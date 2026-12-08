package com.example.data.chat

import com.example.core.logging.VetoLogger
import com.example.data.MockData
import com.example.data.remote.dto.ChatMessageDto
import com.example.data.remote.dto.ConversationDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.PendingOperation
import com.example.data.sync.SyncManager
import com.example.models.*
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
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
import java.util.UUID

/**
 * Production Firebase Firestore-backed implementation of ChatRepository.
 * Supports realtime conversations, direct messaging, context attachments, and offline caching.
 */
class FirestoreChatRepository(
    initialChats: List<Conversation> = MockData.initialChats,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val syncManager: SyncManager? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val conversationsListenerBinder: ((FirebaseFirestore?, String, (List<Conversation>?, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : ChatRepository {

    private val tag = "FirestoreChatRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _conversations = MutableStateFlow(initialChats)
    override val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _blockedUserIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedUserIds: StateFlow<Set<String>> = _blockedUserIds.asStateFlow()

    private val _reports = MutableStateFlow<List<MessageReport>>(emptyList())
    override val reports: StateFlow<List<MessageReport>> = _reports.asStateFlow()

    private val _notificationEvents = MutableStateFlow<List<ChatNotificationEvent>>(emptyList())
    override val notificationEvents: StateFlow<List<ChatNotificationEvent>> = _notificationEvents.asStateFlow()

    private val _drafts = MutableStateFlow<Map<String, String>>(emptyMap())
    override val drafts: StateFlow<Map<String, String>> = _drafts.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private val _syncState = MutableStateFlow(RepositorySyncState())
    val syncState: StateFlow<RepositorySyncState> = _syncState.asStateFlow()

    private var activeUserId: String = ""
    private var conversationsListener: ListenerRegistration? = null
    private val messageListeners = mutableMapOf<String, ListenerRegistration>()
    private val cachedMessagesByConvId = mutableMapOf<String, List<Message>>()

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && conversationsListener != null) return
        val userChanged = activeUserId != userId
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && hasSessionCheck(userId)) {
            if (userChanged) {
                _conversations.value = emptyList()
            }
            attachConversationsListener(userId)
        } else {
            _conversations.value = emptyList()
            _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
        }
    }

    fun retry() {
        val targetUserId = activeUserId
        if (targetUserId.isBlank() || !hasSessionCheck(targetUserId)) return
        if (conversationsListener != null) return
        _repositoryError.value = null
        attachConversationsListener(targetUserId)
    }

    private fun attachConversationsListener(userId: String) {
        if (conversationsListener != null) return
        val customBinder = conversationsListenerBinder
        val firestore = firestoreProvider()
        if (customBinder == null && firestore == null) return
        _syncState.value = RepositorySyncState.loading()
        val onEvent: (List<Conversation>?, Throwable?) -> Unit = { remoteConvs, error ->
            if (error != null) {
                val msg = FirestoreAuthGuard.handleListenerError(tag, "Conversations", error, userId) {
                    conversationsListener?.remove()
                    conversationsListener = null
                }
                _repositoryError.value = msg
                _syncState.value = RepositorySyncState.fromError(error, msg)
            } else if (remoteConvs != null) {
                val currentMap = _conversations.value.associateBy { it.id }
                val merged = remoteConvs.map { remote ->
                    val cachedMsgs = cachedMessagesByConvId[remote.id]
                        ?: currentMap[remote.id]?.messages
                        ?: remote.messages
                    remote.copy(messages = cachedMsgs)
                }
                _conversations.value = merged
                _repositoryError.value = null
                _syncState.value = RepositorySyncState.loaded()
            }
        }
        try {
            conversationsListener = customBinder?.invoke(firestore, userId, onEvent)
                ?: firestore!!.collection(FirestoreCollections.CONVERSATIONS)
                    .whereArrayContains("participantIds", userId)
                    .limit(50)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val remoteConvs = snapshot.documents.mapNotNull { doc ->
                                try {
                                    val dto = doc.toObject(ConversationDto::class.java)
                                    dto?.let { EntityMappers.toDomain(it, currentUserId = userId) to it.updatedAtMillis }
                                } catch (e: Exception) {
                                    VetoLogger.w(tag, "Failed to parse conversation doc ${doc.id}: ${e::class.java.simpleName}")
                                    null
                                }
                            }.sortedByDescending { it.second }.map { it.first }
                            onEvent(remoteConvs, null)
                        }
                    }
        } catch (e: Throwable) {
            val msg = FirestoreAuthGuard.handleListenerError(tag, "Conversations", e, userId) {
                conversationsListener?.remove()
                conversationsListener = null
            }
            _repositoryError.value = msg
            _syncState.value = RepositorySyncState.fromError(e, msg)
        }
    }

    fun observeMessages(conversationId: String) {
        if (conversationId.isBlank() || messageListeners.containsKey(conversationId)) return
        if (!FirestoreAuthGuard.hasActiveSessionFor(activeUserId)) return
        val firestore = firestoreProvider() ?: return
        try {
            val reg = firestore.collection(FirestoreCollections.CONVERSATIONS)
                .document(conversationId)
                .collection(FirestoreCollections.MESSAGES)
                .orderBy("createdAtMillis", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "Messages", error, conversationId) {
                            messageListeners.remove(conversationId)?.remove()
                        }
                        _repositoryError.value = msg
                        _syncState.value = RepositorySyncState.fromError(error, msg)
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val msgs = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(ChatMessageDto::class.java)?.let {
                                EntityMappers.toDomain(it, currentUserId = activeUserId)
                            }
                        }
                        cachedMessagesByConvId[conversationId] = msgs
                        _conversations.value = _conversations.value.map { conv ->
                            if (conv.id == conversationId) conv.copy(messages = msgs) else conv
                        }
                        _repositoryError.value = null
                    }
                }
            messageListeners[conversationId] = reg
        } catch (e: Throwable) {
            val msg = FirestoreAuthGuard.handleListenerError(tag, "Messages", e, conversationId) {
                messageListeners.remove(conversationId)?.remove()
            }
            _repositoryError.value = msg
            _syncState.value = RepositorySyncState.fromError(e, msg)
        }
    }

    override fun getConversation(id: String): Conversation? {
        return _conversations.value.find { it.id == id }
    }

    override fun getMessages(conversationId: String): List<Message> {
        return _conversations.value.find { it.id == conversationId }?.messages ?: emptyList()
    }

    override fun createDirectConversation(currentUserId: String, targetUser: User): Conversation {
        val existing = _conversations.value.find { conv ->
            conv.type == ConversationType.DIRECT &&
                (conv.participantIds.contains(targetUser.id) || conv.participantUser?.id == targetUser.id)
        }
        if (existing != null) return existing

        val newId = "conv_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val newConv = Conversation(
            id = newId,
            type = ConversationType.DIRECT,
            participantIds = listOf(currentUserId, targetUser.id).distinct(),
            participants = listOf(targetUser),
            title = targetUser.name,
            subtitle = targetUser.specialty,
            avatarReference = targetUser.avatarUrl ?: targetUser.avatarInitials,
            createdAt = "Just now",
            updatedAt = "Just now",
            lastMessage = "Started direct consultation",
            lastMessageAt = "Just now",
            lastMessageTime = "Just now",
            unreadCount = 0,
            participantUser = targetUser,
            messages = emptyList()
        )

        _conversations.value = listOf(newConv) + _conversations.value

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(newConv).copy(updatedAtMillis = now)
                    firestore.collection(FirestoreCollections.CONVERSATIONS)
                        .document(newId)
                        .set(dto)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Conversation", newId).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to create conversation in Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }

        return newConv
    }

    override fun createOrGetContextualConversation(
        type: ConversationType,
        contextId: String,
        title: String,
        subtitle: String,
        participantUser: User?,
        initialMessage: String?,
        currentUserId: String,
        sender: User?
    ): Conversation {
        val existing = _conversations.value.find { conv ->
            conv.type == type && conv.contextId == contextId
        }
        if (existing != null) return existing

        val newId = "conv_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val participants = listOfNotNull(participantUser)
        val effectiveUserId = currentUserId.ifBlank { activeUserId }
        val participantIds = listOfNotNull(effectiveUserId.takeIf { it.isNotBlank() }, participantUser?.id).distinct()

        val initialMsgObj = if (!initialMessage.isNullOrBlank()) {
            val resolvedSender = sender ?: User(
                id = effectiveUserId,
                name = "Veterinary Colleague",
                title = "Veterinarian"
            )
            Message(
                id = "msg_${UUID.randomUUID().toString().take(8)}",
                conversationId = newId,
                senderId = resolvedSender.id,
                senderName = resolvedSender.name,
                content = initialMessage,
                timestamp = "Just now",
                isFromMe = true,
                isRead = true,
                senderVerificationStatus = resolvedSender.verificationStatus,
                type = MessageType.TEXT,
                createdAt = "Just now",
                status = MessageStatus.SENT
            )
        } else null

        val newConv = Conversation(
            id = newId,
            type = type,
            participantIds = participantIds,
            participants = participants,
            title = title,
            subtitle = subtitle,
            avatarReference = participantUser?.avatarUrl ?: participantUser?.avatarInitials ?: "VT",
            createdAt = "Just now",
            updatedAt = "Just now",
            lastMessage = initialMessage ?: "Consultation channel opened",
            lastMessageAt = "Just now",
            lastMessageTime = "Just now",
            unreadCount = 0,
            contextId = contextId,
            participantUser = participantUser,
            messages = listOfNotNull(initialMsgObj)
        )

        if (initialMsgObj != null) {
            cachedMessagesByConvId[newId] = listOf(initialMsgObj)
        }
        _conversations.value = listOf(newConv) + _conversations.value

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(newConv).copy(updatedAtMillis = now)
                    val convRef = firestore.collection(FirestoreCollections.CONVERSATIONS).document(newId)
                    convRef.set(dto).await()

                    if (initialMsgObj != null) {
                        val msgDto = EntityMappers.toDto(initialMsgObj).copy(createdAtMillis = now + 1)
                        convRef.collection(FirestoreCollections.MESSAGES)
                            .document(initialMsgObj.id)
                            .set(msgDto)
                            .await()
                    }
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Conversation", newId).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to create contextual conversation in Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }

        return newConv
    }

    override fun sendMessage(
        conversationId: String,
        content: String,
        sender: User,
        type: MessageType,
        replyToMessageId: String?,
        mediaReferences: List<String>,
        contextReferenceId: String?,
        contextReferenceTitle: String?
    ): Message {
        val msgId = "msg_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val message = Message(
            id = msgId,
            conversationId = conversationId,
            senderId = sender.id,
            senderName = sender.name,
            content = content,
            timestamp = "Just now",
            isFromMe = true,
            isRead = true,
            senderVerificationStatus = sender.verificationStatus,
            type = type,
            mediaReferences = mediaReferences,
            replyToMessageId = replyToMessageId,
            createdAt = "Just now",
            status = MessageStatus.SENT,
            contextReferenceId = contextReferenceId,
            contextReferenceTitle = contextReferenceTitle
        )

        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) {
                val updatedMsgs = conv.messages + message
                cachedMessagesByConvId[conversationId] = updatedMsgs
                conv.copy(
                    messages = updatedMsgs,
                    lastMessage = content,
                    lastMessageAt = "Just now",
                    lastMessageTime = "Just now",
                    updatedAt = "Just now"
                )
            } else conv
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(message).copy(createdAtMillis = now)
                    firestore.collection(FirestoreCollections.CONVERSATIONS)
                        .document(conversationId)
                        .collection(FirestoreCollections.MESSAGES)
                        .document(msgId)
                        .set(dto)
                        .await()

                    firestore.collection(FirestoreCollections.CONVERSATIONS)
                        .document(conversationId)
                        .update(
                            mapOf(
                                "lastMessage" to content,
                                "lastMessageAt" to "Just now",
                                "updatedAt" to "Just now",
                                "updatedAtMillis" to now
                            )
                        )
                        .await()
                } catch (e: Throwable) {
                    val errMsg = FirestoreErrorMapper.mapException(e, "Message", msgId).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to write chat message to Firestore: $errMsg", e)
                    _repositoryError.value = errMsg
                    syncManager?.enqueuePendingOperation(
                        PendingOperation(
                            entityType = "chatMessage",
                            entityId = msgId,
                            action = "CREATE",
                            payloadJson = "{\"conversationId\":\"$conversationId\",\"content\":\"$content\"}"
                        )
                    )
                }
            }
        }

        return message
    }

    override fun replyToMessage(
        conversationId: String,
        replyToMessageId: String,
        content: String,
        sender: User
    ): Message {
        return sendMessage(
            conversationId = conversationId,
            content = content,
            sender = sender,
            replyToMessageId = replyToMessageId
        )
    }

    override fun editMessage(
        conversationId: String,
        messageId: String,
        newContent: String,
        senderId: String
    ): Boolean {
        var edited = false
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) {
                val updatedMessages = conv.messages.map { msg ->
                    if (msg.id == messageId && msg.senderId == senderId) {
                        edited = true
                        msg.copy(content = newContent, isEdited = true, editedAt = "Just now")
                    } else msg
                }
                cachedMessagesByConvId[conversationId] = updatedMessages
                conv.copy(messages = updatedMessages)
            } else conv
        }

        if (edited) {
            scope.launch {
                val firestore = firestoreProvider()
                if (firestore != null) {
                    try {
                        firestore.collection(FirestoreCollections.CONVERSATIONS)
                            .document(conversationId)
                            .collection(FirestoreCollections.MESSAGES)
                            .document(messageId)
                            .update(mapOf("content" to newContent, "isEdited" to true, "editedAt" to "Just now"))
                            .await()
                    } catch (e: Throwable) {
                        val msg = FirestoreErrorMapper.mapException(e, "Message", messageId).userFriendlyMessage()
                        VetoLogger.w(tag, "Failed to edit message in Firestore: $msg")
                        _repositoryError.value = msg
                    }
                }
            }
        }
        return edited
    }

    override fun deleteMessage(
        conversationId: String,
        messageId: String,
        senderId: String
    ): Boolean {
        var deleted = false
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) {
                val updatedMessages = conv.messages.filterNot {
                    if (it.id == messageId && it.senderId == senderId) {
                        deleted = true
                        true
                    } else false
                }
                cachedMessagesByConvId[conversationId] = updatedMessages
                conv.copy(messages = updatedMessages)
            } else conv
        }

        if (deleted) {
            scope.launch {
                val firestore = firestoreProvider()
                if (firestore != null) {
                    try {
                        firestore.collection(FirestoreCollections.CONVERSATIONS)
                            .document(conversationId)
                            .collection(FirestoreCollections.MESSAGES)
                            .document(messageId)
                            .delete()
                            .await()
                    } catch (e: Throwable) {
                        val msg = FirestoreErrorMapper.mapException(e, "Message", messageId).userFriendlyMessage()
                        VetoLogger.w(tag, "Failed to delete message in Firestore: $msg")
                        _repositoryError.value = msg
                    }
                }
            }
        }
        return deleted
    }

    override fun markConversationAsRead(conversationId: String) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) it.copy(unreadCount = 0) else it
        }
        val uid = activeUserId
        if (uid.isNotBlank()) {
            updateConversationFieldPath(conversationId, FieldPath.of("unreadCountByUser", uid), 0)
        }
    }

    override fun archiveConversation(conversationId: String) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) it.copy(isArchived = true) else it
        }
        val uid = activeUserId
        if (uid.isNotBlank()) {
            updateConversationFieldPath(conversationId, FieldPath.of("archivedByUser", uid), true)
        }
    }

    override fun unarchiveConversation(conversationId: String) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) it.copy(isArchived = false) else it
        }
        val uid = activeUserId
        if (uid.isNotBlank()) {
            updateConversationFieldPath(conversationId, FieldPath.of("archivedByUser", uid), false)
        }
    }

    override fun muteConversation(conversationId: String) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) it.copy(isMuted = true) else it
        }
        val uid = activeUserId
        if (uid.isNotBlank()) {
            updateConversationFieldPath(conversationId, FieldPath.of("mutedByUser", uid), true)
        }
    }

    override fun unmuteConversation(conversationId: String) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) it.copy(isMuted = false) else it
        }
        val uid = activeUserId
        if (uid.isNotBlank()) {
            updateConversationFieldPath(conversationId, FieldPath.of("mutedByUser", uid), false)
        }
    }

    private fun updateConversationFieldPath(conversationId: String, fieldPath: FieldPath, value: Any) {
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.CONVERSATIONS)
                    .document(conversationId)
                    .update(fieldPath, value)
                    .await()
            } catch (e: Throwable) {
                VetoLogger.w(tag, "Failed to update conversation $conversationId: ${e.message}")
            }
        }
    }

    override fun searchConversations(query: String): List<Conversation> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return _conversations.value
        return _conversations.value.filter {
            it.title.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.lastMessage.lowercase().contains(q)
        }
    }

    override fun searchMessages(conversationId: String, query: String): List<Message> {
        val q = query.trim().lowercase()
        val msgs = getMessages(conversationId)
        if (q.isBlank()) return msgs
        return msgs.filter { it.content.lowercase().contains(q) }
    }

    override fun saveDraft(conversationId: String, draft: String) {
        _drafts.value = _drafts.value + (conversationId to draft)
    }

    override fun getDraft(conversationId: String): String? {
        return _drafts.value[conversationId]
    }

    override fun clearDraft(conversationId: String) {
        _drafts.value = _drafts.value - conversationId
    }

    override fun reportMessage(
        messageId: String,
        conversationId: String,
        reason: MessageReportReason,
        details: String,
        reporterId: String
    ) {
        val report = MessageReport(
            id = "rep_${UUID.randomUUID().toString().take(8)}",
            messageId = messageId,
            conversationId = conversationId,
            reportedByUserId = reporterId,
            reason = reason,
            details = details
        )
        _reports.value = listOf(report) + _reports.value

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.CONVERSATIONS)
                    .document(conversationId)
                    .collection(FirestoreCollections.REPORTS)
                    .document(report.id)
                    .set(
                        mapOf(
                            "id" to report.id,
                            "messageId" to messageId,
                            "conversationId" to conversationId,
                            "reportedByUserId" to reporterId,
                            "reason" to reason.name,
                            "details" to details
                        )
                    )
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "MessageReport", report.id).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    override fun blockUser(userId: String) {
        _blockedUserIds.value = _blockedUserIds.value + userId
    }

    override fun unblockUser(userId: String) {
        _blockedUserIds.value = _blockedUserIds.value - userId
    }

    override fun addNotificationEvent(event: ChatNotificationEvent) {
        _notificationEvents.value = listOf(event) + _notificationEvents.value
    }

    fun cleanup() {
        conversationsListener?.remove()
        conversationsListener = null
        messageListeners.values.forEach { it.remove() }
        messageListeners.clear()
        cachedMessagesByConvId.clear()
    }
}
