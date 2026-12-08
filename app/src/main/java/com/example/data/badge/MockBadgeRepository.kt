package com.example.data.badge

import com.example.core.security.RolePermissionMatrix
import com.example.core.verification.DuplicateEvidenceDetector
import com.example.data.MockData
import com.example.data.backend.BadgeFieldOverrides
import com.example.models.AccountStatus
import com.example.models.BadgeApplication
import com.example.models.BadgeApplicationKind
import com.example.models.BadgeAuditAction
import com.example.models.BadgeAuditEntry
import com.example.models.BadgeLifecycleOperation
import com.example.models.BadgeSanitizer
import com.example.models.PrivateBadgeEvidenceRef
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeStatus
import com.example.models.ProfessionalBadgeType
import com.example.models.PublicBadgeProfile
import com.example.models.User
import com.example.models.VerificationStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * In-memory stateful [BadgeRepository] enforcing the exact same security, separation-of-duties,
 * anti-self-approval, anti-fraud, concurrency, and public/private isolation invariants as Cloud Functions.
 */
class MockBadgeRepository(
    initialUsers: List<User> = listOf(
        MockData.currentUser,
        MockData.drAhmed,
        MockData.drSara,
        MockData.drYoussef,
        MockData.drElena,
        MockData.drLayla
    ),
    initialApplications: List<BadgeApplication> = defaultSampleApplications(),
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) : BadgeRepository {

    private val _applications = MutableStateFlow(initialApplications)
    override val applications: StateFlow<List<BadgeApplication>> = _applications.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<BadgeAuditEntry>>(emptyList())
    override val auditLogs: StateFlow<List<BadgeAuditEntry>> = _auditLogs.asStateFlow()

    private val userBadgesByUid = linkedMapOf<String, List<ProfessionalBadge>>()
    private val privateEvidenceByAppId = linkedMapOf<String, PrivateBadgeEvidenceRef>()

    private val _publicProfiles = MutableStateFlow<Map<String, PublicBadgeProfile>>(emptyMap())
    override val publicProfiles: StateFlow<Map<String, PublicBadgeProfile>> = _publicProfiles.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    override val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private val knownUserMeta = linkedMapOf<String, User>()

    init {
        initialUsers.forEach { user ->
            knownUserMeta[user.id] = user
            if (user.professionalBadges.isNotEmpty()) {
                userBadgesByUid[user.id] = user.professionalBadges
            }
        }
        rebuildPublicProfiles()
    }

    override suspend fun submitApplication(
        actor: User,
        application: BadgeApplication,
        sanitizedJpegBytes: ByteArray?,
        submittedDocumentNumberOrCardCode: String,
        aiExtractedRawSummary: String,
        tamperFlags: List<String>
    ): Result<BadgeApplication> {
        if (actor.id.isBlank() || actor.accountStatus == AccountStatus.SUSPENDED) {
            return Result.failure(SecurityException("Active authenticated account required to submit a badge application."))
        }
        if (application.isSuspectedFabricated || tamperFlags.isNotEmpty()) {
            return Result.failure(IllegalArgumentException("Submitted evidence failed anti-tamper verification."))
        }
        if (application.applicationKind == BadgeApplicationKind.NOMINATION) {
            if (application.badgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                return Result.failure(IllegalArgumentException("Peer nomination is restricted to Distinguished Professional."))
            }
            if (!RolePermissionMatrix.canNominateColleagueForDistinguished(actor, application.targetUid)) {
                return Result.failure(SecurityException("Cannot nominate self as a peer or target UID is invalid."))
            }
        } else if (application.targetUid != actor.id) {
            return Result.failure(SecurityException("Self-applications must target your own account."))
        }

        if (application.badgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST) {
            val spec = application.effectiveSpecialty()
            if (BadgeSanitizer.isOverbroadSpecialtyClaim(spec)) {
                return Result.failure(IllegalArgumentException("Explicit narrow specialty is required; overbroad claims are blocked."))
            }
        }
        if (application.badgeType == ProfessionalBadgeType.UNIVERSITY_FACULTY &&
            application.effectiveInstitution().isBlank()
        ) {
            return Result.failure(IllegalArgumentException("University or institution name is required."))
        }
        if (application.badgeType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL &&
            application.achievementSummary.isBlank() &&
            application.nominationRationale.isBlank()
        ) {
            return Result.failure(IllegalArgumentException("Documented achievements or nomination rationale required."))
        }

        val existingHashes = privateEvidenceByAppId.values.map { it.evidenceSha256 } +
            _applications.value.map { it.evidenceSha256 }
        if (DuplicateEvidenceDetector.isDuplicateSha256(application.evidenceSha256, existingHashes)) {
            return Result.failure(IllegalArgumentException("Duplicate evidence detected; please submit an original credential."))
        }

        val duplicatePending = _applications.value.any {
            it.targetUid == application.targetUid &&
                it.badgeType == application.badgeType &&
                it.status == ProfessionalBadgeStatus.PENDING &&
                (application.badgeType != ProfessionalBadgeType.VERIFIED_SPECIALIST ||
                    it.effectiveSpecialty().equals(application.effectiveSpecialty(), ignoreCase = true))
        }
        if (duplicatePending) {
            return Result.failure(IllegalStateException("A pending ${application.badgeType.titleEn} application already exists."))
        }

        val now = timeProvider()
        val appId = application.id.ifBlank { "badgeapp_${UUID.randomUUID().toString().take(8)}" }
        val evidId = application.evidenceRefId.ifBlank { "evid_${UUID.randomUUID().toString().take(8)}" }
        val safePath = application.privateStoragePath.ifBlank {
            if (sanitizedJpegBytes != null) "badgeEvidence/${actor.id}/$appId/document.jpg" else ""
        }
        val clampedAiStatus = if (application.isSuspectedFabricated) "NEEDS_RESUBMISSION"
        else if (application.aiPreCheckStatus == "PENDING") "PENDING"
        else "NEEDS_RESUBMISSION"

        val normalized = application.copy(
            id = appId,
            applicantUid = actor.id,
            nominatorUid = if (application.applicationKind == BadgeApplicationKind.NOMINATION) actor.id else null,
            nominatorName = if (application.applicationKind == BadgeApplicationKind.NOMINATION) actor.name else null,
            status = ProfessionalBadgeStatus.PENDING, // Server invariant: never self-approved
            aiPreCheckStatus = clampedAiStatus,
            evidenceRefId = evidId,
            privateStoragePath = safePath,
            reviewerUid = null,
            reviewedAtMillis = null,
            linkedBadgeId = null,
            reviewVersion = 1L,
            submittedAtMillis = now,
            updatedAtMillis = now
        )

        privateEvidenceByAppId[appId] = PrivateBadgeEvidenceRef(
            evidenceRefId = evidId,
            applicationId = appId,
            ownerUid = actor.id,
            badgeType = normalized.badgeType,
            storagePath = safePath,
            evidenceSha256 = normalized.evidenceSha256,
            submittedDocumentType = normalized.submittedDocumentType,
            redactedCredentialPreview = submittedDocumentNumberOrCardCode.takeIf { it.isNotBlank() }
                ?.let { "***${it.takeLast(4)}" }.orEmpty(),
            aiExtractedRawSummary = aiExtractedRawSummary,
            tamperFlags = tamperFlags,
            createdAtMillis = now
        )

        _applications.value = listOf(normalized) + _applications.value
        appendAudit(
            BadgeAuditEntry(
                id = "baudit_${UUID.randomUUID().toString().take(8)}",
                applicationId = appId,
                targetUid = normalized.targetUid,
                badgeType = normalized.badgeType,
                action = if (normalized.applicationKind == BadgeApplicationKind.NOMINATION) {
                    BadgeAuditAction.NOMINATED
                } else {
                    BadgeAuditAction.SUBMITTED
                },
                actorUid = actor.id,
                actorRoleSummary = actor.appRole.name,
                previousStatus = "NONE",
                newStatus = "PENDING",
                reason = "Submitted for review",
                timestampMillis = now
            )
        )
        return Result.success(normalized)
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
    ): Result<ProfessionalBadge> {
        val now = timeProvider()
        val app = applicationId?.let { id -> _applications.value.firstOrNull { it.id == id } }
        if (applicationId != null && app == null) {
            return Result.failure(NoSuchElementException("Application '$applicationId' not found."))
        }

        val resolvedTargetUid = app?.targetUid ?: targetUid
        val resolvedType = app?.badgeType ?: badgeType

        if (RolePermissionMatrix.isSelfBadgeInvolvement(actor, resolvedTargetUid, app?.applicantUid, app?.nominatorUid)) {
            appendAudit(
                BadgeAuditEntry(
                    id = "baudit_blk_${UUID.randomUUID().toString().take(8)}",
                    badgeId = badgeId ?: app?.linkedBadgeId,
                    applicationId = applicationId.orEmpty(),
                    targetUid = resolvedTargetUid,
                    badgeType = resolvedType,
                    action = BadgeAuditAction.UNAUTHORIZED_ATTEMPT_BLOCKED,
                    actorUid = actor.id,
                    actorRoleSummary = actor.appRole.name,
                    previousStatus = app?.status?.name ?: "",
                    newStatus = "BLOCKED",
                    reason = "Self-approval / self-modification blocked",
                    timestampMillis = now
                )
            )
            return Result.failure(SecurityException("Anti-self-approval: you cannot review or modify your own badge or nomination."))
        }

        if (!RolePermissionMatrix.canManageBadgeLifecycle(actor, resolvedType, resolvedTargetUid, app?.applicantUid, app?.nominatorUid)) {
            appendAudit(
                BadgeAuditEntry(
                    id = "baudit_blk_${UUID.randomUUID().toString().take(8)}",
                    badgeId = badgeId ?: app?.linkedBadgeId,
                    applicationId = applicationId.orEmpty(),
                    targetUid = resolvedTargetUid,
                    badgeType = resolvedType,
                    action = BadgeAuditAction.UNAUTHORIZED_ATTEMPT_BLOCKED,
                    actorUid = actor.id,
                    actorRoleSummary = actor.appRole.name,
                    previousStatus = app?.status?.name ?: "",
                    newStatus = "BLOCKED",
                    reason = "Separated authority missing for ${resolvedType.name}",
                    timestampMillis = now
                )
            )
            return Result.failure(SecurityException("Insufficient badge governance permissions for ${resolvedType.titleEn}."))
        }

        if (expectedReviewVersion != null && app != null && app.reviewVersion != expectedReviewVersion) {
            return Result.failure(IllegalStateException("Concurrent review conflict detected; refresh and try again."))
        }

        val cleanReason = reason.trim()
        if (operation.requiresMandatoryReason && cleanReason.isBlank()) {
            return Result.failure(IllegalArgumentException("A mandatory reason is required for ${operation.labelEn}."))
        }

        val existingList = userBadgesByUid[resolvedTargetUid].orEmpty()
        val targetBadgeId = badgeId ?: app?.linkedBadgeId
        val existingBadge = existingList.firstOrNull {
            (targetBadgeId != null && it.badgeId == targetBadgeId) ||
                (it.type == resolvedType &&
                    (resolvedType != ProfessionalBadgeType.VERIFIED_SPECIALIST ||
                        it.verifiedSpecialty.equals(
                            overrides.verifiedSpecialty ?: app?.effectiveSpecialty(),
                            ignoreCase = true
                        )))
        }

        val effectiveInstitution = (overrides.institution ?: existingBadge?.issuingAuthorityOrInstitution ?: app?.effectiveInstitution()).orEmpty().trim()
        val effectiveFaculty = (overrides.faculty ?: existingBadge?.faculty ?: app?.effectiveFaculty()).orEmpty().trim()
        val effectiveDepartment = (overrides.department ?: existingBadge?.department ?: app?.effectiveDepartment()).orEmpty().trim()
        val effectiveAcademicPos = (overrides.academicPosition ?: existingBadge?.academicPosition ?: app?.effectiveAcademicPosition()).orEmpty().trim()
        val effectiveSpecialty = (overrides.verifiedSpecialty ?: existingBadge?.verifiedSpecialty ?: app?.effectiveSpecialty()).orEmpty().trim()
        val effectiveCriteria = (overrides.criteria ?: existingBadge?.criteria ?: app?.achievementSummary ?: app?.nominationRationale).orEmpty().trim()
        val effectiveRationale = (overrides.decisionRationale ?: cleanReason.takeIf { it.isNotBlank() } ?: existingBadge?.decisionRationale).orEmpty().trim()

        if (operation == BadgeLifecycleOperation.APPROVE && resolvedType == ProfessionalBadgeType.VERIFIED_SPECIALIST) {
            if (BadgeSanitizer.isOverbroadSpecialtyClaim(effectiveSpecialty)) {
                return Result.failure(IllegalArgumentException("Explicit narrow verified specialty required before approval."))
            }
        }
        if (operation == BadgeLifecycleOperation.APPROVE && resolvedType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
            if (effectiveCriteria.isBlank() && effectiveRationale.isBlank()) {
                return Result.failure(IllegalArgumentException("Distinguished Committee decision rationale or criteria required."))
            }
        }

        val previousStatus = existingBadge?.status ?: app?.status ?: ProfessionalBadgeStatus.PENDING
        val nextStatus = when (operation) {
            BadgeLifecycleOperation.APPROVE -> ProfessionalBadgeStatus.ACTIVE
            BadgeLifecycleOperation.REJECT -> ProfessionalBadgeStatus.REJECTED
            BadgeLifecycleOperation.REQUEST_MORE_EVIDENCE -> ProfessionalBadgeStatus.MORE_EVIDENCE_REQUIRED
            BadgeLifecycleOperation.SUSPEND -> ProfessionalBadgeStatus.SUSPENDED
            BadgeLifecycleOperation.EXPIRE -> ProfessionalBadgeStatus.EXPIRED
            BadgeLifecycleOperation.REVOKE -> ProfessionalBadgeStatus.REVOKED
            BadgeLifecycleOperation.REQUEST_REVERIFICATION ->
                if (existingBadge?.status == ProfessionalBadgeStatus.ACTIVE) {
                    ProfessionalBadgeStatus.ACTIVE
                } else {
                    ProfessionalBadgeStatus.MORE_EVIDENCE_REQUIRED
                }
        }

        val resolvedBadgeId = existingBadge?.badgeId
            ?: app?.linkedBadgeId
            ?: "badge_${resolvedType.name.lowercase()}_${resolvedTargetUid.take(6)}_$now"

        val reverifDays = resolvedType.defaultReverificationIntervalDays
        val updatedBadge = ProfessionalBadge(
            badgeId = resolvedBadgeId,
            type = resolvedType,
            publicTitleEn = resolvedType.titleEn,
            publicTitleAr = resolvedType.titleAr,
            status = nextStatus,
            issuingAuthorityOrInstitution = effectiveInstitution.ifBlank {
                if (resolvedType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) "VETO Distinguished Committee" else ""
            },
            verifiedSpecialty = if (resolvedType == ProfessionalBadgeType.VERIFIED_SPECIALIST) effectiveSpecialty else null,
            faculty = if (resolvedType == ProfessionalBadgeType.UNIVERSITY_FACULTY) effectiveFaculty.ifBlank { null } else null,
            department = if (resolvedType == ProfessionalBadgeType.UNIVERSITY_FACULTY) effectiveDepartment.ifBlank { null } else null,
            academicPosition = if (resolvedType == ProfessionalBadgeType.UNIVERSITY_FACULTY) effectiveAcademicPos.ifBlank { null } else null,
            criteria = if (resolvedType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) effectiveCriteria.ifBlank { null } else null,
            decisionRationale = if (resolvedType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) effectiveRationale.ifBlank { null } else null,
            issuedAtMillis = existingBadge?.issuedAtMillis?.takeIf { it > 0L }
                ?: if (operation == BadgeLifecycleOperation.APPROVE) now else 0L,
            expiresAtMillis = when (operation) {
                BadgeLifecycleOperation.EXPIRE -> now
                else -> expiresAtMillis ?: existingBadge?.expiresAtMillis
            },
            lastReverifiedAtMillis = if (operation == BadgeLifecycleOperation.APPROVE) now else existingBadge?.lastReverifiedAtMillis,
            nextReverificationAtMillis = when (operation) {
                BadgeLifecycleOperation.REQUEST_REVERIFICATION -> now
                BadgeLifecycleOperation.APPROVE -> reverifDays?.let { now + it * 86_400_000L }
                else -> existingBadge?.nextReverificationAtMillis
            },
            reviewerUid = actor.id,
            statusNote = cleanReason.ifBlank { null },
            auditHistoryCount = (existingBadge?.auditHistoryCount ?: 0) + 1
        )

        userBadgesByUid[resolvedTargetUid] = existingList.filterNot { it.badgeId == resolvedBadgeId } + updatedBadge
        knownUserMeta[resolvedTargetUid]?.let { existingUser ->
            knownUserMeta[resolvedTargetUid] = existingUser.copy(
                professionalBadges = userBadgesByUid[resolvedTargetUid].orEmpty(),
                verifiedSpecialties = BadgeSanitizer.deriveVerifiedSpecialties(userBadgesByUid[resolvedTargetUid].orEmpty(), now)
            )
        }
        rebuildPublicProfiles(now)

        if (app != null) {
            val updatedApp = app.copy(
                status = nextStatus,
                reviewerUid = actor.id,
                reviewedAtMillis = now,
                updatedAtMillis = now,
                reviewVersion = app.reviewVersion + 1,
                decisionReason = cleanReason.ifBlank { null },
                decisionRationale = updatedBadge.decisionRationale,
                linkedBadgeId = resolvedBadgeId,
                reviewerCorrectedInstitution = overrides.institution ?: app.reviewerCorrectedInstitution,
                reviewerCorrectedFaculty = overrides.faculty ?: app.reviewerCorrectedFaculty,
                reviewerCorrectedDepartment = overrides.department ?: app.reviewerCorrectedDepartment,
                reviewerCorrectedAcademicPosition = overrides.academicPosition ?: app.reviewerCorrectedAcademicPosition,
                reviewerCorrectedSpecialty = overrides.verifiedSpecialty ?: app.reviewerCorrectedSpecialty,
                reverificationRequestedAtMillis = if (operation == BadgeLifecycleOperation.REQUEST_REVERIFICATION) {
                    now
                } else {
                    app.reverificationRequestedAtMillis
                }
            )
            _applications.value = _applications.value.map { if (it.id == app.id) updatedApp else it }
            if (!internalReviewerNotes.isNullOrBlank()) {
                privateEvidenceByAppId[app.id]?.let { evid ->
                    privateEvidenceByAppId[app.id] = evid.copy(
                        badgeId = resolvedBadgeId,
                        internalReviewerNotes = internalReviewerNotes.trim()
                    )
                }
            }
        }

        val auditAction = when (operation) {
            BadgeLifecycleOperation.APPROVE -> BadgeAuditAction.APPROVED
            BadgeLifecycleOperation.REJECT -> BadgeAuditAction.REJECTED
            BadgeLifecycleOperation.REQUEST_MORE_EVIDENCE -> BadgeAuditAction.MORE_EVIDENCE_REQUESTED
            BadgeLifecycleOperation.SUSPEND -> BadgeAuditAction.SUSPENDED
            BadgeLifecycleOperation.EXPIRE -> BadgeAuditAction.EXPIRED
            BadgeLifecycleOperation.REVOKE -> BadgeAuditAction.REVOKED
            BadgeLifecycleOperation.REQUEST_REVERIFICATION -> BadgeAuditAction.REVERIFICATION_REQUESTED
        }
        appendAudit(
            BadgeAuditEntry(
                id = "baudit_${UUID.randomUUID().toString().take(8)}",
                badgeId = resolvedBadgeId,
                applicationId = applicationId.orEmpty(),
                targetUid = resolvedTargetUid,
                badgeType = resolvedType,
                action = auditAction,
                actorUid = actor.id,
                actorRoleSummary = actor.appRole.name,
                previousStatus = previousStatus.name,
                newStatus = nextStatus.name,
                reason = cleanReason,
                timestampMillis = now
            )
        )
        return Result.success(updatedBadge)
    }

    override suspend fun manageGovernanceRole(
        actor: User,
        targetUid: String,
        badgeReviewer: Boolean?,
        distinguishedCommittee: Boolean?
    ): Result<Unit> {
        if (!RolePermissionMatrix.canManageBadgeGovernanceRoles(actor)) {
            return Result.failure(SecurityException("Only the Owner can assign or revoke separated badge governance roles."))
        }
        if (targetUid == actor.id || targetUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Valid non-self target UID is required."))
        }
        knownUserMeta[targetUid]?.let { target ->
            knownUserMeta[targetUid] = target.copy(
                isBadgeReviewerClaim = badgeReviewer ?: target.isBadgeReviewerClaim,
                isDistinguishedCommitteeClaim = distinguishedCommittee ?: target.isDistinguishedCommitteeClaim
            )
        }
        return Result.success(Unit)
    }

    override suspend fun getPrivateEvidenceForApplication(
        actor: User,
        applicationId: String
    ): Result<PrivateBadgeEvidenceRef?> {
        val app = _applications.value.firstOrNull { it.id == applicationId }
        val isOwn = app != null && (app.applicantUid == actor.id || app.targetUid == actor.id)
        if (!isOwn && !RolePermissionMatrix.canViewPrivateBadgeEvidence(actor)) {
            return Result.failure(SecurityException("Private badge evidence access denied."))
        }
        return Result.success(privateEvidenceByAppId[applicationId])
    }

    override suspend fun loadPrivateEvidenceImageBytes(
        actor: User,
        storagePath: String
    ): Result<ByteArray> {
        if (!RolePermissionMatrix.canViewPrivateBadgeEvidence(actor)) {
            return Result.failure(SecurityException("Private evidence image access denied."))
        }
        return Result.failure(IllegalStateException("Local mock environment has no uploaded Storage binary."))
    }

    override suspend fun refreshForActor(actor: User): Result<Unit> {
        rebuildPublicProfiles(timeProvider())
        return Result.success(Unit)
    }

    override suspend fun refreshPublicBadgeDirectory(): Result<Map<String, PublicBadgeProfile>> {
        rebuildPublicProfiles(timeProvider())
        return Result.success(_publicProfiles.value)
    }

    override fun getPublicBadgesForUser(uid: String, nowMillis: Long): List<ProfessionalBadge> {
        return BadgeSanitizer.filterActivePublicBadges(userBadgesByUid[uid].orEmpty(), nowMillis)
    }

    override fun clearSessionCache() {
        _repositoryError.value = null
    }

    private fun appendAudit(entry: BadgeAuditEntry) {
        _auditLogs.value = listOf(entry) + _auditLogs.value
    }

    private fun rebuildPublicProfiles(nowMillis: Long = timeProvider()) {
        val map = linkedMapOf<String, PublicBadgeProfile>()
        val allUids = (knownUserMeta.keys + userBadgesByUid.keys).toSet()
        for (uid in allUids) {
            val baseUser = knownUserMeta[uid] ?: User(id = uid, name = uid)
            val badges = userBadgesByUid[uid] ?: baseUser.professionalBadges
            val enrichedUser = baseUser.copy(professionalBadges = badges)
            map[uid] = BadgeSanitizer.buildPublicBadgeProfile(enrichedUser, nowMillis)
        }
        _publicProfiles.value = map
    }

    companion object {
        fun defaultSampleApplications(): List<BadgeApplication> {
            val now = System.currentTimeMillis()
            return listOf(
                BadgeApplication(
                    id = "badgeapp_sample_faculty_1",
                    targetUid = MockData.drLayla.id,
                    targetName = MockData.drLayla.name,
                    applicantUid = MockData.drLayla.id,
                    applicationKind = BadgeApplicationKind.SELF_APPLICATION,
                    badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
                    status = ProfessionalBadgeStatus.PENDING,
                    submittedDocumentType = "UNIVERSITY_STAFF_ID",
                    declaredInstitution = "Cairo University",
                    declaredFaculty = "Faculty of Veterinary Medicine",
                    declaredDepartment = "Department of Avian & Wildlife Medicine",
                    declaredAcademicPosition = "Lecturer",
                    aiExtractedName = MockData.drLayla.name,
                    aiExtractedInstitution = "Cairo University",
                    aiExtractedFaculty = "Faculty of Veterinary Medicine",
                    aiExtractedDepartment = "Avian & Wildlife Medicine",
                    aiExtractedAcademicPosition = "Lecturer",
                    aiConfidenceScore = 0.91,
                    aiPreCheckStatus = "PENDING",
                    evidenceRefId = "evid_sample_faculty_1",
                    submittedAtMillis = now - 3_600_000L,
                    updatedAtMillis = now - 3_600_000L
                )
            )
        }
    }
}
