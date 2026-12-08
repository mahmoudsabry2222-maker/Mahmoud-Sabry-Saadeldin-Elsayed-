package com.example.data.clinic

import com.example.core.location.GeoUtils
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.remote.dto.ClinicDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.remote.mappers.EntityMappers
import com.example.models.Clinic
import com.example.models.VerificationStatus
import com.example.models.VeterinaryFacilityType
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Production Cloud Firestore implementation of ClinicRepository.
 * Manages queries, real-time snapshot listener, and distance-based filtering.
 */
class FirestoreClinicRepository(
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val mockFallback: MockClinicRepository = MockClinicRepository(),
    private val allowMockFallback: Boolean = true,
    private val clinicsListenerBinder: ((FirebaseFirestore?, (List<Clinic>?, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : ClinicRepository {

    private val tag = "FirestoreClinicRepo"

    private val _clinics = MutableStateFlow<List<Clinic>>(emptyList())
    override val clinics: StateFlow<List<Clinic>> = _clinics.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private val _syncState = MutableStateFlow(RepositorySyncState())
    val syncState: StateFlow<RepositorySyncState> = _syncState.asStateFlow()

    private var activeUserId: String = ""
    private var clinicsListener: ListenerRegistration? = null

    init {
        if (allowMockFallback) {
            attachClinicsListener()
        }
    }

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && clinicsListener != null) return
        val userChanged = activeUserId != userId
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && (allowMockFallback || hasSessionCheck(userId))) {
            if (userChanged && !allowMockFallback) {
                _clinics.value = emptyList()
            }
            attachClinicsListener()
        } else if (!allowMockFallback) {
            _clinics.value = emptyList()
            _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
        }
    }

    fun retry() {
        if (!allowMockFallback && (activeUserId.isBlank() || !hasSessionCheck(activeUserId))) return
        if (clinicsListener != null) return
        _repositoryError.value = null
        attachClinicsListener()
    }

    private fun attachClinicsListener() {
        if (clinicsListener != null) return
        val customBinder = clinicsListenerBinder
        val fs = firestoreProvider()
        if (customBinder == null && fs == null) {
            _clinics.value = if (allowMockFallback) mockFallback.clinics.value else emptyList()
            return
        }
        _syncState.value = RepositorySyncState.loading()
        val onEvent: (List<Clinic>?, Throwable?) -> Unit = { list, error ->
            if (error != null) {
                val msg = FirestoreAuthGuard.handleListenerError(tag, "Clinics", error) {
                    cleanup()
                }
                _repositoryError.value = msg
                _syncState.value = RepositorySyncState.fromError(error, msg)
                if (_clinics.value.isEmpty() && allowMockFallback) {
                    _clinics.value = mockFallback.clinics.value
                }
            } else if (list != null) {
                _repositoryError.value = null
                _syncState.value = RepositorySyncState.loaded()
                _clinics.value = if (list.isNotEmpty() || !allowMockFallback) list else mockFallback.clinics.value
            }
        }
        try {
            clinicsListener = customBinder?.invoke(fs, onEvent)
                ?: fs!!.collection(FirestoreCollections.CLINICS)
                    .whereEqualTo("isActive", true)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val list = snapshot.documents.mapNotNull { doc ->
                                doc.toObject(ClinicDto::class.java)?.let { EntityMappers.toDomain(it) }
                            }
                            onEvent(list, null)
                        }
                    }
        } catch (e: Throwable) {
            val msg = FirestoreAuthGuard.handleListenerError(tag, "Clinics", e) {
                cleanup()
            }
            _repositoryError.value = msg
            _syncState.value = RepositorySyncState.fromError(e, msg)
        }
    }

    fun cleanup() {
        clinicsListener?.remove()
        clinicsListener = null
        _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
    }

    override fun observeClinics(): Flow<List<Clinic>> = callbackFlow {
        val fs = firestoreProvider()
        if (fs == null) {
            trySend(_clinics.value.ifEmpty { if (allowMockFallback) mockFallback.clinics.value else emptyList() })
            awaitClose { }
            return@callbackFlow
        }
        var activeFlowListener: ListenerRegistration? = null
        activeFlowListener = fs.collection(FirestoreCollections.CLINICS)
            .whereEqualTo("isActive", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val msg = FirestoreAuthGuard.handleListenerError(tag, "ClinicsStream", error) {
                        activeFlowListener?.remove()
                        activeFlowListener = null
                    }
                    _repositoryError.value = msg
                    _syncState.value = RepositorySyncState.fromError(error, msg)
                    if (allowMockFallback) {
                        trySend(_clinics.value.ifEmpty { mockFallback.clinics.value })
                    } else if (_clinics.value.isNotEmpty()) {
                        trySend(_clinics.value)
                    }
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(ClinicDto::class.java)?.let { EntityMappers.toDomain(it) }
                    }
                    val result = if (list.isNotEmpty() || !allowMockFallback) list else mockFallback.clinics.value
                    _clinics.value = result
                    _repositoryError.value = null
                    _syncState.value = RepositorySyncState.loaded()
                    trySend(result)
                }
            }
        awaitClose { activeFlowListener?.remove() }
    }

    override suspend fun getClinics(): BackendResult<List<Clinic>> {
        val fs = firestoreProvider()
            ?: return if (allowMockFallback) BackendResult.Success(mockFallback.clinics.value) else BackendResult.Success(emptyList())
        return try {
            val snapshot = fs.collection(FirestoreCollections.CLINICS)
                .whereEqualTo("isActive", true)
                .get()
                .await()

            val list = snapshot.documents.mapNotNull { doc ->
                doc.toObject(ClinicDto::class.java)?.let { EntityMappers.toDomain(it) }
            }
            BackendResult.Success(if (list.isNotEmpty() || !allowMockFallback) list else mockFallback.clinics.value)
        } catch (e: Exception) {
            val fallback = if (allowMockFallback) mockFallback.clinics.value else emptyList()
            if (fallback.isNotEmpty()) BackendResult.Success(fallback)
            else BackendResult.Error(FirestoreErrorMapper.mapException(e, "clinics", "all"))
        }
    }

    override suspend fun getClinic(id: String): BackendResult<Clinic> {
        val fs = firestoreProvider()
            ?: return if (allowMockFallback) mockFallback.getClinic(id) else BackendResult.Error(BackendError.NotFound("Clinic", id))
        return try {
            val doc = fs.collection(FirestoreCollections.CLINICS).document(id).get().await()
            val dto = doc.toObject(ClinicDto::class.java)
            if (dto != null) {
                BackendResult.Success(EntityMappers.toDomain(dto))
            } else if (allowMockFallback) {
                mockFallback.getClinic(id)
            } else {
                BackendResult.Error(BackendError.NotFound("Clinic", id))
            }
        } catch (e: Exception) {
            if (allowMockFallback) {
                val fallbackResult = mockFallback.getClinic(id)
                if (fallbackResult is BackendResult.Success) return fallbackResult
            }
            BackendResult.Error(FirestoreErrorMapper.mapException(e, "clinics", id))
        }
    }

    override suspend fun getClinicsByGovernorate(governorateId: String): BackendResult<List<Clinic>> {
        val current = if (allowMockFallback) _clinics.value.ifEmpty { mockFallback.clinics.value } else _clinics.value
        val filtered = current.filter {
            it.location.governorateId.equals(governorateId, ignoreCase = true)
        }
        return BackendResult.Success(filtered)
    }

    override suspend fun getClinicsByCity(cityId: String): BackendResult<List<Clinic>> {
        val current = if (allowMockFallback) _clinics.value.ifEmpty { mockFallback.clinics.value } else _clinics.value
        val filtered = current.filter {
            it.location.cityId.equals(cityId, ignoreCase = true)
        }
        return BackendResult.Success(filtered)
    }

    override suspend fun getNearbyClinics(
        latitude: Double,
        longitude: Double,
        radiusKm: Double
    ): BackendResult<List<Clinic>> {
        if (!GeoUtils.isValidCoordinate(latitude, longitude)) {
            return BackendResult.Success(emptyList())
        }

        val all = if (allowMockFallback) _clinics.value.ifEmpty { mockFallback.clinics.value } else _clinics.value
        val nearby = all.mapNotNull { clinic ->
            val dist = GeoUtils.calculateDistanceToClinic(latitude, longitude, clinic)
            if (dist != null && dist <= radiusKm) {
                clinic.copy(distanceKm = dist)
            } else null
        }.sortedBy { it.distanceKm }

        return BackendResult.Success(nearby)
    }

    override suspend fun getEmergencyClinics(
        latitude: Double?,
        longitude: Double?,
        radiusKm: Double?
    ): BackendResult<List<Clinic>> {
        val all = if (allowMockFallback) _clinics.value.ifEmpty { mockFallback.clinics.value } else _clinics.value
        val emergencyOnly = all.filter {
            it.emergencyAvailable || it.facilityType == VeterinaryFacilityType.EMERGENCY_CENTER
        }

        val result = if (latitude != null && longitude != null && GeoUtils.isValidCoordinate(latitude, longitude)) {
            emergencyOnly.map { clinic ->
                val dist = GeoUtils.calculateDistanceToClinic(latitude, longitude, clinic)
                clinic.copy(distanceKm = dist)
            }.let { list ->
                if (radiusKm != null) list.filter { (it.distanceKm ?: Double.MAX_VALUE) <= radiusKm }
                else list
            }.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
        } else {
            emergencyOnly
        }

        return BackendResult.Success(result)
    }

    override suspend fun searchClinics(filter: ClinicFilter): BackendResult<List<Clinic>> {
        val all = if (allowMockFallback) _clinics.value.ifEmpty { mockFallback.clinics.value } else _clinics.value
        val userLat = filter.userLatitude
        val userLon = filter.userLongitude
        val hasUserLocation = userLat != null && userLon != null && GeoUtils.isValidCoordinate(userLat, userLon)

        val filtered = all.filter { clinic ->
            val matchesQuery = filter.query.isBlank() ||
                    clinic.name.contains(filter.query, ignoreCase = true) ||
                    clinic.nameAr.contains(filter.query, ignoreCase = true) ||
                    clinic.description.contains(filter.query, ignoreCase = true) ||
                    clinic.services.any { it.contains(filter.query, ignoreCase = true) }

            val matchesGov = filter.governorateId.isNullOrBlank() ||
                    clinic.location.governorateId.equals(filter.governorateId, ignoreCase = true)

            val matchesCity = filter.cityId.isNullOrBlank() ||
                    clinic.location.cityId.equals(filter.cityId, ignoreCase = true)

            val matchesType = filter.facilityType == null || clinic.facilityType == filter.facilityType

            val matchesEmergency = !filter.emergencyOnly || clinic.emergencyAvailable || clinic.facilityType == VeterinaryFacilityType.EMERGENCY_CENTER

            val matchesVerified = !filter.verifiedOnly || clinic.verificationStatus == VerificationStatus.VERIFIED

            val matchesSpecies = filter.speciesFilter == null || clinic.supportedSpecies.contains(filter.speciesFilter)

            val matchesService = filter.serviceFilter.isNullOrBlank() ||
                    clinic.services.any { it.contains(filter.serviceFilter, ignoreCase = true) }

            matchesQuery && matchesGov && matchesCity && matchesType && matchesEmergency && matchesVerified && matchesSpecies && matchesService
        }.map { clinic ->
            if (hasUserLocation) {
                val dist = GeoUtils.calculateDistanceToClinic(userLat!!, userLon!!, clinic)
                clinic.copy(distanceKm = dist)
            } else {
                clinic
            }
        }.filter { clinic ->
            if (hasUserLocation && filter.maxRadiusKm != null) {
                (clinic.distanceKm ?: Double.MAX_VALUE) <= filter.maxRadiusKm
            } else {
                true
            }
        }.sortedWith(compareBy<Clinic> { it.distanceKm ?: Double.MAX_VALUE }
            .thenByDescending { it.verificationStatus == VerificationStatus.VERIFIED }
            .thenByDescending { it.emergencyAvailable }
            .thenByDescending { it.rating }
        )

        return BackendResult.Success(filtered)
    }

    override suspend fun addClinic(clinic: Clinic): BackendResult<Clinic> {
        val previous = _clinics.value
        _clinics.value = listOf(clinic) + previous.filterNot { it.id == clinic.id }
        val fs = firestoreProvider()
            ?: return if (allowMockFallback) mockFallback.addClinic(clinic) else {
                _clinics.value = previous
                BackendResult.Error(BackendError.OfflineError("Firestore is unavailable to save clinic."))
            }
        return try {
            val dto = EntityMappers.toDto(clinic)
            fs.collection(FirestoreCollections.CLINICS).document(clinic.id).set(dto).await()
            BackendResult.Success(clinic)
        } catch (e: Exception) {
            if (allowMockFallback) {
                mockFallback.addClinic(clinic)
            } else {
                _clinics.value = previous
            }
            val err = FirestoreErrorMapper.mapException(e, "clinics", clinic.id)
            _repositoryError.value = err.userFriendlyMessage()
            BackendResult.Error(err)
        }
    }
}
