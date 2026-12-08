package com.example

import com.example.core.diagnostics.AppCheckProbeOutcome
import com.example.core.diagnostics.AuthSessionStateKind
import com.example.core.diagnostics.FirebaseSessionDiagnosticModule
import com.example.core.diagnostics.FirestoreReadProbeOutcome
import com.example.data.auth.FirebaseAuthClient
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.auth.FirebaseUserWrapper
import com.example.data.remote.mappers.EntityMappers
import com.example.data.user.FirestoreUserRepository
import com.example.data.user.UserRepository
import com.example.models.AccountStatus
import com.example.models.AppRole
import com.example.models.AuthState
import com.example.models.RegisterParams
import com.example.models.User
import com.example.models.UserType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger

class ProfileLoadResolutionAndParsingTest {

    private class FakeUser(
        override val uid: String = "uid_profile_fix_1",
        override val email: String? = "dr.omar@veto.eg",
        override val displayName: String? = "Dr. Omar",
        override val isEmailVerified: Boolean = true
    ) : FirebaseUserWrapper {
        override suspend fun getIdToken(forceRefresh: Boolean): String = "fake_id_token"
        override suspend fun getIdTokenClaims(forceRefresh: Boolean): Map<String, Any?> = emptyMap()
        override suspend fun sendEmailVerification() {}
        override suspend fun reload() {}
        override suspend fun delete() {}
    }

    private class FakeAuthClient(
        private var current: FirebaseUserWrapper?
    ) : FirebaseAuthClient {
        override val isAvailable: Boolean = true
        override fun getCurrentUser(): FirebaseUserWrapper? = current
        override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            current ?: error("No user")
        override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            current ?: error("No user")
        override suspend fun sendPasswordResetEmail(email: String) {}
        override suspend fun signOut() { current = null }
        override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit = {}
    }

    private class TrackingUserRepo(
        private val fetchHandler: suspend (String, Boolean) -> Result<User?> = { uid, _ -> Result.success(User(id = uid)) },
        private val updateHandler: suspend (User) -> Result<User> = { Result.success(it) }
    ) : UserRepository {
        private val _currentUser = MutableStateFlow(User())
        override val currentUser: StateFlow<User> = _currentUser.asStateFlow()

        val lastForceRefreshFlags = mutableListOf<Boolean>()
        val cacheClearedCount = AtomicInteger(0)

        override suspend fun updateProfile(updatedUser: User): Result<User> {
            val res = updateHandler(updatedUser)
            res.getOrNull()?.let { _currentUser.value = it }
            return res
        }

        override suspend fun getUserById(userId: String): User? = fetchUserByIdResult(userId, false).getOrNull()

        override suspend fun fetchUserByIdResult(userId: String): Result<User?> =
            fetchUserByIdResult(userId, forceRefresh = false)

        override suspend fun fetchUserByIdResult(userId: String, forceRefresh: Boolean): Result<User?> {
            lastForceRefreshFlags.add(forceRefresh)
            return fetchHandler(userId, forceRefresh)
        }

        override fun setCurrentUser(user: User) {
            _currentUser.value = user
        }

        override fun clearSessionCache() {
            cacheClearedCount.incrementAndGet()
        }
    }

    @Test
    fun parseUserDtoFromMap_recoversMissingIdAndLegacyFieldTypes() {
        val appointedDate = Date(1764000000000L)
        val rawMap = mapOf<String, Any?>(
            "displayName" to "Dr. Salma Hassan",
            "email" to "salma@veto.eg",
            "role" to "specialist",
            "appRole" to "veterinarian",
            "isVerified" to true,
            "online" to true,
            "clinicName" to "Cairo Equine Center",
            "experienceYears" to "12",
            "education" to "Cairo University, MVSc Equine",
            "appointedAtMillis" to Timestamp(appointedDate),
            "accountStatus" to "active"
        )

        val dto = FirestoreUserRepository.parseUserDtoFromMap("uid_legacy_doc", rawMap)
        val domain = EntityMappers.toDomain(dto)

        assertEquals("uid_legacy_doc", domain.id)
        assertEquals("Dr. Salma Hassan", domain.name)
        assertEquals(UserType.SPECIALIST, domain.userType)
        assertEquals(AppRole.VETERINARIAN, domain.appRole)
        assertTrue(dto.verified)
        assertTrue(dto.isOnline)
        assertEquals("Cairo Equine Center", domain.clinicName)
        assertEquals(12, domain.experienceYears)
        assertTrue(domain.education.contains("Cairo University"))
        assertEquals(1764000000000L, domain.appointedAtMillis)
        assertEquals(AccountStatus.ACTIVE, domain.accountStatus)
    }

    @Test
    fun sanitizeDtoForInitialCreate_preservesSpecialistAndTrainerWithoutViolatingCreateRules() {
        val disallowedCreateRoles = setOf("OWNER", "ADMIN", "STAFF", "MODERATOR", "SPECIALIST", "TRAINER")

        val specialistUser = User(
            id = "uid_spec_1",
            name = "Dr. Specialist",
            email = "spec@veto.eg",
            userType = UserType.SPECIALIST,
            specialty = "Bovine Reproduction"
        )
        val specialistDto = FirestoreUserRepository.sanitizeDtoForInitialCreate(EntityMappers.toDto(specialistUser))
        assertFalse(specialistDto.role in disallowedCreateRoles)
        assertFalse((specialistDto.appRole ?: "") in disallowedCreateRoles)
        assertEquals("VETERINARIAN", specialistDto.role)
        assertEquals("SPECIALIST", specialistDto.professionalType)
        val specialistRoundTrip = EntityMappers.toDomain(specialistDto)
        assertEquals(UserType.SPECIALIST, specialistRoundTrip.userType)
        assertEquals(AppRole.VETERINARIAN, specialistRoundTrip.appRole)

        val trainerUser = User(
            id = "uid_train_1",
            name = "Dr. Trainer",
            email = "trainer@veto.eg",
            userType = UserType.TRAINER,
            specialty = "Surgical Wetlab"
        )
        val trainerDto = FirestoreUserRepository.sanitizeDtoForInitialCreate(EntityMappers.toDto(trainerUser))
        assertFalse(trainerDto.role in disallowedCreateRoles)
        assertFalse((trainerDto.appRole ?: "") in disallowedCreateRoles)
        assertEquals("TRAINING_PROVIDER", trainerDto.role)
        assertEquals("TRAINER", trainerDto.professionalType)
        val trainerRoundTrip = EntityMappers.toDomain(trainerDto)
        assertEquals(UserType.TRAINER, trainerRoundTrip.userType)
        assertEquals(AppRole.TRAINING_PROVIDER, trainerRoundTrip.appRole)
    }

    @Test
    fun signUp_profileWritePermissionDenied_surfacesProfileLoadErrorWithRetryInsteadOfAuthError() = runBlocking {
        val createdAuthUser = FakeUser(uid = "uid_signup_perm_denied", email = "newvet@veto.eg")
        val authClient = FakeAuthClient(current = null)
        val signingUpClient = object : FirebaseAuthClient by authClient {
            private var signedIn: FirebaseUserWrapper? = null
            override fun getCurrentUser(): FirebaseUserWrapper? = signedIn
            override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
                signedIn = createdAuthUser
                return createdAuthUser
            }
        }
        val userRepo = TrackingUserRepo(
            updateHandler = {
                Result.failure(
                    FirebaseFirestoreException(
                        "Missing or insufficient permissions.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED
                    )
                )
            }
        )

        val authRepo = FirebaseAuthRepository(
            firebaseClient = signingUpClient,
            userRepository = userRepo
        )
        delay(50)

        val result = authRepo.signUp(
            RegisterParams(
                fullName = "Dr. New Vet",
                email = "newvet@veto.eg",
                password = "Password123!",
                confirmPassword = "Password123!",
                professionalType = UserType.SPECIALIST,
                specialty = "Small Animal Surgery",
                city = "Cairo",
                country = "Egypt"
            )
        )

        assertTrue(result.isFailure)
        val state = authRepo.authState.value
        assertTrue("Expected ProfileLoadError so user can Retry/Run Diagnostics, got $state", state is AuthState.ProfileLoadError)
        val err = state as AuthState.ProfileLoadError
        assertTrue(err.isPermissionDenied)
        assertTrue(err.canRetry)
        assertEquals("uid_signup_perm_denied", err.uid)
        assertNull(authRepo.currentUser.value)
    }

    @Test
    fun resolveProfileAndSignOut_bypassStaleCacheAndClearSessionCache() = runBlocking {
        val fbUser = FakeUser(uid = "uid_cache_check")
        val userRepo = TrackingUserRepo(
            fetchHandler = { uid, _ -> Result.success(User(id = uid, name = "Dr. Live", email = "dr.omar@veto.eg")) }
        )
        val authRepo = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(fbUser),
            userRepository = userRepo
        )
        delay(150)

        assertTrue(userRepo.lastForceRefreshFlags.isNotEmpty())
        assertTrue(userRepo.lastForceRefreshFlags.all { it })

        authRepo.reloadUser()
        assertTrue(userRepo.lastForceRefreshFlags.last())

        authRepo.signOut()
        assertEquals(1, userRepo.cacheClearedCount.get())
    }

    @Test
    fun sessionDiagnostics_reportsAppCheckSuccessAndFailureWithoutExposingToken() = runBlocking {
        val fbUser = FakeUser(uid = "uid_appcheck_diag")
        val logs = mutableListOf<Pair<Boolean, String>>()

        val okModule = FirebaseSessionDiagnosticModule(
            authClientProvider = { FakeAuthClient(fbUser) },
            repoAuthStateProvider = { AuthState.Authenticated(User(id = "uid_appcheck_diag")) },
            firebaseProjectIdProvider = { true to "veto-c2548" },
            userDocumentReadProbe = {
                FirestoreReadProbeOutcome.Success(documentExists = true, schemaStatus = "OK")
            },
            logPrinter = { isWarn, msg -> logs += isWarn to msg },
            appCheckProbe = { AppCheckProbeOutcome.Obtained(expiresInMillis = 1800_000L) }
        )

        val okReport = okModule.runDiagnostics(printToLog = true)
        assertEquals(AuthSessionStateKind.SIGNED_IN, okReport.authSession.sessionState)
        assertEquals(true, okReport.appCheckCheck?.tokenObtained)
        assertEquals("OK", okReport.firestoreReadCheck.schemaStatus)
        assertFalse(logs.single().first)

        logs.clear()
        val failedModule = FirebaseSessionDiagnosticModule(
            authClientProvider = { FakeAuthClient(fbUser) },
            repoAuthStateProvider = {
                AuthState.ProfileLoadError(
                    uid = "uid_appcheck_diag",
                    email = "dr.omar@veto.eg",
                    message = "Permission denied",
                    isPermissionDenied = true,
                    isNetworkError = false
                )
            },
            firebaseProjectIdProvider = { true to "veto-c2548" },
            userDocumentReadProbe = {
                FirestoreReadProbeOutcome.Failure(
                    errorCodeName = "PERMISSION_DENIED",
                    message = "Missing or insufficient permissions.",
                    isPermissionDenied = true
                )
            },
            logPrinter = { isWarn, msg -> logs += isWarn to msg },
            appCheckProbe = {
                AppCheckProbeOutcome.Failed(
                    errorCode = "FirebaseException",
                    message = "Error returned from API. code: 403 body: App attestation failed."
                )
            }
        )

        val failedReport = failedModule.runDiagnostics(printToLog = true)
        assertEquals(false, failedReport.appCheckCheck?.tokenObtained)
        assertTrue(failedReport.formatReport().contains("[Firebase App Check]"))
        assertTrue(failedReport.formatReport().contains("Token Acquired     : false"))
        assertTrue(logs.single().first)
    }
}
