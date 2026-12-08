package com.example.data.auth

import com.example.data.backend.BackendError
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthActionCodeException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

/**
 * Maps Firebase Authentication exceptions into the VETO unified BackendError hierarchy.
 * Ensures internal exception details, stack traces, and raw Firebase tokens are never leaked to user UI.
 */
object FirebaseAuthErrorMapper {

    fun mapToBackendError(throwable: Throwable): BackendError {
        return when (throwable) {
            is FirebaseAuthInvalidUserException -> {
                BackendError.AuthenticationError(
                    reason = "No active veterinary account found with these credentials. Please check your email or register."
                )
            }

            is FirebaseAuthWeakPasswordException -> {
                BackendError.ValidationError(
                    fieldErrors = mapOf("password" to ("Password is too weak. " + (throwable.reason ?: "Please use at least 6 characters with a combination of letters and numbers.")))
                )
            }

            is FirebaseAuthUserCollisionException -> {
                BackendError.ValidationError(
                    fieldErrors = mapOf("email" to "An account with this email address already exists. Please sign in instead.")
                )
            }

            is FirebaseAuthInvalidCredentialsException -> {
                val errorCode = throwable.errorCode
                if (errorCode == "ERROR_INVALID_EMAIL" || throwable.message?.contains("email", ignoreCase = true) == true) {
                    BackendError.ValidationError(
                        fieldErrors = mapOf("email" to "Please enter a valid veterinary email address.")
                    )
                } else {
                    BackendError.AuthenticationError(
                        reason = "Invalid email or password. Please verify your credentials and try again."
                    )
                }
            }

            is FirebaseAuthRecentLoginRequiredException -> {
                BackendError.SessionExpired(
                    message = "This sensitive clinical account action requires recent authentication. Please sign in again."
                )
            }

            is FirebaseAuthActionCodeException -> {
                BackendError.AuthenticationError(
                    reason = "The password reset or verification link has expired or has already been used."
                )
            }

            is FirebaseTooManyRequestsException -> {
                BackendError.RateLimited(
                    retryAfterSeconds = 60,
                    message = "Too many unsuccessful attempts. Access temporarily restricted to protect your account. Please wait 60 seconds."
                )
            }

            is FirebaseNetworkException -> {
                BackendError.NetworkError(
                    message = "Network connection failed. Please check your internet connectivity and try again."
                )
            }

            is FirebaseAuthException -> {
                when (throwable.errorCode) {
                    "ERROR_USER_NOT_FOUND" -> BackendError.AuthenticationError(reason = "Veterinary account not found.")
                    "ERROR_WRONG_PASSWORD" -> BackendError.AuthenticationError(reason = "Invalid email or password.")
                    "ERROR_USER_DISABLED" -> BackendError.PermissionDenied(action = "sign_in", message = "This veterinary professional account has been suspended or deactivated.")
                    "ERROR_TOO_MANY_REQUESTS" -> BackendError.RateLimited(retryAfterSeconds = 60, message = "Too many attempts. Please try again later.")
                    "ERROR_OPERATION_NOT_ALLOWED" -> BackendError.PermissionDenied(action = "sign_in", message = "Email/password sign-in is not enabled for this network.")
                    else -> BackendError.AuthenticationError(reason = "Authentication service error. Please try again.")
                }
            }

            is IllegalStateException -> {
                BackendError.AuthenticationError(reason = throwable.message ?: "Authentication service unavailable.")
            }

            else -> {
                val message = throwable.message?.lowercase() ?: ""
                when {
                    message.contains("network") || message.contains("timeout") || message.contains("connect") -> {
                        BackendError.NetworkError(message = "Network connectivity error during authentication. Please retry.")
                    }
                    message.contains("credential") || message.contains("password") || message.contains("user") -> {
                        BackendError.AuthenticationError(reason = "Authentication failed. Please verify your email and password.")
                    }
                    else -> {
                        BackendError.UnknownError(
                            message = "An unexpected authentication error occurred. Please try again."
                        )
                    }
                }
            }
        }
    }

    fun getDisplayMessage(throwable: Throwable): String {
        return mapToBackendError(throwable).userFriendlyMessage()
    }
}
