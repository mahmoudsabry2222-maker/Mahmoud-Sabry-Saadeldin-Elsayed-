package com.example.data.backend

import com.example.models.BadgeApplication
import com.example.models.BadgeLifecycleOperation
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeStatus
import com.example.models.ProfessionalBadgeType
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

data class BadgeFieldOverrides(
    val institution: String? = null,
    val faculty: String? = null,
    val department: String? = null,
    val academicPosition: String? = null,
    val verifiedSpecialty: String? = null,
    val criteria: String? = null,
    val decisionRationale: String? = null
)

data class SubmitBadgeResult(
    val applicationId: String,
    val evidenceRefId: String,
    val badgeType: ProfessionalBadgeType,
    val status: ProfessionalBadgeStatus
)

data class ReviewBadgeResult(
    val badgeId: String,
    val targetUid: String,
    val badgeType: ProfessionalBadgeType,
    val status: ProfessionalBadgeStatus,
    val updatedBadge: ProfessionalBadge? = null
)

data class ManageGovernanceRoleResult(
    val targetUid: String,
    val badgeReviewer: Boolean,
    val distinguishedCommittee: Boolean
)

/**
 * Authoritative Cloud Functions gateway for Professional Identity & Distinction Badge operations.
 */
interface TrustedBadgeBackend {
    suspend fun submitBadgeApplication(
        application: BadgeApplication,
        submittedDocumentNumberOrCardCode: String = "",
        aiExtractedRawSummary: String = "",
        tamperFlags: List<String> = emptyList()
    ): BackendResult<SubmitBadgeResult>

    suspend fun reviewBadgeApplication(
        applicationId: String?,
        targetUid: String,
        badgeType: ProfessionalBadgeType,
        badgeId: String? = null,
        operation: BadgeLifecycleOperation,
        reason: String = "",
        overrides: BadgeFieldOverrides = BadgeFieldOverrides(),
        expiresAtMillis: Long? = null,
        expectedReviewVersion: Long? = null,
        internalReviewerNotes: String? = null
    ): BackendResult<ReviewBadgeResult>

    suspend fun manageBadgeGovernanceRole(
        targetUid: String,
        badgeReviewer: Boolean?,
        distinguishedCommittee: Boolean?
    ): BackendResult<ManageGovernanceRoleResult>
}

class HttpCallableBadgeBackend(
    private val submitEndpointUrl: String? = null,
    private val reviewEndpointUrl: String? = null,
    private val manageRoleEndpointUrl: String? = null,
    private val region: String = "us-central1",
    private val client: OkHttpClient = OkHttpClient(),
    private val authProvider: () -> FirebaseAuth? = CallableSecurityDefaults::defaultAuthProvider,
    private val tokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val appCheckProvider: () -> FirebaseAppCheck? = CallableSecurityDefaults::defaultAppCheckProvider,
    private val appCheckTokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val isDebugProvider: () -> Boolean = { com.example.BuildConfig.DEBUG },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedBadgeBackend {

    private val executor: CallableSecurityExecutor by lazy {
        CallableSecurityExecutor(
            client = client,
            authProvider = authProvider,
            tokenProvider = tokenProvider,
            appCheckProvider = appCheckProvider,
            appCheckTokenProvider = appCheckTokenProvider
        )
    }

    fun resolveSubmitEndpoint(): String? = resolveEndpoint(
        custom = submitEndpointUrl,
        propName = "veto.badge.submit.endpoint",
        functionName = "submitBadgeApplication"
    )

    fun resolveReviewEndpoint(): String? = resolveEndpoint(
        custom = reviewEndpointUrl,
        propName = "veto.badge.review.endpoint",
        functionName = "reviewBadgeApplication"
    )

    fun resolveManageRoleEndpoint(): String? = resolveEndpoint(
        custom = manageRoleEndpointUrl,
        propName = "veto.badge.governance.endpoint",
        functionName = "manageBadgeGovernanceRole"
    )

    private fun resolveEndpoint(custom: String?, propName: String, functionName: String): String? {
        if (!custom.isNullOrBlank()) return custom
        val sys = System.getProperty(propName)
        if (!sys.isNullOrBlank()) return sys
        return if (isDebugProvider()) {
            "http://10.0.2.2:5001/demo-veto/$region/$functionName"
        } else {
            null
        }
    }

    override suspend fun submitBadgeApplication(
        application: BadgeApplication,
        submittedDocumentNumberOrCardCode: String,
        aiExtractedRawSummary: String,
        tamperFlags: List<String>
    ): BackendResult<SubmitBadgeResult> = withContext(ioDispatcher) {
        val endpoint = resolveSubmitEndpoint() ?: return@withContext unconfiguredError()

        val payload = linkedMapOf<String, Any?>(
            "id" to application.id,
            "targetUid" to application.targetUid,
            "targetName" to application.targetName,
            "nominatorName" to application.nominatorName,
            "applicationKind" to application.applicationKind.name,
            "badgeType" to application.badgeType.name,
            "submittedDocumentType" to application.submittedDocumentType,
            "declaredInstitution" to application.declaredInstitution,
            "declaredFaculty" to application.declaredFaculty,
            "declaredDepartment" to application.declaredDepartment,
            "declaredAcademicPosition" to application.declaredAcademicPosition,
            "declaredSpecialty" to application.declaredSpecialty,
            "achievementSummary" to application.achievementSummary,
            "nominationRationale" to application.nominationRationale,
            "aiExtractedName" to application.aiExtractedName,
            "aiExtractedInstitution" to application.aiExtractedInstitution,
            "aiExtractedFaculty" to application.aiExtractedFaculty,
            "aiExtractedDepartment" to application.aiExtractedDepartment,
            "aiExtractedAcademicPosition" to application.aiExtractedAcademicPosition,
            "aiExtractedSpecialty" to application.aiExtractedSpecialty,
            "aiConfidenceScore" to application.aiConfidenceScore,
            "aiPreCheckStatus" to application.aiPreCheckStatus,
            "aiDetectedIssues" to application.aiDetectedIssues,
            "isSuspectedFabricated" to application.isSuspectedFabricated,
            "evidenceRefId" to application.evidenceRefId,
            "privateStoragePath" to application.privateStoragePath,
            "evidenceSha256" to application.evidenceSha256,
            "submittedDocumentNumberOrCardCode" to submittedDocumentNumberOrCardCode,
            "aiExtractedRawSummary" to aiExtractedRawSummary,
            "tamperFlags" to tamperFlags
        )

        executor.execute(
            endpoint = endpoint,
            actionName = "submitBadgeApplication",
            authRequiredMessage = "Authentication required to submit a professional badge application.",
            networkFailureMessage = "Failed to connect to authoritative verification submission service.",
            payloadData = payload,
            errorMapper = { code, body -> mapError("submitBadgeApplication", code, body) },
            parser = { json ->
                SubmitBadgeResult(
                    applicationId = BackendJson.str(json, "applicationId", application.id),
                    evidenceRefId = BackendJson.str(json, "evidenceRefId", application.evidenceRefId),
                    badgeType = ProfessionalBadgeType.fromRaw(BackendJson.str(json, "badgeType", application.badgeType.name))
                        ?: application.badgeType,
                    status = ProfessionalBadgeStatus.fromRaw(BackendJson.str(json, "status", "PENDING"))
                )
            }
        )
    }

    override suspend fun reviewBadgeApplication(
        applicationId: String?,
        targetUid: String,
        badgeType: ProfessionalBadgeType,
        badgeId: String?,
        operation: BadgeLifecycleOperation,
        reason: String,
        overrides: BadgeFieldOverrides,
        expiresAtMillis: Long?,
        expectedReviewVersion: Long?,
        internalReviewerNotes: String?
    ): BackendResult<ReviewBadgeResult> = withContext(ioDispatcher) {
        val endpoint = resolveReviewEndpoint() ?: return@withContext unconfiguredError()

        val overrideMap = linkedMapOf<String, Any?>()
        overrides.institution?.let { overrideMap["institution"] = it }
        overrides.faculty?.let { overrideMap["faculty"] = it }
        overrides.department?.let { overrideMap["department"] = it }
        overrides.academicPosition?.let { overrideMap["academicPosition"] = it }
        overrides.verifiedSpecialty?.let { overrideMap["verifiedSpecialty"] = it }
        overrides.criteria?.let { overrideMap["criteria"] = it }
        overrides.decisionRationale?.let { overrideMap["decisionRationale"] = it }

        val payload = linkedMapOf<String, Any?>(
            "applicationId" to (applicationId ?: ""),
            "targetUid" to targetUid,
            "badgeType" to badgeType.name,
            "badgeId" to badgeId,
            "operation" to operation.name,
            "reason" to reason,
            "overrides" to overrideMap,
            "expiresAtMillis" to expiresAtMillis,
            "expectedReviewVersion" to expectedReviewVersion,
            "internalReviewerNotes" to internalReviewerNotes
        )

        executor.execute(
            endpoint = endpoint,
            actionName = "reviewBadgeApplication",
            authRequiredMessage = "Authentication required to review badge applications.",
            networkFailureMessage = "Failed to connect to badge governance service.",
            payloadData = payload,
            errorMapper = { code, body -> mapError("reviewBadgeApplication", code, body) },
            parser = { json ->
                val rawBadge = BackendJson.obj(json, "badge")
                val parsedBadge = rawBadge?.let { b ->
                    ProfessionalBadge(
                        badgeId = BackendJson.str(b, "badgeId", ""),
                        type = ProfessionalBadgeType.fromRaw(BackendJson.str(b, "type", badgeType.name)) ?: badgeType,
                        publicTitleEn = BackendJson.str(b, "publicTitleEn", badgeType.titleEn),
                        publicTitleAr = BackendJson.str(b, "publicTitleAr", badgeType.titleAr),
                        status = ProfessionalBadgeStatus.fromRaw(BackendJson.str(b, "status", "PENDING")),
                        issuingAuthorityOrInstitution = BackendJson.str(b, "issuingAuthorityOrInstitution", ""),
                        verifiedSpecialty = BackendJson.nullableStr(b, "verifiedSpecialty"),
                        faculty = BackendJson.nullableStr(b, "faculty"),
                        department = BackendJson.nullableStr(b, "department"),
                        academicPosition = BackendJson.nullableStr(b, "academicPosition"),
                        criteria = BackendJson.nullableStr(b, "criteria"),
                        decisionRationale = BackendJson.nullableStr(b, "decisionRationale"),
                        issuedAtMillis = (b["issuedAtMillis"] as? Number)?.toLong() ?: 0L,
                        expiresAtMillis = (b["expiresAtMillis"] as? Number)?.toLong(),
                        lastReverifiedAtMillis = (b["lastReverifiedAtMillis"] as? Number)?.toLong(),
                        nextReverificationAtMillis = (b["nextReverificationAtMillis"] as? Number)?.toLong(),
                        reviewerUid = BackendJson.str(b, "reviewerUid", ""),
                        auditHistoryCount = BackendJson.int(b, "auditHistoryCount", 0)
                    )
                }
                ReviewBadgeResult(
                    badgeId = BackendJson.str(json, "badgeId", badgeId ?: ""),
                    targetUid = BackendJson.str(json, "targetUid", targetUid),
                    badgeType = ProfessionalBadgeType.fromRaw(BackendJson.str(json, "badgeType", badgeType.name)) ?: badgeType,
                    status = ProfessionalBadgeStatus.fromRaw(BackendJson.str(json, "status", "PENDING")),
                    updatedBadge = parsedBadge
                )
            }
        )
    }

    override suspend fun manageBadgeGovernanceRole(
        targetUid: String,
        badgeReviewer: Boolean?,
        distinguishedCommittee: Boolean?
    ): BackendResult<ManageGovernanceRoleResult> = withContext(ioDispatcher) {
        val endpoint = resolveManageRoleEndpoint() ?: return@withContext unconfiguredError()

        val payload = linkedMapOf<String, Any?>(
            "targetUid" to targetUid,
            "badgeReviewer" to badgeReviewer,
            "distinguishedCommittee" to distinguishedCommittee
        )

        executor.execute(
            endpoint = endpoint,
            actionName = "manageBadgeGovernanceRole",
            authRequiredMessage = "Authentication required to manage badge governance roles.",
            networkFailureMessage = "Failed to connect to governance delegation service.",
            payloadData = payload,
            errorMapper = { code, body -> mapError("manageBadgeGovernanceRole", code, body) },
            parser = { json ->
                ManageGovernanceRoleResult(
                    targetUid = BackendJson.str(json, "targetUid", targetUid),
                    badgeReviewer = BackendJson.bool(json, "badgeReviewer", false),
                    distinguishedCommittee = BackendJson.bool(json, "distinguishedCommittee", false)
                )
            }
        )
    }

    private fun unconfiguredError(): BackendResult.Error = BackendResult.Error(
        BackendError.ServerError(
            statusCode = 503,
            message = "Authoritative badge governance endpoint URL is unconfigured for this environment."
        )
    )

    private fun mapError(action: String, statusCode: Int, responseBody: String): BackendError {
        val lower = responseBody.lowercase()
        val mentionsAppCheck = lower.contains("app check") || lower.contains("appcheck")
        return when (statusCode) {
            401 -> if (mentionsAppCheck) {
                BackendError.PermissionDenied(action, "App Check attestation failed for $action.")
            } else {
                BackendError.SessionExpired("Authentication session expired. Please sign in again.")
            }
            403 -> BackendError.PermissionDenied(
                action,
                if (mentionsAppCheck) "App Check verification rejected $action."
                else "Insufficient permissions to perform $action."
            )
            404 -> BackendError.NotFound("BadgeApplication", action)
            429 -> BackendError.RateLimited(message = "Too many badge governance requests. Please wait.")
            else -> BackendError.ServerError(statusCode, responseBody.ifBlank { "Backend error HTTP $statusCode" })
        }
    }
}
