package com.example.data.backend

import com.example.models.CmeCertificate
import com.example.models.CmeProgress
import com.example.models.User
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

data class CmeCompletionOutcome(
    val certificate: CmeCertificate,
    val cmeProgress: CmeProgress? = null
)

sealed class CmeProgressUpdateRequest {
    data class UpdateAnnualGoal(val targetAnnualPoints: Int) : CmeProgressUpdateRequest()
    data class RecordStudyMinutes(val minutes: Int) : CmeProgressUpdateRequest()
    data class CompleteClinicalCase(val caseId: String) : CmeProgressUpdateRequest()
}

data class CmeProgressMutationOutcome(
    val cmeProgress: CmeProgress,
    val certificate: CmeCertificate? = null
)

/**
 * Authoritative backend contract for CME course completion, progress updates,
 * and server-verified certificate issuance.
 */
interface TrustedCmeBackend {
    suspend fun completeTrainingCourse(
        trainingId: String,
        completionConfirmed: Boolean = true,
        completedPercentage: Int = 100
    ): BackendResult<CmeCompletionOutcome>

    suspend fun updateCmeProgress(
        request: CmeProgressUpdateRequest
    ): BackendResult<CmeProgressMutationOutcome>
}

/**
 * Production implementation invoking Firebase Functions v2 callable endpoints:
 * - `completeTrainingCourse`
 * - `updateCmeProgress`
 *
 * Caller identity is strictly derived server-side from the verified Firebase Auth ID token,
 * and client attestation is attached via Firebase App Check ([CallableSecurityExecutor]).
 * No direct client Firestore writes to `cmeProgress` or `cmeCertificates` occur here.
 */
class HttpCallableCmeBackend(
    private val completeTrainingEndpointUrl: String? = null,
    private val updateProgressEndpointUrl: String? = null,
    private val region: String = "us-central1",
    private val client: OkHttpClient = OkHttpClient(),
    private val authProvider: () -> FirebaseAuth? = CallableSecurityDefaults::defaultAuthProvider,
    private val tokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val appCheckProvider: () -> FirebaseAppCheck? = CallableSecurityDefaults::defaultAppCheckProvider,
    private val appCheckTokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val isDebugProvider: () -> Boolean = { com.example.BuildConfig.DEBUG },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedCmeBackend {

    private val executor: CallableSecurityExecutor by lazy {
        CallableSecurityExecutor(
            client = client,
            authProvider = authProvider,
            tokenProvider = tokenProvider,
            appCheckProvider = appCheckProvider,
            appCheckTokenProvider = appCheckTokenProvider
        )
    }

    fun resolveCompleteTrainingUrl(): String? {
        if (!completeTrainingEndpointUrl.isNullOrBlank()) {
            return completeTrainingEndpointUrl
        }
        val sysProp = System.getProperty("veto.cme.complete.endpoint")
        if (!sysProp.isNullOrBlank()) {
            return sysProp
        }
        if (isDebugProvider()) {
            return "http://10.0.2.2:5001/demo-veto/$region/completeTrainingCourse"
        }
        return null
    }

    fun resolveUpdateProgressUrl(): String? {
        if (!updateProgressEndpointUrl.isNullOrBlank()) {
            return updateProgressEndpointUrl
        }
        val sysProp = System.getProperty("veto.cme.progress.endpoint")
        if (!sysProp.isNullOrBlank()) {
            return sysProp
        }
        if (isDebugProvider()) {
            return "http://10.0.2.2:5001/demo-veto/$region/updateCmeProgress"
        }
        return null
    }

    override suspend fun completeTrainingCourse(
        trainingId: String,
        completionConfirmed: Boolean,
        completedPercentage: Int
    ): BackendResult<CmeCompletionOutcome> {
        val endpoint = resolveCompleteTrainingUrl()
            ?: return BackendResult.Error(
                BackendError.ServerError(
                    statusCode = 503,
                    message = "Authoritative CME completion service is unconfigured for this environment."
                )
            )

        val payloadData = mapOf(
            "trainingId" to trainingId,
            "completionConfirmed" to completionConfirmed,
            "completedPercentage" to completedPercentage
        )

        return executeCallable(
            endpoint = endpoint,
            actionName = "completeTrainingCourse",
            entityName = "Training",
            entityId = trainingId,
            payloadData = payloadData
        ) { resultObj ->
            val certJson = BackendJson.obj(resultObj, "certificate")
                ?: throw IllegalStateException("Missing certificate payload from completeTrainingCourse response")
            val cert = parseCertificate(certJson)
            val progress = BackendJson.obj(resultObj, "cmeProgress")?.let { parseCmeProgress(it) }
            CmeCompletionOutcome(certificate = cert, cmeProgress = progress)
        }
    }

    override suspend fun updateCmeProgress(
        request: CmeProgressUpdateRequest
    ): BackendResult<CmeProgressMutationOutcome> {
        val endpoint = resolveUpdateProgressUrl()
            ?: return BackendResult.Error(
                BackendError.ServerError(
                    statusCode = 503,
                    message = "Authoritative CME progress service is unconfigured for this environment."
                )
            )

        val dataMap = linkedMapOf<String, Any?>()
        val entityId: String
        when (request) {
            is CmeProgressUpdateRequest.UpdateAnnualGoal -> {
                dataMap["action"] = "UPDATE_ANNUAL_GOAL"
                dataMap["targetAnnualPoints"] = request.targetAnnualPoints
                entityId = "goal"
            }
            is CmeProgressUpdateRequest.RecordStudyMinutes -> {
                dataMap["action"] = "RECORD_STUDY_MINUTES"
                dataMap["minutes"] = request.minutes
                entityId = "minutes"
            }
            is CmeProgressUpdateRequest.CompleteClinicalCase -> {
                dataMap["action"] = "COMPLETE_CLINICAL_CASE"
                dataMap["caseId"] = request.caseId
                entityId = request.caseId
            }
        }

        return executeCallable(
            endpoint = endpoint,
            actionName = "updateCmeProgress",
            entityName = "CME",
            entityId = entityId,
            payloadData = dataMap
        ) { resultObj ->
            val progressJson = BackendJson.obj(resultObj, "cmeProgress")
                ?: throw IllegalStateException("Missing cmeProgress payload from updateCmeProgress response")
            val progress = parseCmeProgress(progressJson)
            val cert = BackendJson.obj(resultObj, "certificate")?.let { parseCertificate(it) }
            CmeProgressMutationOutcome(cmeProgress = progress, certificate = cert)
        }
    }

    private suspend fun <T> executeCallable(
        endpoint: String,
        actionName: String,
        entityName: String,
        entityId: String,
        payloadData: Map<String, Any?>,
        parser: (Map<String, Any?>) -> T
    ): BackendResult<T> = withContext(ioDispatcher) {
        executor.execute(
            endpoint = endpoint,
            actionName = actionName,
            authRequiredMessage = "Authentication required for CME operations.",
            networkFailureMessage = "Failed to connect to authoritative CME backend.",
            payloadData = payloadData,
            errorMapper = { statusCode, responseBody ->
                mapHttpError(statusCode, responseBody, actionName, entityName, entityId)
            },
            parser = parser
        )
    }

    private fun mapHttpError(
        statusCode: Int,
        responseBody: String,
        actionName: String,
        entityName: String,
        entityId: String
    ): BackendError {
        val errorObj = BackendJson.tryParseObject(responseBody)?.let { BackendJson.obj(it, "error") }
        val rawErrorMessage = errorObj?.let { BackendJson.str(it, "message") }.orEmpty()
        val errorMessage = com.example.core.logging.VetoLogger.sanitize(rawErrorMessage)
        val errorStatus = errorObj?.let { BackendJson.str(it, "status") }.orEmpty()
        val combined = "$errorStatus $rawErrorMessage $responseBody".lowercase()
        val mentionsAppCheck = combined.contains("app check") || combined.contains("appcheck")

        return when {
            (statusCode == 401 || statusCode == 403) && mentionsAppCheck ->
                BackendError.PermissionDenied(actionName, message = "App Check verification rejected $actionName request.")
            statusCode == 401 || errorStatus == "UNAUTHENTICATED" ->
                BackendError.SessionExpired("Session expired or invalid credentials.")
            statusCode == 403 || errorStatus == "PERMISSION_DENIED" ->
                BackendError.PermissionDenied(actionName, message = errorMessage.ifBlank { "Permission denied for $actionName." })
            statusCode == 404 || errorStatus == "NOT_FOUND" ->
                BackendError.NotFound(entityName, entityId, errorMessage.ifBlank { "$entityName '$entityId' not found." })
            statusCode == 409 || errorStatus == "ALREADY_EXISTS" || combined.contains("already been completed") || combined.contains("already-exists") ->
                BackendError.ValidationError(
                    fieldErrors = mapOf("completion" to errorMessage.ifBlank { "Already completed and credited." }),
                    message = errorMessage.ifBlank { "Already completed and credited." }
                )
            statusCode == 429 || errorStatus == "RESOURCE_EXHAUSTED" ->
                BackendError.RateLimited(message = errorMessage.ifBlank { "Too many requests. Please wait a moment." })
            errorStatus == "FAILED_PRECONDITION" || combined.contains("enrollment is required") || combined.contains("not approved") ->
                BackendError.ValidationError(
                    fieldErrors = mapOf("eligibility" to errorMessage.ifBlank { "Completion eligibility requirements not met." }),
                    message = errorMessage.ifBlank { "Completion eligibility requirements not met." }
                )
            statusCode == 400 || errorStatus == "INVALID_ARGUMENT" ->
                BackendError.ValidationError(
                    fieldErrors = mapOf("input" to errorMessage.ifBlank { "Invalid CME request." }),
                    message = errorMessage.ifBlank { "Invalid CME request." }
                )
            else ->
                BackendError.ServerError(statusCode, errorMessage.ifBlank { "Authoritative CME backend failed: HTTP $statusCode" })
        }
    }

    private fun parseCertificate(json: Map<String, Any?>): CmeCertificate {
        return CmeCertificate(
            certificateId = BackendJson.str(json, "certificateId"),
            trainingId = BackendJson.nullableStr(json, "trainingId"),
            caseId = BackendJson.nullableStr(json, "caseId"),
            userId = BackendJson.str(json, "userId"),
            certificateTitle = BackendJson.str(json, "certificateTitle"),
            recipientName = BackendJson.str(json, "recipientName"),
            issueDate = BackendJson.str(json, "issueDate"),
            cpdPoints = BackendJson.int(json, "cpdPoints", 0),
            verificationCode = BackendJson.str(json, "verificationCode"),
            issuingOrganization = BackendJson.str(
                json,
                "accreditationBody",
                "VETO Veterinary Continuing Education Board"
            ),
            specialty = BackendJson.str(json, "specialty", "Veterinary Continuing Professional Development")
        )
    }

    private fun parseCmeProgress(json: Map<String, Any?>): CmeProgress {
        val certificates = BackendJson.listOfObjects(json, "certificates").map { parseCertificate(it) }
        return CmeProgress(
            totalCpdPoints = BackendJson.int(json, "totalCpdPoints", 0),
            completedTrainingsCount = BackendJson.int(json, "completedTrainingsCount", 0),
            completedClinicalCasesCount = BackendJson.int(json, "completedClinicalCasesCount", 0),
            certificates = certificates,
            learningMinutes = BackendJson.int(json, "learningMinutes", 0),
            currentStreakDays = BackendJson.int(json, "currentStreakDays", 1),
            longestStreakDays = BackendJson.int(json, "longestStreakDays", 1),
            targetAnnualPoints = BackendJson.int(json, "targetAnnualPoints", 30)
        )
    }
}

/**
 * In-memory test double for [TrustedCmeBackend] used in local JVM unit/acceptance tests.
 */
class MockTrustedCmeBackend(
    private val currentUserProvider: () -> User = { User(id = "usr_test", name = "Dr. Test") },
    private val enrolledTrainingIds: MutableSet<String> = mutableSetOf(),
    private val approvedTrainingCpd: MutableMap<String, Pair<String, Int>> = mutableMapOf(),
    private val completedTrainingIds: MutableSet<String> = mutableSetOf(),
    private val completedCaseIds: MutableSet<String> = mutableSetOf(),
    var simulateNetworkError: Boolean = false,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedCmeBackend {

    private var progress = CmeProgress()

    fun seedTraining(trainingId: String, title: String, cpdPoints: Int, enrolled: Boolean = true) {
        approvedTrainingCpd[trainingId] = title to cpdPoints
        if (enrolled) enrolledTrainingIds.add(trainingId)
    }

    override suspend fun completeTrainingCourse(
        trainingId: String,
        completionConfirmed: Boolean,
        completedPercentage: Int
    ): BackendResult<CmeCompletionOutcome> = withContext(ioDispatcher) {
        if (simulateNetworkError) {
            return@withContext BackendResult.Error(BackendError.NetworkError("Simulated network failure"))
        }
        if (!completionConfirmed || completedPercentage < 100) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(mapOf("completion" to "Course completion criteria not met"))
            )
        }
        val meta = approvedTrainingCpd[trainingId]
            ?: return@withContext BackendResult.Error(BackendError.NotFound("Training", trainingId))
        if (!enrolledTrainingIds.contains(trainingId)) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(mapOf("enrollment" to "Confirmed enrollment is required before completion"))
            )
        }
        if (completedTrainingIds.contains(trainingId)) {
            return@withContext BackendResult.Error(
                BackendError.ValidationError(mapOf("completion" to "Training already completed"))
            )
        }
        val user = currentUserProvider()
        val cert = CmeCertificate(
            certificateId = "cert_${trainingId}_${user.id}",
            trainingId = trainingId,
            userId = user.id,
            certificateTitle = meta.first,
            recipientName = user.name,
            issueDate = "2026-11-26",
            cpdPoints = meta.second,
            verificationCode = "VETO-CPD-MOCK0001"
        )
        completedTrainingIds.add(trainingId)
        progress = progress.copy(
            totalCpdPoints = progress.totalCpdPoints + meta.second,
            completedTrainingsCount = progress.completedTrainingsCount + 1,
            learningMinutes = progress.learningMinutes + 90,
            certificates = listOf(cert) + progress.certificates
        )
        BackendResult.Success(CmeCompletionOutcome(certificate = cert, cmeProgress = progress))
    }

    override suspend fun updateCmeProgress(
        request: CmeProgressUpdateRequest
    ): BackendResult<CmeProgressMutationOutcome> = withContext(ioDispatcher) {
        if (simulateNetworkError) {
            return@withContext BackendResult.Error(BackendError.NetworkError("Simulated network failure"))
        }
        when (request) {
            is CmeProgressUpdateRequest.UpdateAnnualGoal -> {
                if (request.targetAnnualPoints !in 5..200) {
                    return@withContext BackendResult.Error(BackendError.ValidationError(mapOf("goal" to "Must be 5..200")))
                }
                progress = progress.copy(targetAnnualPoints = request.targetAnnualPoints)
                BackendResult.Success(CmeProgressMutationOutcome(progress))
            }
            is CmeProgressUpdateRequest.RecordStudyMinutes -> {
                if (request.minutes !in 1..180) {
                    return@withContext BackendResult.Error(BackendError.ValidationError(mapOf("minutes" to "Must be 1..180")))
                }
                progress = progress.copy(learningMinutes = progress.learningMinutes + request.minutes)
                BackendResult.Success(CmeProgressMutationOutcome(progress))
            }
            is CmeProgressUpdateRequest.CompleteClinicalCase -> {
                if (completedCaseIds.contains(request.caseId)) {
                    return@withContext BackendResult.Error(BackendError.ValidationError(mapOf("case" to "Already completed")))
                }
                val user = currentUserProvider()
                val cert = CmeCertificate(
                    certificateId = "cert_case_${request.caseId}_${user.id}",
                    caseId = request.caseId,
                    userId = user.id,
                    certificateTitle = "Interactive Clinical Simulation: ${request.caseId}",
                    recipientName = user.name,
                    issueDate = "2026-11-26",
                    cpdPoints = 5,
                    verificationCode = "VETO-CPD-CASE0001"
                )
                completedCaseIds.add(request.caseId)
                progress = progress.copy(
                    totalCpdPoints = progress.totalCpdPoints + 5,
                    completedClinicalCasesCount = progress.completedClinicalCasesCount + 1,
                    learningMinutes = progress.learningMinutes + 20,
                    certificates = listOf(cert) + progress.certificates
                )
                BackendResult.Success(CmeProgressMutationOutcome(progress, cert))
            }
        }
    }
}
