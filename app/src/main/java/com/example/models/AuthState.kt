package com.example.models

sealed class AuthState {
    object Unauthenticated : AuthState()
    object Authenticating : AuthState()
    data class Authenticated(val user: User) : AuthState()
    data class ProfileLoadError(
        val uid: String,
        val email: String?,
        val message: String,
        val isPermissionDenied: Boolean,
        val isNetworkError: Boolean = false,
        val canRetry: Boolean = true
    ) : AuthState()
    data class AuthenticationError(val message: String) : AuthState()
}

data class AuthSession(
    val token: String,
    val user: User,
    val expiresAt: Long = System.currentTimeMillis() + 86400000L
)

data class RegisterParams(
    val fullName: String,
    val email: String,
    val password: String,
    val confirmPassword: String,
    val professionalType: UserType,
    val specialty: String,
    val country: String,
    val city: String
)

data class LoginParams(
    val email: String,
    val password: String
)
