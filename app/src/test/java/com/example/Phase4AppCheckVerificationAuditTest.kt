package com.example

import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import com.example.core.logging.VetoLogger
import com.example.core.security.AppCheckInitOutcome
import com.example.core.security.AppCheckInitializer
import com.example.core.security.PlatformAppCheckProvider
import com.example.data.backend.BackendError
import com.example.data.backend.BackendJson
import com.example.data.backend.BackendResult
import com.example.data.backend.CallableSecurityExecutor
import com.example.data.backend.HttpCallableCmeBackend
import com.example.data.backend.HttpCallableEnrollmentBackend
import com.example.data.backend.HttpCallableNotificationBackend
import com.example.models.User
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import sun.misc.Unsafe
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.PrintStream
import java.util.concurrent.atomic.AtomicInteger

class Phase4AppCheckVerificationAuditTest {

    private val testUser = User(
        id = "vet_phase4_uid",
        name = "د. طارق منصور \"أبو مازن\"\\عيادة",
        email = "tarek@veto.eg"
    )

    private lateinit var dummyFirebaseApp: FirebaseApp

    @Before
    fun setUp() {
        AppCheckInitializer.resetForTesting()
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
        val options = com.google.firebase.FirebaseOptions.Builder()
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
            set(app, java.util.concurrent.atomic.AtomicBoolean(false))
        }
        return app
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()
        var commitCount: Int = 0

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = this
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = this
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = this
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = this
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = null
            }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                commitCount++
                return true
            }
            override fun apply() {
                if (clearAll) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }

    private class FakeDebugContext(
        private val prefs: SharedPreferences
    ) : ContextWrapper(null) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
    }

    private class FakeIntent(
        private val extrasMap: Map<String, String?>
    ) : Intent() {
        override fun getStringExtra(name: String?): String? = extrasMap[name]
    }

    private class TrackingResponseBody(
        private val payload: String,
        private val closedCounter: AtomicInteger
    ) : ResponseBody() {
        private val bytes = payload.toByteArray(Charsets.UTF_8)
        override fun contentType(): MediaType = "application/json".toMediaType()
        override fun contentLength(): Long = bytes.size.toLong()
        override fun source(): BufferedSource = Buffer().write(bytes)
        override fun close() {
            closedCounter.incrementAndGet()
            super.close()
        }
    }

    private fun readRequestBody(request: okhttp3.Request): String {
        val buffer = Buffer()
        request.body?.writeTo(buffer)
        return buffer.readUtf8()
    }

    // 1 & 2 & 3: Once-per-process App Check init, safe intent handling, Release cannot use Debug
    @Test
    fun appCheck_oncePerProcessEvenWithSubsequentDifferentDebugIntent_andBlocksProviderSwitching() {
        val prefs = InMemorySharedPreferences()
        val fakeCtx = FakeDebugContext(prefs)
        val installedFactories = mutableListOf<AppCheckProviderFactory>()

        val firstIntent = FakeIntent(mapOf("FIREBASE_APPCHECK_DEBUG_TOKEN" to "  debug-uuid-first-1111  "))
        val firstOutcome = AppCheckInitializer.configure(
            context = fakeCtx,
            intent = firstIntent,
            isDebug = true,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug -> PlatformAppCheckProvider.createFactory(debug) },
            providerInstaller = { installedFactories.add(it) }
        )

        assertEquals(AppCheckInitOutcome.INSTALLED_DEBUG, firstOutcome)
        assertEquals(1, installedFactories.size)
        assertEquals(1, prefs.commitCount)
        assertEquals(
            "debug-uuid-first-1111",
            prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
        )

        // Second MainActivity.onCreate with a DIFFERENT intent debug token must NOT reinstall or overwrite secret
        val secondIntent = FakeIntent(mapOf("FIREBASE_APPCHECK_DEBUG_TOKEN" to "debug-uuid-hijack-2222"))
        val secondOutcome = AppCheckInitializer.configure(
            context = fakeCtx,
            intent = secondIntent,
            isDebug = true,
            firebaseAppProvider = { dummyFirebaseApp },
            providerFactoryResolver = { debug -> PlatformAppCheckProvider.createFactory(debug) },
            providerInstaller = { installedFactories.add(it) }
        )

        assertEquals(AppCheckInitOutcome.ALREADY_INSTALLED, secondOutcome)
        assertEquals(1, installedFactories.size)
        assertEquals(1, prefs.commitCount)
        assertEquals(
            "debug-uuid-first-1111",
            prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
        )

        // Switching provider kind mid-process is strictly forbidden
        assertThrows(IllegalStateException::class.java) {
            AppCheckInitializer.configure(
                context = fakeCtx,
                intent = null,
                isDebug = false,
                firebaseAppProvider = { dummyFirebaseApp },
                providerFactoryResolver = { debug -> PlatformAppCheckProvider.createFactory(debug) },
                providerInstaller = { installedFactories.add(it) }
            )
        }
    }

    // 4: Bounded & fail-closed token acquisition (Auth timeout + App Check timeout)
    @Test
    fun tokenAcquisition_isTimeBoundedAndFailClosed_zeroHttpRequestsSent() = runBlocking {
        val httpCalls = AtomicInteger(0)
        val countingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                httpCalls.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        // Auth token hangs past 50ms timeout -> returns NetworkError cleanly, 0 HTTP calls
        val slowAuthExecutor = CallableSecurityExecutor(
            client = countingClient,
            authProvider = { null },
            tokenProvider = {
                delay(400L)
                "never_returned"
            },
            appCheckProvider = { null },
            appCheckTokenProvider = { "app_check_ok" },
            tokenTimeoutMs = 50L
        )
        val authTimeoutRes = slowAuthExecutor.execute(
            endpoint = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            actionName = "enrollInTraining",
            authRequiredMessage = "Auth required",
            networkFailureMessage = "Net fail",
            payloadData = mapOf("trainingId" to "t1"),
            errorMapper = { code, _ -> BackendError.ServerError(code, "HTTP $code") },
            parser = { it }
        )
        assertTrue(authTimeoutRes is BackendResult.Error)
        assertTrue((authTimeoutRes as BackendResult.Error).error is BackendError.NetworkError)

        // App Check token hangs past 50ms timeout -> returns NetworkError cleanly, 0 HTTP calls
        val slowAppCheckExecutor = CallableSecurityExecutor(
            client = countingClient,
            authProvider = { null },
            tokenProvider = { "auth_ok" },
            appCheckProvider = { null },
            appCheckTokenProvider = {
                delay(400L)
                "never_returned"
            },
            tokenTimeoutMs = 50L
        )
        val appCheckTimeoutRes = slowAppCheckExecutor.execute(
            endpoint = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            actionName = "enrollInTraining",
            authRequiredMessage = "Auth required",
            networkFailureMessage = "Net fail",
            payloadData = mapOf("trainingId" to "t1"),
            errorMapper = { code, _ -> BackendError.ServerError(code, "HTTP $code") },
            parser = { it }
        )
        assertTrue(appCheckTimeoutRes is BackendResult.Error)
        assertTrue((appCheckTimeoutRes as BackendResult.Error).error is BackendError.NetworkError)
        assertEquals(0, httpCalls.get())
    }

    // 5, 6, 7: 401 retries once (and preserves NetworkError on IOException), 403 triggers 0 retries, responses always closed
    @Test
    fun httpCallableResponses_alwaysClosed_403NeverRetries_401RetriesOnceAndPreservesRefreshNetworkError() = runBlocking {
        // A: 403 triggers 0 retries (1 call) and closes response
        val closed403 = AtomicInteger(0)
        val calls403 = AtomicInteger(0)
        val client403 = OkHttpClient.Builder()
            .addInterceptor { chain ->
                calls403.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(403)
                    .message("Forbidden")
                    .body(TrackingResponseBody("""{"error":{"status":"PERMISSION_DENIED","message":"Denied"}}""", closed403))
                    .build()
            }
            .build()

        val enroll403 = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            client = client403,
            tokenProvider = { "id_tok" },
            appCheckTokenProvider = { "ac_tok" },
            isDebugProvider = { false }
        )
        val res403 = enroll403.enrollInTraining("t_403", testUser)
        assertTrue(res403 is BackendResult.Error)
        assertTrue((res403 as BackendResult.Error).error is BackendError.PermissionDenied)
        assertEquals("403 must never trigger retries", 1, calls403.get())
        assertEquals("403 response body must be closed", 1, closed403.get())

        // B: 401 -> 200 closes BOTH responses (2 closed total)
        val closed401Retry = AtomicInteger(0)
        val calls401Retry = AtomicInteger(0)
        val client401Retry = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val attempt = calls401Retry.incrementAndGet()
                val code = if (attempt == 1) 401 else 200
                val json = if (attempt == 1) """{"error":{"status":"UNAUTHENTICATED"}}""" else """{"result":{"deliveredCount":1,"recipientIds":["u1"]}}"""
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Unauthorized")
                    .body(TrackingResponseBody(json, closed401Retry))
                    .build()
            }
            .build()

        val notif401 = HttpCallableNotificationBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/notifyCaseDiscussionMessage",
            client = client401Retry,
            tokenProvider = { "id_tok" },
            appCheckTokenProvider = { "ac_tok" },
            isDebugProvider = { false }
        )
        val res401Ok = notif401.notifyCaseDiscussionMessage("case_1", "chat_1", "preview")
        assertTrue(res401Ok is BackendResult.Success)
        assertEquals(2, calls401Retry.get())
        assertEquals("Both initial 401 and retry 200 responses must be closed", 2, closed401Retry.get())

        // C: 401 followed by IOException during forced auth refresh closes initial 401 and returns NetworkError
        val closed401RefreshFail = AtomicInteger(0)
        val client401Once = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body(TrackingResponseBody("""{"error":{"status":"UNAUTHENTICATED"}}""", closed401RefreshFail))
                    .build()
            }
            .build()

        val enrollRefreshIo = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            client = client401Once,
            tokenProvider = { force ->
                if (force) throw IOException("Auth endpoint unreachable") else "initial_id_tok"
            },
            appCheckTokenProvider = { "ac_tok" },
            isDebugProvider = { false }
        )
        val refreshIoRes = enrollRefreshIo.enrollInTraining("t_refresh_io", testUser)
        assertTrue(refreshIoRes is BackendResult.Error)
        assertTrue((refreshIoRes as BackendResult.Error).error is BackendError.NetworkError)
        assertEquals(1, closed401RefreshFail.get())

        // D: Malformed 200 response triggers parser exception -> response STILL closed
        val closedMalformed = AtomicInteger(0)
        val clientMalformed = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(TrackingResponseBody("not-json-at-all", closedMalformed))
                    .build()
            }
            .build()
        val cmeMalformed = HttpCallableCmeBackend(
            completeTrainingEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse",
            client = clientMalformed,
            tokenProvider = { "id_tok" },
            appCheckTokenProvider = { "ac_tok" },
            isDebugProvider = { false }
        )
        val malformedRes = cmeMalformed.completeTrainingCourse("t_bad")
        assertTrue(malformedRes is BackendResult.Error)
        assertEquals(1, closedMalformed.get())
    }

    // 8: Error messages and VetoLogger never contain credentials (including base64 +/=, short prefixes, server echoes)
    @Test
    fun errorMessagesAndVetoLogger_neverExposeCredentials() = runBlocking {
        val base64AuthToken = "eyJ+/abc==.SECRET_ID_PAYLOAD/99+=="
        val appCheckToken = "appCheck_secret+/XYZ=="

        // Short prefix collision test (e.g. token == "app" inside "x-firebase-appcheck: app")
        assertEquals(
            "X-Firebase-AppCheck: [REDACTED]",
            VetoLogger.sanitize("X-Firebase-AppCheck: app")
        )

        // Full base64 Bearer & App Check redaction
        val sanitizedHeaderLine = VetoLogger.sanitize(
            "Authorization: Bearer $base64AuthToken, X-Firebase-AppCheck: $appCheckToken"
        )
        assertFalse(sanitizedHeaderLine.contains(base64AuthToken))
        assertFalse(sanitizedHeaderLine.contains(appCheckToken))
        assertFalse(sanitizedHeaderLine.contains("SECRET_ID_PAYLOAD"))
        assertFalse(sanitizedHeaderLine.contains("appCheck_secret"))

        // VetoLogger fallback println sanitizes throwable.message too
        val originalOut = System.out
        val outBytes = ByteArrayOutputStream()
        System.setOut(PrintStream(outBytes))
        try {
            VetoLogger.e(
                "AuditTest",
                "Failed call with Bearer $base64AuthToken",
                IllegalStateException("X-Firebase-AppCheck: $appCheckToken")
            )
        } finally {
            System.setOut(originalOut)
        }
        val printed = outBytes.toString(Charsets.UTF_8.name())
        assertFalse(printed.contains(base64AuthToken))
        assertFalse(printed.contains(appCheckToken))

        // Server JSON error body echoing credentials must be sanitized in BackendError.message
        val echoingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(403)
                    .message("Forbidden")
                    .body(
                        """{"error":{"status":"PERMISSION_DENIED","message":"Rejected Authorization: Bearer $base64AuthToken X-Firebase-AppCheck: $appCheckToken"}}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                    .build()
            }
            .build()

        val cmeBackend = HttpCallableCmeBackend(
            completeTrainingEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse",
            client = echoingClient,
            tokenProvider = { base64AuthToken },
            appCheckTokenProvider = { appCheckToken },
            isDebugProvider = { false }
        )
        val res = cmeBackend.completeTrainingCourse("train_secret_echo")
        assertTrue(res is BackendResult.Error)
        val err = (res as BackendResult.Error).error
        assertFalse(err.message.contains(base64AuthToken))
        assertFalse(err.message.contains(appCheckToken))
        assertFalse(err.userFriendlyMessage().contains(base64AuthToken))
        assertFalse(err.userFriendlyMessage().contains(appCheckToken))
    }

    // 9: JSON encoding/decoding handles Unicode, Arabic text, escaping, nulls, and rejects invalid JSON
    @Test
    fun backendJsonAndCallablePayload_handleArabicUnicodeEscapingAndNulls() = runBlocking {
        val arabicCaseTitle = "تشخيص طارئ — عيادة فيتو البيطرية 🐾\nالسطر\t\"الثاني\"\\مسار\u0007"
        val encoded = BackendJson.encodeObject(
            mapOf(
                "data" to linkedMapOf(
                    "title" to arabicCaseTitle,
                    "nullableField" to null,
                    "nonFiniteDouble" to Double.NaN,
                    "tags" to listOf("طب بيطري", null, "quotes\"here"),
                    "count" to 7
                )
            )
        )

        assertTrue(encoded.contains("تشخيص طارئ"))
        assertTrue(encoded.contains("\\n"))
        assertTrue(encoded.contains("\\t"))
        assertTrue(encoded.contains("\\\"الثاني\\\""))
        assertTrue(encoded.contains("\\\\مسار"))
        assertTrue(encoded.contains("\\u0007"))
        assertTrue(encoded.contains("\"nullableField\":null"))
        assertTrue(encoded.contains("\"nonFiniteDouble\":null"))
        assertFalse(encoded.contains("NaN"))

        val decodedRoot = BackendJson.parseObjectOrEmpty(encoded)
        val decodedData = BackendJson.obj(decodedRoot, "data")
        assertNotNull(decodedData)
        assertEquals(arabicCaseTitle, BackendJson.str(decodedData!!, "title"))
        assertNull(BackendJson.nullableStr(decodedData, "nullableField"))
        assertEquals("", BackendJson.str(decodedData, "nullableField"))
        assertEquals(listOf("طب بيطري", "quotes\"here"), BackendJson.listOfStrings(decodedData, "tags"))
        assertEquals(7, BackendJson.int(decodedData, "count"))

        // Unicode escape decoding (\u0641\u064a\u062a\u0648 -> فيتو)
        val unicodeDecoded = BackendJson.parseObjectOrEmpty("""{"name":"\u0641\u064a\u062a\u0648"}""")
        assertEquals("فيتو", BackendJson.str(unicodeDecoded, "name"))

        // Strict RFC-8259 rejections: invalid hex escape & trailing garbage
        assertNull(BackendJson.tryParseObject("""{"bad":"\u-001"}"""))
        assertNull(BackendJson.tryParseObject("""{"ok":true} trailing_garbage"""))

        // End-to-end Arabic payload in HttpCallableEnrollmentBackend
        var sentJsonBody = ""
        val captureClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                sentJsonBody = readRequestBody(chain.request())
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"result":{"success":true}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val enrollBackend = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining",
            client = captureClient,
            tokenProvider = { "id_tok" },
            appCheckTokenProvider = { "ac_tok" },
            isDebugProvider = { false }
        )
        val enrollRes = enrollBackend.enrollInTraining("train_ar_1", testUser)
        assertTrue(enrollRes is BackendResult.Success)
        val parsedSent = BackendJson.parseObjectOrEmpty(sentJsonBody)
        val parsedSentData = BackendJson.obj(parsedSent, "data")!!
        assertEquals(testUser.name, BackendJson.str(parsedSentData, "userName"))
    }
}
