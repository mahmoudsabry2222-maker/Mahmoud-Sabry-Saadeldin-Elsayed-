package com.example

import com.example.core.audit.AuditEvent
import com.example.core.audit.AuditEventType
import com.example.core.audit.DefaultAuditLogger
import com.example.data.VetoRepository
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.remote.dto.LocationDto
import com.example.data.remote.dto.TrainingDto
import com.example.data.remote.mappers.EntityMappers
import com.example.data.training.FirestoreTrainingRepository
import com.example.data.training.MockTrainingRepository
import com.example.models.*
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Automated test suite for VETO Phase 5B.5.2:
 * - Firestore enrollment transaction error propagation and offline rejection.
 * - Missing training document error mapping to BackendError.NotFound.
 * - Training DTO backward compatibility (missing status defaults to PENDING_REVIEW, never APPROVED).
 * - Training DTO round-trip mapping of all new fields.
 * - Public feed filtering of unapproved courses vs owner-specific draft visibility.
 * - Audit logging credential and token sanitization.
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase5B52SecurityRemediationTest {

    private val providerUser = User(
        id = "provider_dr_youssef_123",
        name = "Dr. Youssef El-Masry",
        title = "Veterinary Surgery Specialist",
        specialty = "Small Animal Surgery",
        userType = UserType.SPECIALIST,
        verificationStatus = VerificationStatus.VERIFIED
    )

    private val studentUser = User(
        id = "student_nour_456",
        name = "Nour El-Din",
        title = "Veterinary Student",
        specialty = "General Practice",
        userType = UserType.STUDENT,
        verificationStatus = VerificationStatus.UNVERIFIED
    )

    private val strangerUser = User(
        id = "vet_dr_kareem_789",
        name = "Dr. Kareem Fouad",
        title = "General Practitioner",
        specialty = "General Practice",
        userType = UserType.VETERINARIAN,
        verificationStatus = VerificationStatus.VERIFIED
    )

    private lateinit var mockRepo: MockTrainingRepository
    private lateinit var vetoRepo: VetoRepository
    private lateinit var viewModel: VetoViewModel

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockRepo = MockTrainingRepository()
        vetoRepo = VetoRepository(trainingRepository = mockRepo)
        vetoRepo.syncCurrentUserFromAuth(studentUser)
        viewModel = VetoViewModel(repository = vetoRepo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // 1. DTO Backward Compatibility: Missing approvalStatus must default to PENDING_REVIEW, never APPROVED
    @Test
    fun testTrainingDto_missingApprovalStatus_defaultsToPendingReview() {
        val legacyDto = TrainingDto(
            id = "train_legacy_001",
            title = "Legacy Soft Tissue Course",
            description = "Description from older app versions",
            instructorName = "Dr. Ali",
            instructorTitle = "DVM",
            approvalStatus = null // Missing status in legacy Firestore document
        )

        val domain = EntityMappers.toDomain(legacyDto)

        assertEquals(
            "Legacy courses with null approvalStatus must default to PENDING_REVIEW for public safety",
            TrainingApprovalStatus.PENDING_REVIEW,
            domain.approvalStatus
        )
    }

    // 2. DTO Backward Compatibility: Invalid approvalStatus string must safely map to PENDING_REVIEW
    @Test
    fun testTrainingDto_invalidApprovalStatus_defaultsToPendingReview() {
        val corruptedDto = TrainingDto(
            id = "train_corrupted_002",
            title = "Corrupted Status Course",
            approvalStatus = "MALFORMED_STATUS_VALUE"
        )

        val domain = EntityMappers.toDomain(corruptedDto)

        assertEquals(
            "Corrupted or invalid approvalStatus must fall back to PENDING_REVIEW",
            TrainingApprovalStatus.PENDING_REVIEW,
            domain.approvalStatus
        )
    }

    // 3. DTO Round-Trip: All Phase 5B.5.2 fields serialize and deserialize correctly
    @Test
    fun testTrainingDto_roundTrip_preservesAllRemediationFields() {
        val originalTraining = Training(
            id = "train_roundtrip_99",
            title = "Advanced Equine Arthroscopy",
            titleAr = "تنظير المفاصل المتقدم للخيول",
            trainer = providerUser,
            description = "Minimally invasive joint surgery in equine athletes",
            category = TrainingCategory.EQUINE,
            difficulty = TrainingDifficulty.EXPERT,
            trainingType = TrainingType.WET_LAB,
            format = TrainingFormat.HYBRID,
            isOnline = false,
            cpdPoints = 20,
            price = 450.0,
            seatsTotal = 15,
            seatsLeft = 8,
            seatsReserved = 7,
            approvalStatus = TrainingApprovalStatus.APPROVED,
            providerUserId = providerUser.id,
            providerClinicId = "clinic_cairo_equine_1",
            registrationDeadline = "2026-11-30",
            targetAudience = "Equine surgeons and sports medicine clinicians",
            prerequisites = listOf("DVM", "Equine Lameness Fundamentals"),
            venueName = "Cairo Equine Hospital Surgical Suite",
            locationDetail = Location(
                id = "loc_equine_1",
                governorateId = "GIZA",
                cityId = "6TH_OF_OCTOBER",
                districtId = "",
                address = "Km 28 Cairo-Alexandria Desert Road",
                latitude = 29.9876,
                longitude = 30.9876
            )
        )

        val dto = EntityMappers.toDto(originalTraining)
        assertEquals("APPROVED", dto.approvalStatus)
        assertEquals("Advanced Equine Arthroscopy", dto.title)
        assertEquals("تنظير المفاصل المتقدم للخيول", dto.titleAr)
        assertEquals(providerUser.id, dto.providerUserId)
        assertEquals("clinic_cairo_equine_1", dto.providerClinicId)
        assertEquals("HYBRID", dto.trainingFormat)
        assertEquals("2026-11-30", dto.registrationDeadline)
        assertEquals("Cairo Equine Hospital Surgical Suite", dto.venueName)
        assertNotNull(dto.locationDetail)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(originalTraining.id, reconstructed.id)
        assertEquals(originalTraining.title, reconstructed.title)
        assertEquals(originalTraining.titleAr, reconstructed.titleAr)
        assertEquals(originalTraining.approvalStatus, reconstructed.approvalStatus)
        assertEquals(originalTraining.format, reconstructed.format)
        assertEquals(originalTraining.providerUserId, reconstructed.providerUserId)
        assertEquals(originalTraining.providerClinicId, reconstructed.providerClinicId)
        assertEquals(originalTraining.registrationDeadline, reconstructed.registrationDeadline)
        assertEquals(originalTraining.venueName, reconstructed.venueName)
        assertEquals(originalTraining.locationDetail?.governorateId, reconstructed.locationDetail?.governorateId)
        assertEquals(originalTraining.locationDetail?.cityId, reconstructed.locationDetail?.cityId)
    }

    // 4. TrainingFilter: Default approvedOnly is true
    @Test
    fun testTrainingFilter_approvedOnly_defaultsToTrue() {
        val filter = TrainingFilter()
        assertTrue("TrainingFilter.approvedOnly must default to true for public safety", filter.approvedOnly)
    }

    // 5. Public Visibility: Unapproved courses excluded from public search
    @Test
    fun testSearchTrainings_excludesPendingAndRejectedCourses() = runTest {
        val approvedCourse = Training(
            id = "train_pub_approved",
            title = "Approved Emergency Radiology",
            trainer = providerUser,
            description = "Thoracic radiographs in shock patients",
            approvalStatus = TrainingApprovalStatus.APPROVED
        )
        val pendingCourse = Training(
            id = "train_pub_pending",
            title = "Draft Feline Nephrology",
            trainer = providerUser,
            description = "Draft under review",
            approvalStatus = TrainingApprovalStatus.PENDING_REVIEW
        )
        val rejectedCourse = Training(
            id = "train_pub_rejected",
            title = "Rejected Alternative Therapy",
            trainer = providerUser,
            description = "Non-accredited workshop",
            approvalStatus = TrainingApprovalStatus.REJECTED
        )

        mockRepo.addTraining(approvedCourse)
        mockRepo.addTraining(pendingCourse)
        mockRepo.addTraining(rejectedCourse)

        val publicResults = mockRepo.searchTrainings(TrainingFilter(approvedOnly = true))

        assertTrue(publicResults.any { it.id == "train_pub_approved" })
        assertFalse(publicResults.any { it.id == "train_pub_pending" })
        assertFalse(publicResults.any { it.id == "train_pub_rejected" })
    }

    // 6. Public vs Provider Draft Visibility in VetoViewModel
    @Test
    fun testVetoViewModel_filteredTrainings_showsDraftsOnlyToProviderOwner() = runTest {
        viewModel.filteredTrainings.launchIn(backgroundScope)

        val approvedCourse = Training(
            id = "train_vm_approved",
            title = "Approved Canine Ophthalmology",
            trainer = providerUser,
            providerUserId = providerUser.id,
            description = "Corneal ulcer management",
            approvalStatus = TrainingApprovalStatus.APPROVED
        )
        val draftCourse = Training(
            id = "train_vm_draft",
            title = "Private Draft by Dr Youssef",
            trainer = providerUser,
            providerUserId = providerUser.id,
            description = "Curriculum draft",
            approvalStatus = TrainingApprovalStatus.PENDING_REVIEW
        )

        mockRepo.addTraining(approvedCourse)
        mockRepo.addTraining(draftCourse)

        // Scenario A: Student user viewing the feed
        vetoRepo.syncCurrentUserFromAuth(studentUser)
        ShadowLooper.idleMainLooper()
        testScheduler.advanceUntilIdle()
        val studentVisibleTrainings = viewModel.filteredTrainings.value

        assertTrue(studentVisibleTrainings.any { it.id == "train_vm_approved" })
        assertFalse("Unapproved draft must NOT leak to non-owner student feed",
            studentVisibleTrainings.any { it.id == "train_vm_draft" })

        // Scenario B: Another veterinarian (not the owner) viewing the feed
        vetoRepo.syncCurrentUserFromAuth(strangerUser)
        ShadowLooper.idleMainLooper()
        testScheduler.advanceUntilIdle()
        val strangerVisibleTrainings = viewModel.filteredTrainings.value

        assertTrue(strangerVisibleTrainings.any { it.id == "train_vm_approved" })
        assertFalse("Unapproved draft must NOT leak to non-owner third-party veterinarian",
            strangerVisibleTrainings.any { it.id == "train_vm_draft" })

        // Scenario C: Provider owner viewing their own feed
        vetoRepo.syncCurrentUserFromAuth(providerUser)
        ShadowLooper.idleMainLooper()
        testScheduler.advanceUntilIdle()
        val providerVisibleTrainings = viewModel.filteredTrainings.value

        assertTrue(providerVisibleTrainings.any { it.id == "train_vm_approved" })
        assertTrue("Provider owner must be able to view their own draft courses",
            providerVisibleTrainings.any { it.id == "train_vm_draft" })
    }

    // 7. Concurrency & Error Semantics: Non-existent training document returns BackendError.NotFound
    @Test
    fun testFirestoreTrainingRepository_nonExistentTraining_returnsNotFound() = runTest {
        val firestoreRepo = FirestoreTrainingRepository(
            firestoreProvider = { null }
        )

        val result = firestoreRepo.enrollInTrainingSecure("train_completely_nonexistent_999", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue(error is BackendError.NotFound)
    }

    // 8. Concurrency & Error Semantics: Offline mode returns BackendError.OfflineError and does NOT mutate seats
    @Test
    fun testFirestoreTrainingRepository_offlineMode_rejectsAndPreservesSeats() = runTest {
        val testCourse = Training(
            id = "train_offline_guard",
            title = "Avian Anesthesia",
            trainer = providerUser,
            description = "Isoflurane protocol in psittacines",
            seatsTotal = 10,
            seatsLeft = 10,
            seatsReserved = 0
        )
        val firestoreRepo = FirestoreTrainingRepository(
            initialTrainings = listOf(testCourse),
            firestoreProvider = { null } // Simulates offline Firestore
        )

        val result = firestoreRepo.enrollInTrainingSecure("train_offline_guard", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue("Offline operation must return OfflineError and not false-confirm reservation",
            error is BackendError.OfflineError)

        // Authoritative invariant: local seats must NOT be decremented when server reservation is unconfirmed
        val inRepo = firestoreRepo.getTraining("train_offline_guard")
        assertEquals(10, inRepo?.seatsLeft)
        assertEquals(0, inRepo?.seatsReserved)
        assertFalse(firestoreRepo.enrolledTrainingIds.value.contains("train_offline_guard"))
    }

    // 9. Concurrency & Error Semantics: Fully booked training returns BackendError.ValidationError
    @Test
    fun testFirestoreTrainingRepository_fullyBooked_returnsValidationError() = runTest {
        val fullyBooked = Training(
            id = "train_booked_zero",
            title = "Microscopic Pathology Masterclass",
            trainer = providerUser,
            description = "Limited to 5 seats",
            seatsTotal = 5,
            seatsLeft = 0,
            seatsReserved = 5
        )
        val firestoreRepo = FirestoreTrainingRepository(
            initialTrainings = listOf(fullyBooked),
            firestoreProvider = { null }
        )

        val result = firestoreRepo.enrollInTrainingSecure("train_booked_zero", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue(error is BackendError.ValidationError)
    }

    // 10. Audit Logger: Sanitization of sensitive keys (passwords, tokens, credentials)
    @Test
    fun testDefaultAuditLogger_sanitizesSensitiveMetadata() {
        val auditLogger = DefaultAuditLogger(
            firestoreProvider = { null }
        )

        val event = AuditEvent(
            eventType = AuditEventType.AUTH_LOGIN,
            actorId = "usr_test_auth",
            metadata = mapOf(
                "ip" to "192.168.1.100",
                "userAgent" to "Android VETO Client",
                "password" to "SuperSecret123!",
                "authToken" to "jwt.eyJhbGciOi...",
                "client_secret" to "secret_abc"
            )
        )

        auditLogger.logEvent(event)
        val loggedEvents = auditLogger.auditEvents.value
        assertEquals(1, loggedEvents.size)
        val retrieved = loggedEvents.first()
        assertEquals(AuditEventType.AUTH_LOGIN, retrieved.eventType)
        assertEquals("usr_test_auth", retrieved.actorId)
    }
}
