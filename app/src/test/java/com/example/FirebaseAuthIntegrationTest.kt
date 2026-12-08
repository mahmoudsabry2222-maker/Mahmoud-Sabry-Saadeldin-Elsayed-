package com.example

import com.example.core.audit.AuditEventType
import com.example.core.audit.DefaultAuditLogger
import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlagState
import com.example.core.backend.FeatureFlags
import com.example.core.security.AuthTokenManager
import com.example.data.VetoRepository
import com.example.data.auth.*
import com.example.data.user.MockUserRepository
import com.example.models.*
import com.example.ui.viewmodel.AuthScreenMode
import com.example.ui.viewmodel.VetoViewModel
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Fake implementation of [FirebaseUserWrapper] for deterministic unit testing.
 */
class FakeFirebaseUser(
    override val uid: String = "fb_uid_test_1234",
    override var email: String? = "dr.alex@veto.app",
    override var displayName: String? = "Dr. Alex Rivera",
    override var isEmailVerified: Boolean = false,
    var mockToken: String? = "mock_jwt_token_alex_12345"
) : FirebaseUserWrapper {

    var verificationSentCount: Int = 0
    var reloadCount: Int = 0
    var deleted: Boolean = false

    override suspend fun getIdToken(forceRefresh: Boolean): String? = mockToken

    override suspend fun sendEmailVerification() {
        verificationSentCount++
    }

    override suspend fun reload() {
        reloadCount++
    }

    override suspend fun delete() {
        deleted = true
    }
}

/**
 * Fake implementation of [FirebaseAuthClient] for comprehensive test coverage.
 */
class FakeFirebaseAuthClient(
    override var isAvailable: Boolean = true,
    var currentUserMock: FakeFirebaseUser? = null
) : FirebaseAuthClient {

    private val authStateListeners = mutableListOf<(FirebaseUserWrapper?) -> Unit>()

    var shouldFailWith: Throwable? = null
    var lastPasswordResetEmail: String? = null
    var signOutCalled: Boolean = false

    override fun getCurrentUser(): FirebaseUserWrapper? = currentUserMock

    override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
        shouldFailWith?.let { throw it }
        val user = FakeFirebaseUser(
            uid = "fb_uid_${email.substringBefore("@").replace(".", "_")}",
            email = email,
            displayName = email.substringBefore("@").replace(".", " ").capitalizeWords()
        )
        currentUserMock = user
        notifyListeners(user)
        return user
    }

    override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
        shouldFailWith?.let { throw it }
        val user = FakeFirebaseUser(
            uid = "fb_uid_${email.substringBefore("@").replace(".", "_")}_new",
            email = email,
            displayName = email.substringBefore("@").replace(".", " ").capitalizeWords()
        )
        currentUserMock = user
        notifyListeners(user)
        return user
    }

    override suspend fun sendPasswordResetEmail(email: String) {
        shouldFailWith?.let { throw it }
        lastPasswordResetEmail = email
    }

    override suspend fun signOut() {
        signOutCalled = true
        currentUserMock = null
        notifyListeners(null)
    }

    override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit {
        authStateListeners.add(listener)
        return { authStateListeners.remove(listener) }
    }

    fun notifyListeners(user: FirebaseUserWrapper?) {
        authStateListeners.forEach { it.invoke(user) }
    }

    private fun String.capitalizeWords(): String =
        split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseAuthIntegrationTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var auditLogger: DefaultAuditLogger
    private lateinit var tokenManager: AuthTokenManager
    private lateinit var userRepository: MockUserRepository
    private lateinit var fakeClient: FakeFirebaseAuthClient
    private lateinit var authRepository: FirebaseAuthRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        auditLogger = DefaultAuditLogger()
        tokenManager = AuthTokenManager()
        userRepository = MockUserRepository()
        fakeClient = FakeFirebaseAuthClient()
        authRepository = FirebaseAuthRepository(
            firebaseClient = fakeClient,
            userRepository = userRepository,
            auditLogger = auditLogger,
            tokenManager = tokenManager,
            coroutineScope = testScope
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testFactoryCreatesMockInDevelopmentAndFirebaseInProduction() {
        val devConfig = BackendConfig(environment = BackendEnvironment.DEVELOPMENT)
        val devFlags = FeatureFlags(initialState = FeatureFlagState(useRemoteBackend = false))
        val devRepo = AuthRepositoryFactory.create(devConfig, devFlags, userRepository, auditLogger, tokenManager)
        assertTrue("Dev environment should provide MockAuthRepository", devRepo is MockAuthRepository)

        val prodConfig = BackendConfig(environment = BackendEnvironment.PRODUCTION)
        val prodFlags = FeatureFlags(initialState = FeatureFlagState(useRemoteBackend = true))
        val prodRepo = AuthRepositoryFactory.create(prodConfig, prodFlags, userRepository, auditLogger, tokenManager, fakeClient)
        assertTrue("Prod environment should provide FirebaseAuthRepository", prodRepo is FirebaseAuthRepository)
    }

    @Test
    fun testSignInMapsFirebaseUidDirectlyToUserId() = testScope.runTest {
        val email = "dr.sarah.veto@example.com"
        val result = authRepository.signIn(email, "SecurePass123!")

        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals("fb_uid_dr_sarah_veto", user?.id)
        assertEquals(email, user?.email)
        assertEquals(AuthState.Authenticated(user!!), authRepository.authState.value)
        assertEquals(user, authRepository.currentUser.value)

        // Token manager sync
        assertTrue(tokenManager.hasValidSession())
        assertEquals("Bearer mock_jwt_token_alex_12345", tokenManager.getAuthorizationHeader())

        // Audit check
        val events = auditLogger.auditEvents.value
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_LOGIN && it.actorId == user.id })
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_LOGIN_SUCCESS && it.actorId == user.id })
    }

    @Test
    fun testSignUpCreatesUserWithFirebaseUidAndUnverifiedProfessionalStatus() = testScope.runTest {
        val params = RegisterParams(
            fullName = "Dr. Michael Chen",
            email = "mchen.vet@hospital.com",
            password = "SurgeryPassword123",
            confirmPassword = "SurgeryPassword123",
            professionalType = UserType.SPECIALIST,
            specialty = "Orthopedic Surgery",
            country = "United Kingdom",
            city = "London"
        )

        val result = authRepository.signUp(params)
        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals("fb_uid_mchen_vet_new", user?.id)
        assertEquals("Dr. Michael Chen", user?.name)
        assertEquals("mchen.vet@hospital.com", user?.email)
        assertEquals(UserType.SPECIALIST, user?.userType)
        // Professional verification status MUST be UNVERIFIED upon registration
        assertEquals(VerificationStatus.UNVERIFIED, user?.verificationStatus)
        assertEquals("London, United Kingdom", user?.location)

        // Verify audit logging
        val events = auditLogger.auditEvents.value
        assertNotNull(user)
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_REGISTER && it.actorId == user!!.id })
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_REGISTER_SUCCESS && it.actorId == user!!.id })
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_EMAIL_VERIFICATION_SENT && it.actorId == user!!.id })
    }

    @Test
    fun testSignOutClearsUserAndTokenSession() = testScope.runTest {
        authRepository.signIn("dr.test@veto.app", "pass123")
        assertTrue(authRepository.authState.value is AuthState.Authenticated)
        assertTrue(tokenManager.hasValidSession())

        authRepository.signOut()

        assertEquals(AuthState.Unauthenticated, authRepository.authState.value)
        assertNull(authRepository.currentUser.value)
        assertFalse(tokenManager.hasValidSession())
        assertNull(tokenManager.getAuthorizationHeader())

        val events = auditLogger.auditEvents.value
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_LOGOUT })
    }

    @Test
    fun testPasswordResetDispatchesAndRecordsAudit() = testScope.runTest {
        val email = "dr.reset@veto.app"
        val result = authRepository.sendPasswordReset(email)

        assertTrue(result.isSuccess)
        assertEquals(email, fakeClient.lastPasswordResetEmail)

        val events = auditLogger.auditEvents.value
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_PASSWORD_RESET && it.actorId == email })
    }

    @Test
    fun testEmailVerificationAndReload() = testScope.runTest {
        val userMock = FakeFirebaseUser(uid = "user_verify_test", isEmailVerified = false)
        fakeClient.currentUserMock = userMock
        authRepository = FirebaseAuthRepository(
            firebaseClient = fakeClient,
            userRepository = userRepository,
            auditLogger = auditLogger,
            tokenManager = tokenManager,
            coroutineScope = testScope
        )

        assertFalse(authRepository.isEmailVerified())
        val verifyResult = authRepository.sendEmailVerification()
        assertTrue(verifyResult.isSuccess)
        assertEquals(1, userMock.verificationSentCount)

        // Mock verification on server side
        userMock.isEmailVerified = true
        val reloadResult = authRepository.reloadUser()
        assertTrue(reloadResult.isSuccess)
        assertTrue(authRepository.isEmailVerified())
    }

    @Test
    fun testAccountDeletionClearsSessionAndRecordsAudit() = testScope.runTest {
        val userMock = FakeFirebaseUser(uid = "user_delete_test")
        fakeClient.currentUserMock = userMock
        authRepository = FirebaseAuthRepository(
            firebaseClient = fakeClient,
            userRepository = userRepository,
            auditLogger = auditLogger,
            tokenManager = tokenManager,
            coroutineScope = testScope
        )

        val deleteResult = authRepository.deleteAccount()
        assertTrue(deleteResult.isSuccess)
        assertTrue(userMock.deleted)
        assertEquals(AuthState.Unauthenticated, authRepository.authState.value)
        assertNull(authRepository.currentUser.value)

        val events = auditLogger.auditEvents.value
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_ACCOUNT_DELETED && it.actorId == "user_delete_test" })
    }

    @Test
    fun testErrorMappingWithoutLeakingStackTraces() {
        val invalidCreds = FirebaseAuthInvalidCredentialsException("ERROR_INVALID_EMAIL", "Malformed email")
        val error1 = FirebaseAuthErrorMapper.mapToBackendError(invalidCreds)
        assertTrue(FirebaseAuthErrorMapper.getDisplayMessage(invalidCreds).contains("valid veterinary email"))

        val collision = FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "Collision")
        val error2 = FirebaseAuthErrorMapper.mapToBackendError(collision)
        assertTrue(FirebaseAuthErrorMapper.getDisplayMessage(collision).contains("already exists"))

        val weakPass = FirebaseAuthWeakPasswordException("ERROR_WEAK_PASSWORD", "Weak", "Password too short")
        val error3 = FirebaseAuthErrorMapper.mapToBackendError(weakPass)
        assertTrue(FirebaseAuthErrorMapper.getDisplayMessage(weakPass).contains("Password is too weak"))

        val network = FirebaseNetworkException("Network connection failed")
        val error4 = FirebaseAuthErrorMapper.mapToBackendError(network)
        assertTrue(FirebaseAuthErrorMapper.getDisplayMessage(network).contains("Network"))

        val rateLimit = FirebaseTooManyRequestsException("Rate limited")
        val error5 = FirebaseAuthErrorMapper.mapToBackendError(rateLimit)
        assertTrue(FirebaseAuthErrorMapper.getDisplayMessage(rateLimit).contains("Too many unsuccessful attempts"))

        val recentLogin = FirebaseAuthRecentLoginRequiredException("ERROR_REQUIRES_RECENT_LOGIN", "Re-auth")
        val error6 = FirebaseAuthErrorMapper.mapToBackendError(recentLogin)
        assertTrue(FirebaseAuthErrorMapper.getDisplayMessage(recentLogin).contains("recent authentication"))
    }

    @Test
    fun testUnavailableFirebaseDoesNotCrashAndReturnsError() = testScope.runTest {
        fakeClient.isAvailable = false
        val result = authRepository.signIn("dr.offline@veto.app", "pass123")

        assertFalse(result.isSuccess)
        assertTrue(authRepository.authState.value is AuthState.AuthenticationError)

        val events = auditLogger.auditEvents.value
        assertTrue(events.any { it.eventType == AuditEventType.AUTH_LOGIN_FAILURE })
    }

    @Test
    fun testVetoViewModelIntegrationWithFirebaseAuth() = testScope.runTest {
        val vetoRepo = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            auditLogger = auditLogger,
            tokenManager = tokenManager
        )
        val viewModel = VetoViewModel(vetoRepo)

        viewModel.signIn("dr.model@veto.app", "modelPass123")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("fb_uid_dr_model", vetoRepo.currentUser.value.id)
        assertFalse(viewModel.uiState.value.isAuthLoading)
        assertNull(viewModel.uiState.value.authErrorMessage)

        viewModel.sendEmailVerification()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Verification email dispatched.", viewModel.uiState.value.statusMessage)

        viewModel.signOut()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(AuthState.Unauthenticated, viewModel.authState.value)
        assertEquals(AuthScreenMode.LOGIN, viewModel.uiState.value.authScreenMode)
    }
}
