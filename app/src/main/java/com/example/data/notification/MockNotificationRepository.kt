package com.example.data.notification

import com.example.data.MockData
import com.example.models.VetoNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MockNotificationRepository(
    initialNotifications: List<VetoNotification> = MockData.initialNotifications
) : NotificationRepository {

    private val _notifications = MutableStateFlow(initialNotifications)
    override val notifications: StateFlow<List<VetoNotification>> = _notifications.asStateFlow()

    override fun markRead(notifId: String) {
        _notifications.value = _notifications.value.map {
            if (it.id == notifId) it.copy(isRead = true) else it
        }
    }

    override fun markAllRead() {
        _notifications.value = _notifications.value.map { it.copy(isRead = true) }
    }

    override fun addNotification(notification: VetoNotification, targetUserId: String) {
        _notifications.value = listOf(notification) + _notifications.value
    }
}
