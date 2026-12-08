package com.example.data.chat

import com.example.models.*
import kotlinx.coroutines.flow.StateFlow

interface ChatRepository {
    val conversations: StateFlow<List<Conversation>>
    val blockedUserIds: StateFlow<Set<String>>
    val reports: StateFlow<List<MessageReport>>
    val notificationEvents: StateFlow<List<ChatNotificationEvent>>
    val drafts: StateFlow<Map<String, String>>

    fun getConversation(id: String): Conversation?
    fun getMessages(conversationId: String): List<Message>

    fun createDirectConversation(currentUserId: String, targetUser: User): Conversation
    fun createOrGetContextualConversation(
        type: ConversationType,
        contextId: String,
        title: String,
        subtitle: String,
        participantUser: User?,
        initialMessage: String? = null,
        currentUserId: String = "usr_current",
        sender: User? = null
    ): Conversation

    fun sendMessage(
        conversationId: String,
        content: String,
        sender: User,
        type: MessageType = MessageType.TEXT,
        replyToMessageId: String? = null,
        mediaReferences: List<String> = emptyList(),
        contextReferenceId: String? = null,
        contextReferenceTitle: String? = null
    ): Message

    fun replyToMessage(
        conversationId: String,
        replyToMessageId: String,
        content: String,
        sender: User
    ): Message

    fun editMessage(
        conversationId: String,
        messageId: String,
        newContent: String,
        senderId: String
    ): Boolean

    fun deleteMessage(
        conversationId: String,
        messageId: String,
        senderId: String
    ): Boolean

    fun markConversationAsRead(conversationId: String)
    fun archiveConversation(conversationId: String)
    fun unarchiveConversation(conversationId: String)
    fun muteConversation(conversationId: String)
    fun unmuteConversation(conversationId: String)

    fun searchConversations(query: String): List<Conversation>
    fun searchMessages(conversationId: String, query: String): List<Message>

    fun saveDraft(conversationId: String, draft: String)
    fun getDraft(conversationId: String): String?
    fun clearDraft(conversationId: String)

    fun reportMessage(
        messageId: String,
        conversationId: String,
        reason: MessageReportReason,
        details: String,
        reporterId: String
    )

    fun blockUser(userId: String)
    fun unblockUser(userId: String)

    fun addNotificationEvent(event: ChatNotificationEvent)
}
