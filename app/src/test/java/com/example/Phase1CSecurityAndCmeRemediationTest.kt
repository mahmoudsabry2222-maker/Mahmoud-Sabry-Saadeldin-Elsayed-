package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.AppCheckInitOutcome
import com.example.core.security.AppCheckInitializer
import com.example.data.VetoRepository
import com.example.data.VetoRepositoryFactory
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.CmeProgressUpdateRequest
import com.example.data.backend.HttpCallableCmeBackend
import com.example.data.backend.MockTrustedCmeBackend
import com.example.data.backend.MockTrustedEnrollmentBackend
import com.example.data.backend.TrustedEnrollmentBackend
import com.example.data.training.FirestoreTrainingRepository
import com.example.models.*
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase1CSecurityAndCmeRemediationTest {

    private val testDispatcher = StandardTestDispatcher()

    private val vetUser = User(
        id = "vet_user_101",
        name = "Dr. Salma Nabil",
        email = "salma@veto.eg",
        title = "Veterinary Surgeon",
        userType = UserType.VETERINARIAN,
        verificationStatus = VerificationStatus.VERIFIED
    )

    private val approvedCourse = Training(
        id = "train_cme_101",
        title = "Thoracic POCUS Stabilization",
        trainer = User(id = "trainer_1", name = "Dr. Tarek", userType = UserType.SPECIALIST),
        description = "Emergency veterinary ultrasound",
        cpdPoints = 12,
        seatsTotal = 15,
        seatsLeft = 5,
        seatsReserved = 10,
        approvalStatus = TrainingApprovalStatus.APPROVED
    )

    private val createdApps = mutableListOf<FirebaseApp>()

    private fun createIsolatedFirebaseApp(name: String): FirebaseApp {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val existing = FirebaseApp.getApps(context).firstOrNull { it.name == name }
        val app = existing ?: FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("1:123456:android:abcdef")
                .setApiKey("fake-api-key-for-unit-test")
                .setProjectId("veto-c2548")
                .build(),
            name
        )
        if (app !in createdApps) {
            createdApps.add(app)
        }
        clearAppCheckDebugStore(context, app)
        return app
    }

    private fun clearAppCheckDebugStore(context: Context, app: FirebaseApp) {
        context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
            Context.MODE_PRIVATE
        ).edit().clear().commit()
    }

    private fun clearAllAppCheckDebugStores() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(context).forEach { app ->
            clearAppCheckDebugStore(context, app)
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        AppCheckInitializer.resetForTesting()
        clearAllAppCheckDebugStores()
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        createdApps.forEach { app ->
            clearAppCheckDebugStore(context, app)
            runCatching { app.delete() }
        }
        createdApps.clear()
        clearAllAppCheckDebugStores()
        AppCheckInitializer.resetForTesting()
        Dispatchers.resetMain()
    }

    // =========================================================
    // TASK 1 — Release Play Integrity App Check & Fail-Fast Tests
    // =========================================================

    @Test
    fun appCheck_releaseMode_selectsPlayIntegrityAndIgnoresDebugTokenExtra() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firebaseApp = createIsolatedFirebaseApp("phase1c_release_isolated")

        val installedFactories = mutableListOf<AppCheckProviderFactory>()
        val intent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "should-be-ignored-in-release")

        val outcome = AppCheckInitializer.configure(
            context = context,
            intent = intent,
            isDebug = false,
            firebaseAppProvider = { firebaseApp },
            providerInstaller = { factory -> installedFactories.add(factory) }
        )

        assertEquals(AppCheckInitOutcome.INSTALLED_PLAY_INTEGRITY, outcome)
        assertEquals(1, installedFactories.size)
        assertTrue(
            "Release build must install PlayIntegrityAppCheckProviderFactory",
            installedFactories.first() is PlayIntegrityAppCheckProviderFactory
        )

        // Verify debug SharedPreferences were NOT written in release mode
        val debugPrefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.${firebaseApp.persistenceKey}",
            Context.MODE_PRIVATE
        )
        assertNull(debugPrefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null))
    }

    @Test
    fun appCheck_debugMode_selectsDebugProviderFactory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firebaseApp = createIsolatedFirebaseApp("phase1c_debug_isolated")

        val installedFactories = mutableListOf<AppCheckProviderFactory>()
        val outcome = AppCheckInitializer.configure(
            context = context,
            intent = null,
            isDebug = true,
            firebaseAppProvider = { firebaseApp },
            providerInstaller = { factory -> installedFactories.add(factory) }
        )

        assertEquals(AppCheckInitOutcome.INSTALLED_DEBUG, outcome)
        assertEquals(1, installedFactories.size)
        assertTrue(
            "Debug build must install DebugAppCheckProviderFactory",
            installedFactories.first() is DebugAppCheckProviderFactory
        )
    }

    @Test
    fun appCheck_releaseMode_doesNotSwallowInitializationFailures() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firebaseApp = createIsolatedFirebaseApp("phase1c_failfast_isolated")

        // Null FirebaseApp in Release must throw
        assertThrows(IllegalStateException::class.java) {
            AppCheckInitializer.configure(
                context = context,
                intent = null,
                isDebug = false,
                firebaseAppProvider = { null },
                providerInstaller = { }
            )
        }

        // Provider installation exception in Release must propagate loudly
        assertThrows(IllegalStateException::class.java) {
            AppCheckInitializer.configure(
                context = context,
                intent = null,
                isDebug = false,
                firebaseAppProvider = { firebaseApp },
                providerInstaller = { throw SecurityException("Play Integrity unavailable") }
            )
        }
    }

    // =========================================================
    // TASK 2 — Authoritative CME Backend & Repository Tests
    // =========================================================

    @Test
    fun httpCallableCmeBackend_debugVsReleaseResolutionAndUnconfiguredError() = runTest {
        val debugBackend = HttpCallableCmeBackend(isDebugProvider = { true })
        assertTrue(debugBackend.resolveCompleteTrainingUrl()!!.contains("10.0.2.2:5001"))
        assertTrue(debugBackend.resolveUpdateProgressUrl()!!.contains("10.0.2.2:5001"))

        val releaseUnconfigured = HttpCallableCmeBackend(isDebugProvider = { false })
        assertNull(releaseUnconfigured.resolveCompleteTrainingUrl())
        assertNull(releaseUnconfigured.resolveUpdateProgressUrl())

        val completeRes = releaseUnconfigured.completeTrainingCourse("train_cme_101")
        assertTrue(completeRes is BackendResult.Error)
        assertEquals(503, ((completeRes as BackendResult.Error).error as BackendError.ServerError).statusCode)
    }

    @Test
    fun httpCallableCmeBackend_parsesCertificateAndProgress_andHandles409Duplicate() = runTest {
        var callCount = 0
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                callCount++
                val bodyJson = if (callCount == 1) {
                    """
                    {
                      "result": {
                        "success": true,
                        "certificate": {
                          "certificateId": "cert_train_cme_101_vet_user_101",
                          "trainingId": "train_cme_101",
                          "userId": "vet_user_101",
                          "certificateTitle": "Thoracic POCUS Stabilization",
                          "recipientName": "Dr. Salma Nabil",
                          "cpdPoints": 12,
                          "accreditationBody": "VETO Academy",
                          "issueDate": "2026-11-26",
                          "verificationCode": "VETO-CPD-AABBCCDD",
                          "specialty": "Emergency"
                        },
                        "cmeProgress": {
                          "userId": "vet_user_101",
                          "totalCpdPoints": 12,
                          "completedTrainingsCount": 1,
                          "completedClinicalCasesCount": 0,
                          "learningMinutes": 90,
                          "currentStreakDays": 1,
                          "longestStreakDays": 1,
                          "targetAnnualPoints": 30,
                          "certificates": []
                        }
                      }
                    }
                    """.trimIndent()
                } else {
                    """{"error":{"status":"ALREADY_EXISTS","message":"Training 'train_cme_101' has already been completed"}}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (callCount == 1) 200 else 409)
                    .message(if (callCount == 1) "OK" else "Conflict")
                    .body(bodyJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val backend = HttpCallableCmeBackend(
            completeTrainingEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse",
            updateProgressEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/updateCmeProgress",
            client = client,
            tokenProvider = { "valid_id_token" },
            appCheckTokenProvider = { "valid_app_check_token" },
            isDebugProvider = { false }
        )

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(approvedCourse),
            initialCmeProgress = CmeProgress(),
            firestoreProvider = { null },
            trustedCmeBackend = backend
        )

        val first = repo.completeTrainingSecure("train_cme_101", vetUser)
        assertTrue(first is BackendResult.Success)
        val cert = (first as BackendResult.Success).data
        assertEquals("cert_train_cme_101_vet_user_101", cert.certificateId)
        assertEquals(12, repo.cmeProgress.value.totalCpdPoints)
        assertEquals(1, repo.cmeProgress.value.completedTrainingsCount)

        // Second submission receives 409 -> ValidationError and does NOT double points
        val duplicate = repo.completeTrainingSecure("train_cme_101", vetUser)
        assertTrue(duplicate is BackendResult.Error)
        assertTrue((duplicate as BackendResult.Error).error is BackendError.ValidationError)
        assertEquals(12, repo.cmeProgress.value.totalCpdPoints)
    }

    @Test
    fun firestoreTrainingRepository_blocksLegacyDirectCmeMutations() = runTest {
        val mockCme = MockTrustedCmeBackend(currentUserProvider = { vetUser })
        mockCme.seedTraining("train_cme_101", approvedCourse.title, approvedCourse.cpdPoints, enrolled = false)

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(approvedCourse),
            initialCmeProgress = CmeProgress(),
            firestoreProvider = { null },
            trustedCmeBackend = mockCme
        )

        // Synchronous legacy completeTraining must NOT mint local fake certificates or CPD points
        val legacyCert = repo.completeTraining("train_cme_101", vetUser)
        assertNull(legacyCert)
        assertEquals(0, repo.cmeProgress.value.totalCpdPoints)
        assertTrue(repo.cmeProgress.value.certificates.isEmpty())

        // Direct client mutations ignored
        repo.addCpdPoints(100, "Spoofed")
        assertEquals(0, repo.cmeProgress.value.totalCpdPoints)

        // Unenrolled completion via authoritative backend fails
        val unenrolledResult = repo.completeTrainingSecure("train_cme_101", vetUser)
        assertTrue(unenrolledResult is BackendResult.Error)

        // Offline / missing trustedCmeBackend returns OfflineError cleanly
        val noBackendRepo = FirestoreTrainingRepository(
            initialTrainings = listOf(approvedCourse),
            initialCmeProgress = CmeProgress(),
            firestoreProvider = { null },
            trustedCmeBackend = null
        )
        val offlineRes = noBackendRepo.completeTrainingSecure("train_cme_101", vetUser)
        assertTrue(offlineRes is BackendResult.Error)
        assertTrue((offlineRes as BackendResult.Error).error is BackendError.OfflineError)
    }

    // =========================================================
    // TASK 3 — Zero Direct-Firestore Training Enrollment Writes
    // =========================================================

    @Test
    fun firestoreTrainingRepository_neverFallsBackToDirectFirestoreEnrollmentWrites() = runTest {
        var firestoreProviderInvoked = false
        val trackingFirestoreProvider: () -> FirebaseFirestore? = {
            firestoreProviderInvoked = true
            null
        }

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(approvedCourse),
            initialEnrolledIds = emptySet(),
            firestoreProvider = trackingFirestoreProvider,
            trustedEnrollmentBackend = null
        )

        // Legacy synchronous enrollInTraining returns false and never triggers direct Firestore writes
        assertFalse(repo.enrollInTraining("train_cme_101", vetUser))
        assertFalse(firestoreProviderInvoked)
        assertEquals(5, repo.getTraining("train_cme_101")?.seatsLeft)

        // enrollInTrainingSecure without TrustedEnrollmentBackend returns OfflineError without invoking Firestore write fallback
        val result = repo.enrollInTrainingSecure("train_cme_101", vetUser)
        assertTrue(result is BackendResult.Error)
        assertTrue((result as BackendResult.Error).error is BackendError.OfflineError)
        assertFalse(
            "enrollInTrainingSecure must NEVER invoke firestoreProvider as a direct-write fallback",
            firestoreProviderInvoked
        )
        assertEquals(5, repo.getTraining("train_cme_101")?.seatsLeft)
        assertFalse(repo.enrolledTrainingIds.value.contains("train_cme_101"))
    }

    @Test
    fun vetoRepository_productionMode_blocksLegacySyncEnrollmentAndCompletion() = runTest(testDispatcher) {
        val mockEnrollBackend = MockTrustedEnrollmentBackend().apply {
            setCapacity("train_cme_101", 10, 15)
        }
        val mockCmeBackend = MockTrustedCmeBackend(currentUserProvider = { vetUser }).apply {
            seedTraining("train_cme_101", approvedCourse.title, approvedCourse.cpdPoints, enrolled = false)
        }
        val firestoreTrainingRepo = FirestoreTrainingRepository(
            initialTrainings = listOf(approvedCourse),
            initialEnrolledIds = emptySet(),
            initialCmeProgress = CmeProgress(),
            firestoreProvider = { null },
            trustedEnrollmentBackend = mockEnrollBackend,
            trustedCmeBackend = mockCmeBackend,
            ioDispatcher = testDispatcher
        )

        val prodRepo = VetoRepository(
            trainingRepository = firestoreTrainingRepo,
            isProductionMode = true,
            repoDispatcher = testDispatcher
        )
        try {
            // Drain VetoRepository init auth-state collector before seeding approved course
            advanceUntilIdle()
            firestoreTrainingRepo.addTraining(approvedCourse)

            // Legacy synchronous shortcuts are blocked in production mode
            assertFalse(prodRepo.enrollInTraining("train_cme_101"))
            assertNull(prodRepo.completeTraining("train_cme_101"))
            prodRepo.toggleBookTraining("train_cme_101")
            assertFalse(prodRepo.enrolledTrainingIds.value.contains("train_cme_101"))

            // Authoritative path succeeds via TrustedEnrollmentBackend
            val enrollRes = prodRepo.enrollInTrainingSecure("train_cme_101", vetUser)
            assertTrue("Expected BackendResult.Success but got $enrollRes", enrollRes is BackendResult.Success)
            assertTrue(prodRepo.enrolledTrainingIds.value.contains("train_cme_101"))

            // Authoritative CME completion succeeds once enrolled
            mockCmeBackend.seedTraining("train_cme_101", approvedCourse.title, approvedCourse.cpdPoints, enrolled = true)
            val cmeRes = prodRepo.completeTrainingSecure("train_cme_101")
            assertTrue("Expected BackendResult.Success for CME completion but got $cmeRes", cmeRes is BackendResult.Success)
            assertEquals(12, prodRepo.cmeProgress.value.totalCpdPoints)
        } finally {
            prodRepo.closeForTesting()
        }
    }
}
