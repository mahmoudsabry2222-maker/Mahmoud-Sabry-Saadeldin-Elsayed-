package com.example

import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.HttpCallableEnrollmentBackend
import com.example.data.backend.MockTrustedEnrollmentBackend
import com.example.data.training.FirestoreTrainingRepository
import com.example.models.*
import kotlinx.coroutines.Dispatchers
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

/**
 * Unit test suite for VETO Phase 5B.5.5:
 * - TrustedEnrollmentBackend contract and MockTrustedEnrollmentBackend idempotency/capacity.
 * - FirestoreTrainingRepository delegation to TrustedEnrollmentBackend.
 * - Error propagation when authoritative backend reports capacity exhaustion.
 * - Invariant preservation: local seats must not mutate on unconfirmed reservations.
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase5B55TrustedBackendAuthorizationTest {

    private val testDispatcher = StandardTestDispatcher()

    private val studentUser = User(
        id = "student_adel_101",
        name = "Adel Mansour",
        title = "Veterinary Student",
        specialty = "General Practice",
        userType = UserType.STUDENT,
        verificationStatus = VerificationStatus.UNVERIFIED
    )

    private val sampleTraining = Training(
        id = "train_ortho_501",
        title = "Canine Cruciate Ligament Repair",
        trainer = User(
            id = "dr_tarek_specialist",
            name = "Dr. Tarek Hegazy",
            userType = UserType.SPECIALIST,
            verificationStatus = VerificationStatus.VERIFIED
        ),
        description = "Minimally invasive cruciate ligament reconstruction in canine patients",
        seatsTotal = 10,
        seatsLeft = 6,
        seatsReserved = 4,
        approvalStatus = TrainingApprovalStatus.APPROVED
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // 1. MockTrustedEnrollmentBackend: Successful enrollment reserves seat
    @Test
    fun testMockTrustedEnrollmentBackend_successfulEnrollment() = runTest {
        val backend = MockTrustedEnrollmentBackend()
        backend.setCapacity("train_ortho_501", currentEnrolled = 4, maxSeats = 10)

        val result = backend.enrollInTraining("train_ortho_501", studentUser)

        assertTrue(result is BackendResult.Success)
        val enrollment = (result as BackendResult.Success).data
        assertEquals("train_ortho_501", enrollment.trainingId)
        assertEquals(studentUser.id, enrollment.userId)
        assertEquals(TrainingEnrollmentStatus.CONFIRMED, enrollment.status)
    }

    // 2. MockTrustedEnrollmentBackend: Duplicate enrollment is idempotent and prevents double-booking
    @Test
    fun testMockTrustedEnrollmentBackend_duplicateEnrollment_isIdempotent() = runTest {
        val backend = MockTrustedEnrollmentBackend()
        backend.setCapacity("train_ortho_501", currentEnrolled = 4, maxSeats = 10)

        val firstResult = backend.enrollInTraining("train_ortho_501", studentUser)
        assertTrue(firstResult is BackendResult.Success)

        // Retry with same student
        val secondResult = backend.enrollInTraining("train_ortho_501", studentUser)
        assertTrue("Duplicate enrollment must return success idempotently", secondResult is BackendResult.Success)
    }

    // 3. MockTrustedEnrollmentBackend: Capacity exceeded returns ValidationError
    @Test
    fun testMockTrustedEnrollmentBackend_capacityExceeded_returnsValidationError() = runTest {
        val backend = MockTrustedEnrollmentBackend()
        backend.setCapacity("train_ortho_501", currentEnrolled = 10, maxSeats = 10)

        val result = backend.enrollInTraining("train_ortho_501", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue(error is BackendError.ValidationError)
    }

    // 4. FirestoreTrainingRepository delegates to TrustedEnrollmentBackend and mutates local state on success
    @Test
    fun testFirestoreTrainingRepository_delegatesToTrustedBackend_onSuccess() = runTest {
        val backend = MockTrustedEnrollmentBackend()
        backend.setCapacity("train_ortho_501", currentEnrolled = 4, maxSeats = 10)

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(sampleTraining),
            firestoreProvider = { null },
            trustedEnrollmentBackend = backend
        )

        val result = repo.enrollInTrainingSecure("train_ortho_501", studentUser)

        assertTrue(result is BackendResult.Success)
        assertTrue("Enrolled training ID must be recorded", repo.enrolledTrainingIds.value.contains("train_ortho_501"))

        val updatedTraining = repo.getTraining("train_ortho_501")
        assertNotNull(updatedTraining)
        assertEquals(5, updatedTraining?.seatsLeft)
        assertEquals(5, updatedTraining?.seatsReserved)
        assertTrue(updatedTraining?.isBooked == true)
    }

    // 5. FirestoreTrainingRepository preserves local seat counts when backend rejects enrollment
    @Test
    fun testFirestoreTrainingRepository_preservesSeats_whenBackendRejects() = runTest {
        val backend = MockTrustedEnrollmentBackend()
        backend.setCapacity("train_ortho_501", currentEnrolled = 10, maxSeats = 10) // Full

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(sampleTraining),
            firestoreProvider = { null },
            trustedEnrollmentBackend = backend
        )

        val result = repo.enrollInTrainingSecure("train_ortho_501", studentUser)

        assertTrue(result is BackendResult.Error)
        assertFalse(repo.enrolledTrainingIds.value.contains("train_ortho_501"))

        // Seat invariant: Local seats unchanged
        val inRepo = repo.getTraining("train_ortho_501")
        assertEquals(6, inRepo?.seatsLeft)
        assertEquals(4, inRepo?.seatsReserved)
    }

    // 6. HttpCallableEnrollmentBackend: Debug vs Release endpoint resolution isolation
    @Test
    fun testHttpCallableEnrollmentBackend_debugVsReleaseResolution() {
        val debugBackend = HttpCallableEnrollmentBackend(
            customEndpointUrl = null,
            region = "us-central1",
            isDebugProvider = { true }
        )
        val debugUrl = debugBackend.resolveEndpointUrl()
        assertNotNull(debugUrl)
        assertTrue(debugUrl!!.contains("10.0.2.2:5001"))

        val releaseBackend = HttpCallableEnrollmentBackend(
            customEndpointUrl = null,
            region = "us-central1",
            isDebugProvider = { false }
        )
        assertNull("Release mode without configured URL must return null", releaseBackend.resolveEndpointUrl())

        val customBackend = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://custom.endpoint.veto.eg/enroll",
            isDebugProvider = { false }
        )
        assertEquals("https://custom.endpoint.veto.eg/enroll", customBackend.resolveEndpointUrl())
    }

    // 7. HttpCallableEnrollmentBackend: Unconfigured in release returns 503 ServerError
    @Test
    fun testHttpCallableEnrollmentBackend_unconfiguredReleaseReturnsServerError() = runTest {
        val releaseBackend = HttpCallableEnrollmentBackend(
            customEndpointUrl = null,
            isDebugProvider = { false }
        )
        val result = releaseBackend.enrollInTraining("train_ortho_501", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue(error is BackendError.ServerError)
        assertEquals(503, (error as BackendError.ServerError).statusCode)
    }

    // 8. HttpCallableEnrollmentBackend: Missing auth returns AuthenticationError
    @Test
    fun testHttpCallableEnrollmentBackend_missingAuthReturnsAuthenticationError() = runTest {
        val backend = HttpCallableEnrollmentBackend(
            customEndpointUrl = "https://endpoint.veto.eg/enroll",
            authProvider = { null },
            isDebugProvider = { true }
        )
        val result = backend.enrollInTraining("train_ortho_501", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue(error is BackendError.AuthenticationError)
    }

    // 9. FirestoreTrainingRepository: Duplicate enrollment rejected and does not double-book
    @Test
    fun testFirestoreTrainingRepository_duplicateEnrollmentRejected() = runTest {
        val backend = MockTrustedEnrollmentBackend()
        backend.setCapacity("train_ortho_501", currentEnrolled = 4, maxSeats = 10)

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(sampleTraining),
            firestoreProvider = { null },
            trustedEnrollmentBackend = backend
        )

        val first = repo.enrollInTrainingSecure("train_ortho_501", studentUser)
        assertTrue(first is BackendResult.Success)

        // Duplicate enrollment attempt
        val second = repo.enrollInTrainingSecure("train_ortho_501", studentUser)
        assertTrue(second is BackendResult.Error)
        val error = (second as BackendResult.Error).error
        assertTrue(error is BackendError.ValidationError)
        assertTrue(error.message.contains("already enrolled"))

        // Seat count unchanged on duplicate attempt
        val inRepo = repo.getTraining("train_ortho_501")
        assertEquals(5, inRepo?.seatsLeft)
        assertEquals(5, inRepo?.seatsReserved)
    }

    // 10. FirestoreTrainingRepository: Rejection of unapproved or pending training
    @Test
    fun testFirestoreTrainingRepository_unapprovedTrainingRejected() = runTest {
        val pendingTraining = sampleTraining.copy(
            id = "train_pending_99",
            approvalStatus = TrainingApprovalStatus.PENDING_REVIEW,
            seatsLeft = 10,
            seatsReserved = 0
        )
        val backend = MockTrustedEnrollmentBackend()

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(pendingTraining),
            firestoreProvider = { null },
            trustedEnrollmentBackend = backend
        )

        val result = repo.enrollInTrainingSecure("train_pending_99", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue(error is BackendError.ValidationError)
        assertTrue(error.message.contains("not approved"))

        assertFalse(repo.enrolledTrainingIds.value.contains("train_pending_99"))
        val inRepo = repo.getTraining("train_pending_99")
        assertEquals(10, inRepo?.seatsLeft)
        assertEquals(0, inRepo?.seatsReserved)
    }

    // 11. FirestoreTrainingRepository: Network failure is not misrepresented as enrollment
    @Test
    fun testFirestoreTrainingRepository_networkFailureNotMisrepresented() = runTest {
        val backend = MockTrustedEnrollmentBackend(simulateNetworkError = true)
        backend.setCapacity("train_ortho_501", currentEnrolled = 4, maxSeats = 10)

        val repo = FirestoreTrainingRepository(
            initialTrainings = listOf(sampleTraining),
            firestoreProvider = { null },
            trustedEnrollmentBackend = backend
        )

        val result = repo.enrollInTrainingSecure("train_ortho_501", studentUser)
        assertTrue(result is BackendResult.Error)
        val error = (result as BackendResult.Error).error
        assertTrue(error is BackendError.NetworkError)

        // Invariant: Enrolled list not updated, seats not decremented
        assertFalse(repo.enrolledTrainingIds.value.contains("train_ortho_501"))
        val inRepo = repo.getTraining("train_ortho_501")
        assertEquals(6, inRepo?.seatsLeft)
        assertEquals(4, inRepo?.seatsReserved)
        assertFalse(inRepo?.isBooked == true)
    }
}
