package com.example.data.auth

import com.example.models.AuthState
import com.example.models.RegisterParams
import com.example.models.User
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>
    val currentUser: StateFlow<User?>

    suspend fun signIn(email: String, password: String): Result<User>
    suspend fun signUp(params: RegisterParams): Result<User>
    suspend fun signOut()
    suspend fun sendPasswordReset(email: String): Result<Unit>
    fun setCurrentUser(user: User)

    // Additive Phase 5B.1 capabilities
    suspend fun sendEmailVerification(): Result<Unit> = Result.success(Unit)
    suspend fun reloadUser(): Result<User?> = Result.success(currentUser.value)
    suspend fun isEmailVerified(): Boolean = true
    suspend fun deleteAccount(): Result<Unit> = Result.success(Unit)
    suspend fun getIdToken(forceRefresh: Boolean = false): String? = null
    suspend fun refreshSessionClaims(): Result<User?> = reloadUser()
    suspend fun retryProfileLoad(): Result<User?> = reloadUser()
}
