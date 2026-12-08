package com.example.data.admin

import com.example.core.audit.AuditEvent
import com.example.core.audit.AuditEventType
import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repository contract for the VETO Owner / Admin / Moderator Governance Console.
 */
interface AdminRepository {
    val stats: StateFlow<AdminDashboardStats>
    val users: StateFlow<List<User>>
    val verificationQueue: StateFlow<List<VerificationSubmission>>
    val moderationReports: StateFlow<List<ModerationReportItem>>
    val auditLogs: StateFlow<List<AuditEvent>>
    val appSettings: StateFlow<AdminAppSettings>
    val isLoading: StateFlow<Boolean>
    val repositoryError: StateFlow<String?>

    suspend fun refreshDashboard(actor: User): Result<Unit>
    suspend fun loadPrivateVerificationImage(storagePath: String): Result<ByteArray>
    suspend fun reviewVerification(
        actor: User,
        submission: VerificationSubmission,
        decision: DocumentVerificationStatus,
        rejectionReason: String?
    ): Result<Unit>
    suspend fun suspendUser(actor: User, target: User, reason: String): Result<Unit>
    suspend fun reactivateUser(actor: User, target: User): Result<Unit>
    suspend fun assignRole(actor: User, target: User, newRole: AppRole): Result<Unit>
    suspend fun moderateContent(
        actor: User,
        report: ModerationReportItem,
        removeContent: Boolean,
        note: String
    ): Result<Unit>
    suspend fun updateAppSettings(actor: User, settings: AdminAppSettings): Result<Unit>
    fun clearSessionCache()
}

/**
 * Explicit mock/test implementation of [AdminRepository] — used strictly in unit tests and explicit mock mode.
 */
class MockAdminRepository(
    initialUsers: List<User> = emptyList(),
    initialQueue: List<VerificationSubmission> = emptyList(),
    initialReports: List<ModerationReportItem> = emptyList(),
    initialAuditLogs: List<AuditEvent> = emptyList()
) : AdminRepository {

    private val _stats = MutableStateFlow(AdminDashboardStats())
    override val stats: StateFlow<AdminDashboardStats> = _stats.asStateFlow()

    private val _users = MutableStateFlow(initialUsers)
    override val users: StateFlow<List<User>> = _users.asStateFlow()

    private val _verificationQueue = MutableStateFlow(initialQueue)
    override val verificationQueue: StateFlow<List<VerificationSubmission>> = _verificationQueue.asStateFlow()

    private val _moderationReports = MutableStateFlow(initialReports)
    override val moderationReports: StateFlow<List<ModerationReportItem>> = _moderationReports.asStateFlow()

    private val _auditLogs = MutableStateFlow(initialAuditLogs)
    override val auditLogs: StateFlow<List<AuditEvent>> = _auditLogs.asStateFlow()

    private val _appSettings = MutableStateFlow(AdminAppSettings())
    override val appSettings: StateFlow<AdminAppSettings> = _appSettings.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    override val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    init {
        recomputeStats()
    }

    override suspend fun refreshDashboard(actor: User): Result<Unit> {
        recomputeStats()
        return Result.success(Unit)
    }

    override suspend fun loadPrivateVerificationImage(storagePath: String): Result<ByteArray> {
        return Result.failure(IllegalStateException("No private verification image binary in mock mode."))
    }

    override suspend fun reviewVerification(
        actor: User,
        submission: VerificationSubmission,
        decision: DocumentVerificationStatus,
        rejectionReason: String?
    ): Result<Unit> {
        if (actor.id == submission.userId) {
            return Result.failure(SecurityException("Reviewers cannot review their own verification submission."))
        }
        if ((decision == DocumentVerificationStatus.REJECTED || decision == DocumentVerificationStatus.NEEDS_RESUBMISSION) &&
            rejectionReason.isNullOrBlank()
        ) {
            return Result.failure(IllegalArgumentException("Rejection reason is required."))
        }
        _verificationQueue.value = _verificationQueue.value.map {
            if (it.id == submission.id) {
                it.copy(
                    documentVerificationStatus = decision,
                    status = decision.toLegacyVerificationStatus(),
                    rejectionReason = rejectionReason,
                    reviewedByUid = actor.id,
                    reviewedAtMillis = System.currentTimeMillis()
                )
            } else it
        }
        _users.value = _users.value.map { u ->
            if (u.id == submission.userId) {
                u.copy(
                    documentVerificationStatus = decision,
                    verificationStatus = decision.toLegacyVerificationStatus()
                )
            } else u
        }
        recomputeStats()
        return Result.success(Unit)
    }

    override suspend fun suspendUser(actor: User, target: User, reason: String): Result<Unit> {
        if (target.appRole == AppRole.OWNER || target.isOwnerClaim) {
            return Result.failure(SecurityException("Owner account cannot be suspended."))
        }
        _users.value = _users.value.map {
            if (it.id == target.id) it.copy(accountStatus = AccountStatus.SUSPENDED, suspensionReason = reason) else it
        }
        recomputeStats()
        return Result.success(Unit)
    }

    override suspend fun reactivateUser(actor: User, target: User): Result<Unit> {
        _users.value = _users.value.map {
            if (it.id == target.id) it.copy(accountStatus = AccountStatus.ACTIVE, suspensionReason = null) else it
        }
        recomputeStats()
        return Result.success(Unit)
    }

    override suspend fun assignRole(actor: User, target: User, newRole: AppRole): Result<Unit> {
        if (target.appRole == AppRole.OWNER || target.isOwnerClaim || newRole == AppRole.OWNER) {
            return Result.failure(SecurityException("Owner role cannot be altered remotely."))
        }
        _users.value = _users.value.map {
            if (it.id == target.id) {
                it.copy(
                    appRole = newRole,
                    isAdminClaim = newRole == AppRole.ADMIN,
                    isModeratorClaim = newRole == AppRole.MODERATOR
                )
            } else it
        }
        recomputeStats()
        return Result.success(Unit)
    }

    override suspend fun moderateContent(
        actor: User,
        report: ModerationReportItem,
        removeContent: Boolean,
        note: String
    ): Result<Unit> {
        _moderationReports.value = _moderationReports.value.map {
            if (it.id == report.id) {
                it.copy(status = if (removeContent) ModerationReportStatus.REMOVED else ModerationReportStatus.DISMISSED)
            } else it
        }
        recomputeStats()
        return Result.success(Unit)
    }

    override suspend fun updateAppSettings(actor: User, settings: AdminAppSettings): Result<Unit> {
        _appSettings.value = settings.copy(updatedByUid = actor.id, updatedAtMillis = System.currentTimeMillis())
        return Result.success(Unit)
    }

    override fun clearSessionCache() {
        _users.value = emptyList()
        _verificationQueue.value = emptyList()
        _moderationReports.value = emptyList()
        _auditLogs.value = emptyList()
        _stats.value = AdminDashboardStats()
    }

    private fun recomputeStats() {
        val allUsers = _users.value
        val allReqs = _verificationQueue.value
        _stats.value = AdminDashboardStats(
            totalUsers = allUsers.size,
            verifiedVets = allUsers.count { it.appRole == AppRole.VETERINARIAN && it.documentVerificationStatus == DocumentVerificationStatus.APPROVED },
            verifiedStudents = allUsers.count { it.appRole == AppRole.VETERINARY_STUDENT && it.documentVerificationStatus == DocumentVerificationStatus.APPROVED },
            pendingVerifications = allReqs.count { it.documentVerificationStatus == DocumentVerificationStatus.PENDING },
            rejectedVerifications = allReqs.count { it.documentVerificationStatus == DocumentVerificationStatus.REJECTED || it.documentVerificationStatus == DocumentVerificationStatus.NEEDS_RESUBMISSION },
            reportedContentCount = _moderationReports.value.count { it.status == ModerationReportStatus.OPEN },
            trainingProviders = allUsers.count { it.appRole == AppRole.TRAINING_PROVIDER },
            suspendedUsers = allUsers.count { it.accountStatus == AccountStatus.SUSPENDED }
        )
    }
}
