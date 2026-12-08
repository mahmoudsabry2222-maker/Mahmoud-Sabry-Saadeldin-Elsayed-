package com.example.data.chat

import com.example.data.MockData
import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockChatRepository : ChatRepository {

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    override val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _blockedUserIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedUserIds: StateFlow<Set<String>> = _blockedUserIds.asStateFlow()

    private val _reports = MutableStateFlow<List<MessageReport>>(emptyList())
    override val reports: StateFlow<List<MessageReport>> = _reports.asStateFlow()

    private val _notificationEvents = MutableStateFlow<List<ChatNotificationEvent>>(emptyList())
    override val notificationEvents: StateFlow<List<ChatNotificationEvent>> = _notificationEvents.asStateFlow()

    private val _drafts = MutableStateFlow<Map<String, String>>(emptyMap())
    override val drafts: StateFlow<Map<String, String>> = _drafts.asStateFlow()

    init {
        // Load Initial Seed Conversations
        _conversations.value = MockData.initialChats
    }

    override fun getConversation(id: String): Conversation? {
        return _conversations.value.find { it.id == id }
    }

    override fun getMessages(conversationId: String): List<Message> {
        return _conversations.value.find { it.id == conversationId }?.messages ?: emptyList()
    }

    override fun createDirectConversation(currentUserId: String, targetUser: User): Conversation {
        // 1. Check if blocked
        if (_blockedUserIds.value.contains(targetUser.id)) {
            val existing = _conversations.value.find { conv ->
                conv.type == ConversationType.DIRECT &&
                    (conv.participantIds.contains(targetUser.id) || conv.participantUser?.id == targetUser.id)
            }
            if (existing != null) {
                return existing.copy(isBlockedByMe = true)
            }
        }

        // 2. Check if a direct conversation already exists between these two users
        val existing = _conversations.value.find { conv ->
            conv.type == ConversationType.DIRECT &&
                (conv.participantIds.contains(targetUser.id) || conv.participantUser?.id == targetUser.id)
        }
        if (existing != null) {
            return existing
        }

        // 3. Create new direct conversation
        val newConv = Conversation(
            id = "conv_direct_${targetUser.id}_${UUID.randomUUID().toString().take(6)}",
            type = ConversationType.DIRECT,
            participantIds = listOf(currentUserId, targetUser.id),
            participants = listOf(targetUser),
            title = targetUser.name,
            subtitle = targetUser.title,
            avatarReference = targetUser.avatarInitials,
            createdAt = "Just now",
            updatedAt = "Just now",
            lastMessage = "Started conversation with ${targetUser.name}",
            lastMessageAt = "Just now",
            unreadCount = 0,
            contextType = ConversationType.DIRECT,
            contextId = targetUser.id,
            isArchived = false,
            isMuted = false,
            isOnline = true,
            participantUser = targetUser,
            memberCount = 2,
            messages = listOf(
                Message(
                    id = "msg_init_${UUID.randomUUID().toString().take(6)}",
                    conversationId = "conv_direct_${targetUser.id}",
                    senderId = currentUserId,
                    senderName = "You",
                    senderVerificationStatus = VerificationStatus.VERIFIED,
                    type = MessageType.SYSTEM,
                    content = "Direct veterinary consultation channel opened with ${targetUser.name}.",
                    createdAt = "Just now",
                    status = MessageStatus.SENT,
                    isFromMe = true,
                    isRead = true
                )
            )
        )

        _conversations.value = listOf(newConv) + _conversations.value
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
        val resolvedSender = sender ?: User(id = currentUserId, name = "Dr. Mahmoud Behary", email = "dr.mahmoud@veto.app", title = "Veterinary Surgeon")
        // Find existing conversation with same context
        val existing = _conversations.value.find { conv ->
            conv.contextType == type && (conv.contextId == contextId || conv.id == "chat_market_$contextId" || conv.caseId == contextId)
        }
        if (existing != null) {
            if (initialMessage != null && initialMessage.isNotBlank()) {
                sendMessage(
                    conversationId = existing.id,
                    content = initialMessage,
                    sender = resolvedSender,
                    type = when (type) {
                        ConversationType.MARKETPLACE_INQUIRY -> MessageType.MARKETPLACE_REFERENCE
                        ConversationType.EMERGENCY -> MessageType.EMERGENCY_REFERENCE
                        ConversationType.CLINICAL_CASE -> MessageType.CASE_REFERENCE
                        else -> MessageType.TEXT
                    },
                    contextReferenceId = contextId,
                    contextReferenceTitle = title
                )
            }
            return _conversations.value.first { it.id == existing.id }
        }

        val convId = when (type) {
            ConversationType.MARKETPLACE_INQUIRY -> "chat_market_$contextId"
            ConversationType.EMERGENCY -> "chat_emergency_$contextId"
            ConversationType.CLINICAL_CASE -> "chat_case_$contextId"
            else -> "conv_${type.name.lowercase()}_$contextId"
        }

        val initialMessages = mutableListOf<Message>()
        if (initialMessage != null && initialMessage.isNotBlank()) {
            initialMessages.add(
                Message(
                    id = "msg_${UUID.randomUUID().toString().take(8)}",
                    conversationId = convId,
                    senderId = currentUserId,
                    senderName = "Dr. Mahmoud Behary",
                    senderVerificationStatus = VerificationStatus.VERIFIED,
                    type = when (type) {
                        ConversationType.MARKETPLACE_INQUIRY -> MessageType.MARKETPLACE_REFERENCE
                        ConversationType.EMERGENCY -> MessageType.EMERGENCY_REFERENCE
                        ConversationType.CLINICAL_CASE -> MessageType.CASE_REFERENCE
                        else -> MessageType.TEXT
                    },
                    content = initialMessage,
                    createdAt = "Just now",
                    status = MessageStatus.SENT,
                    isFromMe = true,
                    isRead = true,
                    contextReferenceId = contextId,
                    contextReferenceTitle = title
                )
            )
        }

        val newConv = Conversation(
            id = convId,
            type = type,
            participantIds = if (participantUser != null) listOf(currentUserId, participantUser.id) else listOf(currentUserId),
            participants = if (participantUser != null) listOf(participantUser) else emptyList(),
            title = title,
            subtitle = subtitle,
            avatarReference = participantUser?.avatarInitials ?: "VT",
            createdAt = "Just now",
            updatedAt = "Just now",
            lastMessage = initialMessage ?: "Consultation channel started",
            lastMessageAt = "Just now",
            unreadCount = 0,
            contextType = type,
            contextId = contextId,
            isArchived = false,
            isMuted = false,
            isOnline = true,
            participantUser = participantUser,
            caseId = if (type == ConversationType.CLINICAL_CASE) contextId else null,
            memberCount = if (participantUser != null) 2 else 1,
            messages = initialMessages
        )

        _conversations.value = listOf(newConv) + _conversations.value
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
        val conv = _conversations.value.find { it.id == conversationId }
            ?: throw IllegalArgumentException("Conversation not found: $conversationId")

        val targetParticipantId = conv.participantUser?.id ?: conv.participantIds.firstOrNull { it != sender.id }
        if (targetParticipantId != null && _blockedUserIds.value.contains(targetParticipantId)) {
            throw IllegalStateException("Cannot send message: User is blocked.")
        }

        var replyContent: String? = null
        var replySender: String? = null
        if (replyToMessageId != null) {
            val targetMsg = conv.messages.find { it.id == replyToMessageId }
            replyContent = targetMsg?.content
            replySender = targetMsg?.senderName
        }

        val message = Message(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            conversationId = conversationId,
            senderId = sender.id,
            senderName = sender.name,
            senderVerificationStatus = sender.verificationStatus,
            type = type,
            content = content,
            mediaReferences = mediaReferences,
            replyToMessageId = replyToMessageId,
            replyToMessageContent = replyContent,
            replyToSenderName = replySender,
            createdAt = "Just now",
            timestamp = "Just now",
            status = MessageStatus.SENT,
            isEdited = false,
            isFromMe = true,
            isRead = true,
            contextReferenceId = contextReferenceId ?: conv.contextId,
            contextReferenceTitle = contextReferenceTitle ?: conv.title
        )

        _conversations.value = _conversations.value.map { c ->
            if (c.id == conversationId) {
                c.copy(
                    lastMessage = if (sender.id == "usr_current") "You: $content" else "${sender.name}: $content",
                    lastMessageAt = "Just now",
                    lastMessageTime = "Just now",
                    updatedAt = "Just now",
                    messages = c.messages + message,
                    draftText = null
                )
            } else c
        }

        // Clear local draft for this conversation
        clearDraft(conversationId)

        // Trigger Local Notification Event for Contextual/Emergency/Marketplace
        when (conv.type) {
            ConversationType.EMERGENCY -> {
                addNotificationEvent(
                    ChatNotificationEvent(
                        id = "notif_chat_${UUID.randomUUID().toString().take(6)}",
                        conversationId = conversationId,
                        senderName = sender.name,
                        messagePreview = content,
                        type = ChatNotificationType.EMERGENCY_CONSULTATION,
                        contextTitle = conv.title
                    )
                )
            }
            ConversationType.MARKETPLACE_INQUIRY -> {
                addNotificationEvent(
                    ChatNotificationEvent(
                        id = "notif_chat_${UUID.randomUUID().toString().take(6)}",
                        conversationId = conversationId,
                        senderName = sender.name,
                        messagePreview = content,
                        type = ChatNotificationType.MARKETPLACE_INQUIRY,
                        contextTitle = conv.title
                    )
                )
            }
            else -> {
                addNotificationEvent(
                    ChatNotificationEvent(
                        id = "notif_chat_${UUID.randomUUID().toString().take(6)}",
                        conversationId = conversationId,
                        senderName = sender.name,
                        messagePreview = content,
                        type = ChatNotificationType.NEW_MESSAGE,
                        contextTitle = conv.title
                    )
                )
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
            type = MessageType.TEXT,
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
                    if (msg.id == messageId && (msg.senderId == senderId || msg.isFromMe)) {
                        edited = true
                        msg.copy(
                            content = newContent,
                            isEdited = true,
                            editedAt = "Just now"
                        )
                    } else msg
                }
                conv.copy(
                    messages = updatedMessages,
                    lastMessage = if (updatedMessages.lastOrNull()?.id == messageId) {
                        "You (edited): $newContent"
                    } else conv.lastMessage
                )
            } else conv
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
                val updatedMessages = conv.messages.filter { msg ->
                    if (msg.id == messageId && (msg.senderId == senderId || msg.isFromMe)) {
                        deleted = true
                        false
                    } else true
                }
                conv.copy(
                    messages = updatedMessages,
                    lastMessage = updatedMessages.lastOrNull()?.content ?: "No messages"
                )
            } else conv
        }
        return deleted
    }

    override fun markConversationAsRead(conversationId: String) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) {
                conv.copy(
                    unreadCount = 0,
                    messages = conv.messages.map { it.copy(isRead = true, status = MessageStatus.READ) }
                )
            } else conv
        }
    }

    override fun archiveConversation(conversationId: String) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) conv.copy(isArchived = true) else conv
        }
    }

    override fun unarchiveConversation(conversationId: String) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) conv.copy(isArchived = false) else conv
        }
    }

    override fun muteConversation(conversationId: String) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) conv.copy(isMuted = true) else conv
        }
    }

    override fun unmuteConversation(conversationId: String) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) conv.copy(isMuted = false) else conv
        }
    }

    override fun searchConversations(query: String): List<Conversation> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return _conversations.value
        return _conversations.value.filter { conv ->
            conv.title.lowercase().contains(q) ||
                conv.subtitle.lowercase().contains(q) ||
                conv.lastMessage.lowercase().contains(q) ||
                conv.messages.any { it.content.lowercase().contains(q) }
        }
    }

    override fun searchMessages(conversationId: String, query: String): List<Message> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val conv = getConversation(conversationId) ?: return emptyList()
        return conv.messages.filter { it.content.lowercase().contains(q) }
    }

    override fun saveDraft(conversationId: String, draft: String) {
        _drafts.value = _drafts.value + (conversationId to draft)
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) conv.copy(draftText = draft) else conv
        }
    }

    override fun getDraft(conversationId: String): String? {
        return _drafts.value[conversationId] ?: _conversations.value.find { it.id == conversationId }?.draftText
    }

    override fun clearDraft(conversationId: String) {
        _drafts.value = _drafts.value - conversationId
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) conv.copy(draftText = null) else conv
        }
    }

    override fun reportMessage(
        messageId: String,
        conversationId: String,
        reason: MessageReportReason,
        details: String,
        reporterId: String
    ) {
        val report = MessageReport(
            id = "rep_msg_${UUID.randomUUID().toString().take(8)}",
            messageId = messageId,
            conversationId = conversationId,
            reportedByUserId = reporterId,
            reason = reason,
            details = details
        )
        _reports.value = listOf(report) + _reports.value
    }

    override fun blockUser(userId: String) {
        _blockedUserIds.value = _blockedUserIds.value + userId
        _conversations.value = _conversations.value.map { conv ->
            if (conv.participantIds.contains(userId) || conv.participantUser?.id == userId) {
                conv.copy(isBlockedByMe = true)
            } else conv
        }
    }

    override fun unblockUser(userId: String) {
        _blockedUserIds.value = _blockedUserIds.value - userId
        _conversations.value = _conversations.value.map { conv ->
            if (conv.participantIds.contains(userId) || conv.participantUser?.id == userId) {
                conv.copy(isBlockedByMe = false)
            } else conv
        }
    }

    override fun addNotificationEvent(event: ChatNotificationEvent) {
        _notificationEvents.value = listOf(event) + _notificationEvents.value
    }
}
