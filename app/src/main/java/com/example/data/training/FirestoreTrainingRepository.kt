package com.example.data.training

import com.example.core.location.GeoUtils
import com.example.core.logging.VetoLogger
import com.example.core.validation.TrainingEnrollmentValidator
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.CmeProgressMutationOutcome
import com.example.data.backend.CmeProgressUpdateRequest
import com.example.data.backend.TrustedCmeBackend
import com.example.data.backend.TrustedEnrollmentBackend
import com.example.data.remote.dto.CmeProgressDto
import com.example.data.remote.dto.TrainingDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.SyncManager
import com.example.models.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Production Firebase Firestore-backed implementation of TrainingRepository.
 * Handles veterinary CME/CPD courses, webinars, certificates, and learning streaks.
 *
 * ZERO-TRUST INVARIANTS:
 * - Seat enrollment mutations go exclusively through [TrustedEnrollmentBackend] (`enrollInTraining`).
 * - CME completion, CPD point awards, and certificate issuance go exclusively through [TrustedCmeBackend].
 * - Never writes directly to `/trainings/{id}/enrollments`, `/cmeProgress`, or `/cmeCertificates`.
 */
class FirestoreTrainingRepository(
    initialTrainings: List<Training> = MockTrainingRepository().trainings.value,
    initialEnrolledIds: Set<String> = setOf("train_2"),
    initialSavedIds: Set<String> = setOf("train_1", "train_3"),
    initialCmeProgress: CmeProgress = CmeProgress(
        totalCpdPoints = 24,
        completedTrainingsCount = 2,
        completedClinicalCasesCount = 5,
        certificates = emptyList(),
        learningMinutes = 720,
        currentStreakDays = 6,
        longestStreakDays = 14,
        targetAnnualPoints = 30
    ),
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val syncManager: SyncManager? = null,
    private val trustedEnrollmentBackend: TrustedEnrollmentBackend? = null,
    private val trustedCmeBackend: TrustedCmeBackend? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val trainingsListenerBinder: ((FirebaseFirestore?, (List<Training>?, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val cmeListenerBinder: ((FirebaseFirestore?, String, (CmeProgress?, Boolean, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : TrainingRepository {

    private val tag = "FirestoreTrainingRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _trainings = MutableStateFlow(initialTrainings)
    override val trainings: StateFlow<List<Training>> = _trainings.asStateFlow()

    private val _enrolledTrainingIds = MutableStateFlow<Set<String>>(initialEnrolledIds)
    override val enrolledTrainingIds: StateFlow<Set<String>> = _enrolledTrainingIds.asStateFlow()

    private val _savedTrainingIds = MutableStateFlow<Set<String>>(initialSavedIds)
    override val savedTrainingIds: StateFlow<Set<String>> = _savedTrainingIds.asStateFlow()

    private val _cmeProgress = MutableStateFlow(initialCmeProgress)
    override val cmeProgress: StateFlow<CmeProgress> = _cmeProgress.asStateFlow()

    private var activeUserId: String = ""
    private var trainingsListener: ListenerRegistration? = null
    private var cmeListener: ListenerRegistration? = null

    private val _listenerError = MutableStateFlow<String?>(null)
    val listenerError: StateFlow<String?> = _listenerError.asStateFlow()

    private val _syncState = MutableStateFlow(RepositorySyncState())
    val syncState: StateFlow<RepositorySyncState> = _syncState.asStateFlow()

    private val _cmeSyncState = MutableStateFlow(RepositorySyncState())
    val cmeSyncState: StateFlow<RepositorySyncState> = _cmeSyncState.asStateFlow()

    internal fun configuredCallableEndpoints(): List<String> = buildList {
        val enrollBackend = trustedEnrollmentBackend as? com.example.data.backend.HttpCallableEnrollmentBackend
        if (!enrollBackend?.resolveEndpointUrl().isNullOrBlank()) {
            add("enrollInTraining")
        }
        val cmeBackend = trustedCmeBackend as? com.example.data.backend.HttpCallableCmeBackend
        if (!cmeBackend?.resolveCompleteTrainingUrl().isNullOrBlank()) {
            add("completeTrainingCourse")
        }
        if (!cmeBackend?.resolveUpdateProgressUrl().isNullOrBlank()) {
            add("updateCmeProgress")
        }
    }

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && trainingsListener != null && cmeListener != null) return
        val userChanged = activeUserId != userId
        activeUserId = userId
        _listenerError.value = null
        cleanup()
        if (userId.isNotBlank() && hasSessionCheck(userId)) {
            if (userChanged) {
                _trainings.value = emptyList()
                _cmeProgress.value = CmeProgress()
            }
            attachTrainingsListener()
            attachCmeProgressListener(userId)
        } else {
            _trainings.value = emptyList()
            _enrolledTrainingIds.value = emptySet()
            _savedTrainingIds.value = emptySet()
            _cmeProgress.value = CmeProgress()
            _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
            _cmeSyncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
        }
    }

    fun retry() {
        val targetUserId = activeUserId
        if (targetUserId.isBlank() || !hasSessionCheck(targetUserId)) return
        _listenerError.value = null
        if (trainingsListener == null) {
            attachTrainingsListener()
        }
        if (cmeListener == null) {
            attachCmeProgressListener(targetUserId)
        }
    }

    private fun attachTrainingsListener() {
        if (trainingsListener != null) return
        val customBinder = trainingsListenerBinder
        val firestore = firestoreProvider()
        if (customBinder == null && firestore == null) return
        _syncState.value = RepositorySyncState.loading()
        val onEvent: (List<Training>?, Throwable?) -> Unit = { remoteTrainings, error ->
            if (error != null) {
                val errMsg = FirestoreAuthGuard.handleListenerError(tag, "Trainings", error) {
                    trainingsListener?.remove()
                    trainingsListener = null
                }
                _listenerError.value = errMsg
                _syncState.value = RepositorySyncState.fromError(error, errMsg)
            } else if (remoteTrainings != null) {
                if (!_cmeSyncState.value.isError) {
                    _listenerError.value = null
                }
                _syncState.value = RepositorySyncState.loaded()
                val localDrafts = _trainings.value.filter {
                    it.approvalStatus != TrainingApprovalStatus.APPROVED &&
                        (activeUserId.isBlank() || it.providerUserId == activeUserId)
                }
                _trainings.value = (remoteTrainings + localDrafts).distinctBy { it.id }
            }
        }
        try {
            // Public query explicitly filters approvalStatus == APPROVED to comply with Firestore security rules
            trainingsListener = customBinder?.invoke(firestore, onEvent)
                ?: firestore!!.collection(FirestoreCollections.TRAININGS)
                    .whereEqualTo("approvalStatus", TrainingApprovalStatus.APPROVED.name)
                    .limit(50)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val remoteTrainings = snapshot.documents.mapNotNull { doc ->
                                try {
                                    val dto = doc.toObject(TrainingDto::class.java)
                                    dto?.let { EntityMappers.toDomain(it) }
                                } catch (e: Exception) {
                                    VetoLogger.w(tag, "Failed to parse training doc ${doc.id}: ${e::class.java.simpleName}")
                                    null
                                }
                            }
                            onEvent(remoteTrainings, null)
                        }
                    }
        } catch (e: Throwable) {
            val errMsg = FirestoreAuthGuard.handleListenerError(tag, "Trainings", e) {
                trainingsListener?.remove()
                trainingsListener = null
            }
            _listenerError.value = errMsg
            _syncState.value = RepositorySyncState.fromError(e, errMsg)
        }
    }

    private fun attachCmeProgressListener(userId: String) {
        if (cmeListener != null) return
        val customBinder = cmeListenerBinder
        val firestore = firestoreProvider()
        if (customBinder == null && firestore == null) return
        _cmeSyncState.value = RepositorySyncState.loading()
        val onEvent: (CmeProgress?, Boolean, Throwable?) -> Unit = { progress, exists, error ->
            if (error != null) {
                val errMsg = FirestoreAuthGuard.handleListenerError(tag, "CmeProgress", error, userId) {
                    cmeListener?.remove()
                    cmeListener = null
                }
                _listenerError.value = errMsg
                _cmeSyncState.value = RepositorySyncState.fromError(error, errMsg)
            } else {
                if (!_syncState.value.isError) {
                    _listenerError.value = null
                }
                _cmeSyncState.value = RepositorySyncState.loaded()
                if (exists && progress != null) {
                    _cmeProgress.value = progress
                }
            }
        }
        try {
            cmeListener = customBinder?.invoke(firestore, userId, onEvent)
                ?: firestore!!.collection(FirestoreCollections.CME_PROGRESS)
                    .document(userId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, false, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            if (snapshot.exists()) {
                                val domain = snapshot.toObject(CmeProgressDto::class.java)?.let { EntityMappers.toDomain(it) }
                                onEvent(domain, true, null)
                            } else {
                                onEvent(null, false, null)
                            }
                        }
                    }
        } catch (e: Throwable) {
            val errMsg = FirestoreAuthGuard.handleListenerError(tag, "CmeProgress", e, userId) {
                cmeListener?.remove()
                cmeListener = null
            }
            _listenerError.value = errMsg
            _cmeSyncState.value = RepositorySyncState.fromError(e, errMsg)
        }
    }

    override fun getTraining(id: String): Training? {
        return _trainings.value.find { it.id == id }
    }

    override fun enrollInTraining(trainingId: String, user: User): Boolean {
        VetoLogger.w(
            tag,
            "Legacy direct enrollInTraining() blocked in Firestore mode for trainingId=$trainingId; use enrollInTrainingSecure()."
        )
        return false
    }

    override fun cancelEnrollment(trainingId: String, userId: String): Boolean {
        if (!_enrolledTrainingIds.value.contains(trainingId)) return false
        _enrolledTrainingIds.value = _enrolledTrainingIds.value - trainingId
        _trainings.value = _trainings.value.map {
            if (it.id == trainingId) {
                it.copy(
                    isBooked = false,
                    seatsLeft = it.seatsLeft + 1,
                    seatsReserved = (it.seatsReserved - 1).coerceAtLeast(0)
                )
            } else it
        }
        return true
    }

    override fun completeTraining(trainingId: String, user: User): CmeCertificate? {
        VetoLogger.w(
            tag,
            "Direct synchronous completeTraining() disabled in Firestore mode for trainingId=$trainingId; use completeTrainingSecure()."
        )
        return null
    }

    override fun toggleSaveTraining(trainingId: String) {
        val current = _savedTrainingIds.value.toMutableSet()
        val willSave = !current.contains(trainingId)
        if (willSave) current.add(trainingId) else current.remove(trainingId)
        _savedTrainingIds.value = current

        _trainings.value = _trainings.value.map {
            if (it.id == trainingId) it.copy(isSaved = willSave) else it
        }
    }

    override fun addCpdPoints(points: Int, reason: String) {
        VetoLogger.w(
            tag,
            "Direct client addCpdPoints() ignored in Firestore mode ($reason); CME progress is strictly server-computed."
        )
    }

    override fun addCertificate(certificate: CmeCertificate) {
        VetoLogger.w(
            tag,
            "Direct client addCertificate() ignored in Firestore mode (${certificate.certificateId}); certificates are issued strictly server-side."
        )
    }

    override fun incrementLearningMinutes(minutes: Int) {
        VetoLogger.w(
            tag,
            "Direct client incrementLearningMinutes() ignored in Firestore mode; use updateCmeProgressSecure()."
        )
    }

    override fun getCertificate(certificateId: String): CmeCertificate? {
        return _cmeProgress.value.certificates.find { it.certificateId == certificateId }
    }

    override suspend fun addTraining(training: Training): BackendResult<Training> = withContext(ioDispatcher) {
        val assignedId = if (training.id.isBlank()) "train_${UUID.randomUUID().toString().take(8)}" else training.id
        val finalTraining = training.copy(id = assignedId)
        val firestore = firestoreProvider()
        if (firestore != null) {
            try {
                val dto = EntityMappers.toDto(finalTraining)
                firestore.collection(FirestoreCollections.TRAININGS)
                    .document(assignedId)
                    .set(dto)
                    .await()
            } catch (e: Exception) {
                val mapped = FirestoreErrorMapper.mapException(e, "Training", assignedId)
                VetoLogger.e(tag, "Failed to write training to Firestore: ${mapped.userFriendlyMessage()}", e)
                _listenerError.value = mapped.userFriendlyMessage()
                return@withContext BackendResult.Error(mapped)
            }
        }
        _trainings.value = listOf(finalTraining) + _trainings.value
        BackendResult.Success(finalTraining)
    }

    override suspend fun searchTrainings(filter: TrainingFilter): List<Training> = withContext(ioDispatcher) {
        _trainings.value.mapNotNull { item ->
            if (filter.query.isNotBlank()) {
                val q = filter.query.trim()
                val matchesText = item.title.contains(q, ignoreCase = true) ||
                    item.titleAr.contains(q, ignoreCase = true) ||
                    item.description.contains(q, ignoreCase = true) ||
                    item.specialty.contains(q, ignoreCase = true) ||
                    item.organization.contains(q, ignoreCase = true)
                if (!matchesText) return@mapNotNull null
            }

            if (filter.category != TrainingCategory.ALL && item.category != filter.category) {
                return@mapNotNull null
            }

            if (!filter.specialty.isNullOrBlank() && !item.specialty.contains(filter.specialty, ignoreCase = true)) {
                return@mapNotNull null
            }

            if (filter.format != null && item.format != filter.format) {
                return@mapNotNull null
            }

            if (!filter.governorateId.isNullOrBlank()) {
                if (item.format == TrainingFormat.ONLINE) {
                    if (item.locationDetail?.governorateId != filter.governorateId) return@mapNotNull null
                } else if (item.locationDetail?.governorateId != filter.governorateId) {
                    return@mapNotNull null
                }
            }
            if (!filter.cityId.isNullOrBlank()) {
                if (item.locationDetail?.cityId != filter.cityId) return@mapNotNull null
            }

            if (filter.freeOnly && item.price > 0.0) {
                return@mapNotNull null
            }

            if (filter.availableSeatsOnly && item.seatsLeft <= 0) {
                return@mapNotNull null
            }

            if (filter.approvedOnly && item.approvalStatus != TrainingApprovalStatus.APPROVED) {
                return@mapNotNull null
            }

            val distance = if (filter.userLatitude != null && filter.userLongitude != null &&
                item.locationDetail?.hasValidCoordinates == true
            ) {
                GeoUtils.calculateDistanceKm(
                    filter.userLatitude,
                    filter.userLongitude,
                    item.locationDetail.latitude,
                    item.locationDetail.longitude
                )
            } else null

            if (filter.maxRadiusKm != null) {
                val isOnline = item.format == TrainingFormat.ONLINE
                if (!isOnline && (distance == null || distance > filter.maxRadiusKm)) {
                    return@mapNotNull null
                }
            }

            item.copy(distanceKm = distance)
        }.sortedWith(
            compareBy<Training> { it.distanceKm ?: Double.MAX_VALUE }
                .thenByDescending { it.rating }
        )
    }

    override suspend fun enrollInTrainingSecure(trainingId: String, user: User): BackendResult<TrainingEnrollment> = withContext(ioDispatcher) {
        if (_enrolledTrainingIds.value.contains(trainingId)) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(
                    fieldErrors = mapOf("enrollment" to "You are already enrolled in this training session"),
                    message = "You are already enrolled in this training session"
                )
            )
        }

        val training = getTraining(trainingId)
            ?: return@withContext BackendResult.Error(BackendError.NotFound("Training", trainingId))

        if (training.seatsLeft <= 0) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(
                    fieldErrors = mapOf("seats" to "This training session is fully booked"),
                    message = "This training session is fully booked"
                )
            )
        }

        if (training.approvalStatus != TrainingApprovalStatus.APPROVED) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(
                    fieldErrors = mapOf("approval" to "This training is not approved for public enrollment"),
                    message = "This training is not approved for public enrollment"
                )
            )
        }

        // Authoritative server-side enrollment path exclusively via TrustedEnrollmentBackend
        if (trustedEnrollmentBackend == null) {
            return@withContext BackendResult.Error(
                BackendError.OfflineError(
                    "Authoritative enrollment service is unavailable. Training enrollment requires a verified Cloud Functions backend and does not fall back to direct database writes."
                )
            )
        }

        val backendResult = trustedEnrollmentBackend.enrollInTraining(trainingId, user)
        if (backendResult is BackendResult.Success) {
            _enrolledTrainingIds.value = _enrolledTrainingIds.value + trainingId
            _trainings.value = _trainings.value.map { item ->
                if (item.id == trainingId) {
                    val newSeatsLeft = (item.seatsLeft - 1).coerceAtLeast(0)
                    item.copy(
                        isBooked = true,
                        seatsLeft = newSeatsLeft,
                        seatsReserved = item.seatsTotal - newSeatsLeft
                    )
                } else item
            }
        }
        return@withContext backendResult
    }

    override suspend fun approveTraining(trainingId: String, adminUser: User): BackendResult<Training> = withContext(ioDispatcher) {
        val isAuthorized = adminUser.userType == UserType.SPECIALIST ||
            adminUser.userType == UserType.TRAINER ||
            adminUser.verificationStatus == VerificationStatus.VERIFIED

        if (!isAuthorized) {
            return@withContext BackendResult.Error(
                BackendError.PermissionDenied(
                    action = "approveTraining",
                    requiredRole = "SPECIALIST, TRAINER, or VERIFIED"
                )
            )
        }

        val training = getTraining(trainingId)
            ?: return@withContext BackendResult.Error(BackendError.NotFound("Training", trainingId))

        // Application-level self-approval prevention: An independent reviewer must approve
        val isSelfApproval = (training.providerUserId != null && training.providerUserId == adminUser.id) ||
            training.trainer.id == adminUser.id
        if (isSelfApproval) {
            return@withContext BackendResult.Error(
                BackendError.PermissionDenied(
                    action = "approveTraining",
                    message = "Self-approval is prohibited. An independent reviewer must approve this training session."
                )
            )
        }

        val firestore = firestoreProvider()
        if (firestore != null) {
            try {
                firestore.collection(FirestoreCollections.TRAININGS)
                    .document(trainingId)
                    .update("approvalStatus", TrainingApprovalStatus.APPROVED.name)
                    .await()
            } catch (e: Exception) {
                VetoLogger.w(tag, "Failed to update approvalStatus on Firestore: ${e.message}")
                val mappedError = FirestoreErrorMapper.mapException(e, "Training", trainingId)
                return@withContext BackendResult.Error(mappedError)
            }
        }

        val updated = training.copy(approvalStatus = TrainingApprovalStatus.APPROVED)
        _trainings.value = _trainings.value.map {
            if (it.id == trainingId) updated else it
        }
        BackendResult.Success(updated)
    }

    override suspend fun completeTrainingSecure(
        trainingId: String,
        user: User,
        completionConfirmed: Boolean
    ): BackendResult<CmeCertificate> = withContext(ioDispatcher) {
        val backend = trustedCmeBackend
            ?: return@withContext BackendResult.Error(
                BackendError.OfflineError(
                    "Authoritative CME completion service is unavailable. Completing courses and issuing certificates requires the Cloud Functions backend."
                )
            )

        val result = backend.completeTrainingCourse(
            trainingId = trainingId,
            completionConfirmed = completionConfirmed,
            completedPercentage = if (completionConfirmed) 100 else 0
        )

        when (result) {
            is BackendResult.Success -> {
                val outcome = result.data
                outcome.cmeProgress?.let { serverProgress ->
                    _cmeProgress.value = serverProgress
                } ?: run {
                    val prev = _cmeProgress.value
                    _cmeProgress.value = prev.copy(
                        totalCpdPoints = prev.totalCpdPoints + outcome.certificate.cpdPoints,
                        completedTrainingsCount = prev.completedTrainingsCount + 1,
                        certificates = listOf(outcome.certificate) + prev.certificates.filter {
                            it.certificateId != outcome.certificate.certificateId
                        }
                    )
                }
                _trainings.value = _trainings.value.map { item ->
                    if (item.id == trainingId) item.copy(isCompleted = true) else item
                }
                BackendResult.Success(outcome.certificate)
            }
            is BackendResult.Error -> result
            is BackendResult.Loading -> BackendResult.Error(BackendError.UnknownError("Unexpected loading state"))
        }
    }

    override suspend fun updateCmeProgressSecure(
        request: CmeProgressUpdateRequest
    ): BackendResult<CmeProgressMutationOutcome> = withContext(ioDispatcher) {
        val backend = trustedCmeBackend
            ?: return@withContext BackendResult.Error(
                BackendError.OfflineError(
                    "Authoritative CME progress service is unavailable."
                )
            )

        val result = backend.updateCmeProgress(request)
        if (result is BackendResult.Success) {
            _cmeProgress.value = result.data.cmeProgress
        }
        result
    }

    fun cleanup() {
        trainingsListener?.remove()
        trainingsListener = null
        cmeListener?.remove()
        cmeListener = null
        _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
        _cmeSyncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
    }
}
