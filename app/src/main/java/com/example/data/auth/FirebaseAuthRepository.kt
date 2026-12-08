package com.example.data.auth

import com.example.core.audit.AuditEventType
import com.example.core.audit.AuditLogger
import com.example.core.audit.DefaultAuditLogger
import com.example.core.logging.VetoLogger
import com.example.core.security.AuthTokenManager
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.google.firebase.firestore.FirebaseFirestoreException
import com.example.data.user.MockUserRepository
import com.example.data.user.UserRepository
import com.example.models.AccountStatus
import com.example.models.AppRole
import com.example.models.AuthState
import com.example.models.DocumentVerificationStatus
import com.example.models.RegisterParams
import com.example.models.User
import com.example.models.VerificationStatus
import com.example.models.toDefaultAppRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

/**
 * Production implementation of [AuthRepository] powered by Firebase Authentication.
 *
 * Guarantees:
 * - Stable 1:1 mapping from Firebase UID to VETO [User.id].
 * - Clean state management through [AuthState] and [currentUser] StateFlows.
 * - Complete isolation of Firebase SDK calls behind repository and client interfaces.
 * - Error mapping to [BackendError] without leaking stack traces or sensitive credentials.
 * - Separation between Firebase email verification and clinical [VerificationStatus].
 * - Full audit trail recording for authentication and credential events.
 */
class FirebaseAuthRepository(
    private val firebaseClient: FirebaseAuthClient = DefaultFirebaseAuthClient(),
    private val userRepository: UserRepository = MockUserRepository(),
    private val auditLogger: AuditLogger = DefaultAuditLogger(),
    private val tokenManager: AuthTokenManager = AuthTokenManager(),
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _currentUser = MutableStateFlow<User?>(null)
    override val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private var removeListener: (() -> Unit)? = null
    private val authResolutionMutex = Mutex()
    private val authStateGeneration = AtomicLong(0L)
    @Volatile
    private var latestObservedAuthUid: String? = null
    @Volatile
    private var lastSettledGeneration: Long = -1L
    @Volatile
    private var lastSettledUid: String? = null
    @Volatile
    private var inFlightAuthUid: String? = null

    init {
        val initialUser = firebaseClient.getCurrentUser()
        latestObservedAuthUid = initialUser?.uid
        val startupGeneration = authStateGeneration.get()
        if (initialUser != null) {
            _authState.value = AuthState.Authenticating
        }
        coroutineScope.launch {
            restoreSession(startupGeneration)
        }
        listenToAuthChanges()
    }

    private fun isInvalidAuthSessionError(error: Throwable): Boolean {
        val name = error::class.java.simpleName.lowercase()
        val msg = error.message.orEmpty().lowercase()
        return name.contains("invaliduser") ||
            msg.contains("user not found") ||
            msg.contains("no user record") ||
            msg.contains("user has been disabled") ||
            msg.contains("token has been revoked") ||
            msg.contains("invalid refresh token") ||
            msg.contains("user token expired")
    }

    private class ProfileResolutionException(
        val uid: String,
        val email: String?,
        val isPermissionDenied: Boolean,
        val isNetworkError: Boolean,
        val causeCode: String? = null,
        val userMessage: String,
        cause: Throwable? = null
    ) : Exception(userMessage, cause)

    private fun applyProfileLoadError(error: ProfileResolutionException) {
        VetoLogger.w(
            "VETO_AuthRepo",
            "Preserving Firebase Auth session while surfacing profile load failure (code=${error.causeCode ?: "UNKNOWN"}, permissionDenied=${error.isPermissionDenied}, network=${error.isNetworkError})"
        )
        _currentUser.value = null
        _authState.value = AuthState.ProfileLoadError(
            uid = error.uid,
            email = error.email,
            message = error.userMessage,
            isPermissionDenied = error.isPermissionDenied,
            isNetworkError = error.isNetworkError,
            canRetry = true
        )
    }

    private fun isGenerationCurrent(expectedGeneration: Long, uid: String?): Boolean {
        return authStateGeneration.get() == expectedGeneration && latestObservedAuthUid == uid
    }

    private fun ensureTargetAuthState(uid: String?): Long {
        if (latestObservedAuthUid != uid) {
            latestObservedAuthUid = uid
            return authStateGeneration.incrementAndGet()
        }
        return authStateGeneration.get()
    }

    private fun isUidAlreadyResolvedOrInFlight(uid: String, generation: Long): Boolean {
        if (inFlightAuthUid == uid) return true
        if (_currentUser.value?.id == uid) return true
        if ((_authState.value as? AuthState.ProfileLoadError)?.uid == uid) return true
        return lastSettledGeneration == generation && lastSettledUid == uid
    }

    private suspend fun resolveSessionLocked(
        fbUser: FirebaseUserWrapper,
        expectedGeneration: Long,
        refreshSessionToken: Boolean
    ) {
        if (!isGenerationCurrent(expectedGeneration, fbUser.uid)) {
            return
        }
        if (isUidAlreadyResolvedOrInFlight(fbUser.uid, expectedGeneration)) {
            return
        }

        if (_currentUser.value?.id != fbUser.uid) {
            _currentUser.value = null
            _authState.value = AuthState.Authenticating
        }

        inFlightAuthUid = fbUser.uid
        try {
            if (refreshSessionToken) {
                val refreshedToken = try {
                    fbUser.getIdToken(forceRefresh = true)
                } catch (tokenErr: Throwable) {
                    if (isInvalidAuthSessionError(tokenErr)) {
                        if (isGenerationCurrent(expectedGeneration, fbUser.uid)) {
                            _currentUser.value = null
                            _authState.value = AuthState.Unauthenticated
                            tokenManager.clearSession()
                            lastSettledGeneration = expectedGeneration
                            lastSettledUid = null
                            try {
                                firebaseClient.signOut()
                            } catch (_: Throwable) {
                            }
                        }
                        return
                    }
                    null
                }
                if (!isGenerationCurrent(expectedGeneration, fbUser.uid)) {
                    return
                }
                if (refreshedToken != null) {
                    tokenManager.setSession(token = refreshedToken, expiresInSeconds = 3600L)
                } else {
                    try {
                        fbUser.getIdToken(forceRefresh = false)?.let { cachedToken ->
                            if (isGenerationCurrent(expectedGeneration, fbUser.uid)) {
                                tokenManager.setSession(token = cachedToken, expiresInSeconds = 3600L)
                            }
                        }
                    } catch (_: Throwable) {
                    }
                }
            }

            val user = resolveUserProfile(
                fbUser = fbUser,
                forceRefreshClaims = false,
                expectedGeneration = expectedGeneration
            )
            if (!isGenerationCurrent(expectedGeneration, fbUser.uid)) {
                return
            }
            _currentUser.value = user
            _authState.value = AuthState.Authenticated(user)
            lastSettledGeneration = expectedGeneration
            lastSettledUid = fbUser.uid
        } catch (pre: ProfileResolutionException) {
            if (isGenerationCurrent(expectedGeneration, fbUser.uid)) {
                applyProfileLoadError(pre)
                lastSettledGeneration = expectedGeneration
                lastSettledUid = fbUser.uid
            }
        } catch (e: Throwable) {
            if (isGenerationCurrent(expectedGeneration, fbUser.uid)) {
                val msg = FirebaseAuthErrorMapper.mapToBackendError(e).userFriendlyMessage()
                _currentUser.value = null
                _authState.value = AuthState.AuthenticationError(msg)
                tokenManager.clearSession()
                lastSettledGeneration = expectedGeneration
                lastSettledUid = fbUser.uid
            }
        } finally {
            if (inFlightAuthUid == fbUser.uid) {
                inFlightAuthUid = null
            }
        }
    }

    /**
     * Attempts to restore active user session from Firebase Auth on startup.
     */
    private suspend fun restoreSession(startupGeneration: Long) {
        authResolutionMutex.withLock {
            if (authStateGeneration.get() != startupGeneration) {
                return
            }
            val fbUser = firebaseClient.getCurrentUser()
            if (fbUser != null) {
                val activeGen = ensureTargetAuthState(fbUser.uid)
                resolveSessionLocked(
                    fbUser = fbUser,
                    expectedGeneration = activeGen,
                    refreshSessionToken = true
                )
            } else if (latestObservedAuthUid == null && authStateGeneration.get() == startupGeneration) {
                _currentUser.value = null
                _authState.value = AuthState.Unauthenticated
                tokenManager.clearSession()
                lastSettledGeneration = startupGeneration
                lastSettledUid = null
            }
        }
    }

    /**
     * Attaches listener to track Firebase auth state changes.
     */
    private fun listenToAuthChanges() {
        removeListener?.invoke()
        removeListener = firebaseClient.addAuthStateListener { fbUser ->
            val capturedGeneration = if (latestObservedAuthUid != fbUser?.uid) {
                latestObservedAuthUid = fbUser?.uid
                authStateGeneration.incrementAndGet()
            } else {
                authStateGeneration.get()
            }
            coroutineScope.launch {
                authResolutionMutex.withLock {
                    if (!isGenerationCurrent(capturedGeneration, fbUser?.uid)) {
                        return@withLock
                    }
                    if (fbUser != null) {
                        resolveSessionLocked(
                            fbUser = fbUser,
                            expectedGeneration = capturedGeneration,
                            refreshSessionToken = true
                        )
                    } else {
                        _currentUser.value = null
                        _authState.value = AuthState.Unauthenticated
                        tokenManager.clearSession()
                        lastSettledGeneration = capturedGeneration
                        lastSettledUid = null
                    }
                }
            }
        }
    }

    override suspend fun signIn(email: String, password: String): Result<User> {
        val trimmedEmail = email.trim().lowercase()
        _authState.value = AuthState.Authenticating

        if (!firebaseClient.isAvailable) {
            val errorMsg = "Firebase Authentication is not configured or unavailable on this device."
            _authState.value = AuthState.AuthenticationError(errorMsg)
            auditLogger.log(
                eventType = AuditEventType.AUTH_LOGIN_FAILURE,
                actorId = trimmedEmail,
                metadata = mapOf("reason" to "firebase_unavailable")
            )
            return Result.failure(IllegalStateException(errorMsg))
        }

        return authResolutionMutex.withLock {
            var activeUid: String? = null
            try {
                val fbUser = firebaseClient.signInWithEmailAndPassword(trimmedEmail, password)
                activeUid = fbUser.uid
                val opGen = ensureTargetAuthState(fbUser.uid)
                inFlightAuthUid = fbUser.uid
                val idToken = try {
                    fbUser.getIdToken(forceRefresh = true)
                } catch (tokenErr: Throwable) {
                    if (isInvalidAuthSessionError(tokenErr)) {
                        throw tokenErr
                    }
                    try {
                        fbUser.getIdToken(forceRefresh = false)
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (idToken != null && isGenerationCurrent(opGen, fbUser.uid)) {
                    tokenManager.setSession(token = idToken, expiresInSeconds = 3600L)
                }
                val user = resolveUserProfile(
                    fbUser = fbUser,
                    forceRefreshClaims = false,
                    expectedGeneration = opGen
                )
                if (!isGenerationCurrent(opGen, fbUser.uid)) {
                    return@withLock Result.failure(IllegalStateException("Authentication session changed during sign-in."))
                }
                _currentUser.value = user
                _authState.value = AuthState.Authenticated(user)
                lastSettledGeneration = opGen
                lastSettledUid = fbUser.uid

                auditLogger.log(
                    eventType = AuditEventType.AUTH_LOGIN,
                    actorId = user.id,
                    metadata = mapOf("email" to user.email, "provider" to "firebase")
                )
                auditLogger.log(
                    eventType = AuditEventType.AUTH_LOGIN_SUCCESS,
                    actorId = user.id,
                    metadata = mapOf("email" to user.email)
                )

                Result.success(user)
            } catch (pre: ProfileResolutionException) {
                applyProfileLoadError(pre)
                lastSettledUid = pre.uid
                lastSettledGeneration = authStateGeneration.get()
                auditLogger.log(
                    eventType = AuditEventType.DATA_SYNC_FAILED,
                    actorId = pre.uid,
                    metadata = mapOf(
                        "reason" to when {
                            pre.isPermissionDenied -> "profile_read_permission_denied"
                            pre.isNetworkError -> "profile_read_network_unavailable"
                            else -> "profile_read_error"
                        }
                    )
                )
                Result.failure(Exception(pre.userMessage, pre))
            } catch (e: Throwable) {
                val error = FirebaseAuthErrorMapper.mapToBackendError(e)
                val userMessage = error.userFriendlyMessage()
                _currentUser.value = null
                _authState.value = AuthState.AuthenticationError(userMessage)
                tokenManager.clearSession()

                auditLogger.log(
                    eventType = AuditEventType.AUTH_LOGIN_FAILURE,
                    actorId = trimmedEmail,
                    metadata = mapOf("reason" to userMessage)
                )
                Result.failure(Exception(userMessage, e))
            } finally {
                if (activeUid == null || inFlightAuthUid == activeUid) {
                    inFlightAuthUid = null
                }
            }
        }
    }

    override suspend fun signUp(params: RegisterParams): Result<User> {
        val trimmedEmail = params.email.trim().lowercase()
        _authState.value = AuthState.Authenticating

        if (!firebaseClient.isAvailable) {
            val errorMsg = "Firebase Authentication is not configured or unavailable on this device."
            _authState.value = AuthState.AuthenticationError(errorMsg)
            auditLogger.log(
                eventType = AuditEventType.AUTH_REGISTER_FAILURE,
                actorId = trimmedEmail,
                metadata = mapOf("reason" to "firebase_unavailable")
            )
            return Result.failure(IllegalStateException(errorMsg))
        }

        return authResolutionMutex.withLock {
            var activeUid: String? = null
            try {
                val fbUser = firebaseClient.createUserWithEmailAndPassword(trimmedEmail, params.password)
                activeUid = fbUser.uid
                val opGen = ensureTargetAuthState(fbUser.uid)
                inFlightAuthUid = fbUser.uid

                val idToken = try {
                    fbUser.getIdToken(forceRefresh = true)
                } catch (tokenErr: Throwable) {
                    if (isInvalidAuthSessionError(tokenErr)) {
                        throw tokenErr
                    }
                    try {
                        fbUser.getIdToken(forceRefresh = false)
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (idToken != null && isGenerationCurrent(opGen, fbUser.uid)) {
                    tokenManager.setSession(token = idToken, expiresInSeconds = 3600L)
                }

                val newUser = User(
                    id = fbUser.uid,
                    name = params.fullName.trim(),
                    email = trimmedEmail,
                    title = "${params.professionalType.displayName} • ${params.specialty.trim()}",
                    userType = params.professionalType,
                    verificationStatus = VerificationStatus.UNVERIFIED,
                    location = "${params.city.trim()}, ${params.country.trim()}",
                    city = params.city.trim(),
                    country = params.country.trim(),
                    specialty = params.specialty.trim(),
                    avatarInitials = params.fullName.toInitials()
                )

                val profileResult = userRepository.updateProfile(newUser)
                if (profileResult.isFailure) {
                    throw buildProfileResolutionException(
                        fbUser = fbUser,
                        cause = profileResult.exceptionOrNull()
                            ?: IllegalStateException("Failed to create your user profile in Cloud Firestore.")
                    )
                }
                if (!isGenerationCurrent(opGen, fbUser.uid)) {
                    return@withLock Result.failure(IllegalStateException("Authentication session changed during sign-up."))
                }
                val persistedUser = profileResult.getOrNull() ?: newUser
                userRepository.setCurrentUser(persistedUser)

                _currentUser.value = persistedUser
                _authState.value = AuthState.Authenticated(persistedUser)
                lastSettledGeneration = opGen
                lastSettledUid = persistedUser.id

                // Attempt email verification dispatch
                try {
                    fbUser.sendEmailVerification()
                    auditLogger.log(
                        eventType = AuditEventType.AUTH_EMAIL_VERIFICATION_SENT,
                        actorId = newUser.id,
                        metadata = mapOf("email" to newUser.email)
                    )
                } catch (_: Throwable) {
                    // Email verification dispatch failure is non-fatal to registration
                }

                auditLogger.log(
                    eventType = AuditEventType.AUTH_REGISTER,
                    actorId = newUser.id,
                    metadata = mapOf("email" to newUser.email, "userType" to newUser.userType.name)
                )
                auditLogger.log(
                    eventType = AuditEventType.AUTH_REGISTER_SUCCESS,
                    actorId = newUser.id,
                    metadata = mapOf("email" to newUser.email)
                )

                Result.success(persistedUser)
            } catch (pre: ProfileResolutionException) {
                applyProfileLoadError(pre)
                lastSettledUid = pre.uid
                lastSettledGeneration = authStateGeneration.get()
                auditLogger.log(
                    eventType = AuditEventType.DATA_SYNC_FAILED,
                    actorId = pre.uid,
                    metadata = mapOf(
                        "reason" to when {
                            pre.isPermissionDenied -> "signup_profile_write_permission_denied"
                            pre.isNetworkError -> "signup_profile_write_network_unavailable"
                            else -> "signup_profile_write_error"
                        }
                    )
                )
                Result.failure(Exception(pre.userMessage, pre))
            } catch (e: Throwable) {
                val error = FirebaseAuthErrorMapper.mapToBackendError(e)
                val userMessage = error.userFriendlyMessage()
                _currentUser.value = null
                _authState.value = AuthState.AuthenticationError(userMessage)
                tokenManager.clearSession()

                auditLogger.log(
                    eventType = AuditEventType.AUTH_REGISTER_FAILURE,
                    actorId = trimmedEmail,
                    metadata = mapOf("reason" to userMessage)
                )
                Result.failure(Exception(userMessage, e))
            } finally {
                if (activeUid == null || inFlightAuthUid == activeUid) {
                    inFlightAuthUid = null
                }
            }
        }
    }

    override suspend fun signOut() {
        latestObservedAuthUid = null
        val signOutGen = authStateGeneration.incrementAndGet()
        authResolutionMutex.withLock {
            val currentUserId = _currentUser.value?.id ?: "anonymous"
            // Clear session state first so downstream observers detach Firestore listeners
            // before FirebaseAuth invalidates request.auth.
            inFlightAuthUid = null
            lastSettledGeneration = signOutGen
            lastSettledUid = null
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
            tokenManager.clearSession()
            userRepository.clearSessionCache()
            try {
                firebaseClient.signOut()
            } finally {
                auditLogger.log(
                    eventType = AuditEventType.AUTH_LOGOUT,
                    actorId = currentUserId
                )
            }
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        val trimmedEmail = email.trim().lowercase()
        if (trimmedEmail.isBlank()) {
            return Result.failure(Exception("Please provide a valid registered email address."))
        }

        if (!firebaseClient.isAvailable) {
            return Result.failure(IllegalStateException("Firebase Authentication is not configured."))
        }

        return try {
            firebaseClient.sendPasswordResetEmail(trimmedEmail)
            auditLogger.log(
                eventType = AuditEventType.AUTH_PASSWORD_RESET,
                actorId = trimmedEmail
            )
            auditLogger.log(
                eventType = AuditEventType.AUTH_PASSWORD_RESET_REQUESTED,
                actorId = trimmedEmail
            )
            Result.success(Unit)
        } catch (e: Throwable) {
            val error = FirebaseAuthErrorMapper.mapToBackendError(e)
            val userMessage = error.userFriendlyMessage()
            Result.failure(Exception(userMessage, e))
        }
    }

    override suspend fun sendEmailVerification(): Result<Unit> {
        val fbUser = firebaseClient.getCurrentUser()
            ?: return Result.failure(Exception("No authenticated user to verify."))

        return try {
            fbUser.sendEmailVerification()
            auditLogger.log(
                eventType = AuditEventType.AUTH_EMAIL_VERIFICATION_SENT,
                actorId = fbUser.uid
            )
            Result.success(Unit)
        } catch (e: Throwable) {
            val error = FirebaseAuthErrorMapper.mapToBackendError(e)
            Result.failure(Exception(error.userFriendlyMessage(), e))
        }
    }

    override suspend fun reloadUser(): Result<User?> = authResolutionMutex.withLock {
        val fbUser = firebaseClient.getCurrentUser() ?: run {
            latestObservedAuthUid = null
            lastSettledUid = null
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
            tokenManager.clearSession()
            return@withLock Result.success(null)
        }

        val opGen = ensureTargetAuthState(fbUser.uid)
        inFlightAuthUid = fbUser.uid
        return@withLock try {
            fbUser.reload()
            val user = resolveUserProfile(
                fbUser = fbUser,
                forceRefreshClaims = true,
                expectedGeneration = opGen
            )
            if (!isGenerationCurrent(opGen, fbUser.uid)) {
                return@withLock Result.failure(IllegalStateException("Authentication session changed during reload."))
            }
            _currentUser.value = user
            _authState.value = AuthState.Authenticated(user)
            lastSettledGeneration = opGen
            lastSettledUid = fbUser.uid
            Result.success(user)
        } catch (pre: ProfileResolutionException) {
            if (isGenerationCurrent(opGen, fbUser.uid)) {
                applyProfileLoadError(pre)
                lastSettledGeneration = opGen
                lastSettledUid = fbUser.uid
            }
            Result.failure(Exception(pre.userMessage, pre))
        } catch (e: Throwable) {
            val error = FirebaseAuthErrorMapper.mapToBackendError(e)
            Result.failure(Exception(error.userFriendlyMessage(), e))
        } finally {
            if (inFlightAuthUid == fbUser.uid) {
                inFlightAuthUid = null
            }
        }
    }

    override suspend fun retryProfileLoad(): Result<User?> = authResolutionMutex.withLock {
        val fbUser = firebaseClient.getCurrentUser() ?: run {
            latestObservedAuthUid = null
            lastSettledUid = null
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
            tokenManager.clearSession()
            return@withLock Result.success(null)
        }

        val opGen = ensureTargetAuthState(fbUser.uid)
        inFlightAuthUid = fbUser.uid
        _authState.value = AuthState.Authenticating
        return@withLock try {
            try {
                fbUser.getIdToken(forceRefresh = true)?.let { refreshed ->
                    if (isGenerationCurrent(opGen, fbUser.uid)) {
                        tokenManager.setSession(token = refreshed, expiresInSeconds = 3600L)
                    }
                }
            } catch (_: Throwable) {
                // Keep existing auth session even if token refresh fails transiently
            }
            val user = resolveUserProfile(
                fbUser = fbUser,
                forceRefreshClaims = true,
                expectedGeneration = opGen
            )
            if (!isGenerationCurrent(opGen, fbUser.uid)) {
                return@withLock Result.failure(IllegalStateException("Authentication session changed during retry."))
            }
            _currentUser.value = user
            _authState.value = AuthState.Authenticated(user)
            lastSettledGeneration = opGen
            lastSettledUid = fbUser.uid
            Result.success(user)
        } catch (pre: ProfileResolutionException) {
            if (isGenerationCurrent(opGen, fbUser.uid)) {
                applyProfileLoadError(pre)
                lastSettledGeneration = opGen
                lastSettledUid = fbUser.uid
            }
            Result.failure(Exception(pre.userMessage, pre))
        } catch (e: Throwable) {
            val error = FirebaseAuthErrorMapper.mapToBackendError(e)
            val msg = error.userFriendlyMessage()
            if (isGenerationCurrent(opGen, fbUser.uid)) {
                _currentUser.value = null
                _authState.value = AuthState.AuthenticationError(msg)
            }
            Result.failure(Exception(msg, e))
        } finally {
            if (inFlightAuthUid == fbUser.uid) {
                inFlightAuthUid = null
            }
        }
    }

    override suspend fun refreshSessionClaims(): Result<User?> = reloadUser()

    override suspend fun isEmailVerified(): Boolean {
        return firebaseClient.getCurrentUser()?.isEmailVerified ?: false
    }

    override suspend fun deleteAccount(): Result<Unit> = authResolutionMutex.withLock {
        val fbUser = firebaseClient.getCurrentUser()
            ?: return@withLock Result.failure(Exception("No active account session to delete."))
        val actorId = fbUser.uid

        return@withLock try {
            latestObservedAuthUid = null
            val delGen = authStateGeneration.incrementAndGet()
            lastSettledGeneration = delGen
            lastSettledUid = null
            inFlightAuthUid = null
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
            tokenManager.clearSession()
            userRepository.clearSessionCache()
            fbUser.delete()

            auditLogger.log(
                eventType = AuditEventType.AUTH_ACCOUNT_DELETED,
                actorId = actorId
            )
            Result.success(Unit)
        } catch (e: Throwable) {
            val error = FirebaseAuthErrorMapper.mapToBackendError(e)
            Result.failure(Exception(error.userFriendlyMessage(), e))
        }
    }

    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        return try {
            val token = firebaseClient.getCurrentUser()?.getIdToken(forceRefresh)
            if (token != null) {
                tokenManager.setSession(token = token, expiresInSeconds = 3600L)
            }
            token
        } catch (e: Throwable) {
            null
        }
    }

    override fun setCurrentUser(user: User) {
        val existing = _currentUser.value
        val withPreservedClaims = if (existing != null && existing.id == user.id) {
            user.copy(
                isOwnerClaim = existing.isOwnerClaim,
                isAdminClaim = existing.isAdminClaim,
                isModeratorClaim = existing.isModeratorClaim,
                isBadgeReviewerClaim = existing.isBadgeReviewerClaim,
                isDistinguishedCommitteeClaim = existing.isDistinguishedCommitteeClaim
            )
        } else {
            user
        }
        _currentUser.value = withPreservedClaims
        _authState.value = AuthState.Authenticated(withPreservedClaims)
        userRepository.setCurrentUser(withPreservedClaims)
    }

    private fun buildProfileResolutionException(
        fbUser: FirebaseUserWrapper,
        cause: Throwable?
    ): ProfileResolutionException {
        val fsEx = FirestoreAuthGuard.findFirestoreException(cause)
        val fsCode = fsEx?.code
        val causalNodes = FirestoreAuthGuard.causalChain(cause)
        val isPermissionDenied = FirestoreAuthGuard.isPermissionDenied(cause)
        val isUnauthenticated = fsCode == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
            causalNodes.any { it.message?.contains("UNAUTHENTICATED", ignoreCase = true) == true }
        val isNetworkError = !isPermissionDenied && !isUnauthenticated && FirestoreAuthGuard.isNetworkError(cause)
        val causeCode = fsCode?.name ?: cause?.let { it::class.java.simpleName }
        val message = when {
            isPermissionDenied ->
                "Your sign-in succeeded, but access to your cloud veterinary profile was denied. Please check your security rules or App Check configuration and retry."
            isUnauthenticated ->
                "Your sign-in succeeded, but Firestore rejected the session or App Check token (UNAUTHENTICATED). Please run Diagnostics or sign in again and retry."
            isNetworkError ->
                "Your sign-in succeeded, but your profile could not be loaded because the network is unavailable. Check your connection and retry."
            else ->
                "Your sign-in succeeded, but your cloud profile could not be loaded right now. Please retry."
        }
        return ProfileResolutionException(
            uid = fbUser.uid,
            email = fbUser.email,
            isPermissionDenied = isPermissionDenied,
            isNetworkError = isNetworkError,
            causeCode = causeCode,
            userMessage = message,
            cause = cause
        )
    }

    /**
     * Resolves or constructs a domain [User] mapped directly to the Firebase UID,
     * applying authoritative Firebase Auth custom claims and blocking suspended accounts.
     *
     * Distinguishes:
     * A) Existing document read succeeds -> parse and return persisted profile.
     * B) Missing document read succeeds -> create initial UNVERIFIED profile safely.
     * C) Read/create fails with PERMISSION_DENIED -> fail without creating an ephemeral profile.
     * D) Network/unavailable/other errors -> fail distinguishably so retry does not duplicate profiles.
     */
    private suspend fun resolveUserProfile(
        fbUser: FirebaseUserWrapper,
        forceRefreshClaims: Boolean = false,
        expectedGeneration: Long? = null
    ): User {
        var claims = try {
            fbUser.getIdTokenClaims(forceRefreshClaims)
        } catch (_: Throwable) {
            emptyMap()
        }

        var fetchResult = userRepository.fetchUserByIdResult(fbUser.uid, forceRefresh = true)
        if (fetchResult.isFailure && !forceRefreshClaims) {
            claims = try {
                fbUser.getIdTokenClaims(forceRefresh = true)
            } catch (_: Throwable) {
                claims
            }
            fetchResult = userRepository.fetchUserByIdResult(fbUser.uid, forceRefresh = true)
        }

        // Outcomes C & D: Firestore read failed — NEVER treat as missing document or synthesize an ephemeral profile.
        if (fetchResult.isFailure) {
            throw buildProfileResolutionException(fbUser, fetchResult.exceptionOrNull())
        }

        val roleClaim = (claims["role"] as? String)?.uppercase()
        val isOwnerClaim = (claims["owner"] as? Boolean == true) || roleClaim == "OWNER"
        val isAdminClaim = isOwnerClaim || (claims["admin"] as? Boolean == true) || roleClaim == "ADMIN"
        val isModeratorClaim = isAdminClaim || (claims["moderator"] as? Boolean == true) || roleClaim == "MODERATOR"
        val isBadgeReviewerClaim = isOwnerClaim || (claims["badgeReviewer"] as? Boolean == true)
        val isDistinguishedCommitteeClaim = isOwnerClaim || (claims["distinguishedCommittee"] as? Boolean == true)
        val isVerifiedClaim = claims["verified"] as? Boolean == true
        val isSuspendedClaim = claims["suspended"] as? Boolean == true

        val existing = fetchResult.getOrNull()
        val baseUser = if (existing != null) {
            // Outcome A: Existing document read succeeded.
            existing
        } else {
            // Outcome B: Document truly absent and read succeeded -> create initial UNVERIFIED profile once.
            val name = fbUser.displayName?.ifBlank { null }
                ?: fbUser.email?.substringBefore("@")?.replace(".", " ")?.capitalizeWords()
                ?: "Veterinary Professional"

            val createdUser = User(
                id = fbUser.uid,
                name = name,
                email = fbUser.email ?: "",
                title = "Veterinary Professional",
                verificationStatus = VerificationStatus.UNVERIFIED,
                avatarInitials = name.toInitials(),
                appRole = AppRole.VETERINARIAN,
                documentVerificationStatus = DocumentVerificationStatus.NOT_SUBMITTED
            )
            val createResult = userRepository.updateProfile(createdUser)
            if (createResult.isFailure) {
                throw buildProfileResolutionException(fbUser, createResult.exceptionOrNull())
            }
            createResult.getOrNull() ?: createdUser
        }

        val resolvedRole = when {
            isOwnerClaim -> AppRole.OWNER
            isAdminClaim -> AppRole.ADMIN
            isModeratorClaim -> AppRole.MODERATOR
            baseUser.appRole.isPrivilegedStaff() -> baseUser.userType.toDefaultAppRole()
            else -> baseUser.appRole
        }

        val resolvedUser = baseUser.copy(
            appRole = resolvedRole,
            isOwnerClaim = isOwnerClaim,
            isAdminClaim = isAdminClaim,
            isModeratorClaim = isModeratorClaim,
            isBadgeReviewerClaim = isBadgeReviewerClaim,
            isDistinguishedCommitteeClaim = isDistinguishedCommitteeClaim,
            verificationStatus = if (isVerifiedClaim) VerificationStatus.VERIFIED else baseUser.verificationStatus,
            documentVerificationStatus = if (isVerifiedClaim) DocumentVerificationStatus.APPROVED else baseUser.documentVerificationStatus,
            accountStatus = if (isSuspendedClaim) AccountStatus.SUSPENDED else baseUser.accountStatus
        )

        if (resolvedUser.accountStatus == AccountStatus.SUSPENDED) {
            if (expectedGeneration != null && !isGenerationCurrent(expectedGeneration, fbUser.uid)) {
                return resolvedUser
            }
            val reasonSuffix = resolvedUser.suspensionReason?.takeIf { it.isNotBlank() }?.let { " Reason: $it" } ?: ""
            try {
                firebaseClient.signOut()
            } catch (_: Throwable) {
                // Ignore sign-out cleanup errors
            }
            tokenManager.clearSession()
            throw IllegalStateException("This VETO account has been suspended by administration.$reasonSuffix")
        }

        if (expectedGeneration == null || isGenerationCurrent(expectedGeneration, fbUser.uid)) {
            userRepository.setCurrentUser(resolvedUser)
        }
        return resolvedUser
    }

    private fun String.toInitials(): String {
        val parts = trim().split(" ").filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "VP"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }

    private fun String.capitalizeWords(): String =
        split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
}
