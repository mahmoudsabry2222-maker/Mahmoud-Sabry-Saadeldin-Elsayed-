package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.diagnostics.AuthSessionStateKind
import com.example.core.diagnostics.FirebaseSessionDiagnosticModule
import com.example.core.diagnostics.FirestoreReadAccessStatus
import com.example.core.diagnostics.FirestoreReadProbeOutcome
import com.example.data.VetoRepository
import com.example.data.auth.AuthProviderDetail
import com.example.data.auth.FirebaseAuthClient
import com.example.data.auth.FirebaseUserWrapper
import com.example.data.auth.MockAuthRepository
import com.example.models.AuthState
import com.example.models.User
import com.example.ui.components.SessionDiagnosticsDialog
import com.example.ui.theme.VetoTheme
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseSessionDiagnosticModuleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class DiagnosticFakeUser(
        override val uid: String,
        override val email: String? = "dr.amina@veto.eg",
        override val displayName: String? = "Dr. Amina",
        override val isEmailVerified: Boolean = true,
        override val primaryProviderId: String = "firebase",
        override val isAnonymous: Boolean = false,
        override val tenantId: String? = null,
        override val providerDetails: List<AuthProviderDetail> = listOf(
            AuthProviderDetail(providerId = "firebase", providerUid = uid, isPrimaryFirebaseProvider = true),
            AuthProviderDetail(providerId = "password", providerUid = "dr.amina@veto.eg", isPrimaryFirebaseProvider = false),
            AuthProviderDetail(providerId = "google.com", providerUid = "1087654321", isPrimaryFirebaseProvider = false)
        ),
        override val creationTimestampMillis: Long? = 1764000000000L,
        override val lastSignInTimestampMillis: Long? = 1764400000000L
    ) : FirebaseUserWrapper {
        override suspend fun getIdToken(forceRefresh: Boolean): String = "secret_id_token_must_not_be_printed"
        override suspend fun sendEmailVerification() {}
        override suspend fun reload() {}
        override suspend fun delete() {}
    }

    private class DiagnosticFakeAuthClient(
        private val currentUser: FirebaseUserWrapper?,
        override val isAvailable: Boolean = true
    ) : FirebaseAuthClient {
        override fun getCurrentUser(): FirebaseUserWrapper? = currentUser
        override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            currentUser ?: error("No user")
        override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            currentUser ?: error("No user")
        override suspend fun sendPasswordResetEmail(email: String) {}
        override suspend fun signOut() {}
        override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit = {}
    }

    @Test
    fun printAuthSessionState_signedIn_printsUidAndProvidersWithoutLeakingTokensOrRawEmail() {
        val loggedMessages = mutableListOf<Pair<Boolean, String>>()
        val user = DiagnosticFakeUser(uid = "uid_veto_prod_42")
        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { DiagnosticFakeAuthClient(user) },
            repoAuthStateProvider = { AuthState.Authenticated(User(id = "uid_veto_prod_42", name = "Dr. Amina")) },
            firebaseProjectIdProvider = { true to "veto-c2548" },
            applicationIdProvider = { "com.aistudio.veto.community" },
            clockMillisProvider = { 1764400100000L },
            logPrinter = { isWarn, msg -> loggedMessages += isWarn to msg }
        )

        val snapshot = module.printAuthSessionState()

        assertEquals(AuthSessionStateKind.SIGNED_IN, snapshot.sessionState)
        assertEquals("uid_veto_prod_42", snapshot.uid)
        assertEquals("firebase", snapshot.primaryProviderId)
        assertEquals(3, snapshot.providerDetails.size)
        assertEquals(1, loggedMessages.size)
        assertFalse(loggedMessages.first().first)

        val printed = loggedMessages.first().second
        assertTrue(printed.contains("UID                : uid_veto_prod_42"))
        assertTrue(printed.contains("providerId=password"))
        assertTrue(printed.contains("providerId=google.com"))
        assertTrue(printed.contains("dr***@veto.eg"))
        assertFalse("Raw email should be masked in diagnostic log output", printed.contains("dr.amina@veto.eg"))
        assertFalse("ID token must never appear in logs", printed.contains("secret_id_token_must_not_be_printed"))
    }

    @Test
    fun runDiagnostics_signedOut_skipsFirestoreProbeWithWarning() = runBlocking {
        val loggedMessages = mutableListOf<Pair<Boolean, String>>()
        val probeCalls = AtomicInteger(0)
        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { DiagnosticFakeAuthClient(currentUser = null) },
            repoAuthStateProvider = { AuthState.Unauthenticated },
            firebaseProjectIdProvider = { true to "veto-c2548" },
            userDocumentReadProbe = {
                probeCalls.incrementAndGet()
                FirestoreReadProbeOutcome.FirestoreUnavailable
            },
            logPrinter = { isWarn, msg -> loggedMessages += isWarn to msg }
        )

        val report = module.runDiagnostics(printToLog = true)

        assertEquals(0, probeCalls.get())
        assertEquals(AuthSessionStateKind.SIGNED_OUT, report.authSession.sessionState)
        assertNull(report.authSession.uid)
        assertEquals(FirestoreReadAccessStatus.SKIPPED_UNAUTHENTICATED, report.firestoreReadCheck.status)
        assertFalse(report.firestoreReadCheck.rulesPermittingRead)
        assertTrue(loggedMessages.single().first)
    }

    @Test
    fun checkCurrentUserDocumentReadAccess_permittedWhenDocumentExists() = runBlocking {
        val user = DiagnosticFakeUser(uid = "uid_existing_1")
        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { DiagnosticFakeAuthClient(user) },
            repoAuthStateProvider = { AuthState.Authenticated(User(id = "uid_existing_1")) },
            firebaseProjectIdProvider = { true to "veto-c2548" },
            userDocumentReadProbe = { uid ->
                assertEquals("uid_existing_1", uid)
                FirestoreReadProbeOutcome.Success(
                    documentExists = true,
                    fromCache = false,
                    documentIdMatchesUid = true,
                    presentRuleFields = listOf("id", "appRole", "accountStatus")
                )
            },
            logPrinter = { _, _ -> }
        )

        val report = module.runDiagnostics(printToLog = true)

        assertTrue(report.firestoreReadCheck.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.PERMITTED_DOCUMENT_EXISTS, report.firestoreReadCheck.status)
        assertEquals("users/uid_existing_1", report.firestoreReadCheck.documentPath)
        assertEquals(true, report.firestoreReadCheck.documentExists)
        assertEquals(true, report.firestoreReadCheck.documentIdMatchesUid)
        assertTrue(report.formatReport().contains("Rules Permit Read  : true"))
    }

    @Test
    fun checkCurrentUserDocumentReadAccess_permittedWhenDocumentMissing() = runBlocking {
        val user = DiagnosticFakeUser(uid = "uid_missing_1")
        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { DiagnosticFakeAuthClient(user) },
            userDocumentReadProbe = {
                FirestoreReadProbeOutcome.Success(documentExists = false, fromCache = false)
            },
            logPrinter = { _, _ -> }
        )

        val result = module.checkCurrentUserDocumentReadAccess()

        assertTrue(result.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.PERMITTED_DOCUMENT_MISSING, result.status)
        assertEquals(false, result.documentExists)
    }

    @Test
    fun checkCurrentUserDocumentReadAccess_permissionDenied_reportsSecurityRulesDenial() = runBlocking {
        val loggedMessages = mutableListOf<Pair<Boolean, String>>()
        val user = DiagnosticFakeUser(uid = "uid_denied_1")
        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { DiagnosticFakeAuthClient(user) },
            repoAuthStateProvider = {
                AuthState.ProfileLoadError(
                    uid = "uid_denied_1",
                    email = "dr.amina@veto.eg",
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
            logPrinter = { isWarn, msg -> loggedMessages += isWarn to msg }
        )

        val report = module.runDiagnostics(printToLog = true)

        assertFalse(report.firestoreReadCheck.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES, report.firestoreReadCheck.status)
        assertEquals("PERMISSION_DENIED", report.firestoreReadCheck.errorCode)
        assertTrue(loggedMessages.single().first)
        assertTrue(report.formatReport().contains("DENIED (PERMISSION_DENIED)"))
    }

    @Test
    fun checkCurrentUserDocumentReadAccess_networkUnavailable_isDistinguishedFromRulesDenial() = runBlocking {
        val user = DiagnosticFakeUser(uid = "uid_offline_1")
        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { DiagnosticFakeAuthClient(user) },
            userDocumentReadProbe = {
                FirestoreReadProbeOutcome.Failure(
                    errorCodeName = "UNAVAILABLE",
                    message = "Failed to get document from server.",
                    isNetworkUnavailable = true
                )
            },
            logPrinter = { _, _ -> }
        )

        val result = module.checkCurrentUserDocumentReadAccess()

        assertFalse(result.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.UNAVAILABLE_NETWORK, result.status)
    }

    @Test
    fun viewModelAndDialog_displaysDiagnosticReportAndSupportsRerun() {
        val probeCount = AtomicInteger(0)
        val user = DiagnosticFakeUser(uid = "uid_ui_diag_9")
        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { DiagnosticFakeAuthClient(user) },
            repoAuthStateProvider = { AuthState.Authenticated(User(id = "uid_ui_diag_9")) },
            firebaseProjectIdProvider = { true to "veto-c2548" },
            userDocumentReadProbe = {
                probeCount.incrementAndGet()
                FirestoreReadProbeOutcome.Success(documentExists = true, fromCache = false)
            },
            logPrinter = { _, _ -> }
        )
        val repo = VetoRepository(
            authRepository = MockAuthRepository(),
            sessionDiagnosticModule = module
        )
        val viewModel = VetoViewModel(repository = repo)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            VetoTheme {
                if (uiState.isDiagnosticsDialogOpen) {
                    SessionDiagnosticsDialog(
                        report = uiState.diagnosticReport,
                        isRunning = uiState.isRunningDiagnostics,
                        onRefresh = { viewModel.refreshSessionDiagnostics() },
                        onDismiss = { viewModel.closeSessionDiagnostics() }
                    )
                }
            }
        }

        viewModel.openSessionDiagnostics()
        composeRule.waitUntil(timeoutMillis = 5000) {
            ShadowLooper.idleMainLooper()
            val state = viewModel.uiState.value
            state.isDiagnosticsDialogOpen && !state.isRunningDiagnostics && state.diagnosticReport != null
        }
        composeRule.waitForIdle()

        val report = viewModel.uiState.value.diagnosticReport
        assertEquals("uid_ui_diag_9", report?.authSession?.uid)
        assertEquals(1, probeCount.get())

        composeRule.onNodeWithTag("diagnostics_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("uid_ui_diag_9").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("firebase, password, google.com").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_rules_pill").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("diagnostics_refresh_btn").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            ShadowLooper.idleMainLooper()
            probeCount.get() == 2 && !viewModel.uiState.value.isRunningDiagnostics
        }
        assertEquals(2, probeCount.get())
        repo.closeForTesting()
    }
}
