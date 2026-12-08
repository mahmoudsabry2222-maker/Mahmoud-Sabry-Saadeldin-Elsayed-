package com.example.data.user

import com.example.models.User
import kotlinx.coroutines.flow.StateFlow

interface UserRepository {
    val currentUser: StateFlow<User>
    suspend fun updateProfile(updatedUser: User): Result<User>
    suspend fun updateProfilePhoto(
        userId: String,
        avatarUrl: String?,
        profilePhotoPath: String?
    ): Result<User> {
        val current = currentUser.value
        if (userId.isBlank() || current.id != userId) {
            return Result.failure(IllegalStateException("Authenticated user session changed."))
        }
        return updateProfile(
            current.copy(
                avatarUrl = avatarUrl,
                profilePhotoPath = profilePhotoPath
            )
        )
    }
    suspend fun getUserById(userId: String): User?
    suspend fun fetchUserByIdResult(userId: String): Result<User?> = Result.success(getUserById(userId))
    suspend fun fetchUserByIdResult(userId: String, forceRefresh: Boolean): Result<User?> =
        fetchUserByIdResult(userId)
    fun setCurrentUser(user: User)
    fun clearSessionCache() {}
}
