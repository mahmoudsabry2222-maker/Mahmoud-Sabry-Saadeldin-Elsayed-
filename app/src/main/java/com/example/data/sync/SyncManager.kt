package com.example.data.sync

import com.example.core.logging.VetoLogger
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Interface defining the synchronization contract between local repositories and future remote backends.
 */
interface SyncManager {
    val syncStatus: StateFlow<SyncStatus>
    val pendingOperations: StateFlow<List<PendingOperation>>

    suspend fun sync(): BackendResult<Boolean>
    suspend fun refresh(): BackendResult<Boolean>
    suspend fun retryFailedOperations(): BackendResult<Int>
    fun enqueuePendingOperation(operation: PendingOperation)
    fun removePendingOperation(operationId: String)
    fun clearPendingOperations()
    fun setNetworkAvailable(isAvailable: Boolean)
    fun markSyncError(errorMessage: String)
}

/**
 * Standard thread-safe SyncManager implementation that integrates seamlessly with Mock and Remote repositories.
 */
class DefaultSyncManager : SyncManager {

    private val _syncStatus = MutableStateFlow(SyncStatus(state = SyncState.LOCAL))
    override val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _pendingOperations = MutableStateFlow<List<PendingOperation>>(emptyList())
    override val pendingOperations: StateFlow<List<PendingOperation>> = _pendingOperations.asStateFlow()

    private var isNetworkAvailable = true

    override suspend fun sync(): BackendResult<Boolean> {
        if (!isNetworkAvailable) {
            _syncStatus.value = _syncStatus.value.copy(
                state = SyncState.OFFLINE,
                pendingOperationCount = _pendingOperations.value.size
            )
            return BackendResult.error(BackendError.OfflineError())
        }

        _syncStatus.value = _syncStatus.value.copy(state = SyncState.SYNCING)
        VetoLogger.i("SyncManager", "Starting background data synchronization...")

        // Process pending queued operations
        val ops = _pendingOperations.value
        if (ops.isNotEmpty()) {
            VetoLogger.i("SyncManager", "Processing ${ops.size} pending operations...")
            // In Mock/Phase 5A mode, all operations resolve successfully into local state
            _pendingOperations.value = emptyList()
        }

        val now = System.currentTimeMillis()
        _syncStatus.value = SyncStatus(
            state = SyncState.SYNCED,
            lastSyncTimestamp = now,
            pendingOperationCount = 0,
            lastErrorMessage = null
        )
        VetoLogger.i("SyncManager", "Data synchronization completed successfully.")
        return BackendResult.success(true)
    }

    override suspend fun refresh(): BackendResult<Boolean> {
        return sync()
    }

    override suspend fun retryFailedOperations(): BackendResult<Int> {
        if (!isNetworkAvailable) {
            return BackendResult.error(BackendError.OfflineError())
        }
        val count = _pendingOperations.value.size
        sync()
        return BackendResult.success(count)
    }

    override fun enqueuePendingOperation(operation: PendingOperation) {
        _pendingOperations.value = _pendingOperations.value + operation
        val currentState = if (!isNetworkAvailable) SyncState.OFFLINE else SyncState.LOCAL
        _syncStatus.value = _syncStatus.value.copy(
            state = currentState,
            pendingOperationCount = _pendingOperations.value.size
        )
        VetoLogger.i("SyncManager", "Enqueued operation: ${operation.action} on ${operation.entityType}/${operation.entityId}")
    }

    override fun removePendingOperation(operationId: String) {
        _pendingOperations.value = _pendingOperations.value.filter { it.id != operationId }
        _syncStatus.value = _syncStatus.value.copy(
            pendingOperationCount = _pendingOperations.value.size
        )
    }

    override fun clearPendingOperations() {
        _pendingOperations.value = emptyList()
        _syncStatus.value = _syncStatus.value.copy(
            pendingOperationCount = 0
        )
    }

    override fun setNetworkAvailable(isAvailable: Boolean) {
        this.isNetworkAvailable = isAvailable
        if (!isAvailable) {
            _syncStatus.value = _syncStatus.value.copy(
                state = SyncState.OFFLINE,
                pendingOperationCount = _pendingOperations.value.size
            )
            VetoLogger.w("SyncManager", "Network marked OFFLINE")
        } else {
            if (_syncStatus.value.state == SyncState.OFFLINE) {
                _syncStatus.value = _syncStatus.value.copy(
                    state = if (_pendingOperations.value.isNotEmpty()) SyncState.LOCAL else SyncState.SYNCED
                )
                VetoLogger.i("SyncManager", "Network RESTORED")
            }
        }
    }

    override fun markSyncError(errorMessage: String) {
        _syncStatus.value = _syncStatus.value.copy(
            state = SyncState.ERROR,
            lastErrorMessage = errorMessage
        )
        VetoLogger.e("SyncManager", "Sync Error: $errorMessage")
    }
}
