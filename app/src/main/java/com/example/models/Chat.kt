package com.example.models

enum class ConversationType(val displayName: String) {
    DIRECT("Direct"),
    GROUP("Group"),
    EMERGENCY("Emergency"),
    MARKETPLACE_INQUIRY("Marketplace"),
    CLINICAL_CASE("Clinical Case"),
    MENTORSHIP("Mentorship")
}

enum class ChatType {
    PRIVATE,
    GROUP,
    CLINICAL_CASE,
    MARKETPLACE,
    EMERGENCY,
    MENTORSHIP
}

enum class MessageType {
    TEXT,
    IMAGE,
    CASE_REFERENCE,
    EMERGENCY_REFERENCE,
    MARKETPLACE_REFERENCE,
    SYSTEM,
    FILE,
    VOICE,
    VIDEO
}

enum class MessageStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

enum class MessageReportReason(val displayName: String) {
    HARASSMENT("Harassment or Defamation"),
    SPAM("Spam or Promotional Abuse"),
    MEDICAL_MISINFORMATION("Medical Misinformation or Dangerous Advice"),
    INAPPROPRIATE_CONTENT("Inappropriate or Graphic Content"),
    OTHER("Other Policy Violation")
}

data class MessageReport(
    val id: String,
    val messageId: String,
    val conversationId: String,
    val reportedByUserId: String,
    val reason: MessageReportReason,
    val details: String,
    val timestamp: String = "Just now"
)

data class Message(
    val id: String,
    val senderId: String,
    val senderName: String,
    val content: String,
    val timestamp: String = "Just now",
    val isFromMe: Boolean = false,
    val isRead: Boolean = true,
    val conversationId: String = "",
    val senderVerificationStatus: VerificationStatus = VerificationStatus.VERIFIED,
    val type: MessageType = MessageType.TEXT,
    val mediaReferences: List<String> = emptyList(),
    val replyToMessageId: String? = null,
    val replyToMessageContent: String? = null,
    val replyToSenderName: String? = null,
    val createdAt: String = timestamp,
    val status: MessageStatus = if (isFromMe) MessageStatus.READ else MessageStatus.SENT,
    val isEdited: Boolean = false,
    val editedAt: String? = null,
    val reactions: List<String> = emptyList(),
    val replyToText: String? = replyToMessageContent,
    val contextReferenceId: String? = null,
    val contextReferenceTitle: String? = null
)

data class Conversation(
    val id: String,
    val type: ConversationType = ConversationType.DIRECT,
    val participantIds: List<String> = emptyList(),
    val participants: List<User> = emptyList(),
    val title: String,
    val subtitle: String,
    val avatarReference: String? = null,
    val createdAt: String = "Just now",
    val updatedAt: String = "Just now",
    val lastMessage: String = "",
    val lastMessageAt: String = "Just now",
    val lastMessageTime: String = lastMessageAt,
    val unreadCount: Int = 0,
    val contextType: ConversationType = type,
    val contextId: String? = null,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val isOnline: Boolean = false,
    val participantUser: User? = participants.firstOrNull(),
    val caseId: String? = if (type == ConversationType.CLINICAL_CASE) contextId else null,
    val memberCount: Int = if (participants.isNotEmpty()) participants.size else 2,
    val messages: List<Message> = emptyList(),
    val chatType: ChatType = when (type) {
        ConversationType.DIRECT -> ChatType.PRIVATE
        ConversationType.GROUP -> ChatType.GROUP
        ConversationType.CLINICAL_CASE -> ChatType.CLINICAL_CASE
        ConversationType.MARKETPLACE_INQUIRY -> ChatType.MARKETPLACE
        ConversationType.EMERGENCY -> ChatType.EMERGENCY
        ConversationType.MENTORSHIP -> ChatType.MENTORSHIP
    },
    val draftText: String? = null,
    val isBlockedByMe: Boolean = false,
    val isBlockedByOther: Boolean = false
)

typealias Chat = Conversation

enum class NotificationType {
    LIKE,
    COMMENT,
    CASE_UPDATE,
    TRAINING_REMINDER,
    CME_CERTIFICATE,
    MARKETPLACE_OFFER,
    FOLLOW,
    SYSTEM
}

data class VetoNotification(
    val id: String,
    val title: String,
    val message: String,
    val timestamp: String,
    val type: NotificationType,
    val isRead: Boolean = false,
    val referenceId: String? = null
)

enum class ChatNotificationType {
    NEW_MESSAGE,
    CONTEXTUAL_INQUIRY,
    EMERGENCY_CONSULTATION,
    MARKETPLACE_INQUIRY
}

data class ChatNotificationEvent(
    val id: String,
    val conversationId: String,
    val senderName: String,
    val messagePreview: String,
    val type: ChatNotificationType,
    val timestamp: String = "Just now",
    val contextTitle: String? = null
)
