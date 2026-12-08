package com.example.data.sync

import java.util.UUID

/**
 * High-level synchronization states for VETO offline-first architecture.
 */
enum class SyncState {
    LOCAL,     // Working with local data only
    SYNCING,   // Actively pushing/pulling changes
    SYNCED,    // Local and remote data are fully aligned
    OFFLINE,   // Network is unavailable, actions are queued
    ERROR      // Last synchronization encountered an error
}

/**
 * Current health and synchronization status snapshot.
 */
data class SyncStatus(
    val state: SyncState = SyncState.LOCAL,
    val lastSyncTimestamp: Long? = null,
    val pendingOperationCount: Int = 0,
    val lastErrorMessage: String? = null
) {
    val isOnline: Boolean get() = state != SyncState.OFFLINE
    val hasPendingChanges: Boolean get() = pendingOperationCount > 0
}

/**
 * Represents a queued operation when network connectivity is absent or intermittent.
 */
data class PendingOperation(
    val id: String = "op_${UUID.randomUUID().toString().take(10)}",
    val entityType: String, // "POST", "CASE", "MESSAGE", "LISTING", "TRAINING"
    val entityId: String,
    val action: String,     // "CREATE", "UPDATE", "DELETE", "TRIAGE", "ENROLL"
    val payloadJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0
)
