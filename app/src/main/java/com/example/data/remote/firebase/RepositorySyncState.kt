package com.example.data.remote.firebase

/**
 * Distinguishes listener/repository synchronization lifecycle states so callers
 * and UI can tell IDLE, LOADING, LOADED (including legitimately empty collections),
 * and ERROR (permission denied, network error, etc.) apart.
 */
enum class RepositoryLoadStatus {
    IDLE,
    LOADING,
    LOADED,
    ERROR
}

data class RepositorySyncState(
    val status: RepositoryLoadStatus = RepositoryLoadStatus.IDLE,
    val errorMessage: String? = null,
    val isPermissionDenied: Boolean = false,
    val isNetworkError: Boolean = false
) {
    val isLoading: Boolean get() = status == RepositoryLoadStatus.LOADING
    val isError: Boolean get() = status == RepositoryLoadStatus.ERROR
    val hasLoadedSuccessfully: Boolean get() = status == RepositoryLoadStatus.LOADED

    companion object {
        fun loading(): RepositorySyncState = RepositorySyncState(status = RepositoryLoadStatus.LOADING)

        fun loaded(): RepositorySyncState = RepositorySyncState(status = RepositoryLoadStatus.LOADED)

        fun fromError(error: Throwable, userFriendlyMessage: String): RepositorySyncState = RepositorySyncState(
            status = RepositoryLoadStatus.ERROR,
            errorMessage = userFriendlyMessage,
            isPermissionDenied = FirestoreAuthGuard.isPermissionDenied(error),
            isNetworkError = FirestoreAuthGuard.isNetworkError(error)
        )
    }
}
