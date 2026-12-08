package com.example.data.badge

import com.example.core.logging.VetoLogger
import com.example.core.security.RolePermissionMatrix
import com.example.core.verification.DuplicateEvidenceDetector
import com.example.data.backend.BackendResult
import com.example.data.backend.BadgeFieldOverrides
import com.example.data.backend.TrustedBadgeBackend
import com.example.data.remote.dto.PublicBadgeProfileDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreDatabaseProvider
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.mappers.EntityMappers
import com.example.data.verification.StorageDocumentUploader
import com.example.data.verification.VerificationDocumentStorage
import com.example.models.AccountStatus
import com.example.models.BadgeApplication
import com.example.models.BadgeApplicationKind
import com.example.models.BadgeAuditAction
import com.example.models.BadgeAuditEntry
import com.example.models.BadgeLifecycleOperation
import com.example.models.BadgeSanitizer
import com.example.models.Permission
import com.example.models.PrivateBadgeEvidenceRef
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeStatus
import com.example.models.ProfessionalBadgeType
import com.example.models.PublicBadgeProfile
import com.example.models.User
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Production Firebase Firestore + Private Storage + Authoritative Cloud Functions implementation of [BadgeRepository].
 *
 * Security & privacy invariants:
 * - Zero unauthorized broad queries: queries against `/badgeApplications` and `/badgeAuditLogs` strictly match
 *   Firestore security rules (`applicantUid`/`targetUid`/`nominatorUid` for users; scoped `badgeType` equality
 *   queries for separated `badgeReviewer` / `distinguishedCommittee` authorities).
 * - All authoritative badge state transitions, custom-claim appointments, and `publicBadgeProfiles` updates
 *   happen exclusively via App Check + Auth-gated Cloud Functions ([TrustedBadgeBackend]).
 * - Private evidence files are uploaded strictly to `badgeEvidence/{uid}/{appId}/document.jpg` without public download URLs.
 */
class FirestoreBadgeRepository(
    private val trustedBackend: TrustedBadgeBackend,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val documentStorage: VerificationDocumentStorage = StorageDocumentUploader(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : BadgeRepository {

    private val tag = "VETO_FirestoreBadgeRepo"

    private val _applications = MutableStateFlow<List<BadgeApplication>>(emptyList())
    override val applications: StateFlow<List<BadgeApplication>> = _applications.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<BadgeAuditEntry>>(emptyList())
    override val auditLogs: StateFlow<List<BadgeAuditEntry>> = _auditLogs.asStateFlow()

    private val _publicProfiles = MutableStateFlow<Map<String, PublicBadgeProfile>>(emptyMap())
    override val publicProfiles: StateFlow<Map<String, PublicBadgeProfile>> = _publicProfiles.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    override val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    override suspend fun submitApplication(
        actor: User,
        application: BadgeApplication,
        sanitizedJpegBytes: ByteArray?,
        submittedDocumentNumberOrCardCode: String,
        aiExtractedRawSummary: String,
        tamperFlags: List<String>
    ): Result<BadgeApplication> = withContext(ioDispatcher) {
        if (actor.id.isBlank() || actor.accountStatus == AccountStatus.SUSPENDED) {
            return@withContext Result.failure(SecurityException("Active authenticated account required to submit a badge application."))
        }
        if (application.isSuspectedFabricated || tamperFlags.isNotEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Submitted evidence failed anti-tamper verification."))
        }
        if (application.applicationKind == BadgeApplicationKind.NOMINATION) {
            if (application.badgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                return@withContext Result.failure(IllegalArgumentException("Peer nomination is restricted to Distinguished Professional."))
            }
            if (!RolePermissionMatrix.canNominateColleagueForDistinguished(actor, application.targetUid)) {
                return@withContext Result.failure(SecurityException("Cannot nominate self as a peer or target UID is invalid."))
            }
        } else if (application.targetUid != actor.id) {
            return@withContext Result.failure(SecurityException("Self-applications must target your own account."))
        }
        if (application.badgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST &&
            BadgeSanitizer.isOverbroadSpecialtyClaim(application.effectiveSpecialty())
        ) {
            return@withContext Result.failure(IllegalArgumentException("Explicit narrow specialty is required; overbroad claims are blocked."))
        }
        if (application.badgeType == ProfessionalBadgeType.UNIVERSITY_FACULTY &&
            application.effectiveInstitution().isBlank()
        ) {
            return@withContext Result.failure(IllegalArgumentException("University or institution name is required."))
        }

        val existingHashes = _applications.value.map { it.evidenceSha256 }
        if (DuplicateEvidenceDetector.isDuplicateSha256(application.evidenceSha256, existingHashes)) {
            return@withContext Result.failure(IllegalArgumentException("Duplicate evidence detected; please submit an original credential."))
        }

        val appId = application.id.takeIf { it.startsWith("badgeapp_") }
            ?: "badgeapp_${UUID.randomUUID().toString().take(8)}"

        val storagePath = if (sanitizedJpegBytes != null && sanitizedJpegBytes.isNotEmpty()) {
            val uploadRes = documentStorage.uploadPrivateDocument(
                userId = actor.id,
                requestId = appId,
                jpegBytes = sanitizedJpegBytes,
                sha256Hex = application.evidenceSha256,
                documentType = application.submittedDocumentType
            )
            if (uploadRes.isFailure) {
                val err = uploadRes.exceptionOrNull()
                val msg = err?.message ?: "Failed to upload private supporting evidence."
                _repositoryError.value = msg
                return@withContext Result.failure(Exception(msg, err))
            }
            uploadRes.getOrThrow()
        } else {
            application.privateStoragePath
        }

        val payloadApp = application.copy(
            id = appId,
            applicantUid = actor.id,
            nominatorUid = if (application.applicationKind == BadgeApplicationKind.NOMINATION) actor.id else null,
            nominatorName = if (application.applicationKind == BadgeApplicationKind.NOMINATION) actor.name else null,
            status = ProfessionalBadgeStatus.PENDING,
            privateStoragePath = storagePath
        )

        when (
            val backendRes = trustedBackend.submitBadgeApplication(
                application = payloadApp,
                submittedDocumentNumberOrCardCode = submittedDocumentNumberOrCardCode,
                aiExtractedRawSummary = aiExtractedRawSummary,
                tamperFlags = tamperFlags
            )
        ) {
            is BackendResult.Success -> {
                val now = System.currentTimeMillis()
                val saved = payloadApp.copy(
                    id = backendRes.data.applicationId.ifBlank { appId },
                    evidenceRefId = backendRes.data.evidenceRefId,
                    status = backendRes.data.status,
                    submittedAtMillis = if (payloadApp.submittedAtMillis > 0L) payloadApp.submittedAtMillis else now,
                    updatedAtMillis = now
                )
                _applications.value = listOf(saved) + _applications.value.filterNot { it.id == saved.id }
                refreshForActor(actor)
                Result.success(saved)
            }
            is BackendResult.Error -> {
                val msg = backendRes.error.userFriendlyMessage()
                VetoLogger.e(tag, "submitBadgeApplication failed: $msg")
                _repositoryError.value = msg
                Result.failure(Exception(msg))
            }
            is BackendResult.Loading -> Result.failure(IllegalStateException("Badge submission is still in progress."))
        }
    }

    override suspend fun reviewOrManageBadge(
        actor: User,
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
    ): Result<ProfessionalBadge> = withContext(ioDispatcher) {
        val existingApp = applicationId?.let { id -> _applications.value.firstOrNull { it.id == id } }
        val resolvedTargetUid = existingApp?.targetUid ?: targetUid
        val resolvedType = existingApp?.badgeType ?: badgeType

        if (RolePermissionMatrix.isSelfBadgeInvolvement(actor, resolvedTargetUid, existingApp?.applicantUid, existingApp?.nominatorUid)) {
            return@withContext Result.failure(SecurityException("Anti-self-approval: you cannot review or modify your own badge or nomination."))
        }
        if (!RolePermissionMatrix.canManageBadgeLifecycle(actor, resolvedType, resolvedTargetUid, existingApp?.applicantUid, existingApp?.nominatorUid)) {
            return@withContext Result.failure(SecurityException("Insufficient badge governance permissions for ${resolvedType.titleEn}."))
        }
        if (operation.requiresMandatoryReason && reason.trim().isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("A mandatory reason is required for ${operation.labelEn}."))
        }

        when (
            val res = trustedBackend.reviewBadgeApplication(
                applicationId = applicationId,
                targetUid = resolvedTargetUid,
                badgeType = resolvedType,
                badgeId = badgeId,
                operation = operation,
                reason = reason.trim(),
                overrides = overrides,
                expiresAtMillis = expiresAtMillis,
                expectedReviewVersion = expectedReviewVersion,
                internalReviewerNotes = internalReviewerNotes
            )
        ) {
            is BackendResult.Success -> {
                val badge = res.data.updatedBadge ?: ProfessionalBadge(
                    badgeId = res.data.badgeId,
                    type = res.data.badgeType,
                    publicTitleEn = res.data.badgeType.titleEn,
                    publicTitleAr = res.data.badgeType.titleAr,
                    status = res.data.status,
                    reviewerUid = actor.id
                )
                refreshForActor(actor)
                refreshPublicBadgeDirectory()
                Result.success(badge)
            }
            is BackendResult.Error -> {
                val msg = res.error.userFriendlyMessage()
                VetoLogger.e(tag, "reviewBadgeApplication failed: $msg")
                _repositoryError.value = msg
                Result.failure(Exception(msg))
            }
            is BackendResult.Loading -> Result.failure(IllegalStateException("Badge review request is still in progress."))
        }
    }

    override suspend fun manageGovernanceRole(
        actor: User,
        targetUid: String,
        badgeReviewer: Boolean?,
        distinguishedCommittee: Boolean?
    ): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canManageBadgeGovernanceRoles(actor)) {
            return@withContext Result.failure(SecurityException("Only the Owner can assign or revoke separated badge governance roles."))
        }
        if (targetUid.isBlank() || targetUid == actor.id) {
            return@withContext Result.failure(IllegalArgumentException("Valid non-self target UID is required."))
        }
        when (val res = trustedBackend.manageBadgeGovernanceRole(targetUid, badgeReviewer, distinguishedCommittee)) {
            is BackendResult.Success -> {
                refreshForActor(actor)
                Result.success(Unit)
            }
            is BackendResult.Error -> {
                val msg = res.error.userFriendlyMessage()
                _repositoryError.value = msg
                Result.failure(Exception(msg))
            }
            is BackendResult.Loading -> Result.failure(IllegalStateException("Governance role update is still in progress."))
        }
    }

    override suspend fun getPrivateEvidenceForApplication(
        actor: User,
        applicationId: String
    ): Result<PrivateBadgeEvidenceRef?> = withContext(ioDispatcher) {
        val app = _applications.value.firstOrNull { it.id == applicationId }
        val isOwn = app != null && (app.applicantUid == actor.id || app.targetUid == actor.id)
        if (!isOwn && !RolePermissionMatrix.canViewPrivateBadgeEvidence(actor)) {
            return@withContext Result.failure(SecurityException("Private badge evidence access denied."))
        }
        val fs = firestoreProvider()
            ?: return@withContext Result.failure(IllegalStateException("Firestore is not initialized."))
        try {
            val evidId = app?.evidenceRefId?.takeIf { it.isNotBlank() }
            val doc = if (evidId != null) {
                fs.collection(FirestoreCollections.PRIVATE_BADGE_EVIDENCE).document(evidId).get().await()
            } else {
                val snap = fs.collection(FirestoreCollections.PRIVATE_BADGE_EVIDENCE)
                    .whereEqualTo("applicationId", applicationId)
                    .limit(1)
                    .get()
                    .await()
                snap.documents.firstOrNull()
            }
            if (doc == null || !doc.exists()) {
                Result.success(null)
            } else {
                Result.success(parsePrivateEvidence(doc))
            }
        } catch (e: Throwable) {
            val msg = FirestoreErrorMapper.mapException(e, "PrivateBadgeEvidence", applicationId).userFriendlyMessage()
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun loadPrivateEvidenceImageBytes(
        actor: User,
        storagePath: String
    ): Result<ByteArray> = withContext(ioDispatcher) {
        val isOwnPath = storagePath.startsWith("badgeEvidence/${actor.id}/")
        if (!isOwnPath && !RolePermissionMatrix.canViewPrivateBadgeEvidence(actor)) {
            return@withContext Result.failure(SecurityException("Authorized badge reviewer or committee claims required."))
        }
        if (storagePath.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("No private document image path stored for this application."))
        }
        documentStorage.downloadPrivateDocumentBytes(storagePath)
    }

    override suspend fun refreshForActor(actor: User): Result<Unit> = withContext(ioDispatcher) {
        if (actor.id.isBlank() || !hasSessionCheck(actor.id)) {
            _applications.value = emptyList()
            _auditLogs.value = emptyList()
            _repositoryError.value = null
            return@withContext Result.success(Unit)
        }
        val fs = firestoreProvider()
            ?: return@withContext Result.failure(IllegalStateException("Firestore is not initialized."))

        _isLoading.value = true
        _repositoryError.value = null
        try {
            val mergedApps = linkedMapOf<String, BadgeApplication>()

            suspend fun runAppQuery(query: Query) {
                val snap = query.get().await()
                snap.documents.mapNotNull { parseApplication(it) }.forEach { app ->
                    mergedApps[app.id] = app
                }
            }

            // Always allowed by rules for own items
            runAppQuery(fs.collection(FirestoreCollections.BADGE_APPLICATIONS).whereEqualTo("applicantUid", actor.id))
            runAppQuery(fs.collection(FirestoreCollections.BADGE_APPLICATIONS).whereEqualTo("targetUid", actor.id))
            runAppQuery(fs.collection(FirestoreCollections.BADGE_APPLICATIONS).whereEqualTo("nominatorUid", actor.id))

            // Separated badge reviewer scope (Faculty / Specialist / Vet)
            if (RolePermissionMatrix.hasPermission(actor, Permission.REVIEW_FACULTY_AND_SPECIALIST_BADGES)) {
                try {
                    listOf(
                        ProfessionalBadgeType.VERIFIED_VETERINARIAN,
                        ProfessionalBadgeType.UNIVERSITY_FACULTY,
                        ProfessionalBadgeType.VERIFIED_SPECIALIST
                    ).forEach { allowedType ->
                        runAppQuery(
                            fs.collection(FirestoreCollections.BADGE_APPLICATIONS)
                                .whereEqualTo("badgeType", allowedType.name)
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    if (FirestoreAuthGuard.isPermissionDenied(e)) {
                        VetoLogger.w(tag, "Badge reviewer queue skipped on PERMISSION_DENIED (claims may require token refresh)")
                    } else {
                        throw e
                    }
                }
            }

            // Separated Distinguished Committee scope
            if (RolePermissionMatrix.hasPermission(actor, Permission.REVIEW_DISTINGUISHED_BADGES)) {
                try {
                    runAppQuery(
                        fs.collection(FirestoreCollections.BADGE_APPLICATIONS)
                            .whereEqualTo("badgeType", ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL.name)
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    if (FirestoreAuthGuard.isPermissionDenied(e)) {
                        VetoLogger.w(tag, "Distinguished committee queue skipped on PERMISSION_DENIED (claims may require token refresh)")
                    } else {
                        throw e
                    }
                }
            }

            _applications.value = mergedApps.values.sortedByDescending { it.submittedAtMillis }

            // Audit logs (authorized badge reviewers, committee, or Owner only — never ordinary ADMIN)
            if (RolePermissionMatrix.canViewBadgeAuditLogs(actor)) {
                try {
                    val auditSnap = fs.collection(FirestoreCollections.BADGE_AUDIT_LOGS)
                        .orderBy("timestampMillis", Query.Direction.DESCENDING)
                        .limit(100)
                        .get()
                        .await()
                    _auditLogs.value = auditSnap.documents.mapNotNull { parseAuditEntry(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    if (FirestoreAuthGuard.isPermissionDenied(e)) {
                        VetoLogger.w(tag, "Badge audit logs skipped on PERMISSION_DENIED (claims may require token refresh)")
                        _auditLogs.value = emptyList()
                    } else {
                        throw e
                    }
                }
            } else {
                _auditLogs.value = emptyList()
            }

            refreshPublicBadgeDirectoryInternal(fs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val msg = FirestoreErrorMapper.mapException(e, "BadgeGovernance").userFriendlyMessage()
            VetoLogger.e(tag, "refreshForActor failed: $msg", e)
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        } finally {
            _isLoading.value = false
        }
    }

    override suspend fun refreshPublicBadgeDirectory(): Result<Map<String, PublicBadgeProfile>> =
        withContext(ioDispatcher) {
            val fs = firestoreProvider()
                ?: return@withContext Result.failure(IllegalStateException("Firestore is not initialized."))
            try {
                val map = refreshPublicBadgeDirectoryInternal(fs)
                Result.success(map)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "PublicBadgeDirectory").userFriendlyMessage()
                Result.failure(Exception(msg, e))
            }
        }

    override fun getPublicBadgesForUser(uid: String, nowMillis: Long): List<ProfessionalBadge> {
        val profile = _publicProfiles.value[uid] ?: return emptyList()
        return BadgeSanitizer.filterActivePublicBadges(profile.badges, nowMillis)
    }

    override fun clearSessionCache() {
        _applications.value = emptyList()
        _auditLogs.value = emptyList()
        _repositoryError.value = null
        _isLoading.value = false
    }

    private suspend fun refreshPublicBadgeDirectoryInternal(fs: FirebaseFirestore): Map<String, PublicBadgeProfile> {
        val snap = fs.collection(FirestoreCollections.PUBLIC_BADGE_PROFILES).get().await()
        val now = System.currentTimeMillis()
        val map = linkedMapOf<String, PublicBadgeProfile>()
        for (doc in snap.documents) {
            val dto = doc.toObject(PublicBadgeProfileDto::class.java)
            if (dto != null) {
                val domain = EntityMappers.toDomain(dto.copy(uid = dto.uid.ifBlank { doc.id }))
                val filtered = domain.copy(
                    badges = BadgeSanitizer.filterActivePublicBadges(domain.badges, now)
                )
                map[filtered.uid] = filtered
            }
        }
        _publicProfiles.value = map
        return map
    }

    private fun parseApplication(doc: DocumentSnapshot): BadgeApplication? {
        val badgeType = ProfessionalBadgeType.fromRaw(doc.getString("badgeType")) ?: return null
        val kind = try {
            BadgeApplicationKind.valueOf(doc.getString("applicationKind") ?: BadgeApplicationKind.SELF_APPLICATION.name)
        } catch (_: Exception) {
            BadgeApplicationKind.SELF_APPLICATION
        }
        @Suppress("UNCHECKED_CAST")
        val issues = (doc.get("aiDetectedIssues") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()

        return BadgeApplication(
            id = doc.getString("id") ?: doc.id,
            targetUid = doc.getString("targetUid") ?: "",
            targetName = doc.getString("targetName") ?: "",
            applicantUid = doc.getString("applicantUid") ?: "",
            nominatorUid = doc.getString("nominatorUid"),
            nominatorName = doc.getString("nominatorName"),
            applicationKind = kind,
            badgeType = badgeType,
            status = ProfessionalBadgeStatus.fromRaw(doc.getString("status")),
            submittedDocumentType = doc.getString("submittedDocumentType") ?: "",
            declaredInstitution = doc.getString("declaredInstitution") ?: "",
            declaredFaculty = doc.getString("declaredFaculty") ?: "",
            declaredDepartment = doc.getString("declaredDepartment") ?: "",
            declaredAcademicPosition = doc.getString("declaredAcademicPosition") ?: "",
            declaredSpecialty = doc.getString("declaredSpecialty") ?: "",
            achievementSummary = doc.getString("achievementSummary") ?: "",
            nominationRationale = doc.getString("nominationRationale") ?: "",
            aiExtractedName = doc.getString("aiExtractedName") ?: "",
            aiExtractedInstitution = doc.getString("aiExtractedInstitution") ?: "",
            aiExtractedFaculty = doc.getString("aiExtractedFaculty") ?: "",
            aiExtractedDepartment = doc.getString("aiExtractedDepartment") ?: "",
            aiExtractedAcademicPosition = doc.getString("aiExtractedAcademicPosition") ?: "",
            aiExtractedSpecialty = doc.getString("aiExtractedSpecialty") ?: "",
            aiConfidenceScore = doc.getDouble("aiConfidenceScore") ?: 0.0,
            aiPreCheckStatus = doc.getString("aiPreCheckStatus") ?: "PENDING",
            aiDetectedIssues = issues,
            isSuspectedFabricated = doc.getBoolean("isSuspectedFabricated") ?: false,
            reviewerCorrectedInstitution = doc.getString("reviewerCorrectedInstitution"),
            reviewerCorrectedFaculty = doc.getString("reviewerCorrectedFaculty"),
            reviewerCorrectedDepartment = doc.getString("reviewerCorrectedDepartment"),
            reviewerCorrectedAcademicPosition = doc.getString("reviewerCorrectedAcademicPosition"),
            reviewerCorrectedSpecialty = doc.getString("reviewerCorrectedSpecialty"),
            evidenceRefId = doc.getString("evidenceRefId") ?: "",
            privateStoragePath = doc.getString("privateStoragePath") ?: "",
            evidenceSha256 = doc.getString("evidenceSha256") ?: "",
            reviewerUid = doc.getString("reviewerUid"),
            decisionReason = doc.getString("decisionReason"),
            decisionRationale = doc.getString("decisionRationale"),
            linkedBadgeId = doc.getString("linkedBadgeId"),
            reviewVersion = doc.getLong("reviewVersion") ?: 1L,
            submittedAtMillis = doc.getLong("submittedAtMillis") ?: 0L,
            reviewedAtMillis = doc.getLong("reviewedAtMillis"),
            reverificationRequestedAtMillis = doc.getLong("reverificationRequestedAtMillis"),
            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        )
    }

    private fun parsePrivateEvidence(doc: DocumentSnapshot): PrivateBadgeEvidenceRef {
        val badgeType = ProfessionalBadgeType.fromRaw(doc.getString("badgeType")) ?: ProfessionalBadgeType.VERIFIED_VETERINARIAN
        @Suppress("UNCHECKED_CAST")
        val tamperFlags = (doc.get("tamperFlags") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
        return PrivateBadgeEvidenceRef(
            evidenceRefId = doc.getString("evidenceRefId") ?: doc.id,
            applicationId = doc.getString("applicationId") ?: "",
            badgeId = doc.getString("badgeId"),
            ownerUid = doc.getString("ownerUid") ?: "",
            badgeType = badgeType,
            storagePath = doc.getString("storagePath") ?: "",
            evidenceSha256 = doc.getString("evidenceSha256") ?: "",
            submittedDocumentType = doc.getString("submittedDocumentType") ?: "",
            redactedCredentialPreview = doc.getString("redactedCredentialPreview") ?: "",
            aiExtractedRawSummary = doc.getString("aiExtractedRawSummary") ?: "",
            internalReviewerNotes = doc.getString("internalReviewerNotes") ?: "",
            tamperFlags = tamperFlags,
            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
        )
    }

    private fun parseAuditEntry(doc: DocumentSnapshot): BadgeAuditEntry? {
        val badgeType = ProfessionalBadgeType.fromRaw(doc.getString("badgeType")) ?: return null
        val action = try {
            BadgeAuditAction.valueOf(doc.getString("action") ?: BadgeAuditAction.SUBMITTED.name)
        } catch (_: Exception) {
            BadgeAuditAction.SUBMITTED
        }
        return BadgeAuditEntry(
            id = doc.getString("id") ?: doc.id,
            badgeId = doc.getString("badgeId"),
            applicationId = doc.getString("applicationId") ?: "",
            targetUid = doc.getString("targetUid") ?: "",
            badgeType = badgeType,
            action = action,
            actorUid = doc.getString("actorUid") ?: "",
            actorRoleSummary = doc.getString("actorRoleSummary") ?: "",
            previousStatus = doc.getString("previousStatus") ?: "",
            newStatus = doc.getString("newStatus") ?: "",
            reason = doc.getString("reason") ?: "",
            timestampMillis = doc.getLong("timestampMillis") ?: 0L
        )
    }
}
