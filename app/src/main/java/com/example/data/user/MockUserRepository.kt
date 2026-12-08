package com.example.data.user

import com.example.data.MockData
import com.example.models.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MockUserRepository(initialUser: User = MockData.currentUser) : UserRepository {
    private val _currentUser = MutableStateFlow(initialUser)
    override val currentUser: StateFlow<User> = _currentUser.asStateFlow()

    private val userDatabase = mutableMapOf<String, User>(
        initialUser.id to initialUser
    )

    override suspend fun updateProfile(updatedUser: User): Result<User> {
        _currentUser.value = updatedUser
        userDatabase[updatedUser.id] = updatedUser
        return Result.success(updatedUser)
    }

    override suspend fun updateProfilePhoto(
        userId: String,
        avatarUrl: String?,
        profilePhotoPath: String?
    ): Result<User> {
        val base = userDatabase[userId] ?: _currentUser.value.takeIf { it.id == userId }
            ?: return Result.failure(IllegalStateException("Authenticated user session changed."))
        val updated = base.copy(avatarUrl = avatarUrl, profilePhotoPath = profilePhotoPath)
        _currentUser.value = updated
        userDatabase[userId] = updated
        return Result.success(updated)
    }

    override suspend fun getUserById(userId: String): User? {
        return userDatabase[userId]
    }

    override fun setCurrentUser(user: User) {
        _currentUser.value = user
        userDatabase[user.id] = user
    }
}
