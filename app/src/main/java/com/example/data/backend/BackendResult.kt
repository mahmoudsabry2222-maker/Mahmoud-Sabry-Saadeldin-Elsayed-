package com.example.data.backend

/**
 * Type-safe state wrapper for all remote and synchronization operations in VETO.
 */
sealed class BackendResult<out T> {

    data class Success<out T>(
        val data: T,
        val isFromCache: Boolean = false
    ) : BackendResult<T>()

    data class Loading(
        val progress: Float? = null,
        val message: String? = null
    ) : BackendResult<Nothing>()

    data class Error(
        val error: BackendError
    ) : BackendResult<Nothing>()

    val isSuccess: Boolean get() = this is Success
    val isLoading: Boolean get() = this is Loading
    val isError: Boolean get() = this is Error

    fun getOrNull(): T? = when (this) {
        is Success -> data
        else -> null
    }

    fun getOrDefault(defaultValue: @UnsafeVariance T): T = when (this) {
        is Success -> data
        else -> defaultValue
    }

    fun <R> map(transform: (T) -> R): BackendResult<R> = when (this) {
        is Success -> Success(transform(data), isFromCache)
        is Loading -> Loading(progress, message)
        is Error -> Error(error)
    }

    inline fun <R> fold(
        onSuccess: (T) -> R,
        onLoading: (Loading) -> R,
        onError: (BackendError) -> R
    ): R = when (this) {
        is Success -> onSuccess(data)
        is Loading -> onLoading(this)
        is Error -> onError(error)
    }

    companion object {
        fun <T> success(data: T, isFromCache: Boolean = false): BackendResult<T> =
            Success(data, isFromCache)

        fun <T> loading(progress: Float? = null, message: String? = null): BackendResult<T> =
            Loading(progress, message)

        fun <T> error(error: BackendError): BackendResult<T> =
            Error(error)

        fun <T> networkError(message: String = "Network connection failed", cause: Throwable? = null): BackendResult<T> =
            Error(BackendError.NetworkError(message, cause))
    }
}
