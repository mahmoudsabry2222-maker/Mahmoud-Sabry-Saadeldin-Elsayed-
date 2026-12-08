package com.example.core.audit

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.core.logging.VetoLogger
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreDatabaseProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import kotlinx.coroutines.withContext

/**
 * Interface and in-memory engine for recording and observing audit logs in VETO.
 */
interface AuditLogger {
    val auditEvents: StateFlow<List<AuditEvent>>
    val lastPersistenceError: StateFlow<String?>
    fun logEvent(event: AuditEvent)
    suspend fun logEventDurable(event: AuditEvent): BackendResult<AuditEvent>
    fun log(
        eventType: AuditEventType,
        actorId: String,
        targetEntityId: String? = null,
        contextId: String? = null,
        metadata: Map<String, String> = emptyMap()
    ): AuditEvent
    fun getEventsByActor(actorId: String): List<AuditEvent>
    fun getEventsByType(type: AuditEventType): List<AuditEvent>
    fun clearLogs()
}

class DefaultAuditLogger(
    private val maxCapacity: Int = 500,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AuditLogger {

    private val scope = CoroutineScope(ioDispatcher)
    private val _auditEvents = MutableStateFlow<List<AuditEvent>>(emptyList())
    override val auditEvents: StateFlow<List<AuditEvent>> = _auditEvents.asStateFlow()

    private val _lastPersistenceError = MutableStateFlow<String?>(null)
    override val lastPersistenceError: StateFlow<String?> = _lastPersistenceError.asStateFlow()

    override fun logEvent(event: AuditEvent) {
        // In-memory capture ensures immediate local observability
        val current = _auditEvents.value
        val updated = (listOf(event) + current).take(maxCapacity)
        _auditEvents.value = updated
        VetoLogger.i("Audit", "Logged ${event.eventType} by actor=${event.actorId} target=${event.targetEntityId}")

        // Attempt durable remote audit persistence when Firestore is available
        val firestore = firestoreProvider()
        if (firestore != null) {
            scope.launch {
                try {
                    // Privacy & security filter: Never persist secrets, tokens, or credentials
                    val sanitizedMetadata = sanitizeMetadata(event.metadata)
                    val docData = mapOf(
                        "id" to event.id,
                        "eventType" to event.eventType.name,
                        "actorId" to event.actorId,
                        "targetEntityId" to (event.targetEntityId ?: ""),
                        "contextId" to (event.contextId ?: ""),
                        "timestamp" to event.timestamp,
                        "metadata" to sanitizedMetadata
                    )
                    firestore.collection(FirestoreCollections.AUDIT_LOGS)
                        .document(event.id)
                        .set(docData)
                        .await()
                    _lastPersistenceError.value = null
                } catch (e: Exception) {
                    val errMsg = "Remote audit write failed: ${e.message}"
                    VetoLogger.w("Audit", "$errMsg (retained in local memory)")
                    _lastPersistenceError.value = errMsg
                }
            }
        } else {
            VetoLogger.d("Audit", "Firestore unavailable; audit event retained in in-memory buffer (ephemeral offline mode)")
        }
    }

    override suspend fun logEventDurable(event: AuditEvent): BackendResult<AuditEvent> = withContext(ioDispatcher) {
        val current = _auditEvents.value
        val updated = (listOf(event) + current).take(maxCapacity)
        _auditEvents.value = updated
        VetoLogger.i("Audit", "Durable log ${event.eventType} by actor=${event.actorId}")

        val firestore = firestoreProvider()
            ?: return@withContext BackendResult.Error(
                BackendError.OfflineError("Firestore unavailable; audit event retained in local memory buffer.")
            )

        try {
            val sanitizedMetadata = sanitizeMetadata(event.metadata)
            val docData = mapOf(
                "id" to event.id,
                "eventType" to event.eventType.name,
                "actorId" to event.actorId,
                "targetEntityId" to (event.targetEntityId ?: ""),
                "contextId" to (event.contextId ?: ""),
                "timestamp" to event.timestamp,
                "metadata" to sanitizedMetadata
            )
            firestore.collection(FirestoreCollections.AUDIT_LOGS)
                .document(event.id)
                .set(docData)
                .await()
            _lastPersistenceError.value = null
            BackendResult.Success(event)
        } catch (e: Exception) {
            val errMsg = "Remote audit write failed: ${e.message}"
            VetoLogger.w("Audit", errMsg)
            _lastPersistenceError.value = errMsg
            BackendResult.Error(BackendError.ServerError(500, errMsg))
        }
    }

    private fun sanitizeMetadata(metadata: Map<String, String>): Map<String, String> {
        return metadata.filterKeys { key ->
            val lower = key.lowercase()
            !lower.contains("password") &&
                !lower.contains("token") &&
                !lower.contains("secret") &&
                !lower.contains("credential") &&
                !lower.contains("auth")
        }
    }

    override fun log(
        eventType: AuditEventType,
        actorId: String,
        targetEntityId: String?,
        contextId: String?,
        metadata: Map<String, String>
    ): AuditEvent {
        val event = AuditEvent(
            eventType = eventType,
            actorId = actorId,
            targetEntityId = targetEntityId,
            contextId = contextId,
            metadata = metadata
        )
        logEvent(event)
        return event
    }

    override fun getEventsByActor(actorId: String): List<AuditEvent> {
        return _auditEvents.value.filter { it.actorId == actorId }
    }

    override fun getEventsByType(type: AuditEventType): List<AuditEvent> {
        return _auditEvents.value.filter { it.eventType == type }
    }

    override fun clearLogs() {
        _auditEvents.value = emptyList()
    }
}
