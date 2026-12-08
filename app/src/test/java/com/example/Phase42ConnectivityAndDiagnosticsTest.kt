package com.example

import android.content.ContextWrapper
import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlagState
import com.example.core.backend.FeatureFlags
import com.example.core.diagnostics.AppCheckProbeOutcome
import com.example.core.diagnostics.AuthSessionStateKind
import com.example.core.diagnostics.CallableBackendEndpointSnapshot
import com.example.core.diagnostics.CallableBackendReadinessStatus
import com.example.core.diagnostics.FirebaseDiagnosticModule
import com.example.core.diagnostics.FirebaseSessionDiagnosticModule
import com.example.core.diagnostics.FirestoreReadAccessStatus
import com.example.core.diagnostics.FirestoreReadProbeOutcome
import com.example.core.security.AppCheckInitOutcome
import com.example.core.security.AppCheckInitializer
import com.example.core.security.PlatformAppCheckProvider
import com.example.data.VetoRepository
import com.example.data.auth.AuthProviderDetail
import com.example.data.auth.FirebaseAuthClient
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.auth.FirebaseUserWrapper
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.CallableSecurityExecutor
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.user.UserRepository
import com.example.models.AppRole
import com.example.models.AuthState
import com.example.models.RegisterParams
import com.example.models.User
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import sun.misc.Unsafe
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class Phase42ConnectivityAndDiagnosticsTest {

    private companion object {
        const val EXPECTED_NAMED_DB_ID = "ai-studio-android-veto-163a9c66-a0dd-4e81-a671-7125c5aeab08"
        const val EXPECTED_FUNCTIONS_REGION = "us-central1"
    }

    private lateinit var dummyContext: ContextWrapper
    private lateinit var dummyFirebaseApp: FirebaseApp

    @Before
    fun setUp() {
        AppCheckInitializer.resetForTesting()
        dummyContext = object : ContextWrapper(null) {}
        dummyFirebaseApp = allocateStubFirebaseApp()
    }

    @After
    fun tearDown() {
        AppCheckInitializer.resetForTesting()
    }

    private fun allocateStubFirebaseApp(): FirebaseApp {
        val unsafeField = Unsafe::class.java.getDeclaredField("theUnsafe")
        unsafeField.isAccessible = true
        val unsafe = unsafeField.get(null) as Unsafe
        val app = unsafe.allocateInstance(FirebaseApp::class.java) as FirebaseApp
        val options = FirebaseOptions.Builder()
            .setApplicationId("1:651846100552:android:stub")
            .setApiKey("stub-test-value")
            .setProjectId("veto-c2548")
            .build()
        FirebaseApp::class.java.getDeclaredField("name").apply {
            isAccessible = true
            set(app, FirebaseApp.DEFAULT_APP_NAME)
        }
        FirebaseApp::class.java.getDeclaredField("options").apply {
            isAccessible = true
            set(app, options)
        }
        FirebaseApp::class.java.getDeclaredField("deleted").apply {
            isAccessible = true
            set(app, AtomicBoolean(false))
        }
        return app
    }

    private class ScriptedFbUser(
        override val uid: String,
        override val email: String? = "dr.karim@veto.eg",
        override val displayName: String? = "Dr. Karim",
        override val isEmailVerified: Boolean = true,
        override val primaryProviderId: String = "password",
        override val providerDetails: List<AuthProviderDetail> = listOf(
            AuthProviderDetail("firebase", uid, isPrimaryFirebaseProvider = true),
            AuthProviderDetail("password", email, isPrimaryFirebaseProvider = false)
        ),
        private val claims: Map<String, Any?> = emptyMap(),
        private val idTokenValue: String = "secret_auth_id_token_xyz"
    ) : FirebaseUserWrapper {
        override suspend fun getIdToken(forceRefresh: Boolean): String = idTokenValue
        override suspend fun getIdTokenClaims(forceRefresh: Boolean): Map<String, Any?> = claims
        override suspend fun sendEmailVerification() {}
        override suspend fun reload() {}
        override suspend fun delete() {}
    }

    private class ScriptedAuthClient(
        private var currentUser: FirebaseUserWrapper?,
        override val isAvailable: Boolean = true
    ) : FirebaseAuthClient {
        private var listener: ((FirebaseUserWrapper?) -> Unit)? = null
        val signOutCalls = AtomicInteger(0)

        fun updateUserAndNotify(user: FirebaseUserWrapper?) {
            currentUser = user
            listener?.invoke(user)
        }

        override fun getCurrentUser(): FirebaseUserWrapper? = currentUser

        override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
            return currentUser ?: error("No user scripted for signIn")
        }

        override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
            return currentUser ?: error("No user scripted for signUp")
        }

        override suspend fun sendPasswordResetEmail(email: String) {}

        override suspend fun signOut() {
            signOutCalls.incrementAndGet()
            currentUser = null
        }

        override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit {
            this.listener = listener
            return { this.listener = null }
        }
    }

    private class ScriptedUserRepository(
        private val onFetch: suspend (uid: String) -> Result<User?>,
        private val onUpdate: suspend (User) -> Result<User> = { Result.success(it) }
    ) : UserRepository {
        private val _currentUser = MutableStateFlow(User())
        override val currentUser: StateFlow<User> = _currentUser.asStateFlow()
        val fetchCalls = AtomicInteger(0)
        val updateCalls = AtomicInteger(0)

        override suspend fun updateProfile(updatedUser: User): Result<User> {
            updateCalls.incrementAndGet()
            val res = onUpdate(updatedUser)
            res.getOrNull()?.let { _currentUser.value = it }
            return res
        }

        override suspend fun updateProfilePhoto(
            userId: String,
            avatarUrl: String?,
            profilePhotoPath: String?
        ): Result<User> = Result.success(_currentUser.value)

        override suspend fun getUserById(userId: String): User? =
            fetchUserByIdResult(userId, false).getOrNull()

        override suspend fun fetchUserByIdResult(userId: String): Result<User?> =
            fetchUserByIdResult(userId, false)

        override suspend fun fetchUserByIdResult(userId: String, forceRefresh: Boolean): Result<User?> {
            fetchCalls.incrementAndGet()
            return onFetch(userId)
        }

        override fun setCurrentUser(user: User) {
            _currentUser.value = user
        }

        override fun clearSessionCache() {
            _currentUser.value = User()
        }
    }

    private fun resolveProjectRoot(): File {
        val candidates = listOf(File("."), File(".."))
        return candidates.firstOrNull { File(it, "app/src/main/res/values/firebase_applet_config.xml").exists() }
            ?: error("Unable to locate project root from ${File(".").absolutePath}")
    }

    // 1. Named database selection across XML config and Kotlin repositories
    @Test
    fun namedDatabaseSelection_usesProvisionedNamedDatabaseAcrossAppSource() {
        val root = resolveProjectRoot()
        val configXml = File(root, "app/src/main/res/values/firebase_applet_config.xml").readText()
        assertTrue(configXml.contains("""name="firestore_database_id""""))
        assertTrue(configXml.contains(EXPECTED_NAMED_DB_ID))

        val mainKotlinFiles = File(root, "app/src/main/java")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
        assertTrue(mainKotlinFiles.isNotEmpty())

        for (file in mainKotlinFiles) {
            val content = file.readText()
            assertFalse(
                "Parameterless FirebaseFirestore.getInstance() is prohibited (${file.name})",
                Regex("""FirebaseFirestore\.getInstance\s*\(\s*\)""").containsMatchIn(content)
            )
            assertFalse(
                "Single-arg FirebaseFirestore.getInstance(app) targeting (default) is prohibited (${file.name})",
                Regex("""FirebaseFirestore\.getInstance\s*\(\s*[A-Za-z0-9_]+\s*\)""").containsMatchIn(content)
            )
        }
    }

    // 2. Signed-in profile read & complete 12-item diagnostic report
    @Test
    fun signedInProfileRead_andFull12StateDiagnosticReport_succeedWithoutLeakingSecrets() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val uid = "uid_signed_in_42"
            val fbUser = ScriptedFbUser(uid = uid, email = "dr.karim@veto.eg", isEmailVerified = true)
            val authClient = ScriptedAuthClient(currentUser = null)
            val storedUser = User(
                id = uid,
                name = "Dr. Karim Mansour",
                email = "dr.karim@veto.eg",
                appRole = AppRole.VETERINARIAN,
                verificationStatus = VerificationStatus.VERIFIED
            )
            val userRepo = ScriptedUserRepository(onFetch = { requestedUid ->
                assertEquals(uid, requestedUid)
                Result.success(storedUser)
            })
            val authRepo = FirebaseAuthRepository(
                firebaseClient = authClient,
                userRepository = userRepo,
                coroutineScope = scope
            )

            // No profile read happens while signed out
            assertEquals(0, userRepo.fetchCalls.get())
            assertEquals(AuthState.Unauthenticated, authRepo.authState.value)

            authClient.updateUserAndNotify(fbUser)
            val signInResult = authRepo.signIn("dr.karim@veto.eg", "valid-password")
            assertTrue(signInResult.isSuccess)
            assertTrue(authRepo.authState.value is AuthState.Authenticated)
            assertEquals(uid, authRepo.currentUser.value?.id)

            val diagModule = FirebaseSessionDiagnosticModule(
                authClientProvider = { authClient },
                repoAuthStateProvider = { authRepo.authState.value },
                firebaseProjectIdProvider = { true to "veto-c2548" },
                userDocumentReadProbe = { requestedUid ->
                    assertEquals(uid, requestedUid)
                    FirestoreReadProbeOutcome.Success(
                        documentExists = true,
                        fromCache = false,
                        documentIdMatchesUid = true,
                        presentRuleFields = listOf("id", "appRole", "accountStatus"),
                        schemaStatus = "OK"
                    )
                },
                appCheckProbe = { AppCheckProbeOutcome.Obtained(expiresInMillis = 3_540_000L) },
                firestoreDatabaseIdProvider = { EXPECTED_NAMED_DB_ID },
                callableEndpointSnapshotProvider = {
                    CallableBackendEndpointSnapshot(
                        functionsRegion = EXPECTED_FUNCTIONS_REGION,
                        configuredEndpoints = listOf(
                            "enrollInTraining",
                            "completeTrainingCourse",
                            "updateCmeProgress",
                            "notifyCaseDiscussionMessage"
                        ),
                        totalExpectedEndpoints = 4
                    )
                },
                logPrinter = { _, _ -> }
            )

            val report = diagModule.runDiagnostics(printToLog = true)
            assertTrue(report.authSession.isFirebaseAppInitialized)
            assertTrue(report.authSession.isFirebaseAuthInitialized)
            assertEquals(AuthSessionStateKind.SIGNED_IN, report.authSession.sessionState)
            assertTrue(report.authSession.isEmailVerified)
            assertEquals(EXPECTED_NAMED_DB_ID, report.firestoreReadCheck.firestoreDatabaseId)
            assertEquals(FirestoreReadAccessStatus.PERMITTED_DOCUMENT_EXISTS, report.firestoreReadCheck.status)
            assertTrue(report.appCheckCheck?.tokenObtained == true)
            assertEquals(3_540_000L, report.appCheckCheck?.expiresInMillis)
            assertEquals(EXPECTED_FUNCTIONS_REGION, report.callableBackendCheck?.functionsRegion)
            assertEquals(CallableBackendReadinessStatus.READY, report.callableBackendCheck?.status)
            assertTrue(report.isCoreFirebaseHealthy)

            val text = report.formatReport()
            assertTrue(text.contains("FirebaseApp Ready  : true"))
            assertTrue(text.contains("FirebaseAuth Ready : true"))
            assertTrue(text.contains("Email Verified     : true"))
            assertTrue(text.contains("Named Database ID  : $EXPECTED_NAMED_DB_ID"))
            assertTrue(text.contains("Token TTL (ms)     : 3540000 (3540s)"))
            assertTrue(text.contains("Functions Region   : $EXPECTED_FUNCTIONS_REGION"))
            assertTrue(text.contains("Readiness Status   : READY"))
            assertFalse(text.contains("secret_auth_id_token_xyz"))
            assertFalse(text.contains("dr.karim@veto.eg"))
        } finally {
            scope.cancel()
        }
    }

    // 3. Permission denied handling (direct + wrapped causal exception) never logs user out or fakes missing doc
    @Test
    fun permissionDeniedHandling_preservesAuthSessionAndSurfacesWrappedWriteDenials() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val uid = "uid_perm_denied"
            val fbUser = ScriptedFbUser(uid = uid)
            val authClient = ScriptedAuthClient(currentUser = fbUser)
            val wrappedCreateDenial = Exception(
                "Access restricted: you do not have permission to access this User.",
                FirebaseFirestoreException("Missing or insufficient permissions.", FirebaseFirestoreException.Code.PERMISSION_DENIED)
            )
            val userRepo = ScriptedUserRepository(
                onFetch = { Result.success(null) },
                onUpdate = { Result.failure(wrappedCreateDenial) }
            )
            val authRepo = FirebaseAuthRepository(
                firebaseClient = authClient,
                userRepository = userRepo,
                coroutineScope = scope
            )

            // Wait for startup restore or retry explicitly
            val retryResult = authRepo.retryProfileLoad()
            assertTrue(retryResult.isFailure)
            assertEquals(0, authClient.signOutCalls.get())
            assertNotNull("FirebaseAuth session must stay signed in on ProfileLoadError", authClient.getCurrentUser())

            val state = authRepo.authState.value
            assertTrue("Expected ProfileLoadError, got $state", state is AuthState.ProfileLoadError)
            val loadErr = state as AuthState.ProfileLoadError
            assertTrue("Wrapped PERMISSION_DENIED must set isPermissionDenied=true", loadErr.isPermissionDenied)
            assertFalse(loadErr.isNetworkError)
            assertEquals(uid, loadErr.uid)

            // Diagnostics distinguishes PERMISSION_DENIED cleanly
            val diagModule = FirebaseSessionDiagnosticModule(
                authClientProvider = { authClient },
                repoAuthStateProvider = { authRepo.authState.value },
                userDocumentReadProbe = {
                    FirestoreReadProbeOutcome.Failure(
                        errorCodeName = "PERMISSION_DENIED",
                        message = "Missing or insufficient permissions.",
                        isPermissionDenied = true
                    )
                },
                appCheckProbe = { AppCheckProbeOutcome.Obtained(120_000L) },
                firestoreDatabaseIdProvider = { EXPECTED_NAMED_DB_ID },
                logPrinter = { _, _ -> }
            )
            val report = diagModule.runDiagnostics(printToLog = false)
            assertEquals(FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES, report.firestoreReadCheck.status)
            assertFalse(report.firestoreReadCheck.rulesPermittingRead)
            assertFalse(report.isCoreFirebaseHealthy)
        } finally {
            scope.cancel()
        }
    }

    // 4. Missing profile creation + absent optional diagnostics document must NOT fail health
    @Test
    fun missingProfileCreatesInitialUserOnce_andAbsentOptionalDiagnosticsDoesNotFailHealth() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val uid = "uid_first_signup"
            val fbUser = ScriptedFbUser(uid = uid, email = "new.vet@veto.eg", isEmailVerified = false)
            val authClient = ScriptedAuthClient(currentUser = fbUser)
            val userRepo = ScriptedUserRepository(
                onFetch = { Result.success(null) },
                onUpdate = { created -> Result.success(created.copy(title = "Saved Title")) }
            )
            val authRepo = FirebaseAuthRepository(
                firebaseClient = authClient,
                userRepository = userRepo,
                coroutineScope = scope
            )

            val res = authRepo.signUp(
                RegisterParams(
                    fullName = "Dr. Sara",
                    email = "new.vet@veto.eg",
                    password = "StrongPassword!1",
                    confirmPassword = "StrongPassword!1",
                    professionalType = UserType.VETERINARIAN,
                    specialty = "Surgery",
                    city = "Cairo",
                    country = "Egypt"
                )
            )
            assertTrue(res.isSuccess)
            assertEquals("Saved Title", res.getOrNull()?.title)
            assertEquals("Saved Title", authRepo.currentUser.value?.title)
            assertTrue(userRepo.updateCalls.get() >= 1)

            // Optional diagnostics doc absent still keeps Firebase core healthy
            val sessionDiag = FirebaseSessionDiagnosticModule(
                authClientProvider = { authClient },
                repoAuthStateProvider = { authRepo.authState.value },
                firebaseProjectIdProvider = { true to "veto-c2548" },
                userDocumentReadProbe = {
                    FirestoreReadProbeOutcome.Success(documentExists = true, fromCache = false)
                },
                appCheckProbe = { AppCheckProbeOutcome.Obtained(60_000L) },
                firestoreDatabaseIdProvider = { EXPECTED_NAMED_DB_ID },
                logPrinter = { _, _ -> }
            )
            val optionalDiagModule = FirebaseDiagnosticModule(
                authClientProvider = { authClient },
                diagnosticsDocumentReadProbe = { _, _ ->
                    FirestoreReadProbeOutcome.Success(documentExists = false, fromCache = false)
                },
                logPrinter = { _, _ -> }
            )

            val baseReport = sessionDiag.runDiagnostics(printToLog = false)
            val optionalRead = optionalDiagModule.trigger(printToLog = false).diagnosticsReadResult
            val combined = baseReport.copy(diagnosticsCollectionReadCheck = optionalRead)

            assertEquals(FirestoreReadAccessStatus.PERMITTED_DOCUMENT_MISSING, combined.diagnosticsCollectionReadCheck?.status)
            assertTrue(combined.diagnosticsCollectionReadCheck?.rulesPermittingRead == true)
            assertTrue(combined.isCoreFirebaseHealthy)
            assertTrue(
                combined.diagnosticsCollectionReadCheck?.diagnosticSummary
                    ?.contains("Firebase Firestore is healthy") == true
            )
        } finally {
            scope.cancel()
        }
    }

    // 5, 6, 7. App Check token missing, App Check timeout/cancellation, Auth token missing
    @Test
    fun callableSecurityExecutor_blocksWhenAppCheckMissingTimedOutOrAuthMissing() = runBlocking {
        val httpCalls = AtomicInteger(0)
        val countingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                httpCalls.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"result":{"ok":true}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        // A: App Check token missing -> PermissionDenied, 0 HTTP calls
        val missingAppCheck = CallableSecurityExecutor(
            client = countingClient,
            authProvider = { null },
            tokenProvider = { "valid_id_tok" },
            appCheckProvider = { null },
            appCheckTokenProvider = { "" }
        ).execute(
            endpoint = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            actionName = "enrollInTraining",
            authRequiredMessage = "Auth required",
            networkFailureMessage = "Net fail",
            payloadData = mapOf("trainingId" to "t1"),
            errorMapper = { code, _ -> BackendError.ServerError(code, "HTTP $code") },
            parser = { it }
        )
        assertTrue(missingAppCheck is BackendResult.Error)
        assertTrue((missingAppCheck as BackendResult.Error).error is BackendError.PermissionDenied)

        // B: App Check token timeout -> NetworkError, 0 HTTP calls
        val timedOutAppCheck = CallableSecurityExecutor(
            client = countingClient,
            authProvider = { null },
            tokenProvider = { "valid_id_tok" },
            appCheckProvider = { null },
            appCheckTokenProvider = {
                delay(500L)
                "late_app_check"
            },
            tokenTimeoutMs = 50L
        ).execute(
            endpoint = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            actionName = "enrollInTraining",
            authRequiredMessage = "Auth required",
            networkFailureMessage = "Net fail",
            payloadData = mapOf("trainingId" to "t1"),
            errorMapper = { code, _ -> BackendError.ServerError(code, "HTTP $code") },
            parser = { it }
        )
        assertTrue(timedOutAppCheck is BackendResult.Error)
        assertTrue((timedOutAppCheck as BackendResult.Error).error is BackendError.NetworkError)

        // C: Auth token missing -> AuthenticationError, 0 HTTP calls
        val missingAuth = CallableSecurityExecutor(
            client = countingClient,
            authProvider = { null },
            tokenProvider = { null },
            appCheckProvider = { null },
            appCheckTokenProvider = { "valid_app_check" }
        ).execute(
            endpoint = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            actionName = "enrollInTraining",
            authRequiredMessage = "Auth required",
            networkFailureMessage = "Net fail",
            payloadData = mapOf("trainingId" to "t1"),
            errorMapper = { code, _ -> BackendError.ServerError(code, "HTTP $code") },
            parser = { it }
        )
        assertTrue(missingAuth is BackendResult.Error)
        assertTrue((missingAuth as BackendResult.Error).error is BackendError.AuthenticationError)
        assertEquals(0, httpCalls.get())

        // D: Parent coroutine cancellation propagates cleanly without swallowing as NetworkError
        val job = async {
            CallableSecurityExecutor(
                client = countingClient,
                authProvider = { null },
                tokenProvider = { "valid_id_tok" },
                appCheckProvider = { null },
                appCheckTokenProvider = {
                    delay(5_000L)
                    "never"
                },
                tokenTimeoutMs = 15_000L
            ).execute(
                endpoint = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
                actionName = "enrollInTraining",
                authRequiredMessage = "Auth required",
                networkFailureMessage = "Net fail",
                payloadData = mapOf("trainingId" to "t1"),
                errorMapper = { code, _ -> BackendError.ServerError(code, "HTTP $code") },
                parser = { it }
            )
        }
        delay(20L)
        job.cancel(CancellationException("User closed screen"))
        var caughtCancel = false
        try {
            job.await()
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue("CancellationException must propagate cleanly", caughtCancel)
    }

    // 8. Network unavailable + race condition guard (earlier failed result never overwrites valid profile)
    @Test
    fun networkUnavailable_distinguishedFromPermissionDenied_andStaleFailureNeverOverwritesValidProfile() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val uid = "uid_race_check"
            val fbUser = ScriptedFbUser(uid = uid)
            val authClient = ScriptedAuthClient(currentUser = fbUser)
            val attempt = AtomicInteger(0)
            val firstFetchEntered = CompletableDeferred<Unit>()
            val releaseFirstFetch = CompletableDeferred<Unit>()

            val userRepo = ScriptedUserRepository(
                onFetch = {
                    val callNo = attempt.incrementAndGet()
                    if (callNo == 1) {
                        firstFetchEntered.complete(Unit)
                        releaseFirstFetch.await()
                        Result.failure(
                            Exception(
                                "Wrapped offline error",
                                IOException("Transient offline socket")
                            )
                        )
                    } else {
                        Result.success(User(id = uid, name = "Dr. Valid Resolved", email = "dr.karim@veto.eg"))
                    }
                }
            )
            // Construct repository while initial user triggers startup restore that stalls on attempt 1
            val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val authRepo = FirebaseAuthRepository(
                firebaseClient = authClient,
                userRepository = userRepo,
                coroutineScope = bgScope
            )
            firstFetchEntered.await()
            // Even when attempt 1 fails with wrapped IOException after release:
            releaseFirstFetch.complete(Unit)

            // Retry resolves valid profile via mutex serialization
            var retryRes = authRepo.retryProfileLoad()
            if (retryRes.isFailure) {
                retryRes = authRepo.retryProfileLoad()
            }
            assertTrue(retryRes.isSuccess)
            assertTrue(authRepo.authState.value is AuthState.Authenticated)
            assertEquals("Dr. Valid Resolved", authRepo.currentUser.value?.name)
            bgScope.cancel()

            // Confirm causal network error classification + diagnostic status
            assertTrue(
                FirestoreAuthGuard.isNetworkError(
                    Exception("Wrapped", IOException("Socket closed"))
                )
            )
            assertFalse(
                FirestoreAuthGuard.isPermissionDenied(
                    Exception("Wrapped", IOException("Socket closed"))
                )
            )

            val diag = FirebaseSessionDiagnosticModule(
                authClientProvider = { authClient },
                userDocumentReadProbe = {
                    FirestoreReadProbeOutcome.Failure(
                        errorCodeName = "UNAVAILABLE",
                        message = "Network unreachable",
                        isNetworkUnavailable = true
                    )
                },
                appCheckProbe = { AppCheckProbeOutcome.Failed("NetworkError", "Timed out connecting") },
                firestoreDatabaseIdProvider = { EXPECTED_NAMED_DB_ID },
                logPrinter = { _, _ -> }
            ).runDiagnostics(printToLog = false)

            assertEquals(FirestoreReadAccessStatus.UNAVAILABLE_NETWORK, diag.firestoreReadCheck.status)
            assertEquals(CallableBackendReadinessStatus.APP_CHECK_NOT_READY, diag.callableBackendCheck?.status)
            assertFalse(diag.isCoreFirebaseHealthy)
        } finally {
            scope.cancel()
        }
    }

    // 9. Provider initialization order & Release/Debug isolation
    @Test
    fun providerInitOrder_releaseBindsPlayIntegrityFirst_debugInstallsOnceBeforeUiCalls() {
        val installed = mutableListOf<AppCheckProviderFactory>()

        // Simulate VetoApplication.onCreate() in Release followed by MainActivity.onCreate()
        val appOutcome = AppCheckInitializer.configure(
            context = dummyContext,
            intent = null,
            isDebug = false,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug -> PlatformAppCheckProvider.createFactory(debug) },
            providerInstaller = { installed.add(it) }
        )
        val activityOutcome = AppCheckInitializer.configure(
            context = dummyContext,
            intent = null,
            isDebug = false,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug -> PlatformAppCheckProvider.createFactory(debug) },
            providerInstaller = { installed.add(it) }
        )

        assertEquals(AppCheckInitOutcome.INSTALLED_PLAY_INTEGRITY, appOutcome)
        assertEquals(AppCheckInitOutcome.ALREADY_INSTALLED, activityOutcome)
        assertEquals(1, installed.size)
        assertTrue(installed.single() is PlayIntegrityAppCheckProviderFactory)
        assertFalse(installed.single() is DebugAppCheckProviderFactory)

        // Reset and simulate Debug MainActivity.onCreate() once
        AppCheckInitializer.resetForTesting()
        installed.clear()
        val debugOutcome = AppCheckInitializer.configure(
            context = dummyContext,
            intent = null,
            isDebug = true,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug -> PlatformAppCheckProvider.createFactory(debug) },
            providerInstaller = { installed.add(it) }
        )
        assertEquals(AppCheckInitOutcome.INSTALLED_DEBUG, debugOutcome)
        assertEquals(1, installed.size)
        assertTrue(installed.single() is DebugAppCheckProviderFactory)
    }

    // 10. No credential leakage in diagnostics or production VetoRepository callable wiring
    @Test
    fun noCredentialLeakage_andVetoRepositoryReportsProductionCallableReadiness() = runBlocking {
        val leakedIdTok = "eyJ.AUTH_SECRET+/99=="
        val leakedAppCheckTok = "appCheck.DEBUG_SECRET+/00=="
        val user = ScriptedFbUser(
            uid = "uid_noleak_1",
            email = "private.clinician@veto.eg",
            idTokenValue = leakedIdTok
        )
        val authClient = ScriptedAuthClient(currentUser = user)
        val logged = mutableListOf<String>()

        val module = FirebaseSessionDiagnosticModule(
            authClientProvider = { authClient },
            repoAuthStateProvider = { AuthState.Authenticated(User(id = "uid_noleak_1")) },
            firebaseProjectIdProvider = { true to "veto-c2548" },
            userDocumentReadProbe = {
                FirestoreReadProbeOutcome.Failure(
                    errorCodeName = "INTERNAL",
                    message = "Rejected Authorization: Bearer $leakedIdTok X-Firebase-AppCheck: $leakedAppCheckTok"
                )
            },
            appCheckProbe = {
                AppCheckProbeOutcome.Failed(
                    errorCode = "403",
                    message = "X-Firebase-AppCheck: $leakedAppCheckTok token=$leakedIdTok"
                )
            },
            firestoreDatabaseIdProvider = { EXPECTED_NAMED_DB_ID },
            logPrinter = { _, msg -> logged.add(msg) }
        )

        val report = module.runDiagnostics(printToLog = true)
        val combinedOutput = report.formatReport() + "\n" + logged.joinToString("\n")
        assertFalse(combinedOutput.contains(leakedIdTok))
        assertFalse(combinedOutput.contains(leakedAppCheckTok))
        assertFalse(combinedOutput.contains("AUTH_SECRET"))
        assertFalse(combinedOutput.contains("DEBUG_SECRET"))
        assertFalse(combinedOutput.contains("private.clinician@veto.eg"))

        // Also check production VetoRepository reports 4/4 configured callable endpoints
        val prodRepo = VetoRepository.createProduction(
            backendConfig = BackendConfig(environment = BackendEnvironment.PRODUCTION),
            featureFlags = FeatureFlags(FeatureFlagState(useRemoteBackend = true)),
            firebaseClient = authClient
        )
        try {
            val snapshot = prodRepo.resolveCallableBackendSnapshot()
            assertEquals(EXPECTED_FUNCTIONS_REGION, snapshot.functionsRegion)
            assertEquals(4, snapshot.configuredEndpoints.size)
            assertTrue(
                snapshot.configuredEndpoints.containsAll(
                    listOf(
                        "enrollInTraining",
                        "completeTrainingCourse",
                        "updateCmeProgress",
                        "notifyCaseDiscussionMessage"
                    )
                )
            )
        } finally {
            prodRepo.closeForTesting()
        }
    }
}
