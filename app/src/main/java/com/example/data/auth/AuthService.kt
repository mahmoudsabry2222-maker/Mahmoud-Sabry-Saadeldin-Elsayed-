package com.example.data.auth

import com.example.models.AuthState
import com.example.models.RegisterParams
import com.example.models.User
import kotlinx.coroutines.flow.StateFlow

/**
 * Service abstraction for Authentication operations.
 * Allows effortless transition to Firebase Auth or custom REST OAuth backends in future stages.
 */
class AuthService(
    private val authRepository: AuthRepository
) {
    val authState: StateFlow<AuthState> = authRepository.authState
    val currentUser: StateFlow<User?> = authRepository.currentUser

    suspend fun login(email: String, password: String): Result<User> {
        return authRepository.signIn(email, password)
    }

    suspend fun register(params: RegisterParams): Result<User> {
        return authRepository.signUp(params)
    }

    suspend fun logout() {
        authRepository.signOut()
    }

    suspend fun requestPasswordReset(email: String): Result<Unit> {
        return authRepository.sendPasswordReset(email)
    }
}
