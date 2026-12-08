package com.example.data.backend

/**
 * Structured, type-safe error representation for remote and persistent operations in VETO.
 */
sealed class BackendError(
    open val message: String,
    open val cause: Throwable? = null
) {
    data class NetworkError(
        override val message: String = "Unable to connect to VETO Network. Check your internet connection.",
        override val cause: Throwable? = null
    ) : BackendError(message, cause)

    data class AuthenticationError(
        val reason: String = "Authentication failed. Invalid credentials.",
        val code: Int? = null
    ) : BackendError(reason)

    data class SessionExpired(
        override val message: String = "Session expired. Please log in again."
    ) : BackendError(message)

    data class PermissionDenied(
        val action: String,
        val requiredRole: String? = null,
        override val message: String = "You do not have permission to perform this action: $action"
    ) : BackendError(message)

    data class NotFound(
        val entityName: String,
        val entityId: String,
        override val message: String = "$entityName with ID '$entityId' was not found."
    ) : BackendError(message)

    data class ValidationError(
        val fieldErrors: Map<String, String>,
        override val message: String = "One or more clinical/input fields failed validation."
    ) : BackendError(message)

    data class ServerError(
        val statusCode: Int,
        override val message: String = "VETO server encountered an issue (Status $statusCode). Please try again later."
    ) : BackendError(message)

    data class RateLimited(
        val retryAfterSeconds: Int? = null,
        override val message: String = "Too many requests. Please wait a moment before trying again."
    ) : BackendError(message)

    data class OfflineError(
        override val message: String = "Application is in offline mode. Changes saved locally."
    ) : BackendError(message)

    data class UnknownError(
        override val message: String = "An unexpected error occurred. Please try again.",
        override val cause: Throwable? = null
    ) : BackendError(message, cause)

    /**
     * Provides a clean, clinical-appropriate user-facing error description without stack traces.
     */
    fun userFriendlyMessage(): String = when (this) {
        is NetworkError -> "Network connection unavailable. Please check your signal or Wi-Fi."
        is AuthenticationError -> reason
        is SessionExpired -> message.ifEmpty { "Session expired. Please log in again." }
        is PermissionDenied -> if (!requiredRole.isNullOrBlank()) {
            "Access restricted. $requiredRole permissions required."
        } else {
            "Access restricted. Check your sign-in session or Firestore security rules."
        }
        is NotFound -> "$entityName not found."
        is ValidationError -> fieldErrors.values.firstOrNull() ?: message
        is ServerError -> "Service temporarily unavailable ($statusCode). Please try again shortly."
        is RateLimited -> message.ifEmpty { "Please wait a moment before submitting again." }
        is OfflineError -> "Working offline. Action queued for sync."
        is UnknownError -> message
    }
}
