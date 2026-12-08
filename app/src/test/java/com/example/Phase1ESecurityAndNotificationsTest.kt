package com.example

import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlagState
import com.example.core.backend.FeatureFlags
import com.example.data.VetoRepository
import com.example.data.VetoRepositoryFactory
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.CmeProgressUpdateRequest
import com.example.data.backend.HttpCallableCmeBackend
import com.example.data.backend.HttpCallableNotificationBackend
import com.example.data.backend.MockTrustedNotificationBackend
import com.example.data.cases.MockClinicalCaseRepository
import com.example.data.chat.MockChatRepository
import com.example.data.notification.FirestoreNotificationRepository
import com.example.data.remote.dto.NotificationDto
import com.example.data.remote.mappers.EntityMappers
import com.example.data.training.FirestoreTrainingRepository
import com.example.models.*
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase1ESecurityAndNotificationsTest {

    private val testDispatcher = StandardTestDispatcher()

    private val caseAuthor = User(
        id = "author_vet_1",
        name = "Dr. Karim Mansour",
        email = "karim@veto.eg",
        title = "Feline Specialist",
        userType = UserType.VETERINARIAN,
        verificationStatus = VerificationStatus.VERIFIED
    )

    private val peerVet = User(
        id = "peer_vet_2",
        name = "Dr. Salma Nabil",
        email = "salma@veto.eg",
        title = "Veterinary Surgeon",
        userType = UserType.VETERINARIAN,
        verificationStatus = VerificationStatus.VERIFIED
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // =========================================================
    // TASK 1 — CME Notification Schema & Mapper Alignment
    // =========================================================

    @Test
    fun notificationDto_mapsCompleteTrainingCoursePayloadCleanly() {
        val dto = NotificationDto(
            id = "notif_cme_123",
            userId = "vet_1",
            type = "CME_CERTIFICATE",
            title = "CME Certificate Issued",
            message = "Earned +12 CPD credits for Thoracic POCUS Stabilization.",
            relatedEntityId = "cert_train_cme_101_vet_1",
            timestamp = "Just now",
            isRead = false,
            createdAtEpochMs = 1764187200000L,
            createdAtMillis = 1764187200000L
        )

        val domain = EntityMappers.toDomain(dto)
        assertEquals("notif_cme_123", domain.id)
        assertEquals("CME Certificate Issued", domain.title)
        assertEquals("Earned +12 CPD credits for Thoracic POCUS Stabilization.", domain.message)
        assertEquals("Just now", domain.timestamp)
        assertEquals(NotificationType.CME_CERTIFICATE, domain.type)
        assertEquals("cert_train_cme_101_vet_1", domain.referenceId)
        assertFalse(domain.isRead)
        assertEquals(1764187200000L, dto.resolvedCreatedAtEpochMs())
    }

    @Test
    fun notificationDto_mapsLegacyCmeEarnedAndFallbackEpochMillis() {
        val dto = NotificationDto(
            id = "notif_cme_legacy",
            userId = "vet_1",
            type = "CME_EARNED",
            title = "CME Awarded",
            message = "Earned +5 CPD credits.",
            relatedEntityId = "cert_case_1_vet_1",
            createdAtEpochMs = 0L,
            createdAtMillis = 1700000000000L
        )

        val domain = EntityMappers.toDomain(dto)
        assertEquals(NotificationType.CME_CERTIFICATE, domain.type)
        assertEquals("cert_case_1_vet_1", domain.referenceId)
        assertEquals(1700000000000L, dto.resolvedCreatedAtEpochMs())
    }

    // =========================================================
    // TASK 2 — Production CME Backend Wiring (Factory & createProduction)
    // =========================================================

    @Test
    fun productionFactoryPaths_alwaysInjectHttpCallableCmeBackend_neverNullOrMock() = runTest {
        val factoryRepo = VetoRepositoryFactory.create(
            backendConfig = BackendConfig(environment = BackendEnvironment.PRODUCTION),
            featureFlags = FeatureFlags(initialState = FeatureFlagState(useRemoteBackend = true)),
            useFirestore = true
        )
        val directProdRepo = VetoRepository.createProduction(
            backendConfig = BackendConfig(environment = BackendEnvironment.PRODUCTION),
            featureFlags = FeatureFlags(initialState = FeatureFlagState(useRemoteBackend = true))
        )

        listOf(factoryRepo, directProdRepo).forEach { repo ->
            assertTrue(repo.isProductionMode)
            assertTrue(repo.trainingRepository is FirestoreTrainingRepository)
            assertTrue(repo.notificationRepository is FirestoreNotificationRepository)
            assertTrue(repo.trustedNotificationBackend is HttpCallableNotificationBackend)

            // When unauthenticated in production mode, CME calls fail with AuthenticationError
            // (proving HttpCallableCmeBackend IS injected and active, never missing/OfflineError or Mock).
            val cmeRes = repo.completeTrainingSecure("train_cme_101")
            assertTrue("Expected BackendResult.Error but got $cmeRes", cmeRes is BackendResult.Error)
            val err = (cmeRes as BackendResult.Error).error
            assertFalse(
                "Production CME must never fail with OfflineError due to missing backend injection",
                err is BackendError.OfflineError
            )
            assertTrue(
                "Expected AuthenticationError from HttpCallableCmeBackend, got $err",
                err is BackendError.AuthenticationError
            )

            val progRes = repo.updateCmeProgressSecure(CmeProgressUpdateRequest.UpdateAnnualGoal(40))
            assertTrue(progRes is BackendResult.Error)
            val progErr = (progRes as BackendResult.Error).error
            assertFalse(progErr is BackendError.OfflineError)
            assertTrue(progErr is BackendError.AuthenticationError)
        }
    }

    // =========================================================
    // TASK 3 — Zero Direct Client /notifications Writes
    // =========================================================

    @Test
    fun firestoreNotificationRepository_neverWritesDirectlyToFirestoreNotifications() {
        var firestoreInvoked = false
        val trackingFirestoreProvider: () -> FirebaseFirestore? = {
            firestoreInvoked = true
            null
        }
        val repo = FirestoreNotificationRepository(
            initialNotifications = emptyList(),
            firestoreProvider = trackingFirestoreProvider,
            ioDispatcher = testDispatcher
        )

        repo.addNotification(
            VetoNotification(
                id = "notif_forged_1",
                title = "Injected",
                message = "Should be blocked",
                timestamp = "Just now",
                type = NotificationType.SYSTEM
            ),
            targetUserId = "victim_uid"
        )

        assertFalse(
            "FirestoreNotificationRepository.addNotification must NEVER invoke Firestore client writes",
            firestoreInvoked
        )
        assertTrue(repo.notifications.value.isEmpty())
    }

    @Test
    fun sendCaseDiscussionMessage_inProductionUsesTrustedBackendInsteadOfDirectFirestoreNotificationWrite() = runTest {
        val sampleCase = ClinicalCase(
            id = "case_disc_1",
            title = "Canine GDV Emergency",
            author = caseAuthor,
            timestamp = "Today",
            species = Species.CANINE,
            breed = "Great Dane",
            age = "6y",
            sex = "M",
            chiefComplaint = "Acute abdominal distension",
            medicalHistory = "Non-productive retching",
            physicalExamination = "Tachycardia",
            laboratoryResults = "Lactate 6.5 mmol/L",
            treatmentApproach = "Immediate decompression",
            discussionQuestion = "Best pressor post-op?",
            discussionAccessMode = DiscussionAccessMode.OPEN
        )

        var firestoreWriteInvoked = false
        val firestoreNotifRepo = FirestoreNotificationRepository(
            initialNotifications = emptyList(),
            firestoreProvider = {
                firestoreWriteInvoked = true
                null
            },
            ioDispatcher = testDispatcher
        )
        val mockNotificationBackend = MockTrustedNotificationBackend()
        val mockCasesRepo = MockClinicalCaseRepository(initialCases = listOf(sampleCase))
        val mockChatRepo = MockChatRepository()

        val repo = VetoRepository(
            clinicalCaseRepository = mockCasesRepo,
            chatRepository = mockChatRepo,
            notificationRepository = firestoreNotifRepo,
            trustedNotificationBackend = mockNotificationBackend,
            isProductionMode = true
        )
        repo.syncCurrentUserFromAuth(peerVet)

        val conv = repo.openCaseDiscussionChat(sampleCase).getOrThrow()
        val msgResult = repo.sendCaseDiscussionMessage(
            caseId = sampleCase.id,
            chatId = conv.id,
            text = "Recommend monitoring lactate clearance every 4 hours."
        )
        assertTrue(msgResult.isSuccess)
        runBlocking(Dispatchers.Default) {
            withTimeout(2_000L) {
                while (mockNotificationBackend.dispatchedEvents.isEmpty()) {
                    delay(20L)
                }
            }
        }

        assertFalse(
            "Production sendCaseDiscussionMessage must never attempt direct Firestore /notifications writes",
            firestoreWriteInvoked
        )
        assertEquals(1, mockNotificationBackend.dispatchedEvents.size)
        assertEquals(sampleCase.id, mockNotificationBackend.dispatchedEvents.first().first)
        assertEquals(conv.id, mockNotificationBackend.dispatchedEvents.first().second)
    }

    @Test
    fun httpCallableNotificationBackend_resolvesProductionUrlAndParsesOutcome() = runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val json = """
                    {
                      "result": {
                        "success": true,
                        "deliveredCount": 1,
                        "recipientIds": ["author_vet_1"]
                      }
                    }
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val releaseUnconfigured = HttpCallableNotificationBackend(isDebugProvider = { false })
        assertNull(releaseUnconfigured.resolveEndpointUrl())
        val unconfiguredRes = releaseUnconfigured.notifyCaseDiscussionMessage("c1", "chat1", "hello")
        assertTrue(unconfiguredRes is BackendResult.Error)
        assertEquals(503, ((unconfiguredRes as BackendResult.Error).error as BackendError.ServerError).statusCode)

        val configured = HttpCallableNotificationBackend(
            customEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/notifyCaseDiscussionMessage",
            client = client,
            tokenProvider = { "valid_id_token" },
            appCheckTokenProvider = { "valid_app_check_token" },
            isDebugProvider = { false }
        )
        val okRes = configured.notifyCaseDiscussionMessage("case_1", "chat_1", "Update preview", "msg_1")
        assertTrue(okRes is BackendResult.Success)
        val outcome = (okRes as BackendResult.Success).data
        assertEquals(1, outcome.deliveredCount)
        assertEquals(listOf("author_vet_1"), outcome.recipientIds)
    }
}
