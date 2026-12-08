package com.example

import com.example.core.audit.AuditEventType
import com.example.core.location.EgyptLocationDataset
import com.example.core.location.GeoUtils
import com.example.core.validation.TrainingRegistrationValidator
import com.example.data.VetoRepository
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.training.FirestoreTrainingRepository
import com.example.data.training.MockTrainingRepository
import com.example.models.*
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * Automated test suite for VETO Phase 5B.5:
 * - Training Registration Form Validation (Bilingual titles, seat capacity > 0, price >= 0)
 * - Cascading Location Hierarchy (Gov change resets city/district)
 * - Online Course Location Independence (Online discoverable without coordinates; radius filter never excludes online)
 * - Missing Coordinate Safety (No crash or fabricated distance on null coordinates)
 * - Haversine Distance Engine in Training Discovery
 * - Concurrency & Overbooking Integrity (Duplicate enrollment prevented, 0 seatsLeft rejected)
 * - Review & Approval Workflow (Unauthorized student blocked, verified specialist approved)
 * - MockTrainingRepository & FirestoreTrainingRepository implementation
 * - VetoRepository audit logging & VetoViewModel registration and enrollment state
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase5B5TrainingRegistrationDiscoveryTest {

    private lateinit var mockTrainingRepository: MockTrainingRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    private val instructorUser = User(
        id = "trainer_dr_tarek_456",
        name = "Dr. Tarek Hegazy",
        title = "Veterinary Orthopedic Specialist",
        specialty = "Orthopedic Surgery",
        userType = UserType.SPECIALIST,
        verificationStatus = VerificationStatus.VERIFIED
    )

    private val studentUser = User(
        id = "student_amr_789",
        name = "Amr Khaled",
        title = "Veterinary Student",
        userType = UserType.STUDENT,
        verificationStatus = VerificationStatus.UNVERIFIED
    )

    @Before
    fun setUp() {
        mockTrainingRepository = MockTrainingRepository()
        vetoRepository = VetoRepository(
            trainingRepository = mockTrainingRepository
        )
        vetoRepository.syncCurrentUserFromAuth(instructorUser)
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    // 1. Training Registration Form Validation
    @Test
    fun testTrainingRegistrationValidation_validatesRequiredFields() {
        // Blank title fails
        val blankTitleRes = TrainingRegistrationValidator.validate(
            title = "   ",
            description = "Comprehensive practical course",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 20,
            price = 500.0,
            governorateId = "CAIRO",
            latitude = 30.0444,
            longitude = 31.2357
        )
        assertFalse(blankTitleRes.isValid)
        assertTrue(blankTitleRes.errorMessage?.contains("title", ignoreCase = true) == true)

        // Blank description fails
        val blankDescRes = TrainingRegistrationValidator.validate(
            title = "Canine Fracture Repair",
            description = "  ",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 20,
            price = 500.0,
            governorateId = "CAIRO",
            latitude = 30.0444,
            longitude = 31.2357
        )
        assertFalse(blankDescRes.isValid)
        assertTrue(blankDescRes.errorMessage?.contains("description", ignoreCase = true) == true)

        // Seats <= 0 fails
        val zeroSeatsRes = TrainingRegistrationValidator.validate(
            title = "Canine Fracture Repair",
            description = "Comprehensive hands-on workshop",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 0,
            price = 500.0,
            governorateId = "CAIRO",
            latitude = 30.0444,
            longitude = 31.2357
        )
        assertFalse(zeroSeatsRes.isValid)
        assertTrue(zeroSeatsRes.errorMessage?.contains("seats", ignoreCase = true) == true)

        // Negative price fails
        val negativePriceRes = TrainingRegistrationValidator.validate(
            title = "Canine Fracture Repair",
            description = "Comprehensive hands-on workshop",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 15,
            price = -50.0,
            governorateId = "CAIRO",
            latitude = 30.0444,
            longitude = 31.2357
        )
        assertFalse(negativePriceRes.isValid)
        assertTrue(negativePriceRes.errorMessage?.contains("price", ignoreCase = true) == true)

        // Valid in-person succeeds
        val validInPersonRes = TrainingRegistrationValidator.validate(
            title = "Canine Fracture Repair",
            description = "Comprehensive hands-on workshop",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 15,
            price = 450.0,
            governorateId = "CAIRO",
            latitude = 30.0444,
            longitude = 31.2357
        )
        assertTrue(validInPersonRes.isValid)
    }

    // 2. Online Training Independence: No physical coordinates or governorate required
    @Test
    fun testTrainingRegistrationValidation_onlineRequiresNoLocation() {
        val onlineRes = TrainingRegistrationValidator.validate(
            title = "Veterinary Cytology & Hematology Webinar",
            description = "Interactive online masterclass analyzing blood smears and biopsies",
            format = TrainingFormat.ONLINE,
            seatsTotal = 100,
            price = 0.0, // Free
            governorateId = null,
            latitude = null,
            longitude = null
        )
        assertTrue(onlineRes.isValid)
        assertNull(onlineRes.errorMessage)
    }

    // 3. In-Person Training requires valid Egyptian Coordinates if coordinates are provided
    @Test
    fun testTrainingRegistrationValidation_inPersonCoordinatesWithinEgypt() {
        // Missing governorate for in-person fails
        val missingGovRes = TrainingRegistrationValidator.validate(
            title = "Equine Wet-Lab",
            description = "Live palpation lab",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 10,
            price = 1000.0,
            governorateId = null,
            latitude = null,
            longitude = null
        )
        assertFalse(missingGovRes.isValid)

        // Coordinates outside Egypt (e.g. London: 51.5, -0.1) fail
        val outsideEgyptRes = TrainingRegistrationValidator.validate(
            title = "Equine Wet-Lab",
            description = "Live palpation lab",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 10,
            price = 1000.0,
            governorateId = "GIZA",
            latitude = 51.5074,
            longitude = -0.1278
        )
        assertFalse(outsideEgyptRes.isValid)
        assertTrue(outsideEgyptRes.errorMessage?.contains("Egyptian borders", ignoreCase = true) == true)
    }

    // 4. Egyptian Administrative Cascading Reset
    @Test
    fun testCascadingEgyptianLocationHierarchy() {
        val cairoGov = EgyptLocationDataset.getGovernorate("CAIRO")
        assertNotNull(cairoGov)

        val cairoCities = EgyptLocationDataset.getCitiesInGovernorate("CAIRO")
        assertTrue(cairoCities.isNotEmpty())

        val nasrCity = EgyptLocationDataset.getCity("CAIRO_NASR_CITY")
        assertNotNull(nasrCity)

        val nasrDistricts = EgyptLocationDataset.getDistrictsInCity("CAIRO_NASR_CITY")
        assertTrue(nasrDistricts.isNotEmpty())

        // Simulating governorate change: selecting ALEXANDRIA
        val alexCities = EgyptLocationDataset.getCitiesInGovernorate("ALEXANDRIA")
        assertFalse(alexCities.any { it.id == "CAIRO_NASR_CITY" })
    }

    // 5. MockTrainingRepository addTraining and searchTrainings
    @Test
    fun testMockTrainingRepository_addAndSearchTrainings() = runTest {
        val newTraining = Training(
            id = "train_test_custom_1",
            title = "Feline Diabetes Masterclass",
            titleAr = "ماستر كلاس علاج السكري عند القطط",
            trainer = instructorUser,
            description = "Advanced insulin protocols and CGM sensors",
            format = TrainingFormat.ONLINE,
            seatsTotal = 50,
            seatsLeft = 50,
            price = 0.0,
            specialty = "Endocrinology",
            approvalStatus = TrainingApprovalStatus.APPROVED
        )

        val addResult = mockTrainingRepository.addTraining(newTraining)
        assertTrue(addResult is BackendResult.Success)
        assertEquals("train_test_custom_1", (addResult as BackendResult.Success).data.id)

        // Search by query
        val searchResults = mockTrainingRepository.searchTrainings(
            TrainingFilter(query = "Feline Diabetes")
        )
        assertEquals(1, searchResults.size)
        assertEquals("Feline Diabetes Masterclass", searchResults.first().title)

        // Search by free only
        val freeResults = mockTrainingRepository.searchTrainings(
            TrainingFilter(freeOnly = true)
        )
        assertTrue(freeResults.any { it.id == "train_test_custom_1" })

        // Search by format: ONLINE
        val onlineResults = mockTrainingRepository.searchTrainings(
            TrainingFilter(format = TrainingFormat.ONLINE)
        )
        assertTrue(onlineResults.any { it.id == "train_test_custom_1" })
    }

    // 6. Online Training Distance Filter Resilience: Online courses are never excluded by radius
    @Test
    fun testSearchTrainings_onlineNeverExcludedByDistanceRadius() = runTest {
        // User is at Aswan (24.0889, 32.8998)
        val aswanLat = 24.0889
        val aswanLon = 32.8998

        // Cairo In-Person workshop: Cairo center ~30.0444, ~31.2357 (> 600km from Aswan)
        val cairoTraining = Training(
            id = "train_cairo_physical",
            title = "Cairo Wet Lab",
            trainer = instructorUser,
            description = "Hands on surgery in Cairo",
            format = TrainingFormat.IN_PERSON,
            locationDetail = Location(
                id = "loc_cairo",
                governorateId = "CAIRO",
                latitude = 30.0444,
                longitude = 31.2357
            ),
            seatsTotal = 10,
            seatsLeft = 10,
            approvalStatus = TrainingApprovalStatus.APPROVED
        )

        // Online training without location
        val onlineTraining = Training(
            id = "train_online_global",
            title = "Global Dermatology Webinar",
            trainer = instructorUser,
            description = "Zoom interactive clinic",
            format = TrainingFormat.ONLINE,
            locationDetail = null,
            seatsTotal = 100,
            seatsLeft = 100,
            approvalStatus = TrainingApprovalStatus.APPROVED
        )

        mockTrainingRepository.addTraining(cairoTraining)
        mockTrainingRepository.addTraining(onlineTraining)

        // Search with 50 km radius from Aswan
        val results = mockTrainingRepository.searchTrainings(
            TrainingFilter(
                userLatitude = aswanLat,
                userLongitude = aswanLon,
                maxRadiusKm = 50.0
            )
        )

        // Cairo physical event (>600km) should be excluded
        assertFalse(results.any { it.id == "train_cairo_physical" })

        // Online event MUST NOT be excluded by distance radius
        assertTrue(results.any { it.id == "train_online_global" })
    }

    // 7. Missing Coordinates Safety: No crashes and no fabricated distance
    @Test
    fun testMissingCoordinates_noCrashAndNoFabricatedDistance() = runTest {
        val noCoordTraining = Training(
            id = "train_no_coords",
            title = "Community Outreach Workshop",
            trainer = instructorUser,
            description = "TBD Venue",
            format = TrainingFormat.IN_PERSON,
            locationDetail = Location(
                id = "loc_nocoord",
                governorateId = "CAIRO",
                latitude = 0.0,
                longitude = 0.0
            ),
            seatsTotal = 20,
            seatsLeft = 20
        )
        mockTrainingRepository.addTraining(noCoordTraining)

        val results = mockTrainingRepository.searchTrainings(
            TrainingFilter(userLatitude = 30.0444, userLongitude = 31.2357)
        )
        val item = results.find { it.id == "train_no_coords" }
        assertNotNull(item)
        assertNull(item?.distanceKm) // Safe null, no fabricated 0.0 or random number
    }

    // 8. Concurrency & Overbooking Integrity: Duplicate enrollment prevented
    @Test
    fun testEnrollInTrainingSecure_preventsDuplicateEnrollment() = runTest {
        val testTraining = Training(
            id = "train_concurrency_1",
            title = "Critical Care Workshop",
            trainer = instructorUser,
            description = "Intensive care protocols",
            seatsTotal = 10,
            seatsLeft = 5,
            seatsReserved = 5
        )
        mockTrainingRepository.addTraining(testTraining)

        // First enrollment succeeds
        val enrollResult1 = mockTrainingRepository.enrollInTrainingSecure("train_concurrency_1", studentUser)
        assertTrue(enrollResult1 is BackendResult.Success)
        val enrollment = (enrollResult1 as BackendResult.Success).data
        assertEquals("train_concurrency_1", enrollment.trainingId)
        assertEquals(studentUser.id, enrollment.userId)

        // Seats decremented
        val updatedTraining = mockTrainingRepository.getTraining("train_concurrency_1")
        assertEquals(4, updatedTraining?.seatsLeft)
        assertEquals(6, updatedTraining?.seatsReserved)

        // Second enrollment by same user fails (duplicate prevented)
        val enrollResult2 = mockTrainingRepository.enrollInTrainingSecure("train_concurrency_1", studentUser)
        assertTrue(enrollResult2 is BackendResult.Error)
        val error = (enrollResult2 as BackendResult.Error).error
        assertTrue(error is BackendError.ValidationError)
    }

    // 9. Concurrency & Overbooking Integrity: Fully booked training rejects new applicants
    @Test
    fun testEnrollInTrainingSecure_rejectsWhenFullyBooked() = runTest {
        val fullyBookedTraining = Training(
            id = "train_full_booked",
            title = "Exclusive Neurosurgery Lab",
            trainer = instructorUser,
            description = "Only 2 seats available",
            seatsTotal = 2,
            seatsLeft = 0,
            seatsReserved = 2
        )
        mockTrainingRepository.addTraining(fullyBookedTraining)

        val enrollResult = mockTrainingRepository.enrollInTrainingSecure("train_full_booked", studentUser)
        assertTrue(enrollResult is BackendResult.Error)
        val error = (enrollResult as BackendResult.Error).error
        assertTrue(error is BackendError.ValidationError)
    }

    // 10. Training Review & Approval Workflow: Unauthorized user cannot approve
    @Test
    fun testApproveTraining_unauthorizedUserFails() = runTest {
        val pendingTraining = Training(
            id = "train_pending_review",
            title = "Herbal Medicine in Canines",
            trainer = studentUser,
            description = "Alternative veterinary care",
            approvalStatus = TrainingApprovalStatus.PENDING_REVIEW
        )
        mockTrainingRepository.addTraining(pendingTraining)

        // Student tries to approve
        val approveResult = mockTrainingRepository.approveTraining("train_pending_review", studentUser)
        assertTrue(approveResult is BackendResult.Error)
        val error = (approveResult as BackendResult.Error).error
        assertTrue(error is BackendError.PermissionDenied)
    }

    // 11. Training Review & Approval Workflow: Authorized specialist approves
    @Test
    fun testApproveTraining_authorizedSpecialistSucceeds() = runTest {
        val pendingTraining = Training(
            id = "train_pending_2",
            title = "Avian Endoscopy",
            trainer = studentUser,
            description = "Exotic birds endoscopy",
            approvalStatus = TrainingApprovalStatus.PENDING_REVIEW
        )
        mockTrainingRepository.addTraining(pendingTraining)

        // Specialist approves
        val approveResult = mockTrainingRepository.approveTraining("train_pending_2", instructorUser)
        assertTrue(approveResult is BackendResult.Success)
        val approvedData = (approveResult as BackendResult.Success).data
        assertEquals(TrainingApprovalStatus.APPROVED, approvedData.approvalStatus)

        // Verify updated in repository
        val inRepo = mockTrainingRepository.getTraining("train_pending_2")
        assertEquals(TrainingApprovalStatus.APPROVED, inRepo?.approvalStatus)
    }

    // 12. VetoRepository Audit Logging on Training Registration
    @Test
    fun testVetoRepository_logsAuditOnTrainingRegistration() = runTest {
        val testTraining = Training(
            id = "train_audit_test",
            title = "Anesthesia Monitoring in Critical Patients",
            trainer = instructorUser,
            description = "Capnography, pulse oximetry, and ECG analysis",
            seatsTotal = 25,
            seatsLeft = 25
        )

        val result = vetoRepository.registerTraining(testTraining)
        assertTrue(result is BackendResult.Success)

        val auditLogs = vetoRepository.auditEvents.value
        val registrationEvent = auditLogs.find {
            it.eventType == AuditEventType.POST_CREATED && it.contextId == "training_registration"
        }
        assertNotNull(registrationEvent)
        assertEquals("train_audit_test", registrationEvent?.targetEntityId)
    }

    // 13. VetoViewModel Registration and State Management
    @Test
    fun testVetoViewModel_registrationAndState() = runTest {
        assertFalse(viewModel.uiState.value.isRegisterTrainingOpen)

        viewModel.setRegisterTrainingOpen(true)
        assertTrue(viewModel.uiState.value.isRegisterTrainingOpen)

        val testTraining = Training(
            id = "train_vm_test",
            title = "Small Animal Echocardiography",
            trainer = instructorUser,
            description = "Cardiac Doppler measurements and congenital anomalies",
            format = TrainingFormat.IN_PERSON,
            seatsTotal = 12,
            seatsLeft = 12
        )

        val regResult = viewModel.registerTrainingSync(testTraining)
        assertTrue(regResult is BackendResult.Success)
        assertFalse(viewModel.uiState.value.isRegisterTrainingOpen)
        assertTrue(viewModel.uiState.value.statusMessage?.contains("Training registered successfully") == true)

        // Verify enrollment via ViewModel
        val enrollResult = viewModel.enrollInTrainingSecureSync("train_vm_test")
        assertTrue(enrollResult is BackendResult.Success)
    }

    // 14. FirestoreTrainingRepository null-safe fallback test
    @Test
    fun testFirestoreTrainingRepository_nullProviderSafety() = runTest {
        val firestoreRepo = FirestoreTrainingRepository(
            firestoreProvider = { null } // Simulates offline / null Firestore
        )

        val testTraining = Training(
            id = "train_firestore_offline",
            title = "Fluid Therapy in Shock",
            trainer = instructorUser,
            description = "Crystalloids vs Colloids",
            seatsTotal = 30,
            seatsLeft = 30
        )

        val addResult = firestoreRepo.addTraining(testTraining)
        assertTrue(addResult is BackendResult.Success)

        val searchResult = firestoreRepo.searchTrainings(TrainingFilter(query = "Fluid Therapy"))
        assertEquals(1, searchResult.size)
        assertEquals("train_firestore_offline", searchResult.first().id)

        // Server transaction required: offline mode does NOT falsely represent reservation as confirmed
        val enrollResult = firestoreRepo.enrollInTrainingSecure("train_firestore_offline", studentUser)
        assertTrue(enrollResult is BackendResult.Error)
        val error = (enrollResult as BackendResult.Error).error
        assertTrue(error is BackendError.OfflineError)

        // Seats remain un-decremented locally on failed/unconfirmed server transaction
        val unchanged = firestoreRepo.getTraining("train_firestore_offline")
        assertEquals(30, unchanged?.seatsLeft)
    }
}
