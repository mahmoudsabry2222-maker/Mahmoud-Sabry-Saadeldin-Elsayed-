package com.example.data.auth

import com.example.data.MockData
import com.example.models.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockAuthRepository : AuthRepository {
    // Initial mock user starts logged in for immediate smooth prototyping, with full logout/login workflow
    private val _currentUser = MutableStateFlow<User?>(MockData.currentUser)
    override val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Authenticated(MockData.currentUser))
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // In-memory mock registered accounts (simulating backend user database)
    private val registeredAccounts = mutableMapOf<String, Pair<String, User>>(
        "dr.sarah@veto.app" to ("veto123" to MockData.currentUser),
        "dr.karim@veto.app" to ("veto123" to MockData.currentUser.copy(
            id = "u_karim",
            name = "Dr. Karim Mansour",
            title = "Equine Surgeon & Sports Medicine Specialist",
            specialty = "Equine Surgery",
            userType = UserType.SPECIALIST,
            location = "Alexandria, Egypt",
            email = "dr.karim@veto.app",
            avatarInitials = "KM"
        ))
    )

    override suspend fun signIn(email: String, password: String): Result<User> {
        _authState.value = AuthState.Authenticating
        delay(450) // Realistic network delay simulation

        val normalizedEmail = email.trim().lowercase()
        val account = registeredAccounts[normalizedEmail]

        return if (account != null) {
            val (storedPass, user) = account
            if (storedPass == password) {
                _currentUser.value = user
                _authState.value = AuthState.Authenticated(user)
                Result.success(user)
            } else {
                val errorMsg = "Invalid password. Please check your credentials and try again."
                _authState.value = AuthState.AuthenticationError(errorMsg)
                Result.failure(Exception(errorMsg))
            }
        } else {
            // If new email for demo/mock purposes, create user session smoothly
            val initials = email.take(2).uppercase()
            val newUser = User(
                id = "u_${UUID.randomUUID().toString().take(8)}",
                name = email.substringBefore("@").replace(".", " ").capitalizeWords(),
                title = "Veterinary Professional",
                specialty = "General Practice",
                userType = UserType.VETERINARIAN,
                location = "Cairo, Egypt",
                email = email,
                avatarInitials = initials,
                verificationStatus = VerificationStatus.UNVERIFIED,
                bio = "Licensed veterinary practitioner on VETO.",
                stats = UserStats(reputationPoints = 100)
            )
            registeredAccounts[normalizedEmail] = password to newUser
            _currentUser.value = newUser
            _authState.value = AuthState.Authenticated(newUser)
            Result.success(newUser)
        }
    }

    override suspend fun signUp(params: RegisterParams): Result<User> {
        _authState.value = AuthState.Authenticating
        delay(500) // Simulation

        val normalizedEmail = params.email.trim().lowercase()
        if (registeredAccounts.containsKey(normalizedEmail)) {
            val errorMsg = "An account with this email address already exists. Please sign in."
            _authState.value = AuthState.AuthenticationError(errorMsg)
            return Result.failure(Exception(errorMsg))
        }

        val initials = params.fullName.trim().split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { "VP" }

        val newUser = User(
            id = "u_${UUID.randomUUID().toString().take(8)}",
            name = params.fullName.trim(),
            title = "${params.professionalType.displayName} • ${params.specialty.ifBlank { "General Practice" }}",
            specialty = params.specialty.ifBlank { "General Practice" },
            userType = params.professionalType,
            location = "${params.city}, ${params.country}",
            city = params.city,
            country = params.country,
            email = params.email.trim(),
            avatarInitials = initials,
            verificationStatus = VerificationStatus.UNVERIFIED,
            bio = "Veterinary professional practicing in ${params.city}.",
            education = "Faculty of Veterinary Medicine",
            stats = UserStats(reputationPoints = 50)
        )

        registeredAccounts[normalizedEmail] = params.password to newUser
        _currentUser.value = newUser
        _authState.value = AuthState.Authenticated(newUser)
        return Result.success(newUser)
    }

    override suspend fun signOut() {
        _currentUser.value = null
        _authState.value = AuthState.Unauthenticated
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        delay(400)
        val normalizedEmail = email.trim().lowercase()
        return if (normalizedEmail.isNotBlank()) {
            Result.success(Unit)
        } else {
            Result.failure(Exception("Please provide a valid registered email address"))
        }
    }

    override fun setCurrentUser(user: User) {
        _currentUser.value = user
        _authState.value = AuthState.Authenticated(user)
    }

    override suspend fun sendEmailVerification(): Result<Unit> {
        delay(200)
        return Result.success(Unit)
    }

    override suspend fun reloadUser(): Result<User?> {
        delay(100)
        return Result.success(_currentUser.value)
    }

    override suspend fun isEmailVerified(): Boolean {
        return true
    }

    override suspend fun deleteAccount(): Result<Unit> {
        delay(200)
        val user = _currentUser.value
        if (user != null) {
            registeredAccounts.remove(user.email.trim().lowercase())
        }
        _currentUser.value = null
        _authState.value = AuthState.Unauthenticated
        return Result.success(Unit)
    }

    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        val user = _currentUser.value ?: return null
        return "mock_id_token_${user.id}"
    }

    private fun String.capitalizeWords(): String =
        split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
}
