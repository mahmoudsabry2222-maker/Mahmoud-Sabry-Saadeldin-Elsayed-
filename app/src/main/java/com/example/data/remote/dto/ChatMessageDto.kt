package com.example.data.remote.dto

/**
 * Remote schema for chat conversations and individual clinical messages.
 */
data class ChatMessageDto(
    val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val content: String = "",
    val timestamp: String = "Just now",
    val isFromMe: Boolean = false,
    val isRead: Boolean = true,
    val senderVerificationStatus: String = "VERIFIED",
    val type: String = "TEXT",
    val mediaReferences: List<String> = emptyList(),
    val replyToMessageId: String? = null,
    val replyToMessageContent: String? = null,
    val replyToSenderName: String? = null,
    val createdAt: String = "Just now",
    val status: String = "SENT",
    val isEdited: Boolean = false,
    val editedAt: String? = null,
    val reactions: List<String> = emptyList(),
    val contextReferenceId: String? = null,
    val contextReferenceTitle: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class ConversationDto(
    val id: String = "",
    val type: String = "DIRECT",
    val participantIds: List<String> = emptyList(),
    val title: String = "",
    val subtitle: String = "",
    val avatarReference: String? = null,
    val createdAt: String = "Just now",
    val updatedAt: String = "Just now",
    val lastMessage: String = "",
    val lastMessageAt: String = "Just now",
    val unreadCount: Int = 0,
    val contextId: String? = null,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val unreadCountByUser: Map<String, Int> = emptyMap(),
    val archivedByUser: Map<String, Boolean> = emptyMap(),
    val mutedByUser: Map<String, Boolean> = emptyMap(),
    val isOnline: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
