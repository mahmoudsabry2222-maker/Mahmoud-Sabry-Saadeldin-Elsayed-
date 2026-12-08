package com.example.data.remote.firebase

import com.example.core.logging.VetoLogger
import com.example.data.backend.BackendError
import com.google.firebase.firestore.FirebaseFirestoreException

/**
 * Maps FirebaseFirestoreException and general exceptions to domain-friendly BackendError instances.
 */
object FirestoreErrorMapper {

    private const val TAG = "FirestoreErrorMapper"

    fun mapException(throwable: Throwable, defaultEntityName: String = "Resource", defaultEntityId: String = "unknown"): BackendError {
        val codeName = (throwable as? FirebaseFirestoreException)?.code?.name ?: throwable::class.java.simpleName
        VetoLogger.w(TAG, "Mapping Firestore exception ($codeName) for $defaultEntityName")

        if (throwable is FirebaseFirestoreException) {
            return when (throwable.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    BackendError.PermissionDenied(
                        action = "Firestore Access",
                        message = "Access restricted. Check your sign-in session or Firestore security rules."
                    )
                }
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> {
                    BackendError.AuthenticationError(
                        reason = "Your sign-in session could not be verified. Please sign in again."
                    )
                }
                FirebaseFirestoreException.Code.NOT_FOUND -> {
                    BackendError.NotFound(
                        entityName = defaultEntityName,
                        entityId = defaultEntityId,
                        message = "$defaultEntityName was not found in cloud storage."
                    )
                }
                FirebaseFirestoreException.Code.ALREADY_EXISTS -> {
                    BackendError.ValidationError(
                        fieldErrors = mapOf("id" to "This record already exists."),
                        message = "$defaultEntityName already exists."
                    )
                }
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> {
                    BackendError.RateLimited(
                        message = "Too many cloud requests. Please wait a moment and try again."
                    )
                }
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> {
                    BackendError.NetworkError(
                        message = "Cloud service is temporarily unavailable. Check your connection and retry.",
                        cause = throwable
                    )
                }
                FirebaseFirestoreException.Code.CANCELLED -> {
                    BackendError.UnknownError(
                        message = "Cloud operation was cancelled. Please retry.",
                        cause = throwable
                    )
                }
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION -> {
                    BackendError.ValidationError(
                        fieldErrors = mapOf("query" to "Cloud request could not be processed with the current configuration."),
                        message = "Cloud request could not be processed. Please retry or update."
                    )
                }
                else -> {
                    BackendError.ServerError(
                        statusCode = throwable.code.value(),
                        message = "Cloud service temporarily unavailable. Please try again shortly."
                    )
                }
            }
        }

        return when {
            throwable is SecurityException ||
                (throwable.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true) ->
                BackendError.PermissionDenied(
                    action = "Firestore Access",
                    message = "Access restricted. Check your sign-in session or Firestore security rules."
                )
            throwable is java.io.IOException -> BackendError.NetworkError(
                message = "Network error communicating with cloud storage.",
                cause = throwable
            )
            throwable is IllegalStateException -> BackendError.ValidationError(
                fieldErrors = mapOf("state" to "Application state is not ready for this operation."),
                message = "Unable to complete operation right now. Please try again."
            )
            else -> BackendError.UnknownError(
                message = "An unexpected cloud error occurred. Please try again.",
                cause = throwable
            )
        }
    }
}
