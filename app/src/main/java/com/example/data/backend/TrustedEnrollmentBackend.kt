package com.example.data.backend

import com.example.models.TrainingEnrollment
import com.example.models.TrainingEnrollmentStatus
import com.example.models.User
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.UUID

/**
 * Contract for authoritative, server-verified training enrollment operations.
 *
 * ZERO-TRUST ARCHITECTURE:
 * Client Firestore rules cannot enforce cross-document atomicity between incrementing
 * /trainings/{id}.enrolledCount and creating /trainings/{id}/enrollments/{userId}.
 * A trusted backend (Firebase Cloud Functions / Admin SDK) executes this transaction
 * server-side, deriving student identity directly from the verified auth token.
 */
interface TrustedEnrollmentBackend {
    suspend fun enrollInTraining(
        trainingId: String,
        user: User
    ): BackendResult<TrainingEnrollment>
}

/**
 * Production implementation communicating with the authoritative Cloud Functions callable endpoint:
 * `enrollInTraining`.
 *
 * Verifies caller authentication token via Firebase Auth and Firebase App Check attestation token
 * via [CallableSecurityExecutor], isolates local emulator configurations to Debug builds,
 * and propagates typed errors.
 */
class HttpCallableEnrollmentBackend(
    private val customEndpointUrl: String? = null,
    private val region: String = "us-central1",
    private val client: OkHttpClient = OkHttpClient(),
    private val authProvider: () -> FirebaseAuth? = CallableSecurityDefaults::defaultAuthProvider,
    private val tokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val appCheckProvider: () -> FirebaseAppCheck? = CallableSecurityDefaults::defaultAppCheckProvider,
    private val appCheckTokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val isDebugProvider: () -> Boolean = { com.example.BuildConfig.DEBUG },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedEnrollmentBackend {

    private val executor: CallableSecurityExecutor by lazy {
        CallableSecurityExecutor(
            client = client,
            authProvider = authProvider,
            tokenProvider = tokenProvider,
            appCheckProvider = appCheckProvider,
            appCheckTokenProvider = appCheckTokenProvider
        )
    }

    /**
     * Resolves the target endpoint URL.
     * In debug builds, falls back to local Android emulator loopback if unconfigured.
     * In release builds, requires an explicit custom endpoint URL; never defaults to an emulator URL or invented host.
     */
    fun resolveEndpointUrl(): String? {
        if (!customEndpointUrl.isNullOrBlank()) {
            return customEndpointUrl
        }
        val systemPropertyUrl = System.getProperty("veto.enrollment.endpoint")
        if (!systemPropertyUrl.isNullOrBlank()) {
            return systemPropertyUrl
        }
        // In Debug mode, allow fallback to local Functions emulator loopback
        if (isDebugProvider()) {
            return "http://10.0.2.2:5001/demo-veto/$region/enrollInTraining"
        }
        // In Release mode, unconfigured endpoints return null to block unauthorized/unverified deployment
        return null
    }

    override suspend fun enrollInTraining(
        trainingId: String,
        user: User
    ): BackendResult<TrainingEnrollment> = withContext(ioDispatcher) {
        val endpoint = resolveEndpointUrl()
            ?: return@withContext BackendResult.Error(
                BackendError.ServerError(
                    statusCode = 503,
                    message = "Authoritative enrollment service is unconfigured for this environment. Production Firebase endpoint URL must be supplied by the project administrator."
                )
            )

        val payloadData = mapOf(
            "trainingId" to trainingId,
            "userName" to user.name
        )

        executor.execute(
            endpoint = endpoint,
            actionName = "enrollInTraining",
            authRequiredMessage = "Authentication required for training seat reservation.",
            networkFailureMessage = "Failed to connect to authoritative reservation service.",
            payloadData = payloadData,
            errorMapper = { statusCode, responseBody ->
                mapHttpError(statusCode, responseBody, trainingId)
            },
            parser = { _ ->
                TrainingEnrollment(
                    id = "enroll_${UUID.randomUUID().toString().take(8)}",
                    trainingId = trainingId,
                    userId = user.id,
                    userName = user.name,
                    userEmail = user.email,
                    status = TrainingEnrollmentStatus.CONFIRMED,
                    timestamp = System.currentTimeMillis()
                )
            }
        )
    }

    private fun mapHttpError(
        statusCode: Int,
        responseBody: String,
        trainingId: String
    ): BackendError {
        val lowerBody = responseBody.lowercase()
        val mentionsAppCheck = lowerBody.contains("app check") || lowerBody.contains("appcheck")
        return when (statusCode) {
            401 -> if (mentionsAppCheck) {
                BackendError.PermissionDenied(
                    action = "enrollInTraining",
                    message = "App Check verification failed for training enrollment."
                )
            } else {
                BackendError.SessionExpired("Session expired or invalid credentials.")
            }
            403 -> if (mentionsAppCheck) {
                BackendError.PermissionDenied(
                    action = "enrollInTraining",
                    message = "App Check verification rejected this training enrollment request."
                )
            } else {
                BackendError.PermissionDenied(
                    action = "enrollInTraining",
                    message = "Permission denied for this training session."
                )
            }
            404 -> BackendError.NotFound("Training", trainingId)
            429 -> BackendError.RateLimited(message = "Too many reservation requests. Please wait a moment.")
            else -> {
                if (responseBody.contains("resource-exhausted") || responseBody.contains("fully booked")) {
                    BackendError.ValidationError(fieldErrors = mapOf("seats" to "This training session is fully booked."))
                } else if (responseBody.contains("failed-precondition") || responseBody.contains("not approved")) {
                    BackendError.ValidationError(fieldErrors = mapOf("approval" to "This training is not approved for public enrollment."))
                } else {
                    BackendError.ServerError(statusCode, "Backend reservation failed: HTTP $statusCode")
                }
            }
        }
    }
}

/**
 * In-memory / Mock implementation of TrustedEnrollmentBackend for local unit tests,
 * demo mode, and offline resilience testing.
 */
class MockTrustedEnrollmentBackend(
    private val existingEnrollments: MutableMap<String, MutableSet<String>> = mutableMapOf(),
    private val capacityMap: MutableMap<String, Pair<Int, Int>> = mutableMapOf(), // trainingId -> (enrolled, max)
    private val approvedMap: MutableMap<String, Boolean> = mutableMapOf(),
    var simulateNetworkError: Boolean = false,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedEnrollmentBackend {

    override suspend fun enrollInTraining(
        trainingId: String,
        user: User
    ): BackendResult<TrainingEnrollment> = withContext(ioDispatcher) {
        if (simulateNetworkError) {
            return@withContext BackendResult.Error(BackendError.NetworkError("Simulated network timeout"))
        }

        if (approvedMap[trainingId] == false) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(
                    fieldErrors = mapOf("approval" to "This training is not approved for public enrollment"),
                    message = "This training is not approved for public enrollment"
                )
            )
        }

        val enrolledUsers = existingEnrollments.getOrPut(trainingId) { mutableSetOf() }
        
        // Idempotency: Return existing enrollment without double-booking
        if (enrolledUsers.contains(user.id)) {
            val enrollment = TrainingEnrollment(
                id = "mock_enroll_${user.id}_$trainingId",
                trainingId = trainingId,
                userId = user.id,
                userName = user.name,
                userEmail = user.email,
                status = TrainingEnrollmentStatus.CONFIRMED,
                timestamp = System.currentTimeMillis()
            )
            return@withContext BackendResult.Success(enrollment)
        }

        val (currentEnrolled, maxSeats) = capacityMap[trainingId] ?: Pair(0, 20)
        if (currentEnrolled >= maxSeats) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(
                    fieldErrors = mapOf("seats" to "Training session is fully booked"),
                    message = "This training session is fully booked"
                )
            )
        }

        capacityMap[trainingId] = Pair(currentEnrolled + 1, maxSeats)
        enrolledUsers.add(user.id)

        val enrollment = TrainingEnrollment(
            id = "mock_enroll_${UUID.randomUUID().toString().take(8)}",
            trainingId = trainingId,
            userId = user.id,
            userName = user.name,
            userEmail = user.email,
            status = TrainingEnrollmentStatus.CONFIRMED,
            timestamp = System.currentTimeMillis()
        )
        BackendResult.Success(enrollment)
    }

    fun setCapacity(trainingId: String, currentEnrolled: Int, maxSeats: Int) {
        capacityMap[trainingId] = Pair(currentEnrolled, maxSeats)
    }

    fun setApproval(trainingId: String, approved: Boolean) {
        approvedMap[trainingId] = approved
    }
}
