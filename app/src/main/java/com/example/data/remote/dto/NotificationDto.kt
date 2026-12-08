package com.example.data.remote.dto

/**
 * Remote schema for user notifications.
 */
data class NotificationDto(
    val id: String = "",
    val userId: String = "",
    val type: String = "", // "POST_COMMENT", "EMERGENCY_RESPONSE", "MENTORSHIP_REQUEST", "CME_CERTIFICATE", "CASE_UPDATE", "SYSTEM"
    val title: String = "",
    val message: String = "",
    val relatedEntityId: String? = null,
    val timestamp: String = "Just now",
    val isRead: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val createdAtMillis: Long? = null
) {
    fun resolvedCreatedAtEpochMs(): Long {
        return when {
            createdAtEpochMs > 0L -> createdAtEpochMs
            createdAtMillis != null && createdAtMillis > 0L -> createdAtMillis
            else -> 0L
        }
    }
}
