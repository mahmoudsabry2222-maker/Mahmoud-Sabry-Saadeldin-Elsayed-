package com.example

import android.content.ContextWrapper
import com.example.core.logging.VetoLogger
import com.example.core.security.AppCheckInitOutcome
import com.example.core.security.AppCheckInitializer
import com.example.core.security.PlatformAppCheckProvider
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.CmeProgressUpdateRequest
import com.example.data.backend.HttpCallableCmeBackend
import com.example.data.backend.HttpCallableEnrollmentBackend
import com.example.data.backend.HttpCallableNotificationBackend
import com.example.models.User
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import sun.misc.Unsafe
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.PrintStream
import java.util.concurrent.atomic.AtomicInteger

class Phase3AppCheckAndCallableSecurityTest {

    private val testUser = User(
        id = "vet_phase3_uid",
        name = "Dr. Nadia Hassan",
        email = "nadia@veto.eg"
    )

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
        return unsafe.allocateInstance(FirebaseApp::class.java) as FirebaseApp
    }

    private fun readRequestBody(request: okhttp3.Request): String {
        val buffer = Buffer()
        request.body?.writeTo(buffer)
        return buffer.readUtf8()
    }

    // =====================================================================
    // TASK 1 — App Check Provider Selection & Initialization Ordering
    // =====================================================================

    @Test
    fun appCheckInitializer_debugMode_selectsDebugProviderFactory_andAvoidsDuplicateInstall() {
        val resolvedFlags = mutableListOf<Boolean>()
        val installedFactories = mutableListOf<AppCheckProviderFactory>()

        val firstOutcome = AppCheckInitializer.configure(
            context = dummyContext,
            intent = null,
            isDebug = true,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug ->
                resolvedFlags.add(debug)
                PlatformAppCheckProvider.createFactory(debug)
            },
            providerInstaller = { factory ->
                installedFactories.add(factory)
            }
        )

        assertEquals(AppCheckInitOutcome.INSTALLED_DEBUG, firstOutcome)
        assertEquals(listOf(true), resolvedFlags)
        assertEquals(1, installedFactories.size)
        assertTrue(installedFactories.single() is DebugAppCheckProviderFactory)

        // Second call without new debug token must be an idempotent no-op
        val secondOutcome = AppCheckInitializer.configure(
            context = dummyContext,
            intent = null,
            isDebug = true,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug ->
                resolvedFlags.add(debug)
                PlatformAppCheckProvider.createFactory(debug)
            },
            providerInstaller = { factory ->
                installedFactories.add(factory)
            }
        )

        assertEquals(AppCheckInitOutcome.ALREADY_INSTALLED, secondOutcome)
        assertEquals(1, installedFactories.size)
    }

    @Test
    fun appCheckInitializer_releaseMode_selectsPlayIntegrity_neverDebug_andFailsFast() {
        val resolvedFlags = mutableListOf<Boolean>()
        val installedFactories = mutableListOf<AppCheckProviderFactory>()

        val firstOutcome = AppCheckInitializer.configure(
            context = dummyContext,
            intent = null,
            isDebug = false,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug ->
                resolvedFlags.add(debug)
                PlatformAppCheckProvider.createFactory(debug)
            },
            providerInstaller = { factory ->
                installedFactories.add(factory)
            }
        )

        assertEquals(AppCheckInitOutcome.INSTALLED_PLAY_INTEGRITY, firstOutcome)
        assertEquals(listOf(false), resolvedFlags)
        assertEquals(1, installedFactories.size)
        assertTrue(installedFactories.single() is PlayIntegrityAppCheckProviderFactory)
        assertFalse(installedFactories.single() is DebugAppCheckProviderFactory)

        // Repeat Release call (e.g., MainActivity.onCreate after VetoApplication.onCreate) is idempotent
        val secondOutcome = AppCheckInitializer.configure(
            context = dummyContext,
            intent = null,
            isDebug = false,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug ->
                resolvedFlags.add(debug)
                PlatformAppCheckProvider.createFactory(debug)
            },
            providerInstaller = { factory ->
                installedFactories.add(factory)
            }
        )
        assertEquals(AppCheckInitOutcome.ALREADY_INSTALLED, secondOutcome)
        assertEquals(1, installedFactories.size)

        // Release must fail loudly if FirebaseApp is missing or installer throws
        AppCheckInitializer.resetForTesting()
        assertThrows(IllegalStateException::class.java) {
            AppCheckInitializer.configure(
                context = dummyContext,
                intent = null,
                isDebug = false,
                firebaseAppProvider = { null },
                providerInstaller = { }
            )
        }

        AppCheckInitializer.resetForTesting()
        assertThrows(IllegalStateException::class.java) {
            AppCheckInitializer.configure(
                context = dummyContext,
                intent = null,
                isDebug = false,
                firebaseAppProvider = { dummyFirebaseApp },
                providerInstaller = { throw SecurityException("Play Integrity unavailable") }
            )
        }
    }

    @Test
    fun appLifecycleAndReleaseVariant_enforcePlayIntegrityAndEarlyInitInvariants() {
        val projectRoot = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .firstOrNull { File(it, "src/main/java/com/example/VetoApplication.kt").exists() }
            ?: File("app")

        val releaseProviderSrc = File(projectRoot, "src/release/java/com/example/core/security/PlatformAppCheckProvider.kt").readText()
        assertTrue(releaseProviderSrc.contains("PlayIntegrityAppCheckProviderFactory"))
        assertFalse(
            "Release PlatformAppCheckProvider must NEVER reference DebugAppCheckProviderFactory",
            releaseProviderSrc.contains("DebugAppCheckProviderFactory")
        )

        val appSrc = File(projectRoot, "src/main/java/com/example/VetoApplication.kt").readText()
        val initIdx = appSrc.indexOf("initializeFirebase()")
        val releaseAppCheckIdx = appSrc.indexOf("configureAppCheck(this, null)")
        assertTrue("VetoApplication must call initializeFirebase()", initIdx >= 0)
        assertTrue(
            "VetoApplication must install Release Play Integrity App Check after FirebaseApp init",
            releaseAppCheckIdx > initIdx
        )

        val mainActivitySrc = File(projectRoot, "src/main/java/com/example/MainActivity.kt").readText()
        val superOnCreateIdx = mainActivitySrc.indexOf("super.onCreate(savedInstanceState)")
        val activityAppCheckIdx = mainActivitySrc.indexOf("configureAppCheck(this, intent)")
        val setContentIdx = mainActivitySrc.indexOf("setContent {")
        assertTrue(activityAppCheckIdx > superOnCreateIdx)
        assertTrue(
            "MainActivity must configure App Check BEFORE setContent creates repositories/ViewModel",
            activityAppCheckIdx < setContentIdx
        )
    }

    // =====================================================================
    // TASK 2 — HTTP Callable Headers, Payloads & Fail-Closed App Check
    // =====================================================================

    @Test
    fun enrollmentBackend_attachesAuthAndAppCheckHeaders_andCompatibleCallablePayload() = runBlocking {
        var capturedAuthHeader: String? = null
        var capturedAppCheckHeader: String? = null
        var capturedBody: String? = null

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAuthHeader = req.header("Authorization")
                capturedAppCheckHeader = req.header("X-Firebase-AppCheck")
                capturedBody = readRequestBody(req)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"result":{"success":true}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val backend = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            client = client,
            tokenProvider = { "id_tok_enroll_123" },
            appCheckTokenProvider = { "appcheck_tok_enroll_456" },
            isDebugProvider = { false }
        )

        val result = backend.enrollInTraining("train_cardio_01", testUser)
        assertTrue(result is BackendResult.Success)
        assertEquals("Bearer id_tok_enroll_123", capturedAuthHeader)
        assertEquals("appcheck_tok_enroll_456", capturedAppCheckHeader)
        assertNotNull(capturedBody)
        assertTrue(capturedBody!!.contains("\"data\""))
        assertTrue(capturedBody!!.contains("\"trainingId\":\"train_cardio_01\""))
    }

    @Test
    fun cmeBackend_bothEndpoints_attachAuthAndAppCheckHeaders_andParseCallableResults() = runBlocking {
        val observedHeaders = mutableListOf<Pair<String?, String?>>()
        val observedUrls = mutableListOf<String>()
        val observedBodies = mutableListOf<String>()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                observedHeaders.add(req.header("Authorization") to req.header("X-Firebase-AppCheck"))
                observedUrls.add(req.url.toString())
                observedBodies.add(readRequestBody(req))

                val json = if (req.url.toString().endsWith("completeTrainingCourse")) {
                    """
                    {
                      "result": {
                        "certificate": {
                          "certificateId": "cert_cme_99",
                          "trainingId": "train_cme_99",
                          "userId": "vet_phase3_uid",
                          "certificateTitle": "Feline ICU",
                          "recipientName": "Dr. Nadia Hassan",
                          "issueDate": "2026-12-03",
                          "cpdPoints": 10,
                          "verificationCode": "VETO-CPD-12345678"
                        },
                        "cmeProgress": {
                          "totalCpdPoints": 10,
                          "completedTrainingsCount": 1
                        }
                      }
                    }
                    """.trimIndent()
                } else {
                    """
                    {
                      "result": {
                        "cmeProgress": {
                          "totalCpdPoints": 10,
                          "learningMinutes": 45,
                          "targetAnnualPoints": 40
                        }
                      }
                    }
                    """.trimIndent()
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val backend = HttpCallableCmeBackend(
            completeTrainingEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse",
            updateProgressEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/updateCmeProgress",
            client = client,
            tokenProvider = { "id_tok_cme_123" },
            appCheckTokenProvider = { "appcheck_tok_cme_456" },
            isDebugProvider = { false }
        )

        val completeRes = backend.completeTrainingCourse("train_cme_99")
        assertTrue(completeRes is BackendResult.Success)
        assertEquals("cert_cme_99", (completeRes as BackendResult.Success).data.certificate.certificateId)

        val progressRes = backend.updateCmeProgress(CmeProgressUpdateRequest.RecordStudyMinutes(45))
        assertTrue(progressRes is BackendResult.Success)
        assertEquals(45, (progressRes as BackendResult.Success).data.cmeProgress.learningMinutes)

        assertEquals(2, observedHeaders.size)
        observedHeaders.forEach { (auth, appCheck) ->
            assertEquals("Bearer id_tok_cme_123", auth)
            assertEquals("appcheck_tok_cme_456", appCheck)
        }
        assertTrue(observedBodies[0].contains("\"trainingId\":\"train_cme_99\""))
        assertTrue(observedBodies[1].contains("\"RECORD_STUDY_MINUTES\""))
    }

    @Test
    fun notificationBackend_attachesAuthAndAppCheckHeaders_andParsesOutcome() = runBlocking {
        var capturedAuthHeader: String? = null
        var capturedAppCheckHeader: String? = null
        var capturedBody: String? = null

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAuthHeader = req.header("Authorization")
                capturedAppCheckHeader = req.header("X-Firebase-AppCheck")
                capturedBody = readRequestBody(req)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"result":{"success":true,"deliveredCount":2,"recipientIds":["u1","u2"]}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val backend = HttpCallableNotificationBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/notifyCaseDiscussionMessage",
            client = client,
            tokenProvider = { "id_tok_notif_123" },
            appCheckTokenProvider = { "appcheck_tok_notif_456" },
            isDebugProvider = { false }
        )

        val res = backend.notifyCaseDiscussionMessage("case_77", "chat_77", "Vitals stabilized", "msg_77")
        assertTrue(res is BackendResult.Success)
        val outcome = (res as BackendResult.Success).data
        assertEquals(2, outcome.deliveredCount)
        assertEquals(listOf("u1", "u2"), outcome.recipientIds)
        assertEquals("Bearer id_tok_notif_123", capturedAuthHeader)
        assertEquals("appcheck_tok_notif_456", capturedAppCheckHeader)
        assertTrue(capturedBody!!.contains("\"caseId\":\"case_77\""))
    }

    @Test
    fun allCallableBackends_failClosedWhenAppCheckTokenMissingEmptyOrThrows_zeroHttpRequestsSent() = runBlocking {
        val httpCallCount = AtomicInteger(0)
        val countingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                httpCallCount.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"result":{"success":true}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        // 1) Unavailable FirebaseAppCheck instance
        val enrollNoAppCheck = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            client = countingClient,
            tokenProvider = { "valid_id_tok" },
            appCheckProvider = { null },
            isDebugProvider = { false }
        )
        val resNoAppCheck = enrollNoAppCheck.enrollInTraining("t1", testUser)
        assertTrue(resNoAppCheck is BackendResult.Error)
        assertTrue((resNoAppCheck as BackendResult.Error).error is BackendError.PermissionDenied)

        // 2) Blank App Check token on CME backend
        val cmeBlankAppCheck = HttpCallableCmeBackend(
            completeTrainingEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse",
            updateProgressEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/updateCmeProgress",
            client = countingClient,
            tokenProvider = { "valid_id_tok" },
            appCheckTokenProvider = { "   " },
            isDebugProvider = { false }
        )
        val resBlankCme = cmeBlankAppCheck.completeTrainingCourse("t1")
        assertTrue(resBlankCme is BackendResult.Error)
        assertTrue((resBlankCme as BackendResult.Error).error is BackendError.PermissionDenied)

        val resBlankProgress = cmeBlankAppCheck.updateCmeProgress(CmeProgressUpdateRequest.UpdateAnnualGoal(30))
        assertTrue(resBlankProgress is BackendResult.Error)
        assertTrue((resBlankProgress as BackendResult.Error).error is BackendError.PermissionDenied)

        // 3) Attestation exception on Notification backend
        val notifThrowingAppCheck = HttpCallableNotificationBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/notifyCaseDiscussionMessage",
            client = countingClient,
            tokenProvider = { "valid_id_tok" },
            appCheckTokenProvider = { throw SecurityException("Play Integrity check failed") },
            isDebugProvider = { false }
        )
        val resThrowingNotif = notifThrowingAppCheck.notifyCaseDiscussionMessage("c1", "chat1", "hi")
        assertTrue(resThrowingNotif is BackendResult.Error)
        assertTrue((resThrowingNotif as BackendResult.Error).error is BackendError.PermissionDenied)

        // 4) IOException during App Check token fetch -> NetworkError, still 0 HTTP requests
        val enrollIoAppCheck = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            client = countingClient,
            tokenProvider = { "valid_id_tok" },
            appCheckTokenProvider = { throw IOException("No network for App Check exchange") },
            isDebugProvider = { false }
        )
        val resIo = enrollIoAppCheck.enrollInTraining("t1", testUser)
        assertTrue(resIo is BackendResult.Error)
        assertTrue((resIo as BackendResult.Error).error is BackendError.NetworkError)

        assertEquals(
            "Backends must NEVER send unverified HTTP requests when App Check token acquisition fails",
            0,
            httpCallCount.get()
        )
    }

    @Test
    fun callableBackends_on401_refreshBothAuthAndAppCheckTokensOnce_andNeverLoop() = runBlocking {
        val authRefreshFlags = mutableListOf<Boolean>()
        val appCheckRefreshFlags = mutableListOf<Boolean>()
        val seenHeaders = mutableListOf<Pair<String?, String?>>()
        val attemptCounter = AtomicInteger(0)

        // Case A: 401 on first attempt -> refreshes both -> succeeds on 2nd attempt
        val retrySucceedsClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                seenHeaders.add(req.header("Authorization") to req.header("X-Firebase-AppCheck"))
                val attempt = attemptCounter.incrementAndGet()
                val code = if (attempt == 1) 401 else 200
                val body = if (attempt == 1) """{"error":{"status":"UNAUTHENTICATED"}}""" else """{"result":{"success":true}}"""
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Unauthorized")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val backend = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            client = retrySucceedsClient,
            tokenProvider = { force ->
                authRefreshFlags.add(force)
                if (force) "fresh_id_token" else "stale_id_token"
            },
            appCheckTokenProvider = { force ->
                appCheckRefreshFlags.add(force)
                if (force) "fresh_appcheck_token" else "stale_appcheck_token"
            },
            isDebugProvider = { false }
        )

        val successRes = backend.enrollInTraining("train_retry_1", testUser)
        assertTrue(successRes is BackendResult.Success)
        assertEquals(listOf(false, true), authRefreshFlags)
        assertEquals(listOf(false, true), appCheckRefreshFlags)
        assertEquals(2, attemptCounter.get())
        assertEquals("Bearer stale_id_token" to "stale_appcheck_token", seenHeaders[0])
        assertEquals("Bearer fresh_id_token" to "fresh_appcheck_token", seenHeaders[1])

        // Case B: Persistent 401 -> retries at most ONCE (total 2 HTTP calls), then returns error cleanly
        val persistent401Count = AtomicInteger(0)
        val always401Client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                persistent401Count.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("""{"error":{"status":"UNAUTHENTICATED","message":"App Check token invalid"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val failingBackend = HttpCallableNotificationBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/notifyCaseDiscussionMessage",
            client = always401Client,
            tokenProvider = { "id_tok" },
            appCheckTokenProvider = { "appcheck_tok" },
            isDebugProvider = { false }
        )

        val persistentErr = failingBackend.notifyCaseDiscussionMessage("case_1", "chat_1", "msg")
        assertTrue(persistentErr is BackendResult.Error)
        assertTrue((persistentErr as BackendResult.Error).error is BackendError.PermissionDenied)
        assertEquals("Must stop after exactly 1 forced refresh retry on 401", 2, persistent401Count.get())
    }

    @Test
    fun noAuthOrAppCheckTokenLeakageInLoggerOrErrors() = runBlocking {
        val secretAuth = "eyJhbGciOiJSUzI1NiJ9.SECRET_AUTH_TOKEN_XYZ"
        val secretAppCheck = "eyAppCheckSecretPayload.SECRET_APPCHECK_TOKEN_ABC"

        // 1) VetoLogger redaction check
        val rawLog = "Request failed Authorization: Bearer $secretAuth X-Firebase-AppCheck: $secretAppCheck token=$secretAppCheck"
        val sanitized = VetoLogger.sanitize(rawLog)
        assertFalse("Sanitized log must never contain Auth token", sanitized.contains(secretAuth))
        assertFalse("Sanitized log must never contain App Check token", sanitized.contains(secretAppCheck))
        assertTrue(sanitized.contains("[REDACTED]"))

        // 2) Capture stdout emitted by VetoLogger fallback + verify BackendError never leaks tokens
        val originalOut = System.out
        val capturedOut = ByteArrayOutputStream()
        System.setOut(PrintStream(capturedOut))
        val results = mutableListOf<BackendResult<*>>()
        try {
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(403)
                        .message("Forbidden")
                        .body("""{"error":{"status":"PERMISSION_DENIED","message":"Firebase App Check verification failed"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
                .build()

            val enrollBackend = HttpCallableEnrollmentBackend(
                customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
                client = client,
                tokenProvider = { secretAuth },
                appCheckTokenProvider = { secretAppCheck },
                isDebugProvider = { false }
            )
            results += enrollBackend.enrollInTraining("train_sec", testUser)

            val throwingBackend = HttpCallableCmeBackend(
                completeTrainingEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse",
                client = client,
                tokenProvider = { secretAuth },
                appCheckTokenProvider = { throw IllegalStateException("Attestation refused") },
                isDebugProvider = { false }
            )
            results += throwingBackend.completeTrainingCourse("train_sec")
        } finally {
            System.setOut(originalOut)
        }

        val logsText = capturedOut.toString(Charsets.UTF_8.name())
        assertFalse("Logger output must never expose Auth token", logsText.contains(secretAuth))
        assertFalse("Logger output must never expose App Check token", logsText.contains(secretAppCheck))

        results.forEach { res ->
            assertTrue(res is BackendResult.Error)
            val err = (res as BackendResult.Error).error
            assertFalse(err.message.contains(secretAuth))
            assertFalse(err.message.contains(secretAppCheck))
            assertFalse(err.userFriendlyMessage().contains(secretAuth))
            assertFalse(err.userFriendlyMessage().contains(secretAppCheck))
        }
    }
}
