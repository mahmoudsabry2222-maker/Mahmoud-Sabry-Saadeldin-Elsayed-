package com.example.data.badge

import com.example.data.backend.BadgeFieldOverrides
import com.example.models.BadgeApplication
import com.example.models.BadgeAuditEntry
import com.example.models.BadgeLifecycleOperation
import com.example.models.PrivateBadgeEvidenceRef
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeType
import com.example.models.PublicBadgeProfile
import com.example.models.User
import kotlinx.coroutines.flow.StateFlow

/**
 * Authoritative repository contract for the VETO Professional Identity & Distinction Badge System.
 */
interface BadgeRepository {
    val applications: StateFlow<List<BadgeApplication>>
    val auditLogs: StateFlow<List<BadgeAuditEntry>>
    val publicProfiles: StateFlow<Map<String, PublicBadgeProfile>>
    val isLoading: StateFlow<Boolean>
    val repositoryError: StateFlow<String?>

    suspend fun submitApplication(
        actor: User,
        application: BadgeApplication,
        sanitizedJpegBytes: ByteArray?,
        submittedDocumentNumberOrCardCode: String = "",
        aiExtractedRawSummary: String = "",
        tamperFlags: List<String> = emptyList()
    ): Result<BadgeApplication>

    suspend fun reviewOrManageBadge(
        actor: User,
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
    ): Result<ProfessionalBadge>

    suspend fun manageGovernanceRole(
        actor: User,
        targetUid: String,
        badgeReviewer: Boolean?,
        distinguishedCommittee: Boolean?
    ): Result<Unit>

    suspend fun getPrivateEvidenceForApplication(
        actor: User,
        applicationId: String
    ): Result<PrivateBadgeEvidenceRef?>

    suspend fun loadPrivateEvidenceImageBytes(
        actor: User,
        storagePath: String
    ): Result<ByteArray>

    suspend fun refreshForActor(actor: User): Result<Unit>
    suspend fun refreshPublicBadgeDirectory(): Result<Map<String, PublicBadgeProfile>>
    fun getPublicBadgesForUser(uid: String, nowMillis: Long = System.currentTimeMillis()): List<ProfessionalBadge>
    fun clearSessionCache()
}
