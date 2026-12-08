package com.example.data.emergency

import com.example.core.logging.VetoLogger
import com.example.core.triage.EmergencyTriageEngine
import com.example.data.remote.dto.EmergencyCaseDto
import com.example.data.remote.dto.EmergencyResponseDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.PendingOperation
import com.example.data.sync.SyncManager
import com.example.models.*
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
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
 * Production Firebase Firestore-backed implementation of EmergencyRepository.
 * Handles realtime triage and emergency cases with zero-latency local fallback.
 */
class FirestoreEmergencyRepository(
    initialCases: List<EmergencyCase> = MockEmergencyRepository().emergencyCases.value,
    initialSavedIds: Set<String>? = null,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val syncManager: SyncManager? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : EmergencyRepository {

    private val tag = "FirestoreEmergencyRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _emergencyCases = MutableStateFlow(initialCases)
    override val emergencyCases: StateFlow<List<EmergencyCase>> = _emergencyCases.asStateFlow()

    private val _draftEmergencyCase = MutableStateFlow<DraftEmergencyCase?>(null)
    override val draftEmergencyCase: StateFlow<DraftEmergencyCase?> = _draftEmergencyCase.asStateFlow()

    private val _reports = MutableStateFlow<List<EmergencyCaseReport>>(emptyList())
    override val reports: StateFlow<List<EmergencyCaseReport>> = _reports.asStateFlow()

    private val _savedCaseIds = MutableStateFlow<Set<String>>(
        initialSavedIds ?: initialCases.filter { it.isSaved }.map { it.id }.toSet().ifEmpty { setOf("emg_1") }
    )
    override val savedCaseIds: StateFlow<Set<String>> = _savedCaseIds.asStateFlow()

    private val _blockedAuthorIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedAuthorIds: StateFlow<Set<String>> = _blockedAuthorIds.asStateFlow()

    private val _notificationEvents = MutableStateFlow<List<EmergencyNotificationEvent>>(emptyList())
    override val notificationEvents: StateFlow<List<EmergencyNotificationEvent>> = _notificationEvents.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private var activeUserId: String = ""
    private var emergencyListener: ListenerRegistration? = null
    private val responseListeners = mutableMapOf<String, ListenerRegistration>()
    private val cachedResponsesByCaseId = mutableMapOf<String, List<EmergencyResponse>>()

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && emergencyListener != null) return
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && FirestoreAuthGuard.hasActiveSessionFor(userId)) {
            attachEmergencyListener()
        } else {
            _emergencyCases.value = emptyList()
            _savedCaseIds.value = emptySet()
        }
    }

    private fun attachEmergencyListener() {
        val firestore = firestoreProvider() ?: return
        try {
            emergencyListener = firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "EmergencyCases", error) {
                            emergencyListener?.remove()
                            emergencyListener = null
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val remoteCases = snapshot.documents.mapNotNull { doc ->
                            try {
                                val dto = doc.toObject(EmergencyCaseDto::class.java)
                                dto?.let {
                                    val domain = EntityMappers.toDomain(it, currentUserId = activeUserId)
                                    val cachedResps = cachedResponsesByCaseId[domain.id]
                                    if (cachedResps != null) {
                                        domain.copy(responses = rankResponses(cachedResps))
                                    } else {
                                        domain
                                    }
                                }
                            } catch (e: Exception) {
                                VetoLogger.w(tag, "Failed to deserialize emergency case ${doc.id}: ${e.message}")
                                null
                            }
                        }
                        _emergencyCases.value = remoteCases
                        _savedCaseIds.value = remoteCases.filter { it.isSaved }.map { it.id }.toSet()
                        VetoLogger.i(tag, "Loaded ${remoteCases.size} emergency cases from Firestore realtime stream.")
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach emergency listener: ${e.message}")
        }
    }

    fun observeEmergencyResponses(caseId: String) {
        if (caseId.isBlank() || responseListeners.containsKey(caseId)) return
        if (!FirestoreAuthGuard.hasActiveSessionFor(activeUserId)) return
        val firestore = firestoreProvider() ?: return
        try {
            val reg = firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                .document(caseId)
                .collection(FirestoreCollections.EMERGENCY_RESPONSES)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "EmergencyResponses", error, caseId) {
                            responseListeners.remove(caseId)?.remove()
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val list = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(EmergencyResponseDto::class.java)?.let {
                                EntityMappers.toDomain(it, currentUserId = activeUserId)
                            }
                        }
                        val ranked = rankResponses(list)
                        cachedResponsesByCaseId[caseId] = ranked
                        _emergencyCases.value = _emergencyCases.value.map { c ->
                            if (c.id == caseId) c.copy(responses = ranked, responsesCount = maxOf(c.responsesCount, ranked.size)) else c
                        }
                    }
                }
            responseListeners[caseId] = reg
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach emergency responses listener for $caseId: ${e.message}")
        }
    }

    override fun getEmergencyCase(id: String): EmergencyCase? {
        return _emergencyCases.value.find { it.id == id }
    }

    override fun createEmergencyCase(case: EmergencyCase) {
        val previous = _emergencyCases.value
        _emergencyCases.value = listOf(case) + previous

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(case)
                    firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                        .document(case.id)
                        .set(dto)
                        .await()
                    VetoLogger.i(tag, "Created emergency case in Firestore: ${case.id}")
                } catch (e: Throwable) {
                    _emergencyCases.value = previous
                    val msg = FirestoreErrorMapper.mapException(e, "EmergencyCase", case.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to create emergency case in Firestore: $msg", e)
                    _repositoryError.value = msg
                    syncManager?.enqueuePendingOperation(
                        PendingOperation(
                            entityType = "emergencyCase",
                            entityId = case.id,
                            action = "CREATE",
                            payloadJson = "{\"chiefEmergency\":\"${case.chiefEmergency}\",\"species\":\"${case.species.name}\"}"
                        )
                    )
                }
            }
        }
    }

    override fun updateEmergencyCase(case: EmergencyCase) {
        _emergencyCases.value = _emergencyCases.value.map { if (it.id == case.id) case else it }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(case)
                    firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                        .document(case.id)
                        .update(
                            mapOf<String, Any?>(
                                "updatedAt" to dto.updatedAt,
                                "status" to dto.status,
                                "priority" to dto.priority,
                                "species" to dto.species,
                                "breed" to dto.breed,
                                "age" to dto.age,
                                "weight" to dto.weight,
                                "sex" to dto.sex,
                                "chiefEmergency" to dto.chiefEmergency,
                                "emergencyCategory" to dto.emergencyCategory,
                                "briefHistory" to dto.briefHistory,
                                "clinicalSigns" to dto.clinicalSigns,
                                "currentMedications" to dto.currentMedications,
                                "allergies" to dto.allergies,
                                "temperature" to dto.temperature,
                                "heartRate" to dto.heartRate,
                                "respiratoryRate" to dto.respiratoryRate,
                                "mucousMembranes" to dto.mucousMembranes,
                                "hydrationStatus" to dto.hydrationStatus,
                                "currentActions" to dto.currentActions,
                                "diagnosticSummary" to dto.diagnosticSummary,
                                "media" to dto.media,
                                "helpRequested" to dto.helpRequested,
                                "redFlags" to dto.redFlags,
                                "timeline" to dto.timeline
                            )
                        )
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "EmergencyCase", case.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to update emergency case in Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun updateEmergencyStatus(caseId: String, status: EmergencyStatus, updatedByUserId: String): Boolean {
        var found = false
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                found = true
                val timelineEvent = EmergencyTimelineEvent(
                    id = "evt_${UUID.randomUUID().toString().take(8)}",
                    caseId = caseId,
                    type = EmergencyTimelineEventType.CLINICAL_UPDATE,
                    title = "Status Changed to ${status.displayName}",
                    description = "Case status transitioned to ${status.displayName} by $updatedByUserId",
                    timestamp = "Just now",
                    performedBy = updatedByUserId
                )
                case.copy(
                    status = status,
                    timeline = listOf(timelineEvent) + case.timeline
                )
            } else case
        }

        if (found) {
            scope.launch {
                val firestore = firestoreProvider()
                if (firestore != null) {
                    try {
                        firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                            .document(caseId)
                            .update("status", status.name)
                            .await()
                    } catch (e: Throwable) {
                        val msg = FirestoreErrorMapper.mapException(e, "EmergencyCase", caseId).userFriendlyMessage()
                        VetoLogger.w(tag, "Failed to update emergency status on Firestore: $msg")
                        _repositoryError.value = msg
                    }
                }
            }
        }
        return found
    }

    override fun deleteEmergencyCase(caseId: String) {
        val previous = _emergencyCases.value
        _emergencyCases.value = previous.filterNot { it.id == caseId }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                        .document(caseId)
                        .delete()
                        .await()
                } catch (e: Throwable) {
                    _emergencyCases.value = previous
                    val msg = FirestoreErrorMapper.mapException(e, "EmergencyCase", caseId).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to delete emergency case on Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun toggleSaveEmergencyCase(caseId: String) {
        val currentSaved = _savedCaseIds.value.toMutableSet()
        val willSave = !currentSaved.contains(caseId)
        if (willSave) currentSaved.add(caseId) else currentSaved.remove(caseId)
        _savedCaseIds.value = currentSaved

        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                val newCount = if (willSave) case.savesCount + 1 else (case.savesCount - 1).coerceAtLeast(0)
                case.copy(isSaved = willSave, savesCount = newCount)
            } else case
        }

        val uid = activeUserId
        if (uid.isBlank()) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val delta = if (willSave) 1L else -1L
                val savedArrayOp = if (willSave) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
                firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                    .document(caseId)
                    .update(
                        mapOf(
                            "savesCount" to FieldValue.increment(delta),
                            "savedByUserIds" to savedArrayOp
                        )
                    )
                    .await()
            } catch (_: Throwable) {}
        }
    }

    override fun recordCaseView(caseId: String) {
        _emergencyCases.value = _emergencyCases.value.map {
            if (it.id == caseId) it.copy(viewsCount = it.viewsCount + 1) else it
        }
    }

    override fun addResponse(caseId: String, response: EmergencyResponse) {
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                val updatedResponses = rankResponses(listOf(response) + case.responses)
                cachedResponsesByCaseId[caseId] = updatedResponses
                case.copy(
                    responses = updatedResponses,
                    responsesCount = case.responsesCount + 1
                )
            } else case
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(response)
                    firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                        .document(caseId)
                        .collection(FirestoreCollections.EMERGENCY_RESPONSES)
                        .document(response.id)
                        .set(dto)
                        .await()

                    firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                        .document(caseId)
                        .update("responsesCount", FieldValue.increment(1))
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "EmergencyResponse", response.id).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to write emergency response to Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun toggleHelpfulResponse(caseId: String, responseId: String, authorUserId: String) {
        var targetCaseAuthorId = ""
        val markedUpdates = mutableMapOf<String, Boolean>()
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                targetCaseAuthorId = case.authorId
                val updatedResponses = case.responses.map { resp ->
                    if (resp.id == responseId) {
                        val newMarked = !resp.isMarkedHelpful
                        val newVotes = if (newMarked && !resp.isMarkedHelpful) resp.helpfulVotes + 1 else resp.helpfulVotes
                        markedUpdates[resp.id] = newMarked
                        resp.copy(isMarkedHelpful = newMarked, helpfulVotes = newVotes)
                    } else {
                        if (resp.isMarkedHelpful) {
                            markedUpdates[resp.id] = false
                        }
                        resp.copy(isMarkedHelpful = false)
                    }
                }
                val ranked = rankResponses(updatedResponses)
                cachedResponsesByCaseId[caseId] = ranked
                case.copy(responses = ranked)
            } else case
        }

        val effectiveUid = activeUserId.ifBlank { authorUserId }
        if (effectiveUid.isBlank() || targetCaseAuthorId != effectiveUid || markedUpdates.isEmpty()) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val responsesCollection = firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                    .document(caseId)
                    .collection(FirestoreCollections.EMERGENCY_RESPONSES)
                markedUpdates.forEach { (respId, marked) ->
                    responsesCollection.document(respId)
                        .update("isMarkedHelpful", marked)
                        .await()
                }
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "EmergencyResponse", responseId).userFriendlyMessage()
                VetoLogger.w(tag, "Failed to update helpful solution mark: $msg")
            }
        }
    }

    override fun toggleVoteHelpful(caseId: String, responseId: String) {
        var nowVoted: Boolean? = null
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                val updatedResponses = case.responses.map { resp ->
                    if (resp.id == responseId) {
                        val isVoted = resp.isVotedHelpfulByMe
                        nowVoted = !isVoted
                        val newVotes = if (isVoted) (resp.helpfulVotes - 1).coerceAtLeast(0) else resp.helpfulVotes + 1
                        resp.copy(isVotedHelpfulByMe = !isVoted, helpfulVotes = newVotes)
                    } else resp
                }
                val ranked = rankResponses(updatedResponses)
                cachedResponsesByCaseId[caseId] = ranked
                case.copy(responses = ranked)
            } else case
        }

        val uid = activeUserId
        val nextVotedState = nowVoted ?: return
        if (uid.isBlank()) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val delta = if (nextVotedState) 1L else -1L
                val voterOp = if (nextVotedState) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
                firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                    .document(caseId)
                    .collection(FirestoreCollections.EMERGENCY_RESPONSES)
                    .document(responseId)
                    .update(
                        mapOf(
                            "helpfulVotes" to FieldValue.increment(delta),
                            "helpfulVotedByUserIds" to voterOp
                        )
                    )
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "EmergencyResponse", responseId).userFriendlyMessage()
                VetoLogger.w(tag, "Failed to toggle helpful vote: $msg")
            }
        }
    }

    override fun reportEmergencyCase(report: EmergencyCaseReport) {
        _reports.value = listOf(report) + _reports.value
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == report.caseId) case.copy(isReported = true) else case
        }

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                    .document(report.caseId)
                    .collection(FirestoreCollections.REPORTS)
                    .document(report.id)
                    .set(
                        mapOf(
                            "id" to report.id,
                            "caseId" to report.caseId,
                            "reportedByUserId" to report.reportedByUserId,
                            "reason" to report.reason.name,
                            "details" to (report.details ?: ""),
                            "timestamp" to report.timestamp
                        )
                    )
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "EmergencyReport", report.id).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    override fun blockAuthor(authorId: String) {
        _blockedAuthorIds.value = _blockedAuthorIds.value + authorId
        _emergencyCases.value = _emergencyCases.value.filterNot { it.authorId == authorId }
    }

    override fun unblockAuthor(authorId: String) {
        _blockedAuthorIds.value = _blockedAuthorIds.value - authorId
    }

    override fun saveDraft(draft: DraftEmergencyCase) {
        _draftEmergencyCase.value = draft
    }

    override fun clearDraft() {
        _draftEmergencyCase.value = null
    }

    override fun getDraft(): DraftEmergencyCase? {
        return _draftEmergencyCase.value
    }

    override fun addTimelineEvent(caseId: String, event: EmergencyTimelineEvent) {
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                case.copy(timeline = listOf(event) + case.timeline)
            } else case
        }
    }

    override fun calculateTriage(case: EmergencyCase): EmergencyTriageResult {
        return EmergencyTriageEngine.evaluate(case)
    }

    override fun escalateEmergency(caseId: String, reason: String, performedBy: String): Boolean {
        return updateEmergencyStatus(caseId, EmergencyStatus.ESCALATED, performedBy)
    }

    override fun resolveEmergency(caseId: String, outcome: String, performedBy: String): Boolean {
        return updateEmergencyStatus(caseId, EmergencyStatus.RESOLVED, performedBy)
    }

    override fun linkChatConversation(caseId: String, conversationId: String) {
        val targetCase = _emergencyCases.value.find { it.id == caseId }
        _emergencyCases.value = _emergencyCases.value.map {
            if (it.id == caseId) it.copy(chatConversationId = conversationId) else it
        }
        if (activeUserId.isBlank() || targetCase?.authorId != activeUserId) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.EMERGENCY_CASES)
                    .document(caseId)
                    .update("chatConversationId", conversationId)
                    .await()
            } catch (_: Throwable) {}
        }
    }

    private fun rankResponses(responses: List<EmergencyResponse>): List<EmergencyResponse> {
        return responses.sortedWith(
            compareByDescending<EmergencyResponse> { it.isMarkedHelpful }
                .thenByDescending { it.authorVerificationStatus == VerificationStatus.VERIFIED }
                .thenByDescending { it.responseType.priorityRank }
                .thenByDescending { it.helpfulVotes }
        )
    }

    fun cleanup() {
        emergencyListener?.remove()
        emergencyListener = null
        responseListeners.values.forEach { it.remove() }
        responseListeners.clear()
        cachedResponsesByCaseId.clear()
    }
}
