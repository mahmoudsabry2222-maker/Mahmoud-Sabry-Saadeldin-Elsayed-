package com.example.core.backend

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Feature flag controller allowing gradual, safe rollout of remote infrastructure
 * without mutating client domain code or UI components.
 */
data class FeatureFlagState(
    val useRemoteBackend: Boolean = false,
    val enableRealtimeChat: Boolean = false,
    val enableRemoteMedia: Boolean = false,
    val enablePushNotifications: Boolean = false,
    val enablePayments: Boolean = false,
    val enableOfflineSync: Boolean = true,
    val enableAuditLogging: Boolean = true,
    val enableStrictServerValidation: Boolean = true
)

class FeatureFlags(
    initialState: FeatureFlagState = FeatureFlagState()
) {
    private val _flags = MutableStateFlow(initialState)
    val flags: StateFlow<FeatureFlagState> = _flags.asStateFlow()

    val useRemoteBackend: Boolean get() = _flags.value.useRemoteBackend
    val enableRealtimeChat: Boolean get() = _flags.value.enableRealtimeChat
    val enableRemoteMedia: Boolean get() = _flags.value.enableRemoteMedia
    val enablePushNotifications: Boolean get() = _flags.value.enablePushNotifications
    val enablePayments: Boolean get() = _flags.value.enablePayments
    val enableOfflineSync: Boolean get() = _flags.value.enableOfflineSync
    val enableAuditLogging: Boolean get() = _flags.value.enableAuditLogging

    fun updateFlags(updater: (FeatureFlagState) -> FeatureFlagState) {
        _flags.value = updater(_flags.value)
    }

    fun setUseRemoteBackend(enabled: Boolean) {
        updateFlags { it.copy(useRemoteBackend = enabled) }
    }

    fun resetToDefaults() {
        _flags.value = FeatureFlagState()
    }
}
