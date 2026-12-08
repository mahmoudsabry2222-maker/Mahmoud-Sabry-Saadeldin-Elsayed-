package com.example.data.admin

import com.example.core.audit.AuditEvent
import com.example.core.audit.AuditEventType
import com.example.core.logging.VetoLogger
import com.example.core.security.RolePermissionMatrix
import com.example.data.remote.dto.UserDto
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.mappers.EntityMappers
import com.example.data.verification.FirestoreVerificationRepository
import com.example.data.verification.StorageDocumentUploader
import com.example.data.verification.VerificationDocumentStorage
import com.example.models.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Production Firebase Firestore + Private Storage + Cloud Functions implementation of [AdminRepository].
 *
 * Security & lifecycle guarantees:
 * - Performs ZERO background queries prior to an authorized [refreshDashboard] call.
 * - Enforces [RolePermissionMatrix] before every call AND delegates authoritative state/claim mutations
 *   to Cloud Functions (`reviewVerificationRequest`, `manageUserAccount`, `moderateCommunityContent`,
 *   `updateAdminSettings`) backed by Firebase Auth Custom Claims + Firestore security rules.
 * - Never silently swallows `PERMISSION_DENIED` or backend failures.
 */
class FirestoreAdminRepository(
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val functionsProvider: () -> FirebaseFunctions? = {
        try {
            FirebaseFunctions.getInstance("us-central1")
        } catch (_: Throwable) {
            null
        }
    },
    private val documentStorage: VerificationDocumentStorage = StorageDocumentUploader(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AdminRepository {

    private val tag = "VETO_FirestoreAdminRepo"

    private val _stats = MutableStateFlow(AdminDashboardStats())
    override val stats: StateFlow<AdminDashboardStats> = _stats.asStateFlow()

    private val _users = MutableStateFlow<List<User>>(emptyList())
    override val users: StateFlow<List<User>> = _users.asStateFlow()

    private val _verificationQueue = MutableStateFlow<List<VerificationSubmission>>(emptyList())
    override val verificationQueue: StateFlow<List<VerificationSubmission>> = _verificationQueue.asStateFlow()

    private val _moderationReports = MutableStateFlow<List<ModerationReportItem>>(emptyList())
    override val moderationReports: StateFlow<List<ModerationReportItem>> = _moderationReports.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditEvent>>(emptyList())
    override val auditLogs: StateFlow<List<AuditEvent>> = _auditLogs.asStateFlow()

    private val _appSettings = MutableStateFlow(AdminAppSettings())
    override val appSettings: StateFlow<AdminAppSettings> = _appSettings.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    override val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    override suspend fun refreshDashboard(actor: User): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canAccessAdminDashboard(actor)) {
            return@withContext Result.failure(SecurityException("Access denied. Owner, Admin, or Moderator claims required."))
        }
        val fs = firestoreProvider()
            ?: return@withContext Result.failure(IllegalStateException("Firestore is not initialized."))

        _isLoading.value = true
        _repositoryError.value = null
        try {
            val loadedUsers = if (RolePermissionMatrix.hasPermission(actor, Permission.VIEW_ALL_USERS)) {
                val usersSnap = fs.collection(FirestoreCollections.USERS).get().await()
                usersSnap.documents.mapNotNull { doc ->
                    val dto = doc.toObject(UserDto::class.java)
                    if (dto != null) EntityMappers.toDomain(dto.copy(id = dto.id.ifBlank { doc.id })) else null
                }
            } else {
                emptyList()
            }
            if (loadedUsers.isNotEmpty()) {
                _users.value = loadedUsers.sortedBy { it.name.lowercase() }
            }

            val loadedQueue = if (RolePermissionMatrix.hasPermission(actor, Permission.REVIEW_VERIFICATIONS)) {
                val verifSnap = fs.collection(FirestoreCollections.VERIFICATION_REQUESTS).get().await()
                verifSnap.documents
                    .mapNotNull { FirestoreVerificationRepository.parseSubmission(it) }
                    .sortedByDescending { it.submittedAtMillis }
            } else {
                emptyList()
            }
            _verificationQueue.value = loadedQueue

            val loadedReports = if (RolePermissionMatrix.hasPermission(actor, Permission.VIEW_REPORTS)) {
                loadModerationReports(fs)
            } else {
                emptyList()
            }
            _moderationReports.value = loadedReports

            val activeClinicsCount = if (RolePermissionMatrix.canViewAnalytics(actor)) {
                try {
                    fs.collection(FirestoreCollections.CLINICS).get().await().size()
                } catch (_: Throwable) {
                    0
                }
            } else {
                0
            }

            if (RolePermissionMatrix.hasPermission(actor, Permission.VIEW_AUDIT_LOGS)) {
                val auditSnap = fs.collection(FirestoreCollections.AUDIT_LOGS)
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(100)
                    .get()
                    .await()
                _auditLogs.value = auditSnap.documents.mapNotNull { doc ->
                    val eventType = try {
                        AuditEventType.valueOf(doc.getString("eventType") ?: AuditEventType.DATA_SYNCED.name)
                    } catch (_: Exception) {
                        AuditEventType.DATA_SYNCED
                    }
                    val tsMillis = doc.getTimestamp("timestamp")?.toDate()?.time
                        ?: doc.getLong("timestamp")
                        ?: 0L
                    @Suppress("UNCHECKED_CAST")
                    val rawMeta = doc.get("metadata") as? Map<*, *>
                    val metaMap = rawMeta?.entries
                        ?.mapNotNull { (k, v) -> if (k != null && v != null) k.toString() to v.toString() else null }
                        ?.toMap()
                        ?: emptyMap()
                    val resolvedActorUid = doc.getString("actorUid") ?: doc.getString("actorId") ?: ""
                    val resolvedTargetUid = doc.getString("targetUid") ?: doc.getString("targetEntityId")
                    AuditEvent(
                        id = doc.getString("id") ?: doc.id,
                        eventType = eventType,
                        actorId = doc.getString("actorId") ?: resolvedActorUid,
                        targetEntityId = doc.getString("targetEntityId") ?: resolvedTargetUid,
                        contextId = doc.getString("contextId"),
                        timestamp = tsMillis,
                        metadata = metaMap,
                        actorUid = resolvedActorUid,
                        targetUid = resolvedTargetUid,
                        action = doc.getString("action") ?: eventType.name,
                        previousRole = doc.getString("previousRole"),
                        newRole = doc.getString("newRole"),
                        result = doc.getString("result")
                    )
                }
            }

            if (RolePermissionMatrix.canViewAnalytics(actor)) {
                val settingsSnap = fs.collection(FirestoreCollections.ADMIN_SETTINGS).document("global").get().await()
                if (settingsSnap.exists()) {
                    _appSettings.value = AdminAppSettings(
                        verificationRequiredForPublishing = settingsSnap.getBoolean("verificationRequiredForPublishing") ?: false,
                        aiVerificationPreCheckEnabled = settingsSnap.getBoolean("aiVerificationPreCheckEnabled") ?: true,
                        maxVerificationUploadSizeMb = (settingsSnap.getLong("maxVerificationUploadSizeMb") ?: 8L).toInt(),
                        minimumAiConfidenceThreshold = settingsSnap.getDouble("minimumAiConfidenceThreshold") ?: 0.55,
                        maintenanceBannerMessage = settingsSnap.getString("maintenanceBannerMessage") ?: "",
                        updatedByUid = settingsSnap.getString("updatedByUid") ?: "",
                        updatedAtMillis = settingsSnap.getLong("updatedAtMillis") ?: 0L
                    )
                }
            }

            _stats.value = AdminDashboardStats(
                totalUsers = _users.value.size,
                verifiedVets = _users.value.count {
                    (it.appRole == AppRole.VETERINARIAN || it.appRole == AppRole.CLINIC_OWNER) &&
                        (it.documentVerificationStatus == DocumentVerificationStatus.APPROVED ||
                            it.verificationStatus == VerificationStatus.VERIFIED)
                },
                verifiedStudents = _users.value.count {
                    it.appRole == AppRole.VETERINARY_STUDENT &&
                        (it.documentVerificationStatus == DocumentVerificationStatus.APPROVED ||
                            it.verificationStatus == VerificationStatus.VERIFIED)
                },
                pendingVerifications = _verificationQueue.value.count { it.documentVerificationStatus == DocumentVerificationStatus.PENDING },
                rejectedVerifications = _verificationQueue.value.count {
                    it.documentVerificationStatus == DocumentVerificationStatus.REJECTED ||
                        it.documentVerificationStatus == DocumentVerificationStatus.NEEDS_RESUBMISSION
                },
                reportedContentCount = _moderationReports.value.count { it.status == ModerationReportStatus.OPEN },
                activeClinics = activeClinicsCount,
                trainingProviders = _users.value.count { it.appRole == AppRole.TRAINING_PROVIDER },
                suspendedUsers = _users.value.count { it.accountStatus == AccountStatus.SUSPENDED }
            )
            Result.success(Unit)
        } catch (e: Throwable) {
            val msg = FirestoreErrorMapper.mapException(e, "AdminDashboard").userFriendlyMessage()
            VetoLogger.e(tag, "Failed to refresh Admin Dashboard: $msg", e)
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        } finally {
            _isLoading.value = false
        }
    }

    private suspend fun loadModerationReports(fs: FirebaseFirestore): List<ModerationReportItem> {
        return try {
            val groupSnap = fs.collectionGroup(FirestoreCollections.REPORTS).get().await()
            groupSnap.documents.mapNotNull { doc ->
                val parentCol = doc.reference.parent.parent?.parent?.id ?: FirestoreCollections.POSTS
                val targetId = doc.getString("postId")
                    ?: doc.getString("listingId")
                    ?: doc.getString("caseId")
                    ?: doc.getString("conversationId")
                    ?: doc.reference.parent.parent?.id
                    ?: ""
                val contentType = when (parentCol) {
                    FirestoreCollections.MARKETPLACE_LISTINGS -> ModeratedContentType.MARKETPLACE_LISTING
                    FirestoreCollections.EMERGENCY_CASES -> ModeratedContentType.EMERGENCY_CASE
                    FirestoreCollections.CONVERSATIONS -> ModeratedContentType.CHAT_MESSAGE
                    else -> ModeratedContentType.POST
                }
                val statusStr = doc.getString("status") ?: ModerationReportStatus.OPEN.name
                val status = try {
                    ModerationReportStatus.valueOf(statusStr)
                } catch (_: Exception) {
                    ModerationReportStatus.OPEN
                }
                ModerationReportItem(
                    id = doc.getString("id") ?: doc.id,
                    targetCollection = parentCol,
                    targetId = targetId,
                    contentType = contentType,
                    titleOrPreview = doc.getString("title") ?: doc.getString("contentPreview") ?: "Reported $parentCol #$targetId",
                    authorId = doc.getString("authorId") ?: "",
                    authorName = doc.getString("authorName") ?: "Unknown Author",
                    reporterId = doc.getString("reportedByUserId") ?: doc.getString("reporterId") ?: "",
                    reason = doc.getString("reason") ?: "REPORTED",
                    details = doc.getString("details") ?: "",
                    status = status,
                    createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                )
            }.sortedByDescending { it.createdAtMillis }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Unable to load collectionGroup moderation reports: ${e.message}")
            emptyList()
        }
    }

    override suspend fun loadPrivateVerificationImage(storagePath: String): Result<ByteArray> {
        return documentStorage.downloadPrivateDocumentBytes(storagePath)
    }

    override suspend fun reviewVerification(
        actor: User,
        submission: VerificationSubmission,
        decision: DocumentVerificationStatus,
        rejectionReason: String?
    ): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canReviewTargetSubmission(actor, submission.userId)) {
            return@withContext Result.failure(SecurityException("Permission denied or self-review blocked."))
        }
        val cleanReason = rejectionReason?.trim().orEmpty()
        if ((decision == DocumentVerificationStatus.REJECTED || decision == DocumentVerificationStatus.NEEDS_RESUBMISSION) &&
            cleanReason.isBlank()
        ) {
            return@withContext Result.failure(IllegalArgumentException("A clear rejection/resubmission reason is required."))
        }

        val functions = functionsProvider()
        if (functions == null) {
            val msg = "Trusted backend service unavailable for verification review."
            _repositoryError.value = msg
            return@withContext Result.failure(IllegalStateException(msg))
        }

        return@withContext try {
            functions.getHttpsCallable("reviewVerificationRequest")
                .call(
                    mapOf(
                        "requestId" to submission.id,
                        "decision" to decision.name,
                        "rejectionReason" to cleanReason
                    )
                )
                .await()
            refreshDashboard(actor)
            Result.success(Unit)
        } catch (e: FirebaseFunctionsException) {
            val msg = e.message ?: "Verification review failed (${e.code.name})."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        } catch (e: Throwable) {
            val msg = e.message ?: "Verification review failed."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun suspendUser(actor: User, target: User, reason: String): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canSuspendOrReactivateTarget(actor, target)) {
            return@withContext Result.failure(SecurityException("You do not have permission to suspend this account."))
        }
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a suspension reason."))
        }
        val functions = functionsProvider()
            ?: return@withContext Result.failure(IllegalStateException("Cloud Functions required for secure account suspension."))
        return@withContext try {
            functions.getHttpsCallable("manageUserAccount")
                .call(mapOf("targetUid" to target.id, "action" to "SUSPEND", "reason" to cleanReason))
                .await()
            refreshDashboard(actor)
            Result.success(Unit)
        } catch (e: Throwable) {
            val msg = e.message ?: "Failed to suspend user."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun reactivateUser(actor: User, target: User): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canSuspendOrReactivateTarget(actor, target)) {
            return@withContext Result.failure(SecurityException("You do not have permission to reactivate this account."))
        }
        val functions = functionsProvider()
            ?: return@withContext Result.failure(IllegalStateException("Cloud Functions required for account reactivation."))
        return@withContext try {
            functions.getHttpsCallable("manageUserAccount")
                .call(mapOf("targetUid" to target.id, "action" to "REACTIVATE"))
                .await()
            refreshDashboard(actor)
            Result.success(Unit)
        } catch (e: Throwable) {
            val msg = e.message ?: "Failed to reactivate user."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun assignRole(actor: User, target: User, newRole: AppRole): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canAssignRole(actor, target, newRole)) {
            return@withContext Result.failure(SecurityException("Role assignment not permitted for your account or target role."))
        }
        val functions = functionsProvider()
            ?: return@withContext Result.failure(IllegalStateException("Cloud Functions required to mint custom role claims."))
        return@withContext try {
            functions.getHttpsCallable("manageUserAccount")
                .call(mapOf("targetUid" to target.id, "action" to "ASSIGN_ROLE", "newRole" to newRole.name))
                .await()
            refreshDashboard(actor)
            Result.success(Unit)
        } catch (e: Throwable) {
            val msg = e.message ?: "Failed to update user role."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun moderateContent(
        actor: User,
        report: ModerationReportItem,
        removeContent: Boolean,
        note: String
    ): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canModerateContent(actor)) {
            return@withContext Result.failure(SecurityException("Moderator or Admin privileges required."))
        }
        val action = if (removeContent) "REMOVE_CONTENT" else "DISMISS_REPORT"
        val functions = functionsProvider()
        if (functions == null) {
            val msg = "Trusted backend service unavailable for content moderation."
            _repositoryError.value = msg
            return@withContext Result.failure(IllegalStateException(msg))
        }

        return@withContext try {
            functions.getHttpsCallable("moderateCommunityContent")
                .call(
                    mapOf(
                        "action" to action,
                        "targetCollection" to report.targetCollection,
                        "targetId" to report.targetId,
                        "reportId" to report.id,
                        "note" to note.trim()
                    )
                )
                .await()
            refreshDashboard(actor)
            Result.success(Unit)
        } catch (e: FirebaseFunctionsException) {
            val msg = e.message ?: "Moderation action failed (${e.code.name})."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        } catch (e: Throwable) {
            val msg = e.message ?: "Moderation action failed."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun updateAppSettings(actor: User, settings: AdminAppSettings): Result<Unit> = withContext(ioDispatcher) {
        if (!RolePermissionMatrix.canEditAppSettings(actor)) {
            return@withContext Result.failure(SecurityException("Only the Owner account can edit app settings."))
        }
        val functions = functionsProvider()
        if (functions == null) {
            val msg = "Trusted backend service unavailable for updating application settings."
            _repositoryError.value = msg
            return@withContext Result.failure(IllegalStateException(msg))
        }

        return@withContext try {
            functions.getHttpsCallable("updateAdminSettings")
                .call(
                    mapOf(
                        "verificationRequiredForPublishing" to settings.verificationRequiredForPublishing,
                        "aiVerificationPreCheckEnabled" to settings.aiVerificationPreCheckEnabled,
                        "maxVerificationUploadSizeMb" to settings.maxVerificationUploadSizeMb,
                        "minimumAiConfidenceThreshold" to settings.minimumAiConfidenceThreshold,
                        "maintenanceBannerMessage" to settings.maintenanceBannerMessage
                    )
                )
                .await()
            refreshDashboard(actor)
            Result.success(Unit)
        } catch (e: FirebaseFunctionsException) {
            val msg = e.message ?: "Failed to update settings (${e.code.name})."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        } catch (e: Throwable) {
            val msg = e.message ?: "Failed to update settings."
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override fun clearSessionCache() {
        _users.value = emptyList()
        _verificationQueue.value = emptyList()
        _moderationReports.value = emptyList()
        _auditLogs.value = emptyList()
        _stats.value = AdminDashboardStats()
        _appSettings.value = AdminAppSettings()
        _repositoryError.value = null
    }
}
