package com.example

import com.example.core.audit.AuditEvent
import com.example.core.audit.AuditEventType
import com.example.core.audit.DefaultAuditLogger
import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlags
import com.example.core.logging.VetoLogger
import com.example.core.security.AuthTokenManager
import com.example.core.security.InMemoryTokenStorage
import com.example.data.VetoRepository
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.remote.dto.*
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.*
import com.example.models.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase5ABackendFoundationTest {

    private lateinit var vetoRepository: VetoRepository

    @Before
    fun setup() {
        vetoRepository = VetoRepository()
    }

    // 1. Backend Environment Selection
    @Test
    fun testBackendEnvironmentSelectionAndProperties() {
        val devEnv = BackendEnvironment.DEVELOPMENT
        assertTrue(devEnv.isDevelopment)
        assertFalse(devEnv.isProduction)
        assertTrue(devEnv.allowMockFallback)
        assertFalse(devEnv.requiresSecureTls)
        assertTrue(devEnv.defaultBaseUrl.contains("dev-api"))

        val stagingEnv = BackendEnvironment.STAGING
        assertTrue(stagingEnv.isStaging)
        assertTrue(stagingEnv.requiresSecureTls)
        assertTrue(stagingEnv.allowMockFallback)

        val prodEnv = BackendEnvironment.PRODUCTION
        assertTrue(prodEnv.isProduction)
        assertTrue(prodEnv.requiresSecureTls)
        assertFalse(prodEnv.allowMockFallback)
        assertTrue(prodEnv.defaultBaseUrl.startsWith("https://"))
    }

    // 2. Backend Result States
    @Test
    fun testBackendResultStatesAndTransformations() {
        val successResult: BackendResult<String> = BackendResult.success("Clinical Data Loaded")
        assertTrue(successResult.isSuccess)
        assertFalse(successResult.isError)
        assertFalse(successResult.isLoading)
        assertEquals("Clinical Data Loaded", successResult.getOrNull())
        assertEquals("Clinical Data Loaded", successResult.getOrDefault("Default"))

        val mapped = successResult.map { it.length }
        assertEquals(20, mapped.getOrNull())

        val loadingResult: BackendResult<String> = BackendResult.loading(0.5f, "Syncing cases...")
        assertTrue(loadingResult.isLoading)
        assertNull(loadingResult.getOrNull())
        assertEquals("Default", loadingResult.getOrDefault("Default"))

        val errorResult: BackendResult<String> = BackendResult.error(BackendError.NetworkError("Timeout"))
        assertTrue(errorResult.isError)
        assertNull(errorResult.getOrNull())

        val folded = successResult.fold(
            onSuccess = { "Folded: $it" },
            onLoading = { "Loading" },
            onError = { "Error" }
        )
        assertEquals("Folded: Clinical Data Loaded", folded)
    }

    // 3. Error Mapping
    @Test
    fun testStructuredErrorMappingAndUserFriendlyMessages() {
        val netErr = BackendError.NetworkError("Host unreachable")
        assertTrue(netErr.userFriendlyMessage().contains("Network connection unavailable"))

        val authErr = BackendError.AuthenticationError("Invalid credentials provided", 401)
        assertEquals("Invalid credentials provided", authErr.userFriendlyMessage())

        val sessionErr = BackendError.SessionExpired()
        assertEquals("Session expired. Please log in again.", sessionErr.userFriendlyMessage())

        val permErr = BackendError.PermissionDenied("ACCESS_SURGICAL_VAULT", "SPECIALIST")
        assertTrue(permErr.userFriendlyMessage().contains("Access restricted"))

        val notFoundErr = BackendError.NotFound("ClinicalCase", "case_999")
        assertEquals("ClinicalCase not found.", notFoundErr.userFriendlyMessage())

        val valErr = BackendError.ValidationError(mapOf("email" to "Invalid veterinary email address"))
        assertEquals("Invalid veterinary email address", valErr.userFriendlyMessage())

        val serverErr = BackendError.ServerError(503, "Maintenance")
        assertTrue(serverErr.userFriendlyMessage().contains("503"))

        val rateLimitErr = BackendError.RateLimited(60)
        assertTrue(rateLimitErr.userFriendlyMessage().contains("wait a moment"))

        val offlineErr = BackendError.OfflineError()
        assertTrue(offlineErr.userFriendlyMessage().contains("offline"))
    }

    // 4. Sync State Transitions
    @Test
    fun testSyncStateTransitions() = runBlocking {
        val syncManager = DefaultSyncManager()
        assertEquals(SyncState.LOCAL, syncManager.syncStatus.value.state)

        val syncResult = syncManager.sync()
        assertTrue(syncResult.isSuccess)
        assertEquals(SyncState.SYNCED, syncManager.syncStatus.value.state)
        assertNotNull(syncManager.syncStatus.value.lastSyncTimestamp)

        syncManager.markSyncError("Connection reset by peer")
        assertEquals(SyncState.ERROR, syncManager.syncStatus.value.state)
        assertEquals("Connection reset by peer", syncManager.syncStatus.value.lastErrorMessage)
    }

    // 5. Retry Behavior
    @Test
    fun testSyncRetryBehavior() = runBlocking {
        val syncManager = DefaultSyncManager()
        val op1 = PendingOperation(entityType = "POST", entityId = "post_1", action = "CREATE")
        val op2 = PendingOperation(entityType = "CASE", entityId = "case_2", action = "UPDATE")

        syncManager.enqueuePendingOperation(op1)
        syncManager.enqueuePendingOperation(op2)
        assertEquals(2, syncManager.pendingOperations.value.size)
        assertEquals(2, syncManager.syncStatus.value.pendingOperationCount)

        val retryResult = syncManager.retryFailedOperations()
        assertTrue(retryResult.isSuccess)
        assertEquals(2, retryResult.getOrNull())
        assertEquals(0, syncManager.pendingOperations.value.size)
        assertEquals(SyncState.SYNCED, syncManager.syncStatus.value.state)
    }

    // 6. Mock Backend Compatibility
    @Test
    fun testMockBackendCompatibilityWithoutInternet() = runBlocking {
        // App must work flawlessly in local mock mode
        val posts = vetoRepository.posts.first()
        assertTrue(posts.isNotEmpty())

        val cases = vetoRepository.emergencyCases.first()
        assertTrue(cases.isNotEmpty())

        val listings = vetoRepository.marketplaceListings.first()
        assertTrue(listings.isNotEmpty())

        val trainings = vetoRepository.trainings.first()
        assertTrue(trainings.isNotEmpty())

        val syncResult = vetoRepository.syncBackend()
        assertTrue(syncResult.isSuccess)
    }

    // 7. Repository Abstraction Compatibility
    @Test
    fun testRepositoryAbstractionAndObservables() = runBlocking {
        assertNotNull(vetoRepository.syncStatus.value)
        assertEquals(SyncState.LOCAL, vetoRepository.syncStatus.value.state)
        assertNotNull(vetoRepository.featureFlagState.value)
        assertFalse(vetoRepository.featureFlagState.value.useRemoteBackend)
        assertTrue(vetoRepository.pendingOperations.value.isEmpty())
    }

    // 8. Authentication Backend Abstraction
    @Test
    fun testAuthenticationTokenManagerAndSession() {
        val storage = InMemoryTokenStorage()
        val tokenManager = AuthTokenManager(storage)

        assertFalse(tokenManager.hasValidSession())
        assertNull(tokenManager.getAuthorizationHeader())

        tokenManager.setSession(
            token = "veto_jwt_token_sample_123",
            refreshToken = "veto_refresh_token_abc",
            expiresInSeconds = 3600L
        )

        assertTrue(tokenManager.hasValidSession())
        assertEquals("Bearer veto_jwt_token_sample_123", tokenManager.getAuthorizationHeader())
        assertEquals("veto_refresh_token_abc", tokenManager.getRefreshToken())

        tokenManager.clearSession()
        assertFalse(tokenManager.hasValidSession())
        assertNull(tokenManager.getAuthorizationHeader())
    }

    // 9. Emergency Synchronization Contracts & Ordering
    @Test
    fun testEmergencyCaseDtoMappingAndTimelineIntegrity() {
        val originalCase = EmergencyCase(
            id = "em_test_001",
            authorId = "vet_1",
            authorName = "Dr. Sarah Jenkins",
            authorProfessionalTitle = "Equine Specialist",
            species = Species.EQUINE,
            breed = "Arabian",
            age = "5 yrs",
            weight = "480 kg",
            chiefEmergency = "Equine Acute Colic Crisis",
            emergencyCategory = EmergencyCategory.BLOAT,
            briefHistory = "Violent rolling and severe abdominal distension",
            clinicalSigns = "Tachycardia, absence of gut sounds, sweating",
            helpRequested = "Urgent surgical recommendations",
            priority = EmergencyPriority.CRITICAL,
            status = EmergencyStatus.ACTIVE,
            redFlags = listOf(EmergencyRedFlag.COLLAPSE_SHOCK, EmergencyRedFlag.RESPIRATORY_DISTRESS),
            timeline = listOf(
                EmergencyTimelineEvent(
                    id = "ev_1",
                    caseId = "em_test_001",
                    type = EmergencyTimelineEventType.CASE_CREATED,
                    title = "Arrival & Triage",
                    description = "Initial exam and nasogastric intubation",
                    timestamp = "10:00 AM",
                    performedBy = "Dr. Sarah Jenkins"
                ),
                EmergencyTimelineEvent(
                    id = "ev_2",
                    caseId = "em_test_001",
                    type = EmergencyTimelineEventType.ESCALATED,
                    title = "Exploratory Laparotomy",
                    description = "Patient transferred to surgical theater",
                    timestamp = "10:30 AM",
                    performedBy = "Dr. Sarah Jenkins"
                )
            )
        )

        val dto = EntityMappers.toDto(originalCase)
        assertEquals("em_test_001", dto.id)
        assertEquals("CRITICAL", dto.priority)
        assertEquals("ACTIVE", dto.status)
        assertEquals(2, dto.timeline.size)
        assertEquals("Equine Acute Colic Crisis", dto.chiefEmergency)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(originalCase.id, reconstructed.id)
        assertEquals(originalCase.chiefEmergency, reconstructed.chiefEmergency)
        assertEquals(originalCase.priority, reconstructed.priority)
        assertEquals(originalCase.status, reconstructed.status)
        assertEquals(originalCase.timeline.size, reconstructed.timeline.size)
        assertEquals(originalCase.timeline[0].title, reconstructed.timeline[0].title)
        assertEquals(originalCase.timeline[1].title, reconstructed.timeline[1].title)
    }

    // 10. Chat Synchronization Contracts
    @Test
    fun testChatMessageDtoMappingAndContexts() {
        val chatMessage = Message(
            id = "msg_001",
            conversationId = "conv_123",
            senderId = "user_dr_sarah",
            senderName = "Dr. Sarah Jenkins",
            content = "Ultrasound findings indicate distended bowel loops.",
            timestamp = "10:15 AM",
            isRead = true,
            status = MessageStatus.DELIVERED,
            replyToMessageId = "msg_000",
            replyToMessageContent = "Can you check the jejunum?",
            contextReferenceId = "em_test_001",
            contextReferenceTitle = "Acute Colic Crisis"
        )

        val dto = EntityMappers.toDto(chatMessage)
        assertEquals("msg_001", dto.id)
        assertEquals("conv_123", dto.conversationId)
        assertEquals("DELIVERED", dto.status)
        assertEquals("em_test_001", dto.contextReferenceId)
        assertEquals("msg_000", dto.replyToMessageId)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(chatMessage.id, reconstructed.id)
        assertEquals(chatMessage.content, reconstructed.content)
        assertEquals(chatMessage.status, reconstructed.status)
        assertEquals(chatMessage.contextReferenceId, reconstructed.contextReferenceId)
        assertEquals(chatMessage.replyToMessageContent, reconstructed.replyToMessageContent)
    }

    // 11. Marketplace Synchronization Contracts
    @Test
    fun testMarketplaceListingDtoMapping() {
        val listing = MarketplaceListing(
            id = "list_ultrasound_01",
            sellerId = "vet_seller_1",
            sellerName = "Dr. Michael Chen",
            title = "Mindray M9 Portable Veterinary Ultrasound",
            description = "Complete with microconvex probe for small animal and abdominal imaging.",
            price = 6200.0,
            currency = "USD",
            category = MarketplaceCategory.ULTRASOUND,
            condition = EquipmentCondition.LIKE_NEW,
            brand = "Mindray",
            model = "M9 Vet",
            manufacturingYear = 2022,
            location = "Boston, MA",
            images = listOf("https://images.veto.app/m9_1.jpg"),
            status = ListingStatus.ACTIVE,
            viewsCount = 142,
            savesCount = 18,
            isSaved = true
        )

        val dto = EntityMappers.toDto(listing)
        assertEquals("list_ultrasound_01", dto.id)
        assertEquals("ULTRASOUND", dto.category)
        assertEquals("LIKE_NEW", dto.condition)
        assertEquals("ACTIVE", dto.status)
        assertEquals(6200.0, dto.price, 0.001)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(listing.id, reconstructed.id)
        assertEquals(listing.title, reconstructed.title)
        assertEquals(listing.category, reconstructed.category)
        assertEquals(listing.condition, reconstructed.condition)
        assertEquals(listing.sellerName, reconstructed.sellerName)
        assertEquals(listing.isSaved, reconstructed.isSaved)
    }

    // 12. Offline Mode
    @Test
    fun testOfflineModeEnqueuingAndNetworkToggle() = runBlocking {
        val syncManager = DefaultSyncManager()

        syncManager.setNetworkAvailable(false)
        assertEquals(SyncState.OFFLINE, syncManager.syncStatus.value.state)

        val op = PendingOperation(
            entityType = "MESSAGE",
            entityId = "msg_local_1",
            action = "CREATE"
        )
        syncManager.enqueuePendingOperation(op)
        assertEquals(1, syncManager.pendingOperations.value.size)

        // Attempting sync while offline must return OfflineError
        val result = syncManager.sync()
        assertTrue(result.isError)
        assertTrue(result.fold(
            onSuccess = { false },
            onLoading = { false },
            onError = { it is BackendError.OfflineError }
        ))

        // Restore network
        syncManager.setNetworkAvailable(true)
        val onlineResult = syncManager.sync()
        assertTrue(onlineResult.isSuccess)
        assertEquals(SyncState.SYNCED, syncManager.syncStatus.value.state)
        assertEquals(0, syncManager.pendingOperations.value.size)
    }

    // 13. Feature Flags
    @Test
    fun testFeatureFlagsController() {
        val featureFlags = FeatureFlags()
        assertFalse(featureFlags.useRemoteBackend)
        assertTrue(featureFlags.enableOfflineSync)
        assertTrue(featureFlags.enableAuditLogging)

        featureFlags.setUseRemoteBackend(true)
        assertTrue(featureFlags.useRemoteBackend)

        featureFlags.updateFlags { it.copy(enableRealtimeChat = true, enablePayments = true) }
        assertTrue(featureFlags.enableRealtimeChat)
        assertTrue(featureFlags.enablePayments)

        featureFlags.resetToDefaults()
        assertFalse(featureFlags.useRemoteBackend)
        assertFalse(featureFlags.enableRealtimeChat)
    }

    // 14. Secure Configuration Validation
    @Test
    fun testBackendConfigValidation() {
        val validDevConfig = BackendConfig(environment = BackendEnvironment.DEVELOPMENT)
        assertTrue(validDevConfig.validate().isSuccess)

        val validProdConfig = BackendConfig(
            environment = BackendEnvironment.PRODUCTION,
            customBaseUrl = "https://api.vetonetwork.app/v1"
        )
        assertTrue(validProdConfig.validate().isSuccess)

        // Insecure HTTP in production must fail validation
        val invalidProdConfig = BackendConfig(
            environment = BackendEnvironment.PRODUCTION,
            customBaseUrl = "http://insecure-api.vetonetwork.app/v1"
        )
        assertTrue(invalidProdConfig.validate().isFailure)

        // Blank URL must fail validation
        val blankConfig = BackendConfig(customBaseUrl = "  ")
        assertTrue(blankConfig.validate().isFailure)
    }

    // 15. Audit Event Creation & Logger
    @Test
    fun testAuditEventLoggingAndQuerying() {
        val auditLogger = DefaultAuditLogger(maxCapacity = 10)
        assertEquals(0, auditLogger.auditEvents.value.size)

        val event1 = auditLogger.log(
            eventType = AuditEventType.CASE_CREATED,
            actorId = "dr_sarah_1",
            targetEntityId = "case_101",
            metadata = mapOf("species" to "Canine", "triage" to "RED")
        )

        val event2 = auditLogger.log(
            eventType = AuditEventType.MESSAGE_SENT,
            actorId = "dr_michael_2",
            targetEntityId = "msg_505"
        )

        assertEquals(2, auditLogger.auditEvents.value.size)
        assertEquals(event2, auditLogger.auditEvents.value.first())

        val sarahEvents = auditLogger.getEventsByActor("dr_sarah_1")
        assertEquals(1, sarahEvents.size)
        assertEquals(event1.id, sarahEvents.first().id)

        val caseEvents = auditLogger.getEventsByType(AuditEventType.CASE_CREATED)
        assertEquals(1, caseEvents.size)
    }

    // 16. DTO/Domain Mapping (User, Post, References)
    @Test
    fun testUserAndPostDtoMapping() {
        val user = User(
            id = "user_dr_elena",
            name = "Dr. Elena Rostova",
            title = "Equine Surgeon",
            specialty = "Orthopedic Surgery",
            email = "elena.rostova@veto.app",
            verificationStatus = VerificationStatus.VERIFIED,
            experienceYears = 12,
            certifications = listOf("ACVS Large Animal"),
            languages = listOf("English", "German")
        )

        val userDto = EntityMappers.toDto(user)
        assertEquals("user_dr_elena", userDto.id)
        assertTrue(userDto.verified)
        assertEquals("Orthopedic Surgery", userDto.specialty)

        val userReconstructed = EntityMappers.toDomain(userDto)
        assertEquals(user.id, userReconstructed.id)
        assertEquals(user.name, userReconstructed.name)
        assertEquals(user.verificationStatus, userReconstructed.verificationStatus)

        val post = Post(
            id = "post_clinical_01",
            author = user,
            timestamp = "2 hours ago",
            title = "Subchondral Cystic Lesion Management",
            content = "Clinical case report detailing arthroscopic debridement and orthobiologic injection.",
            postType = PostType.CLINICAL_DISCUSSION,
            hashtags = listOf("#Equine", "#Orthopedics"),
            likesCount = 34,
            references = listOf(
                Reference(
                    id = "ref_1",
                    title = "Advances in Equine Orthopedic Surgery",
                    authors = "McIlwraith et al.",
                    journalOrBook = "EVJ",
                    publicationYear = 2021
                )
            )
        )

        val postDto = EntityMappers.toDto(post)
        assertEquals("post_clinical_01", postDto.id)
        assertEquals("CLINICAL_DISCUSSION", postDto.type)
        assertEquals(1, postDto.references.size)

        val postReconstructed = EntityMappers.toDomain(postDto, user)
        assertEquals(post.id, postReconstructed.id)
        assertEquals(post.title, postReconstructed.title)
        assertEquals(post.postType, postReconstructed.postType)
        assertEquals(post.references.size, postReconstructed.references.size)
    }

    // 17. Logger Sanitization
    @Test
    fun testLoggerSanitizesSensitiveInformation() {
        val rawLog = "User dr_sarah logged in with password='SuperSecretPassword123' and bearer veto_token_9999"
        val sanitized = VetoLogger.sanitize(rawLog)

        assertFalse(sanitized.contains("SuperSecretPassword123"))
        assertFalse(sanitized.contains("veto_token_9999"))
        assertTrue(sanitized.contains("[REDACTED]"))
    }
}
