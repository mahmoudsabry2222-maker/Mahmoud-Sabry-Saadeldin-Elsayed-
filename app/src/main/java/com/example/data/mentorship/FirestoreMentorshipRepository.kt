package com.example.data.mentorship

import com.example.core.logging.VetoLogger
import com.example.data.remote.dto.MentorProfileDto
import com.example.data.remote.dto.MentorshipRequestDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.PendingOperation
import com.example.data.sync.SyncManager
import com.example.models.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Production Firebase Firestore-backed implementation of MentorshipRepository.
 * Manages verified clinical mentors, mentorship requests, and session linkages.
 */
class FirestoreMentorshipRepository(
    initialMentors: List<MentorProfile> = MockMentorshipRepository().mentors.value,
    initialRequests: List<MentorshipRequest> = MockMentorshipRepository().mentorshipRequests.value,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val syncManager: SyncManager? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : MentorshipRepository {

    private val tag = "FirestoreMentorRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _mentors = MutableStateFlow(initialMentors)
    override val mentors: StateFlow<List<MentorProfile>> = _mentors.asStateFlow()

    private val _mentorshipRequests = MutableStateFlow(initialRequests)
    override val mentorshipRequests: StateFlow<List<MentorshipRequest>> = _mentorshipRequests.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private var activeUserId: String = ""
    private var mentorsListener: ListenerRegistration? = null
    private var requestsListener: ListenerRegistration? = null

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && mentorsListener != null && requestsListener != null) return
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && FirestoreAuthGuard.hasActiveSessionFor(userId)) {
            attachListeners()
        } else {
            _mentors.value = emptyList()
            _mentorshipRequests.value = emptyList()
        }
    }

    private fun attachListeners() {
        val firestore = firestoreProvider() ?: return
        try {
            mentorsListener = firestore.collection(FirestoreCollections.MENTOR_PROFILES)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "MentorProfiles", error) {
                            mentorsListener?.remove()
                            mentorsListener = null
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val remoteMentors = snapshot.documents.mapNotNull { doc ->
                            try {
                                val dto = doc.toObject(MentorProfileDto::class.java)
                                dto?.let {
                                    val mentorUser = User(
                                        id = it.userId.ifBlank { doc.id },
                                        name = it.userName,
                                        title = it.userTitle,
                                        specialty = it.specialty,
                                        experienceYears = it.experienceYears,
                                        verificationStatus = if (it.isVerified) VerificationStatus.VERIFIED else VerificationStatus.UNVERIFIED,
                                        certifications = it.qualifications,
                                        languages = it.languages
                                    )
                                    MentorProfile(
                                        id = it.id.ifBlank { doc.id },
                                        user = mentorUser,
                                        specialty = it.specialty,
                                        experienceYears = it.experienceYears,
                                        isAvailable = it.isAvailable,
                                        isOnline = it.isOnline,
                                        mentorshipAreas = it.mentorshipAreas.mapNotNull { areaName ->
                                            try {
                                                MentorshipArea.valueOf(areaName)
                                            } catch (_: Exception) {
                                                null
                                            }
                                        },
                                        aboutMentorship = it.aboutMentorship,
                                        activeMenteesCount = it.activeMenteesCount,
                                        rating = it.rating,
                                        qualifications = it.qualifications,
                                        speciesExpertise = it.speciesExpertise.mapNotNull { sp ->
                                            try {
                                                Species.valueOf(sp)
                                            } catch (_: Exception) {
                                                null
                                            }
                                        },
                                        languages = it.languages,
                                        isVerified = it.isVerified,
                                        completedSessionsCount = it.completedSessionsCount
                                    )
                                }
                            } catch (_: Exception) {
                                null
                            }
                        }
                        _mentors.value = remoteMentors
                    }
                }

            requestsListener = firestore.collection(FirestoreCollections.MENTORSHIP_REQUESTS)
                .whereEqualTo("menteeId", activeUserId)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "MentorshipRequests", error) {
                            requestsListener?.remove()
                            requestsListener = null
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val remoteReqs = snapshot.documents.mapNotNull { doc ->
                            try {
                                val dto = doc.toObject(MentorshipRequestDto::class.java)
                                dto?.let { EntityMappers.toDomain(it) }
                            } catch (_: Exception) {
                                null
                            }
                        }
                        _mentorshipRequests.value = remoteReqs
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach mentorship listeners: ${e.message}")
        }
    }

    override fun getMentor(id: String): MentorProfile? {
        return _mentors.value.find { it.id == id }
    }

    override fun requestMentorship(
        mentorId: String,
        mentee: User,
        topicArea: MentorshipArea,
        message: String
    ): MentorshipRequest {
        val mentor = getMentor(mentorId)
        val newReq = MentorshipRequest(
            id = "req_${UUID.randomUUID().toString().take(8)}",
            mentorId = mentorId,
            menteeId = mentee.id,
            topicArea = topicArea,
            message = message,
            status = MentorshipRequestStatus.PENDING,
            timestamp = "Just now",
            menteeName = mentee.name,
            mentorName = mentor?.name ?: "Dr. Specialist",
            linkedConversationId = null
        )

        val previous = _mentorshipRequests.value
        _mentorshipRequests.value = listOf(newReq) + previous

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(newReq)
                    firestore.collection(FirestoreCollections.MENTORSHIP_REQUESTS)
                        .document(newReq.id)
                        .set(dto)
                        .await()
                } catch (e: Throwable) {
                    _mentorshipRequests.value = previous
                    val msg = FirestoreErrorMapper.mapException(e, "MentorshipRequest", newReq.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to create mentorship request on Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }

        return newReq
    }

    override fun acceptRequest(requestId: String): MentorshipRequest? {
        var updated: MentorshipRequest? = null
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                val u = req.copy(status = MentorshipRequestStatus.ACCEPTED)
                updated = u
                u
            } else req
        }

        if (updated != null) {
            _mentors.value = _mentors.value.map { mentor ->
                if (mentor.id == updated!!.mentorId) {
                    mentor.copy(activeMenteesCount = mentor.activeMenteesCount + 1)
                } else mentor
            }

            scope.launch {
                val firestore = firestoreProvider()
                if (firestore != null) {
                    try {
                        firestore.collection(FirestoreCollections.MENTORSHIP_REQUESTS)
                            .document(requestId)
                            .update("status", MentorshipRequestStatus.ACCEPTED.name)
                            .await()
                    } catch (e: Throwable) {
                        val msg = FirestoreErrorMapper.mapException(e, "MentorshipRequest", requestId).userFriendlyMessage()
                        VetoLogger.w(tag, "Failed to update mentorship request status: $msg")
                        _repositoryError.value = msg
                    }
                }
            }
        }
        return updated
    }

    override fun rejectRequest(requestId: String): Boolean {
        var updated = false
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                updated = true
                req.copy(status = MentorshipRequestStatus.REJECTED)
            } else req
        }

        if (updated) {
            scope.launch {
                val firestore = firestoreProvider()
                if (firestore != null) {
                    try {
                        firestore.collection(FirestoreCollections.MENTORSHIP_REQUESTS)
                            .document(requestId)
                            .update("status", MentorshipRequestStatus.REJECTED.name)
                            .await()
                    } catch (e: Throwable) {
                        val msg = FirestoreErrorMapper.mapException(e, "MentorshipRequest", requestId).userFriendlyMessage()
                        VetoLogger.w(tag, "Failed to reject mentorship request: $msg")
                        _repositoryError.value = msg
                    }
                }
            }
        }
        return updated
    }

    override fun cancelRequest(requestId: String): Boolean {
        var updated = false
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                updated = true
                req.copy(status = MentorshipRequestStatus.CANCELLED)
            } else req
        }
        if (updated) {
            updateRequestFields(requestId, mapOf("status" to MentorshipRequestStatus.CANCELLED.name))
        }
        return updated
    }

    override fun linkConversationToRequest(requestId: String, conversationId: String): Boolean {
        var updated = false
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                updated = true
                req.copy(linkedConversationId = conversationId)
            } else req
        }
        if (updated) {
            updateRequestFields(requestId, mapOf("linkedConversationId" to conversationId))
        }
        return updated
    }

    override fun completeMentorship(requestId: String): Boolean {
        var updated = false
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                updated = true
                req.copy(status = MentorshipRequestStatus.COMPLETED)
            } else req
        }
        if (updated) {
            updateRequestFields(requestId, mapOf("status" to MentorshipRequestStatus.COMPLETED.name))
        }
        return updated
    }

    private fun updateRequestFields(requestId: String, updates: Map<String, Any>) {
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.MENTORSHIP_REQUESTS)
                    .document(requestId)
                    .update(updates)
                    .await()
            } catch (e: Throwable) {
                VetoLogger.w(tag, "Failed to update mentorship request $requestId: ${e.message}")
            }
        }
    }

    override fun searchMentors(
        query: String,
        specialty: String?,
        species: Species?,
        verifiedOnly: Boolean
    ): List<MentorProfile> {
        val q = query.trim().lowercase()
        return _mentors.value.filter { mentor ->
            val matchesQuery = q.isBlank() ||
                mentor.name.lowercase().contains(q) ||
                mentor.specialty.lowercase().contains(q) ||
                mentor.aboutMentorship.lowercase().contains(q)

            val matchesSpecialty = specialty.isNullOrBlank() || mentor.specialty.equals(specialty, ignoreCase = true)
            val matchesSpecies = species == null || mentor.speciesExpertise.contains(species)
            val matchesVerified = !verifiedOnly || mentor.isVerified

            matchesQuery && matchesSpecialty && matchesSpecies && matchesVerified
        }
    }

    fun cleanup() {
        mentorsListener?.remove()
        mentorsListener = null
        requestsListener?.remove()
        requestsListener = null
    }
}
