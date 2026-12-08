package com.example.data.notification

import com.example.core.logging.VetoLogger
import com.example.data.remote.dto.NotificationDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.mappers.EntityMappers
import com.example.models.VetoNotification
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Production Cloud Firestore-backed NotificationRepository scoped by active user ID.
 */
class FirestoreNotificationRepository(
    initialNotifications: List<VetoNotification> = emptyList(),
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : NotificationRepository {

    private val tag = "FirestoreNotifRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _notifications = MutableStateFlow(initialNotifications)
    override val notifications: StateFlow<List<VetoNotification>> = _notifications.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private var activeUserId: String = ""
    private var notifListener: ListenerRegistration? = null

    override fun setActiveUserId(userId: String) {
        if (activeUserId == userId && notifListener != null) return
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isBlank() || !FirestoreAuthGuard.hasActiveSessionFor(userId)) {
            _notifications.value = emptyList()
            return
        }
        val firestore = firestoreProvider() ?: return
        try {
            notifListener = firestore.collection(FirestoreCollections.NOTIFICATIONS)
                .whereEqualTo("userId", userId)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "Notifications", error, userId) {
                            notifListener?.remove()
                            notifListener = null
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val list = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(NotificationDto::class.java)?.let { dto ->
                                dto.resolvedCreatedAtEpochMs() to EntityMappers.toDomain(dto)
                            }
                        }.sortedByDescending { it.first }
                            .map { it.second }
                        _notifications.value = list
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach notifications listener: ${e.message}")
        }
    }

    override fun markRead(notifId: String) {
        _notifications.value = _notifications.value.map {
            if (it.id == notifId) it.copy(isRead = true) else it
        }
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.NOTIFICATIONS)
                    .document(notifId)
                    .update("isRead", true)
                    .await()
            } catch (e: Throwable) {
                VetoLogger.w(tag, "Failed to mark notification read in Firestore: ${e.message}")
            }
        }
    }

    override fun markAllRead() {
        val unreadIds = _notifications.value.filter { !it.isRead }.map { it.id }
        _notifications.value = _notifications.value.map { it.copy(isRead = true) }
        if (unreadIds.isEmpty()) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val batch = firestore.batch()
                unreadIds.forEach { id ->
                    batch.update(firestore.collection(FirestoreCollections.NOTIFICATIONS).document(id), "isRead", true)
                }
                batch.commit().await()
            } catch (e: Throwable) {
                VetoLogger.w(tag, "Failed to mark all notifications read in Firestore: ${e.message}")
            }
        }
    }

    override fun addNotification(notification: VetoNotification, targetUserId: String) {
        // Zero-trust enforcement: firestore.rules restricts /notifications creation strictly to
        // server-side Admin SDK / Cloud Functions (`allow create: if isAdmin()`).
        // Ordinary clients must never write directly to `/notifications`.
        VetoLogger.w(
            tag,
            "Blocked direct client addNotification(${notification.id}) in Firestore mode; use TrustedNotificationBackend."
        )
    }

    fun cleanup() {
        notifListener?.remove()
        notifListener = null
    }
}
