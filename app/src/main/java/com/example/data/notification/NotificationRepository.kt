package com.example.data.notification

import com.example.models.VetoNotification
import kotlinx.coroutines.flow.StateFlow

interface NotificationRepository {
    val notifications: StateFlow<List<VetoNotification>>

    fun markRead(notifId: String)
    fun markAllRead()
    fun setActiveUserId(userId: String) {}
    fun addNotification(notification: VetoNotification, targetUserId: String = "") {}
}
