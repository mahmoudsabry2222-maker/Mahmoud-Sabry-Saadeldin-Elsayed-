package com.example.data

import com.example.core.audit.AuditEvent
import com.example.core.audit.AuditEventType
import com.example.core.audit.AuditLogger
import com.example.core.audit.DefaultAuditLogger
import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlagState
import com.example.core.backend.FeatureFlags
import com.example.core.logging.VetoLogger
import com.example.core.security.AuthTokenManager
import com.example.core.security.RolePermissionMatrix
import com.example.core.verification.VerificationPipelineCoordinator
import com.example.data.admin.AdminRepository
import com.example.data.admin.FirestoreAdminRepository
import com.example.data.admin.MockAdminRepository
import com.example.data.auth.AuthRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.backend.BackendResult
import com.example.data.backend.BadgeFieldOverrides
import com.example.data.badge.BadgeRepository
import com.example.data.badge.FirestoreBadgeRepository
import com.example.data.badge.MockBadgeRepository
import com.example.data.cases.ClinicalCaseRepository
import com.example.data.cases.FirestoreClinicalCaseRepository
import com.example.data.cases.MockClinicalCaseRepository
import com.example.data.chat.ChatRepository
import com.example.data.chat.FirestoreChatRepository
import com.example.data.chat.MockChatRepository
import com.example.data.clinic.FirestoreClinicRepository
import com.example.data.emergency.EmergencyNotificationEvent
import com.example.data.emergency.EmergencyRepository
import com.example.data.emergency.FirestoreEmergencyRepository
import com.example.data.emergency.MockEmergencyRepository
import com.example.data.knowledge.FirestoreKnowledgeRepository
import com.example.data.knowledge.KnowledgeRepository
import com.example.data.knowledge.MockKnowledgeRepository
import com.example.data.learning.FirestoreLearningCaseRepository
import com.example.data.learning.LearningCaseRepository
import com.example.data.learning.MockLearningCaseRepository
import com.example.data.marketplace.FirestoreMarketplaceRepository
import com.example.data.marketplace.MarketplaceRepository
import com.example.data.marketplace.MockMarketplaceRepository
import com.example.data.mentorship.FirestoreMentorshipRepository
import com.example.data.mentorship.MentorshipRepository
import com.example.data.mentorship.MockMentorshipRepository
import com.example.data.notification.FirestoreNotificationRepository
import com.example.data.notification.MockNotificationRepository
import com.example.data.notification.NotificationRepository
import com.example.data.calculators.FirestoreDrugReferenceRepository
import com.example.data.post.FirestorePostRepository
import com.example.data.post.MockPostRepository
import com.example.data.post.PostRepository
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.sync.DefaultSyncManager
import com.example.data.sync.PendingOperation
import com.example.data.sync.SyncManager
import com.example.data.sync.SyncStatus
import com.example.data.training.FirestoreTrainingRepository
import com.example.data.training.MockTrainingRepository
import com.example.data.training.TrainingRepository
import com.example.data.user.FirebaseProfilePhotoStorage
import com.example.data.user.FirestoreUserRepository
import com.example.data.user.LocalMockProfilePhotoStorage
import com.example.data.user.MockUserRepository
import com.example.data.user.ProfilePhotoStorage
import com.example.data.user.UserRepository
import com.example.data.verification.FirestoreVerificationRepository
import com.example.data.verification.MockVerificationRepository
import com.example.data.verification.VerificationRepository
import com.example.models.*
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

class VetoRepository(
    val authRepository: AuthRepository = MockAuthRepository(),
    val userRepository: UserRepository = MockUserRepository(),
    val verificationRepository: VerificationRepository = MockVerificationRepository(),
    val badgeRepository: BadgeRepository = MockBadgeRepository(),
    val postRepository: PostRepository = MockPostRepository(),
    val marketplaceRepository: MarketplaceRepository = MockMarketplaceRepository(),
    val emergencyRepository: EmergencyRepository = MockEmergencyRepository(),
    val chatRepository: ChatRepository = MockChatRepository(),
    val trainingRepository: TrainingRepository = MockTrainingRepository(),
    val mentorshipRepository: MentorshipRepository = MockMentorshipRepository(),
    val learningCaseRepository: LearningCaseRepository = MockLearningCaseRepository(),
    val knowledgeRepository: KnowledgeRepository = MockKnowledgeRepository(),
    val locationRepository: com.example.data.location.LocationRepository = com.example.data.location.MockLocationRepository(),
    val clinicRepository: com.example.data.clinic.ClinicRepository = com.example.data.clinic.MockClinicRepository(),
    val backendConfig: BackendConfig = BackendConfig(),
    val featureFlags: FeatureFlags = FeatureFlags(),
    val syncManager: SyncManager = DefaultSyncManager(),
    val auditLogger: AuditLogger = DefaultAuditLogger(),
    val tokenManager: AuthTokenManager = AuthTokenManager(),
    val clinicalCaseRepository: ClinicalCaseRepository = MockClinicalCaseRepository(),
    val notificationRepository: NotificationRepository = MockNotificationRepository(),
    val adminRepository: AdminRepository = MockAdminRepository(),
    val verificationPipeline: VerificationPipelineCoordinator = VerificationPipelineCoordinator(),
    val drugReferenceRepository: com.example.data.calculators.VeterinaryDrugReferenceRepository =
        com.example.data.calculators.FirestoreDrugReferenceRepository(),
    val profilePhotoStorage: ProfilePhotoStorage = LocalMockProfilePhotoStorage(),
    val trustedNotificationBackend: com.example.data.backend.TrustedNotificationBackend? = null,
    val isProductionMode: Boolean = false,
    private val repoDispatcher: CoroutineDispatcher = Dispatchers.IO,
    val sessionDiagnosticModule: com.example.core.diagnostics.FirebaseSessionDiagnosticModule =
        com.example.core.diagnostics.FirebaseSessionDiagnosticModule(
            repoAuthStateProvider = { authRepository.authState.value },
            callableEndpointSnapshotProvider = {
                buildCallableBackendSnapshot(
                    trainingRepository = trainingRepository,
                    trustedNotificationBackend = trustedNotificationBackend,
                    isProductionMode = isProductionMode,
                    featureFlags = featureFlags
                )
            }
        ),
    val diagnosticModule: com.example.core.diagnostics.FirebaseDiagnosticModule =
        com.example.core.diagnostics.FirebaseDiagnosticModule()
) {
    private val repoScope = CoroutineScope(SupervisorJob() + repoDispatcher)

    internal fun resolveCallableBackendSnapshot(): com.example.core.diagnostics.CallableBackendEndpointSnapshot =
        buildCallableBackendSnapshot(
            trainingRepository = trainingRepository,
            trustedNotificationBackend = trustedNotificationBackend,
            isProductionMode = isProductionMode,
            featureFlags = featureFlags
        )

    internal fun closeForTesting() {
        repoScope.cancel()
    }

    private val _repositoryErrors = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val repositoryErrors: SharedFlow<String> = _repositoryErrors.asSharedFlow()

    private val errorDedupLock = Any()
    private var lastReportedErrorCategory: String? = null
    private var lastReportedErrorMessage: String? = null
    private var lastReportedErrorAtMs: Long = 0L

    private fun resetErrorDeduplication() {
        synchronized(errorDedupLock) {
            lastReportedErrorCategory = null
            lastReportedErrorMessage = null
            lastReportedErrorAtMs = 0L
        }
    }

    private fun emitRepositoryError(message: String) {
        if (message.isBlank()) return
        val shouldEmit = synchronized(errorDedupLock) {
            val now = System.currentTimeMillis()
            val category = when {
                message.contains("Access restricted", ignoreCase = true) ||
                    message.contains("permission", ignoreCase = true) -> "access"
                message.contains("network", ignoreCase = true) ||
                    message.contains("unavailable", ignoreCase = true) ||
                    message.contains("connection", ignoreCase = true) -> "network"
                else -> message
            }
            val withinCooldown = (now - lastReportedErrorAtMs) < 15_000L
            if (withinCooldown && (category == lastReportedErrorCategory || message == lastReportedErrorMessage)) {
                false
            } else {
                lastReportedErrorCategory = category
                lastReportedErrorMessage = message
                lastReportedErrorAtMs = now
                true
            }
        }
        if (shouldEmit) {
            _repositoryErrors.tryEmit(message)
        }
    }

    val postsSyncState: StateFlow<RepositorySyncState> =
        (postRepository as? FirestorePostRepository)?.syncState
            ?: MutableStateFlow(RepositorySyncState.loaded()).asStateFlow()

    val clinicalCasesSyncState: StateFlow<RepositorySyncState> =
        (clinicalCaseRepository as? FirestoreClinicalCaseRepository)?.syncState
            ?: MutableStateFlow(RepositorySyncState.loaded()).asStateFlow()

    // Phase 5A: Backend Foundation & Synchronization Observables
    val syncStatus: StateFlow<SyncStatus> = syncManager.syncStatus
    val pendingOperations: StateFlow<List<PendingOperation>> = syncManager.pendingOperations
    val auditEvents: StateFlow<List<AuditEvent>> = auditLogger.auditEvents
    val featureFlagState: StateFlow<FeatureFlagState> = featureFlags.flags
    private val _currentUser = MutableStateFlow(if (isProductionMode) User() else MockData.currentUser)
    val currentUser: StateFlow<User> = _currentUser.asStateFlow()

    val authState: StateFlow<AuthState> = authRepository.authState

    fun updateUserProfile(updatedUser: User) {
        val previous = _currentUser.value
        _currentUser.value = updatedUser
        userRepository.setCurrentUser(updatedUser)
        authRepository.setCurrentUser(updatedUser)
        if (isProductionMode || featureFlags.useRemoteBackend) {
            repoScope.launch {
                val res = userRepository.updateProfile(updatedUser)
                res.onFailure { err ->
                    _currentUser.value = previous
                    userRepository.setCurrentUser(previous)
                    authRepository.setCurrentUser(previous)
                    _repositoryErrors.tryEmit(err.message ?: "Failed to save profile update.")
                }
            }
        }
    }

    fun syncCurrentUserFromAuth(user: User) {
        _currentUser.value = user
        userRepository.setCurrentUser(user)
    }

    private fun isSessionActiveFor(userId: String): Boolean {
        if (userId.isBlank() || _currentUser.value.id != userId) return false
        if (isProductionMode || featureFlags.useRemoteBackend) {
            return authRepository.currentUser.value?.id == userId
        }
        val authUser = authRepository.currentUser.value
        return authUser == null || authUser.id == userId || authUser.id == MockData.currentUser.id
    }

    suspend fun uploadAndSaveProfilePhoto(
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): Result<User> {
        val initialUser = _currentUser.value
        val sessionUid = initialUser.id
        if (sessionUid.isBlank()) {
            return Result.failure(IllegalStateException("Please sign in to update your profile photo."))
        }
        val oldPhotoPath = initialUser.profilePhotoPath

        val uploadResult = profilePhotoStorage.uploadProfilePhoto(
            userId = sessionUid,
            jpegBytes = jpegBytes,
            onProgress = onProgress
        )
        if (uploadResult.isFailure) {
            return Result.failure(uploadResult.exceptionOrNull() ?: Exception("Failed to upload profile photo."))
        }
        val uploaded = uploadResult.getOrThrow()

        // Guard against user logout or account switch during upload
        if (!isSessionActiveFor(sessionUid)) {
            if (authRepository.currentUser.value?.id == sessionUid) {
                runCatching { profilePhotoStorage.deleteProfilePhoto(uploaded.storagePath, sessionUid) }
            }
            return Result.failure(IllegalStateException("Your account session changed while uploading. Please try again."))
        }

        val firestoreResult = userRepository.updateProfilePhoto(
            userId = sessionUid,
            avatarUrl = uploaded.downloadUrl,
            profilePhotoPath = uploaded.storagePath
        )

        if (firestoreResult.isFailure) {
            // Clean up ONLY the newly uploaded orphan file; never delete the previous photo on failure
            runCatching {
                profilePhotoStorage.deleteProfilePhoto(uploaded.storagePath, sessionUid)
            }.onFailure { cleanupErr ->
                VetoLogger.w("VetoRepository", "Orphan photo cleanup failed for ${uploaded.storagePath}: ${cleanupErr.message}")
            }
            return Result.failure(firestoreResult.exceptionOrNull() ?: Exception("Failed to save profile photo."))
        }

        val savedUser = firestoreResult.getOrThrow()
        if (!isSessionActiveFor(sessionUid)) {
            return Result.failure(IllegalStateException("Your account session changed before completion."))
        }

        _currentUser.value = savedUser
        authRepository.setCurrentUser(savedUser)
        logAuditEvent(
            eventType = AuditEventType.PROFILE_UPDATED,
            targetEntityId = sessionUid,
            contextId = "profile_photo_updated",
            metadata = mapOf("storagePath" to uploaded.storagePath)
        )

        // Only delete old photo AFTER both Storage upload and Firestore save succeeded
        if (!oldPhotoPath.isNullOrBlank() && oldPhotoPath != uploaded.storagePath) {
            runCatching {
                profilePhotoStorage.deleteProfilePhoto(oldPhotoPath, sessionUid)
            }.getOrNull()?.onFailure { deleteErr ->
                VetoLogger.w("VetoRepository", "Non-fatal failure deleting old profile photo $oldPhotoPath: ${deleteErr.message}")
            }
        }

        return Result.success(savedUser)
    }

    suspend fun removeProfilePhoto(): Result<User> {
        val initialUser = _currentUser.value
        val sessionUid = initialUser.id
        if (sessionUid.isBlank()) {
            return Result.failure(IllegalStateException("Please sign in to remove your profile photo."))
        }
        val oldPhotoPath = initialUser.profilePhotoPath

        val firestoreResult = userRepository.updateProfilePhoto(
            userId = sessionUid,
            avatarUrl = null,
            profilePhotoPath = null
        )
        if (firestoreResult.isFailure) {
            return Result.failure(firestoreResult.exceptionOrNull() ?: Exception("Failed to remove profile photo."))
        }

        if (!isSessionActiveFor(sessionUid)) {
            return Result.failure(IllegalStateException("Your account session changed before completion."))
        }

        val savedUser = firestoreResult.getOrThrow()
        _currentUser.value = savedUser
        authRepository.setCurrentUser(savedUser)
        logAuditEvent(
            eventType = AuditEventType.PROFILE_UPDATED,
            targetEntityId = sessionUid,
            contextId = "profile_photo_removed"
        )

        if (!oldPhotoPath.isNullOrBlank()) {
            runCatching {
                profilePhotoStorage.deleteProfilePhoto(oldPhotoPath, sessionUid)
            }.getOrNull()?.onFailure { deleteErr ->
                VetoLogger.w("VetoRepository", "Non-fatal failure deleting removed profile photo $oldPhotoPath: ${deleteErr.message}")
            }
        }

        return Result.success(savedUser)
    }

    val posts: StateFlow<List<Post>> = postRepository.posts
    val blockedUserIds: StateFlow<Set<String>> = postRepository.blockedUserIds
    val mutedUserIds: StateFlow<Set<String>> = postRepository.mutedUserIds
    val followingUserIds: StateFlow<Set<String>> = postRepository.followingUserIds
    val reportedPostIds: StateFlow<Set<String>> = postRepository.reportedPostIds
    val postReports: StateFlow<List<PostReport>> = postRepository.reports
    val draftPost: StateFlow<DraftPost?> = postRepository.draftPost

    val clinicalCases: StateFlow<List<ClinicalCase>> = clinicalCaseRepository.clinicalCases

    val marketplaceListings: StateFlow<List<MarketplaceListing>> = marketplaceRepository.listings
    val marketplaceInquiries: StateFlow<List<SellerInquiry>> = marketplaceRepository.inquiries
    val marketplaceReports: StateFlow<List<MarketplaceListingReport>> = marketplaceRepository.reports
    val savedMarketplaceListingIds: StateFlow<Set<String>> = marketplaceRepository.savedListingIds

    // Emergency Cases
    val emergencyCases: StateFlow<List<EmergencyCase>> = emergencyRepository.emergencyCases
    val draftEmergencyCase: StateFlow<DraftEmergencyCase?> = emergencyRepository.draftEmergencyCase
    val emergencyReports: StateFlow<List<EmergencyCaseReport>> = emergencyRepository.reports
    val savedEmergencyCaseIds: StateFlow<Set<String>> = emergencyRepository.savedCaseIds
    val emergencyNotificationEvents: StateFlow<List<EmergencyNotificationEvent>> = emergencyRepository.notificationEvents

    // Phase 4: Training & CME
    val trainings: StateFlow<List<Training>> = trainingRepository.trainings
    val enrolledTrainingIds: StateFlow<Set<String>> = trainingRepository.enrolledTrainingIds
    val savedTrainingIds: StateFlow<Set<String>> = trainingRepository.savedTrainingIds
    val cmeProgress: StateFlow<CmeProgress> = trainingRepository.cmeProgress

    // Phase 4: Mentorship
    val mentors: StateFlow<List<MentorProfile>> = mentorshipRepository.mentors
    val mentorshipRequests: StateFlow<List<MentorshipRequest>> = mentorshipRepository.mentorshipRequests

    // Phase 4: Interactive Clinical Learning Cases
    val learningCases: StateFlow<List<ClinicalLearningCase>> = learningCaseRepository.learningCases
    val learningCaseProgress: StateFlow<Map<String, LearningCaseProgress>> = learningCaseRepository.userProgress

    // Phase 4: Knowledge Library
    val knowledgeArticles: StateFlow<List<KnowledgeArticle>> = knowledgeRepository.articles
    val bookmarkedKnowledgeArticleIds: StateFlow<Set<String>> = knowledgeRepository.bookmarkedArticleIds

    val chats: StateFlow<List<Conversation>> = chatRepository.conversations
    val chatDrafts: StateFlow<Map<String, String>> = chatRepository.drafts
    val chatReports: StateFlow<List<MessageReport>> = chatRepository.reports
    val chatNotificationEvents: StateFlow<List<ChatNotificationEvent>> = chatRepository.notificationEvents

    val notifications: StateFlow<List<VetoNotification>> = notificationRepository.notifications
    val drugReferences: StateFlow<List<VeterinaryDrugReference>> = drugReferenceRepository.references

    private val _caseOfTheWeek = MutableStateFlow<CaseOfTheWeek?>(
        if (isProductionMode) null else MockData.currentCaseOfTheWeek
    )
    val caseOfTheWeek: StateFlow<CaseOfTheWeek?> = _caseOfTheWeek.asStateFlow()

    val verificationSubmissions: StateFlow<List<VerificationSubmission>> = verificationRepository.submissions

    // Phase 5B.3: Veterinary Locations & Clinics
    val clinics: StateFlow<List<Clinic>> = clinicRepository.clinics

    // Owner / Admin / Moderator Console State
    val adminStats: StateFlow<AdminDashboardStats> = adminRepository.stats
    val adminUsers: StateFlow<List<User>> = adminRepository.users
    val adminVerificationQueue: StateFlow<List<VerificationSubmission>> = adminRepository.verificationQueue
    val adminModerationReports: StateFlow<List<ModerationReportItem>> = adminRepository.moderationReports
    val adminAuditLogs: StateFlow<List<AuditEvent>> = adminRepository.auditLogs
    val adminAppSettings: StateFlow<AdminAppSettings> = adminRepository.appSettings
    val isAdminLoading: StateFlow<Boolean> = adminRepository.isLoading

    // Phase 5 Extension: Professional Identity & Distinction Badge System
    val badgeApplications: StateFlow<List<BadgeApplication>> = badgeRepository.applications
    val badgeAuditLogs: StateFlow<List<BadgeAuditEntry>> = badgeRepository.auditLogs
    val publicBadgeProfiles: StateFlow<Map<String, PublicBadgeProfile>> = badgeRepository.publicProfiles
    val isBadgeCenterLoading: StateFlow<Boolean> = badgeRepository.isLoading

    private var caseOfTheWeekListener: ListenerRegistration? = null

    init {
        if (isProductionMode || featureFlags.useRemoteBackend) {
            repoScope.launch {
                authRepository.currentUser.collect { authUser ->
                    if (authUser != null) {
                        _currentUser.value = authUser
                        userRepository.setCurrentUser(authUser)
                        setActiveUserAcrossRepositories(authUser.id)
                        if (isProductionMode) {
                            attachCaseOfTheWeekListener()
                            repoScope.launch { badgeRepository.refreshForActor(authUser) }
                        }
                    } else {
                        _currentUser.value = User()
                        userRepository.setCurrentUser(User())
                        setActiveUserAcrossRepositories("")
                        adminRepository.clearSessionCache()
                        badgeRepository.clearSessionCache()
                        if (isProductionMode) {
                            caseOfTheWeekListener?.remove()
                            caseOfTheWeekListener = null
                            _caseOfTheWeek.value = null
                        }
                    }
                }
            }
            repoScope.launch {
                userRepository.currentUser.collect { syncedUser ->
                    val authUser = authRepository.currentUser.value
                    if (authUser != null && syncedUser.id.isNotBlank() && syncedUser.id == authUser.id) {
                        val resolvedRole = when {
                            authUser.isOwnerClaim -> AppRole.OWNER
                            authUser.isAdminClaim -> AppRole.ADMIN
                            authUser.isModeratorClaim -> AppRole.MODERATOR
                            syncedUser.appRole.isPrivilegedStaff() -> syncedUser.userType.toDefaultAppRole()
                            else -> syncedUser.appRole
                        }
                        val merged = syncedUser.copy(
                            appRole = resolvedRole,
                            isOwnerClaim = authUser.isOwnerClaim,
                            isAdminClaim = authUser.isAdminClaim,
                            isModeratorClaim = authUser.isModeratorClaim,
                            isBadgeReviewerClaim = authUser.isBadgeReviewerClaim,
                            isDistinguishedCommitteeClaim = authUser.isDistinguishedCommitteeClaim
                        )
                        if (_currentUser.value != merged) {
                            _currentUser.value = merged
                            authRepository.setCurrentUser(merged)
                        }
                    }
                }
            }
            observeRepositoryErrorFlows()
            repoScope.launch {
                authRepository.authState.collect { state ->
                    if (state is AuthState.ProfileLoadError) {
                        sessionDiagnosticModule.printAuthSessionState()
                    }
                }
            }
        }
    }

    private fun setActiveUserAcrossRepositories(userId: String) {
        resetErrorDeduplication()
        (postRepository as? FirestorePostRepository)?.setActiveUserId(userId)
        (clinicalCaseRepository as? FirestoreClinicalCaseRepository)?.setActiveUserId(userId)
        (chatRepository as? FirestoreChatRepository)?.setActiveUserId(userId)
        (verificationRepository as? FirestoreVerificationRepository)?.setActiveUserId(userId)
        (trainingRepository as? FirestoreTrainingRepository)?.setActiveUserId(userId)
        (learningCaseRepository as? FirestoreLearningCaseRepository)?.setActiveUserId(userId)
        (knowledgeRepository as? FirestoreKnowledgeRepository)?.setActiveUserId(userId)
        (marketplaceRepository as? FirestoreMarketplaceRepository)?.setActiveUserId(userId)
        (emergencyRepository as? FirestoreEmergencyRepository)?.setActiveUserId(userId)
        (mentorshipRepository as? FirestoreMentorshipRepository)?.setActiveUserId(userId)
        (clinicRepository as? FirestoreClinicRepository)?.setActiveUserId(userId)
        (drugReferenceRepository as? FirestoreDrugReferenceRepository)?.setActiveUserId(userId)
        notificationRepository.setActiveUserId(userId)
    }

    fun refreshSharedClinicalCasesFeed() {
        (postRepository as? FirestorePostRepository)?.refresh()
        (clinicalCaseRepository as? FirestoreClinicalCaseRepository)?.refresh()
    }

    fun retryCloudSync() {
        resetErrorDeduplication()
        (postRepository as? FirestorePostRepository)?.retry()
        (clinicalCaseRepository as? FirestoreClinicalCaseRepository)?.retry()
        (chatRepository as? FirestoreChatRepository)?.retry()
        (knowledgeRepository as? FirestoreKnowledgeRepository)?.retry()
        (trainingRepository as? FirestoreTrainingRepository)?.retry()
        (clinicRepository as? FirestoreClinicRepository)?.retry()
        if (isProductionMode) {
            attachCaseOfTheWeekListener()
        }
    }

    suspend fun signOut() {
        resetErrorDeduplication()
        _currentUser.value = User()
        userRepository.setCurrentUser(User())
        setActiveUserAcrossRepositories("")
        adminRepository.clearSessionCache()
        badgeRepository.clearSessionCache()
        caseOfTheWeekListener?.remove()
        caseOfTheWeekListener = null
        _caseOfTheWeek.value = null
        authRepository.signOut()
    }

    suspend fun refreshSessionClaims(): Result<User?> {
        val refreshed = authRepository.refreshSessionClaims()
        refreshed.getOrNull()?.let { user ->
            _currentUser.value = user
            userRepository.setCurrentUser(user)
        }
        return refreshed
    }

    fun printAuthSessionDiagnostics(): com.example.core.diagnostics.AuthSessionDiagnosticSnapshot {
        diagnosticModule.printAuthSessionDetails()
        return sessionDiagnosticModule.printAuthSessionState()
    }

    suspend fun triggerFirebaseDiagnostics(
        printToLog: Boolean = true
    ): com.example.core.diagnostics.FirebaseDiagnosticReport {
        return diagnosticModule.trigger(printToLog = printToLog)
    }

    suspend fun runSessionDiagnostics(
        printToLog: Boolean = true
    ): com.example.core.diagnostics.FirebaseSessionDiagnosticReport {
        val baseReport = sessionDiagnosticModule.runDiagnostics(printToLog = printToLog)
        val diagReport = diagnosticModule.trigger(printToLog = printToLog)
        return baseReport.copy(diagnosticsCollectionReadCheck = diagReport.diagnosticsReadResult)
    }

    private fun observeRepositoryErrorFlows() {
        (userRepository as? FirestoreUserRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (verificationRepository as? FirestoreVerificationRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (postRepository as? FirestorePostRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (clinicalCaseRepository as? FirestoreClinicalCaseRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (chatRepository as? FirestoreChatRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (marketplaceRepository as? FirestoreMarketplaceRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (emergencyRepository as? FirestoreEmergencyRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (trainingRepository as? FirestoreTrainingRepository)?.let { repo ->
            repoScope.launch { repo.listenerError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (mentorshipRepository as? FirestoreMentorshipRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (learningCaseRepository as? FirestoreLearningCaseRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (knowledgeRepository as? FirestoreKnowledgeRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (clinicRepository as? FirestoreClinicRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (notificationRepository as? FirestoreNotificationRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        (adminRepository as? FirestoreAdminRepository)?.let { repo ->
            repoScope.launch { repo.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
        }
        repoScope.launch { badgeRepository.repositoryError.filterNotNull().collect { emitRepositoryError(it) } }
    }

    private fun attachCaseOfTheWeekListener() {
        if (caseOfTheWeekListener != null) return
        if (!FirestoreAuthGuard.hasActiveSessionFor(_currentUser.value.id)) return
        val fs = com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull() ?: return
        try {
            caseOfTheWeekListener = fs.collection(FirestoreCollections.CASE_OF_THE_WEEK)
                .limit(1)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError("VetoRepository", "CaseOfTheWeek", error) {
                            caseOfTheWeekListener?.remove()
                            caseOfTheWeekListener = null
                        }
                        emitRepositoryError(msg)
                        return@addSnapshotListener
                    }
                    val doc = snapshot?.documents?.firstOrNull()
                    if (doc == null) {
                        _caseOfTheWeek.value = null
                    } else {
                        val sp = try {
                            Species.valueOf(doc.getString("species") ?: Species.CANINE.name)
                        } catch (_: Exception) {
                            Species.CANINE
                        }
                        @Suppress("UNCHECKED_CAST")
                        val findings = (doc.get("abnormalFindings") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        _caseOfTheWeek.value = CaseOfTheWeek(
                            id = doc.getString("id") ?: doc.id,
                            title = doc.getString("title") ?: "Weekly Diagnostic Challenge",
                            weekNumber = (doc.getLong("weekNumber") ?: 1L).toInt(),
                            species = sp,
                            breed = doc.getString("breed") ?: "",
                            age = doc.getString("age") ?: "",
                            historyAndPresentation = doc.getString("historyAndPresentation") ?: "",
                            vitalSigns = doc.getString("vitalSigns") ?: "",
                            abnormalFindings = findings,
                            imagingClueUrl = doc.getString("imagingClueUrl"),
                            rewardReputation = (doc.getLong("rewardReputation") ?: 100L).toInt(),
                            deadlineText = doc.getString("deadlineText") ?: "",
                            submissionsCount = (doc.getLong("submissionsCount") ?: 0L).toInt(),
                            submissions = emptyList(),
                            isSolved = doc.getBoolean("isSolved") ?: false
                        )
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w("VetoRepository", "Failed to attach CaseOfTheWeek listener: ${e.message}")
        }
    }

    fun observePostComments(postId: String) {
        (postRepository as? FirestorePostRepository)?.observePostComments(postId)
    }

    fun observeCaseComments(caseId: String) {
        clinicalCaseRepository.observeCaseComments(caseId)
    }

    fun observeChatMessages(chatId: String) {
        (chatRepository as? FirestoreChatRepository)?.observeMessages(chatId)
    }

    fun observeEmergencyResponses(caseId: String) {
        (emergencyRepository as? FirestoreEmergencyRepository)?.observeEmergencyResponses(caseId)
    }

    // Post Actions
    fun toggleLikePost(postId: String) = postRepository.toggleLikePost(postId)

    fun toggleSavePost(postId: String) = postRepository.toggleSavePost(postId)

    fun votePoll(postId: String, optionId: String) = postRepository.votePoll(postId, optionId)

    fun addPost(
        title: String,
        content: String,
        hashtags: List<String>,
        category: String,
        postType: PostType = PostType.TEXT,
        pollOptions: List<String> = emptyList(),
        references: List<Reference> = emptyList()
    ) {
        val newPollOpts = pollOptions.mapIndexed { idx, text ->
            PollOption("opt_${idx}_${UUID.randomUUID().toString().take(4)}", text)
        }
        val newPost = Post(
            id = "post_${UUID.randomUUID().toString().take(8)}",
            author = _currentUser.value,
            timestamp = "Just now",
            title = title,
            content = content,
            postType = postType,
            hashtags = hashtags,
            category = category,
            pollOptions = newPollOpts,
            references = references,
            likesCount = 0,
            commentsCount = 0,
            sharesCount = 0,
            savesCount = 0,
            isLiked = false,
            isSaved = false
        )
        postRepository.createPost(newPost)
        _currentUser.value = _currentUser.value.copy(
            stats = _currentUser.value.stats.copy(
                postsCount = _currentUser.value.stats.postsCount + 1,
                reputationPoints = _currentUser.value.stats.reputationPoints + 15
            )
        )
    }

    fun deletePost(postId: String) = postRepository.deletePost(postId)

    fun reportPost(postId: String, reason: ReportReason = ReportReason.OTHER, details: String? = null) {
        postRepository.reportPost(postId, reason, details, _currentUser.value.id)
    }

    fun reportPost(postId: String, reason: String) {
        val mappedReason = when (reason.lowercase()) {
            "spam" -> ReportReason.SPAM
            "misleading" -> ReportReason.MISLEADING_INFO
            "harassment" -> ReportReason.HARASSMENT
            "inappropriate" -> ReportReason.INAPPROPRIATE_CONTENT
            "medical misinformation" -> ReportReason.MEDICAL_MISINFORMATION
            else -> ReportReason.OTHER
        }
        postRepository.reportPost(postId, mappedReason, null, _currentUser.value.id)
    }

    fun blockUser(userId: String) {
        postRepository.blockUser(userId)
        marketplaceRepository.blockSeller(userId)
        emergencyRepository.blockAuthor(userId)
        chatRepository.blockUser(userId)
    }

    fun muteUser(userId: String) = postRepository.muteUser(userId)

    fun toggleFollowUser(userId: String) = postRepository.toggleFollowUser(userId)

    fun addCommentToPost(
        postId: String,
        commentText: String,
        parentCommentId: String? = null,
        references: List<Reference> = emptyList()
    ) {
        postRepository.addComment(postId, _currentUser.value, commentText, parentCommentId, references)
    }

    fun deleteComment(postId: String, commentId: String) = postRepository.deleteComment(postId, commentId)

    fun toggleLikeComment(postId: String, commentId: String) = postRepository.toggleLikeComment(postId, commentId)

    fun saveDraftPost(draft: DraftPost) = postRepository.saveDraft(draft)

    fun clearDraftPost() = postRepository.clearDraft()

    // Clinical Case Actions
    fun toggleLikeCase(caseId: String) {
        clinicalCaseRepository.toggleLikeCase(caseId, _currentUser.value.id)
    }

    fun toggleSaveCase(caseId: String) {
        clinicalCaseRepository.toggleSaveCase(caseId, _currentUser.value.id)
    }

    fun addClinicalCase(
        title: String,
        species: Species,
        breed: String,
        age: String,
        sex: String,
        chiefComplaint: String,
        medicalHistory: String,
        clinicalSigns: List<String>,
        physicalExam: String,
        labResults: String,
        differentialDiagnosis: List<String>,
        treatmentApproach: String,
        discussionQuestion: String,
        hashtags: List<String>,
        weight: String? = null,
        imagingFindings: String? = null,
        finalDiagnosis: String? = null,
        outcome: String? = null,
        timeline: List<CaseTimelineStep> = emptyList(),
        references: List<Reference> = emptyList()
    ) {
        val nextCaseNum = 1024 + clinicalCases.value.size + 1
        val newCase = ClinicalCase(
            id = if (isProductionMode) "case_${UUID.randomUUID().toString().take(8)}" else "CASE #$nextCaseNum",
            title = title,
            author = _currentUser.value,
            timestamp = "Just now",
            species = species,
            breed = breed,
            age = age,
            sex = sex,
            weight = weight,
            chiefComplaint = chiefComplaint,
            medicalHistory = medicalHistory,
            clinicalSigns = clinicalSigns,
            physicalExamination = physicalExam,
            laboratoryResults = labResults,
            imagingFindings = imagingFindings,
            differentialDiagnosis = differentialDiagnosis,
            finalDiagnosis = finalDiagnosis,
            treatmentApproach = treatmentApproach,
            outcome = outcome,
            discussionQuestion = discussionQuestion,
            timeline = timeline,
            references = references,
            hashtags = hashtags,
            likesCount = 0,
            commentsCount = 0,
            savesCount = 0,
            isLiked = false,
            isSaved = false
        )
        clinicalCaseRepository.createClinicalCase(newCase)
        _currentUser.value = _currentUser.value.copy(
            stats = _currentUser.value.stats.copy(
                casesCount = _currentUser.value.stats.casesCount + 1,
                reputationPoints = _currentUser.value.stats.reputationPoints + 50
            )
        )
    }

    fun addCommentToCase(caseId: String, commentText: String, references: List<Reference> = emptyList()) {
        clinicalCaseRepository.addComment(caseId, _currentUser.value, commentText, references)
    }

    fun updateCaseDiscussionAccess(
        caseId: String,
        mode: DiscussionAccessMode,
        allowedUserIds: List<String>
    ): Boolean {
        val target = clinicalCases.value.find { it.id == caseId } ?: return false
        val currentId = _currentUser.value.id
        if (currentId.isBlank() || target.author.id != currentId) return false
        clinicalCaseRepository.updateDiscussionAccess(caseId, mode, allowedUserIds)
        return true
    }

    fun openCaseDiscussionChat(case: ClinicalCase): Result<Conversation> {
        val actor = _currentUser.value
        val liveCase = clinicalCases.value.find { it.id == case.id } ?: case
        if (!liveCase.canUserAccessDiscussion(actor.id)) {
            return Result.failure(
                SecurityException("Discussion access for this clinical case is restricted to approved veterinarians.")
            )
        }
        val conv = chatRepository.createOrGetContextualConversation(
            type = ConversationType.CLINICAL_CASE,
            contextId = liveCase.id,
            title = "${liveCase.id} Clinical Discussion",
            subtitle = liveCase.title,
            participantUser = if (liveCase.author.id != actor.id) liveCase.author else null,
            initialMessage = "Case discussion opened for ${liveCase.title}: ${liveCase.discussionQuestion}",
            currentUserId = actor.id,
            sender = actor
        )
        clinicalCaseRepository.linkChatConversation(liveCase.id, conv.id)
        observeChatMessages(conv.id)
        return Result.success(conv)
    }

    fun sendCaseDiscussionMessage(
        caseId: String,
        chatId: String,
        text: String,
        replyToMessageId: String? = null
    ): Result<Message> {
        val actor = _currentUser.value
        val liveCase = clinicalCases.value.find { it.id == caseId }
            ?: return Result.failure(IllegalArgumentException("Clinical case not found"))
        if (!liveCase.canUserAccessDiscussion(actor.id)) {
            return Result.failure(
                SecurityException("Discussion access is restricted by the case owner.")
            )
        }
        val msg = chatRepository.sendMessage(
            conversationId = chatId,
            content = text,
            sender = actor,
            type = MessageType.TEXT,
            replyToMessageId = replyToMessageId
        )
        if (isProductionMode || trustedNotificationBackend != null) {
            val backend = trustedNotificationBackend
            if (backend != null) {
                repoScope.launch {
                    val dispatchRes = backend.notifyCaseDiscussionMessage(
                        caseId = liveCase.id,
                        chatId = chatId,
                        messagePreview = text.take(80),
                        messageId = msg.id
                    )
                    if (dispatchRes is BackendResult.Error) {
                        VetoLogger.w(
                            "VetoRepository",
                            "Case discussion notification dispatch failed: ${dispatchRes.error.userFriendlyMessage()}"
                        )
                    }
                }
            } else {
                VetoLogger.w(
                    "VetoRepository",
                    "Skipped case discussion notification in production mode: TrustedNotificationBackend is unconfigured."
                )
            }
        } else {
            val targetRecipientId = if (liveCase.author.id != actor.id) liveCase.author.id else actor.id
            notificationRepository.addNotification(
                VetoNotification(
                    id = "notif_case_${UUID.randomUUID().toString().take(8)}",
                    title = "Case Discussion • ${liveCase.title.take(32)}",
                    message = "${actor.name}: ${text.take(80)}",
                    timestamp = "Just now",
                    type = NotificationType.CASE_UPDATE,
                    isRead = false,
                    referenceId = liveCase.id
                ),
                targetUserId = targetRecipientId
            )
        }
        return Result.success(msg)
    }

    // Mentorship & Case of the Week
    fun submitDiagnosisToCaseOfTheWeek(differential: String, diagnosticPlan: String, treatment: String) {
        val current = _caseOfTheWeek.value ?: return
        val sub = DiagnosisSubmission(
            id = "sub_${UUID.randomUUID().toString().take(8)}",
            author = _currentUser.value,
            differentialDiagnosis = differential,
            diagnosticPlan = diagnosticPlan,
            treatmentApproach = treatment,
            timestamp = "Just now",
            upvotes = 0
        )
        _caseOfTheWeek.value = current.copy(
            submissions = listOf(sub) + current.submissions,
            submissionsCount = current.submissionsCount + 1
        )
        _currentUser.value = _currentUser.value.copy(
            stats = _currentUser.value.stats.copy(
                reputationPoints = _currentUser.value.stats.reputationPoints + 25
            )
        )

        if (isProductionMode) {
            repoScope.launch {
                val fs = com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull() ?: return@launch
                try {
                    val docRef = fs.collection(FirestoreCollections.CASE_OF_THE_WEEK).document(current.id)
                    docRef.collection(FirestoreCollections.SUBMISSIONS)
                        .document(sub.id)
                        .set(
                            mapOf(
                                "id" to sub.id,
                                "authorId" to sub.author.id,
                                "authorName" to sub.author.name,
                                "differentialDiagnosis" to differential,
                                "diagnosticPlan" to diagnosticPlan,
                                "treatmentApproach" to treatment,
                                "timestamp" to "Just now",
                                "createdAtMillis" to System.currentTimeMillis()
                            )
                        )
                        .await()
                    docRef.update("submissionsCount", FieldValue.increment(1)).await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "CaseOfTheWeek", sub.id).userFriendlyMessage()
                    _repositoryErrors.tryEmit(msg)
                }
            }
        }
    }

    fun submitVerificationRequest(
        type: VerificationType,
        fullNameOrEntity: String,
        licenseNumber: String,
        authority: String,
        year: String,
        notes: String
    ) {
        val previousStatus = _currentUser.value.verificationStatus
        val previousDocStatus = _currentUser.value.documentVerificationStatus
        val sub = VerificationSubmission(
            id = "verif_${UUID.randomUUID().toString().take(8)}",
            userId = _currentUser.value.id,
            type = type,
            fullNameOrEntity = fullNameOrEntity,
            licenseOrRegistrationNumber = licenseNumber,
            issuingAuthorityOrCountry = authority,
            graduationOrEstablishmentYear = year,
            notes = notes,
            status = VerificationStatus.PENDING,
            documentVerificationStatus = DocumentVerificationStatus.PENDING,
            submittedTimestamp = "Just now",
            submittedAtMillis = System.currentTimeMillis(),
            applicantEmail = _currentUser.value.email
        )
        _currentUser.value = _currentUser.value.copy(
            verificationStatus = VerificationStatus.PENDING,
            documentVerificationStatus = DocumentVerificationStatus.PENDING
        )
        repoScope.launch {
            val result = verificationRepository.submitVerification(sub)
            result.onFailure { err ->
                _currentUser.value = _currentUser.value.copy(
                    verificationStatus = previousStatus,
                    documentVerificationStatus = previousDocStatus
                )
                _repositoryErrors.tryEmit(err.message ?: "Failed to submit verification request.")
            }
        }
    }

    suspend fun submitAiVerifiedDocument(
        submission: VerificationSubmission,
        sanitizedJpegBytes: ByteArray?
    ): Result<VerificationSubmission> {
        val previousStatus = _currentUser.value.verificationStatus
        val previousDocStatus = _currentUser.value.documentVerificationStatus
        val safeSubmission = submission.copy(
            status = VerificationStatus.PENDING,
            documentVerificationStatus = DocumentVerificationStatus.PENDING
        )
        _currentUser.value = _currentUser.value.copy(
            verificationStatus = VerificationStatus.PENDING,
            documentVerificationStatus = DocumentVerificationStatus.PENDING
        )
        val result = verificationRepository.submitVerifiedDocument(safeSubmission, sanitizedJpegBytes)
        result.onFailure { err ->
            _currentUser.value = _currentUser.value.copy(
                verificationStatus = previousStatus,
                documentVerificationStatus = previousDocStatus
            )
            _repositoryErrors.tryEmit(err.message ?: "Failed to submit verification document.")
        }
        return result
    }

    // Owner / Admin / Moderator Governance Operations (RBAC-enforced)
    suspend fun refreshAdminDashboard(): Result<Unit> {
        val actor = _currentUser.value
        if (!RolePermissionMatrix.canAccessAdminDashboard(actor)) {
            return Result.failure(SecurityException("Owner, Admin, or Moderator privileges required."))
        }
        return adminRepository.refreshDashboard(actor)
    }

    suspend fun loadPrivateVerificationImage(storagePath: String): Result<ByteArray> {
        val actor = _currentUser.value
        if (!RolePermissionMatrix.hasPermission(actor, Permission.VIEW_PRIVATE_VERIFICATION_DOCS)) {
            return Result.failure(SecurityException("Authorized verification reviewer claims required."))
        }
        return adminRepository.loadPrivateVerificationImage(storagePath)
    }

    suspend fun reviewVerificationRequest(
        submission: VerificationSubmission,
        decision: DocumentVerificationStatus,
        rejectionReason: String?
    ): Result<Unit> = adminRepository.reviewVerification(_currentUser.value, submission, decision, rejectionReason)

    suspend fun suspendUserAccount(target: User, reason: String): Result<Unit> =
        adminRepository.suspendUser(_currentUser.value, target, reason)

    suspend fun reactivateUserAccount(target: User): Result<Unit> =
        adminRepository.reactivateUser(_currentUser.value, target)

    suspend fun assignUserRole(target: User, newRole: AppRole): Result<Unit> =
        adminRepository.assignRole(_currentUser.value, target, newRole)

    suspend fun moderateReportedContent(
        report: ModerationReportItem,
        removeContent: Boolean,
        note: String = ""
    ): Result<Unit> = adminRepository.moderateContent(_currentUser.value, report, removeContent, note)

    suspend fun updateAdminSettings(settings: AdminAppSettings): Result<Unit> =
        adminRepository.updateAppSettings(_currentUser.value, settings)

    // Phase 5 Extension: Professional Identity & Distinction Badge System
    suspend fun refreshBadgeCenterData(): Result<Unit> =
        badgeRepository.refreshForActor(_currentUser.value)

    suspend fun refreshPublicBadgeDirectory(): Result<Map<String, PublicBadgeProfile>> =
        badgeRepository.refreshPublicBadgeDirectory()

    fun getPublicBadgesForUser(uid: String): List<ProfessionalBadge> =
        badgeRepository.getPublicBadgesForUser(uid)

    suspend fun submitBadgeApplication(
        application: BadgeApplication,
        sanitizedJpegBytes: ByteArray?,
        submittedDocumentNumberOrCardCode: String = "",
        aiExtractedRawSummary: String = "",
        tamperFlags: List<String> = emptyList()
    ): Result<BadgeApplication> {
        val result = badgeRepository.submitApplication(
            actor = _currentUser.value,
            application = application,
            sanitizedJpegBytes = sanitizedJpegBytes,
            submittedDocumentNumberOrCardCode = submittedDocumentNumberOrCardCode,
            aiExtractedRawSummary = aiExtractedRawSummary,
            tamperFlags = tamperFlags
        )
        result.onSuccess { saved ->
            logAuditEvent(
                eventType = if (saved.applicationKind == BadgeApplicationKind.NOMINATION) {
                    AuditEventType.BADGE_NOMINATION_SUBMITTED
                } else {
                    AuditEventType.BADGE_APPLICATION_SUBMITTED
                },
                targetEntityId = saved.targetUid,
                contextId = saved.id,
                metadata = mapOf("badgeType" to saved.badgeType.name)
            )
        }
        return result
    }

    suspend fun reviewOrManageBadge(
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
    ): Result<ProfessionalBadge> {
        val result = badgeRepository.reviewOrManageBadge(
            actor = _currentUser.value,
            applicationId = applicationId,
            targetUid = targetUid,
            badgeType = badgeType,
            badgeId = badgeId,
            operation = operation,
            reason = reason,
            overrides = overrides,
            expiresAtMillis = expiresAtMillis,
            expectedReviewVersion = expectedReviewVersion,
            internalReviewerNotes = internalReviewerNotes
        )
        result.onSuccess { badge ->
            if (targetUid == _currentUser.value.id) {
                val updatedBadges = _currentUser.value.professionalBadges.filterNot { it.badgeId == badge.badgeId } + badge
                _currentUser.value = _currentUser.value.copy(
                    professionalBadges = updatedBadges,
                    verifiedSpecialties = BadgeSanitizer.deriveVerifiedSpecialties(updatedBadges)
                )
            }
        }
        return result
    }

    suspend fun manageBadgeGovernanceRole(
        targetUid: String,
        badgeReviewer: Boolean?,
        distinguishedCommittee: Boolean?
    ): Result<Unit> = badgeRepository.manageGovernanceRole(
        actor = _currentUser.value,
        targetUid = targetUid,
        badgeReviewer = badgeReviewer,
        distinguishedCommittee = distinguishedCommittee
    )

    suspend fun getPrivateBadgeEvidenceForApplication(applicationId: String): Result<PrivateBadgeEvidenceRef?> =
        badgeRepository.getPrivateEvidenceForApplication(_currentUser.value, applicationId)

    suspend fun loadPrivateBadgeEvidenceImage(storagePath: String): Result<ByteArray> =
        badgeRepository.loadPrivateEvidenceImageBytes(_currentUser.value, storagePath)

    fun sendMentorshipRequest(mentorId: String, topicArea: MentorshipArea, message: String): MentorshipRequest {
        return mentorshipRepository.requestMentorship(
            mentorId = mentorId,
            mentee = _currentUser.value,
            topicArea = topicArea,
            message = message
        )
    }

    fun acceptMentorshipRequest(requestId: String): MentorshipRequest? {
        val accepted = mentorshipRepository.acceptRequest(requestId)
        if (accepted != null) {
            // Bridge: automatically create or find a contextual conversation for this mentorship
            val mentorUser = mentorshipRepository.getMentor(accepted.mentorId)?.user ?: User(
                id = accepted.mentorId,
                name = accepted.mentorName,
                email = "",
                title = "Specialist Mentor"
            )
            val conversation = chatRepository.createOrGetContextualConversation(
                type = ConversationType.MENTORSHIP,
                contextId = accepted.id,
                title = "Mentorship: ${accepted.topicArea.displayName}",
                subtitle = "Clinical mentorship between Dr. ${_currentUser.value.name} and ${accepted.mentorName}",
                participantUser = mentorUser,
                initialMessage = "Hello Dr. ${accepted.mentorName}, thank you for accepting my mentorship request on ${accepted.topicArea.displayName}.",
                currentUserId = _currentUser.value.id,
                sender = _currentUser.value
            )
            mentorshipRepository.linkConversationToRequest(accepted.id, conversation.id)
        }
        return accepted
    }

    fun rejectMentorshipRequest(requestId: String): Boolean =
        mentorshipRepository.rejectRequest(requestId)

    fun cancelMentorshipRequest(requestId: String): Boolean =
        mentorshipRepository.cancelRequest(requestId)

    fun completeMentorshipSession(requestId: String): Boolean {
        val success = mentorshipRepository.completeMentorship(requestId)
        if (success) {
            trainingRepository.addCpdPoints(4, "Completed Mentorship Session")
        }
        return success
    }

    fun searchMentors(
        query: String = "",
        specialty: String? = null,
        species: Species? = null,
        verifiedOnly: Boolean = false
    ): List<MentorProfile> = mentorshipRepository.searchMentors(query, specialty, species, verifiedOnly)

    // Training & CME Actions
    fun enrollInTraining(trainingId: String): Boolean {
        if (isProductionMode) {
            VetoLogger.w("VetoRepository", "Blocked legacy synchronous enrollInTraining() in production mode; use enrollInTrainingSecure().")
            return false
        }
        return trainingRepository.enrollInTraining(trainingId, _currentUser.value)
    }

    fun cancelTrainingEnrollment(trainingId: String): Boolean =
        trainingRepository.cancelEnrollment(trainingId, _currentUser.value.id)

    fun completeTraining(trainingId: String): CmeCertificate? {
        if (isProductionMode) {
            VetoLogger.w("VetoRepository", "Blocked legacy synchronous completeTraining() in production mode; use completeTrainingSecure().")
            return null
        }
        return trainingRepository.completeTraining(trainingId, _currentUser.value)
    }

    suspend fun completeTrainingSecure(
        trainingId: String,
        completionConfirmed: Boolean = true
    ): BackendResult<CmeCertificate> =
        trainingRepository.completeTrainingSecure(trainingId, _currentUser.value, completionConfirmed)

    suspend fun updateCmeProgressSecure(
        request: com.example.data.backend.CmeProgressUpdateRequest
    ): BackendResult<com.example.data.backend.CmeProgressMutationOutcome> =
        trainingRepository.updateCmeProgressSecure(request)

    fun toggleBookTraining(trainingId: String) {
        val isEnrolled = trainingRepository.enrolledTrainingIds.value.contains(trainingId)
        if (isEnrolled) {
            trainingRepository.cancelEnrollment(trainingId, _currentUser.value.id)
        } else if (!isProductionMode) {
            trainingRepository.enrollInTraining(trainingId, _currentUser.value)
        } else {
            VetoLogger.w("VetoRepository", "Legacy toggleBookTraining() enroll ignored in production mode; use enrollInTrainingSecure().")
        }
    }

    fun toggleSaveTraining(trainingId: String) =
        trainingRepository.toggleSaveTraining(trainingId)

    fun getTraining(id: String): Training? =
        trainingRepository.getTraining(id)

    fun getCmeCertificate(certificateId: String): CmeCertificate? =
        trainingRepository.getCertificate(certificateId)

    // Interactive Clinical Learning Case Actions
    fun startClinicalLearningCase(caseId: String): LearningCaseProgress =
        learningCaseRepository.startCase(caseId, _currentUser.value.id)

    fun submitLearningCaseAnswer(
        caseId: String,
        stepId: String,
        selectedOptionId: String
    ): Pair<Boolean, LearningCaseProgress> =
        learningCaseRepository.submitStepAnswer(caseId, _currentUser.value.id, stepId, selectedOptionId)

    fun moveToNextLearningCaseStep(caseId: String): LearningCaseProgress =
        learningCaseRepository.moveToNextStep(caseId, _currentUser.value.id)

    fun completeClinicalLearningCase(caseId: String): Pair<Int, CmeCertificate?> {
        val result = learningCaseRepository.completeCase(caseId, _currentUser.value)
        if (!isProductionMode) {
            val cert = result.second
            if (cert != null) {
                trainingRepository.addCertificate(cert)
                trainingRepository.addCpdPoints(cert.cpdPoints, "Completed Interactive Case: ${cert.certificateTitle}")
            }
        }
        return result
    }

    suspend fun completeClinicalLearningCaseSecure(caseId: String): Pair<Int, BackendResult<CmeCertificate?>> {
        val localResult = learningCaseRepository.completeCase(caseId, _currentUser.value)
        val score = localResult.first
        if (!isProductionMode) {
            val cert = localResult.second
            if (cert != null) {
                trainingRepository.addCertificate(cert)
                trainingRepository.addCpdPoints(cert.cpdPoints, "Completed Interactive Case: ${cert.certificateTitle}")
            }
            return Pair(score, BackendResult.Success(cert))
        }
        if (score < 70) {
            return Pair(score, BackendResult.Success(null))
        }
        return when (
            val backendResult = trainingRepository.updateCmeProgressSecure(
                com.example.data.backend.CmeProgressUpdateRequest.CompleteClinicalCase(caseId)
            )
        ) {
            is BackendResult.Success -> Pair(score, BackendResult.Success(backendResult.data.certificate))
            is BackendResult.Error -> Pair(score, backendResult)
            is BackendResult.Loading -> Pair(score, backendResult)
        }
    }

    fun resetClinicalLearningCase(caseId: String) =
        learningCaseRepository.resetCaseProgress(caseId, _currentUser.value.id)

    // Veterinary Knowledge Library Actions
    fun toggleBookmarkKnowledgeArticle(articleId: String) =
        knowledgeRepository.toggleBookmarkArticle(articleId)

    fun searchKnowledgeArticles(
        query: String = "",
        category: KnowledgeCategory? = null,
        species: Species? = null,
        peerReviewedOnly: Boolean = false,
        bookmarkedOnly: Boolean = false
    ): List<KnowledgeArticle> =
        knowledgeRepository.searchArticles(query, category, species, peerReviewedOnly, bookmarkedOnly)


    // Marketplace Actions
    fun toggleSaveListing(listingId: String) = marketplaceRepository.toggleSaveListing(listingId)
    fun saveListing(listingId: String) = marketplaceRepository.saveListing(listingId)
    fun unsaveListing(listingId: String) = marketplaceRepository.unsaveListing(listingId)

    fun addMarketplaceListing(
        title: String,
        description: String,
        price: Double,
        condition: EquipmentCondition,
        category: MarketplaceCategory,
        location: String,
        brand: String? = null,
        model: String? = null,
        manufacturingYear: Int? = null,
        isNegotiable: Boolean = false,
        isPriceOnRequest: Boolean = false,
        sellerType: SellerType = SellerType.VETERINARIAN,
        brandModel: String? = null,
        contactPreference: String = "In-App Chat"
    ) {
        val user = _currentUser.value
        val newListing = MarketplaceListing(
            id = "item_${UUID.randomUUID().toString().take(8)}",
            sellerId = user.id,
            sellerName = user.name,
            sellerType = sellerType,
            sellerVerificationStatus = user.verificationStatus,
            title = title,
            description = description,
            price = price,
            currency = com.example.core.util.CurrencyFormatter.DEFAULT_CURRENCY,
            isNegotiable = isNegotiable,
            isPriceOnRequest = isPriceOnRequest,
            condition = condition,
            category = category,
            brand = brand,
            model = model,
            manufacturingYear = manufacturingYear,
            location = location,
            seller = user,
            createdAt = "Just now",
            datePosted = "Just now",
            brandModel = brandModel ?: (if (brand != null && model != null) "$brand $model" else brand ?: model),
            warrantyMonths = 0,
            contactPreference = contactPreference,
            isFeatured = false,
            isSaved = false,
            viewsCount = 1,
            savesCount = 0,
            inquiryCount = 0,
            status = ListingStatus.ACTIVE
        )
        marketplaceRepository.createListing(newListing)
    }

    fun updateMarketplaceListing(listing: MarketplaceListing) = marketplaceRepository.updateListing(listing)
    fun deleteMarketplaceListing(listingId: String) = marketplaceRepository.deleteListing(listingId)
    fun setMarketplaceListingStatus(listingId: String, status: ListingStatus) = marketplaceRepository.setListingStatus(listingId, status)
    fun recordMarketplaceListingView(listingId: String) = marketplaceRepository.recordListingView(listingId)

    fun sendMarketplaceInquiry(
        listingId: String,
        listingTitle: String,
        sellerId: String,
        message: String,
        offeredPrice: Double? = null,
        buyerPhone: String? = null,
        buyerEmail: String? = null
    ) {
        val user = _currentUser.value
        val inquiry = SellerInquiry(
            id = "inq_${UUID.randomUUID().toString().take(8)}",
            listingId = listingId,
            listingTitle = listingTitle,
            buyerId = user.id,
            buyerName = user.name,
            buyerRole = user.userType.displayName,
            buyerPhone = buyerPhone ?: "+201000000000",
            buyerEmail = buyerEmail ?: user.email,
            sellerId = sellerId,
            message = message,
            offeredPrice = offeredPrice,
            timestamp = "Just now",
            status = InquiryStatus.PENDING
        )
        marketplaceRepository.sendSellerInquiry(inquiry)

        // Also prepare an in-app chat inquiry bridge if seller is not current user
        if (sellerId != user.id) {
            val formattedOffer = offeredPrice?.let { com.example.core.util.CurrencyFormatter.formatPrice(it) }
            val inquiryMsg = "Equipment Inquiry: $message" + (if (formattedOffer != null) " (Offered: $formattedOffer)" else "")
            val sellerUser = User(id = sellerId, name = "Seller", email = "", title = "Equipment Seller")
            chatRepository.createOrGetContextualConversation(
                type = ConversationType.MARKETPLACE_INQUIRY,
                contextId = listingId,
                title = "Equipment: $listingTitle",
                subtitle = "Inquiry with seller",
                participantUser = sellerUser,
                initialMessage = inquiryMsg,
                currentUserId = user.id,
                sender = user
            )
        }
    }

    fun reportMarketplaceListing(
        listingId: String,
        reason: MarketplaceReportReason,
        details: String
    ) {
        marketplaceRepository.reportListing(
            listingId = listingId,
            reason = reason,
            details = details,
            reporterId = _currentUser.value.id
        )
    }

    fun unblockUser(userId: String) {
        postRepository.unblockUser(userId)
        marketplaceRepository.unblockSeller(userId)
        emergencyRepository.unblockAuthor(userId)
        chatRepository.unblockUser(userId)
    }

    fun blockSeller(sellerId: String) {
        blockUser(sellerId)
    }

    // Emergency Case Actions
    fun getEmergencyCase(id: String): EmergencyCase? = emergencyRepository.getEmergencyCase(id)

    fun createEmergencyCase(case: EmergencyCase) = emergencyRepository.createEmergencyCase(case)

    fun updateEmergencyCase(case: EmergencyCase) = emergencyRepository.updateEmergencyCase(case)

    fun updateEmergencyStatus(caseId: String, status: EmergencyStatus, updatedByUserId: String = _currentUser.value.id): Boolean {
        return emergencyRepository.updateEmergencyStatus(caseId, status, updatedByUserId)
    }

    fun deleteEmergencyCase(caseId: String) = emergencyRepository.deleteEmergencyCase(caseId)

    fun toggleSaveEmergencyCase(caseId: String) = emergencyRepository.toggleSaveEmergencyCase(caseId)

    fun recordEmergencyCaseView(caseId: String) = emergencyRepository.recordCaseView(caseId)

    fun addEmergencyResponse(caseId: String, response: EmergencyResponse) = emergencyRepository.addResponse(caseId, response)

    fun toggleHelpfulEmergencyResponse(caseId: String, responseId: String, authorUserId: String = _currentUser.value.id) {
        emergencyRepository.toggleHelpfulResponse(caseId, responseId, authorUserId)
    }

    fun toggleVoteHelpfulEmergencyResponse(caseId: String, responseId: String) {
        emergencyRepository.toggleVoteHelpful(caseId, responseId)
    }

    fun reportEmergencyCase(caseId: String, reason: EmergencyReportReason, details: String?) {
        val report = EmergencyCaseReport(
            id = "rep_emg_${UUID.randomUUID().toString().take(8)}",
            caseId = caseId,
            reportedByUserId = _currentUser.value.id,
            reason = reason,
            details = details
        )
        emergencyRepository.reportEmergencyCase(report)
    }

    fun blockEmergencyAuthor(authorId: String) {
        emergencyRepository.blockAuthor(authorId)
        postRepository.blockUser(authorId)
        marketplaceRepository.blockSeller(authorId)
        chatRepository.blockUser(authorId)
    }

    fun saveEmergencyDraft(draft: DraftEmergencyCase) = emergencyRepository.saveDraft(draft)

    fun clearEmergencyDraft() = emergencyRepository.clearDraft()

    fun getEmergencyDraft(): DraftEmergencyCase? = emergencyRepository.getDraft()

    fun addEmergencyTimelineEvent(caseId: String, event: EmergencyTimelineEvent) =
        emergencyRepository.addTimelineEvent(caseId, event)

    fun calculateEmergencyTriage(case: EmergencyCase): EmergencyTriageResult =
        emergencyRepository.calculateTriage(case)

    fun escalateEmergencyCase(caseId: String, reason: String, performedBy: String = _currentUser.value.name): Boolean =
        emergencyRepository.escalateEmergency(caseId, reason, performedBy)

    fun resolveEmergencyCase(caseId: String, outcome: String, performedBy: String = _currentUser.value.name): Boolean =
        emergencyRepository.resolveEmergency(caseId, outcome, performedBy)

    fun linkEmergencyChat(caseId: String, conversationId: String) =
        emergencyRepository.linkChatConversation(caseId, conversationId)

    // Unified Chat & Messaging Operations
    fun getConversation(id: String): Conversation? = chatRepository.getConversation(id)

    fun getMessages(conversationId: String): List<Message> = chatRepository.getMessages(conversationId)

    fun createDirectConversation(targetUser: User): Conversation =
        chatRepository.createDirectConversation(_currentUser.value.id, targetUser)

    fun createOrGetContextualConversation(
        type: ConversationType,
        contextId: String,
        title: String,
        subtitle: String,
        participantUser: User?,
        initialMessage: String? = null
    ): Conversation = chatRepository.createOrGetContextualConversation(
        type = type,
        contextId = contextId,
        title = title,
        subtitle = subtitle,
        participantUser = participantUser,
        initialMessage = initialMessage,
        currentUserId = _currentUser.value.id,
        sender = _currentUser.value
    )

    fun sendChatMessage(
        chatId: String,
        text: String,
        replyToMessageId: String? = null,
        type: MessageType = MessageType.TEXT,
        mediaReferences: List<String> = emptyList()
    ): Message = chatRepository.sendMessage(
        conversationId = chatId,
        content = text,
        sender = _currentUser.value,
        type = type,
        replyToMessageId = replyToMessageId,
        mediaReferences = mediaReferences
    )

    fun replyToChatMessage(chatId: String, replyToId: String, text: String): Message =
        chatRepository.replyToMessage(chatId, replyToId, text, _currentUser.value)

    fun editChatMessage(chatId: String, messageId: String, newContent: String): Boolean =
        chatRepository.editMessage(chatId, messageId, newContent, _currentUser.value.id)

    fun deleteChatMessage(chatId: String, messageId: String): Boolean =
        chatRepository.deleteMessage(chatId, messageId, _currentUser.value.id)

    fun markConversationRead(chatId: String) = chatRepository.markConversationAsRead(chatId)

    fun archiveConversation(chatId: String) = chatRepository.archiveConversation(chatId)

    fun unarchiveConversation(chatId: String) = chatRepository.unarchiveConversation(chatId)

    fun muteConversation(chatId: String) = chatRepository.muteConversation(chatId)

    fun unmuteConversation(chatId: String) = chatRepository.unmuteConversation(chatId)

    fun searchConversations(query: String): List<Conversation> = chatRepository.searchConversations(query)

    fun searchMessages(chatId: String, query: String): List<Message> = chatRepository.searchMessages(chatId, query)

    fun saveChatDraft(chatId: String, draft: String) = chatRepository.saveDraft(chatId, draft)

    fun getChatDraft(chatId: String): String? = chatRepository.getDraft(chatId)

    fun clearChatDraft(chatId: String) = chatRepository.clearDraft(chatId)

    fun reportChatMessage(
        messageId: String,
        conversationId: String,
        reason: MessageReportReason,
        details: String
    ) = chatRepository.reportMessage(messageId, conversationId, reason, details, _currentUser.value.id)

    // Notifications
    fun markNotificationRead(notifId: String) {
        notificationRepository.markRead(notifId)
    }

    fun markAllNotificationsRead() {
        notificationRepository.markAllRead()
    }

    // Phase 5A: Backend Foundation & Synchronization Actions
    suspend fun syncBackend(): BackendResult<Boolean> {
        val result = syncManager.sync()
        if (result.isSuccess) {
            auditLogger.log(
                eventType = AuditEventType.DATA_SYNCED,
                actorId = _currentUser.value.id,
                metadata = mapOf("result" to "SUCCESS")
            )
        }
        return result
    }

    suspend fun retryBackendSync(): BackendResult<Int> = syncManager.retryFailedOperations()

    fun setNetworkConnectivity(isAvailable: Boolean) {
        syncManager.setNetworkAvailable(isAvailable)
    }

    fun logAuditEvent(
        eventType: AuditEventType,
        targetEntityId: String? = null,
        contextId: String? = null,
        metadata: Map<String, String> = emptyMap()
    ): AuditEvent {
        return auditLogger.log(
            eventType = eventType,
            actorId = _currentUser.value.id,
            targetEntityId = targetEntityId,
            contextId = contextId,
            metadata = metadata
        )
    }

    suspend fun registerClinic(clinic: Clinic): BackendResult<Clinic> {
        val result = clinicRepository.addClinic(clinic)
        if (result is BackendResult.Success) {
            logAuditEvent(
                eventType = AuditEventType.PROFILE_UPDATED,
                targetEntityId = clinic.id,
                contextId = "clinic_registration",
                metadata = mapOf(
                    "name" to clinic.name,
                    "facilityType" to clinic.facilityType.name,
                    "ownerUserId" to (clinic.ownerUserId ?: "")
                )
            )
        }
        return result
    }

    suspend fun registerTraining(training: Training): BackendResult<Training> {
        val result = trainingRepository.addTraining(training)
        if (result is BackendResult.Success) {
            logAuditEvent(
                eventType = AuditEventType.POST_CREATED,
                targetEntityId = result.data.id,
                contextId = "training_registration",
                metadata = mapOf(
                    "title" to result.data.title,
                    "format" to result.data.format.name,
                    "trainerId" to (result.data.trainer.id)
                )
            )
        }
        return result
    }

    suspend fun searchTrainings(filter: TrainingFilter): List<Training> {
        return trainingRepository.searchTrainings(filter)
    }

    suspend fun enrollInTrainingSecure(trainingId: String, user: User): BackendResult<TrainingEnrollment> {
        val result = trainingRepository.enrollInTrainingSecure(trainingId, user)
        if (result is BackendResult.Success) {
            logAuditEvent(
                eventType = AuditEventType.POST_CREATED,
                targetEntityId = trainingId,
                contextId = "training_enrollment",
                metadata = mapOf(
                    "userId" to user.id,
                    "enrollmentId" to result.data.id
                )
            )
        }
        return result
    }

    suspend fun approveTraining(trainingId: String, adminUser: User): BackendResult<Training> {
        val result = trainingRepository.approveTraining(trainingId, adminUser)
        if (result is BackendResult.Success) {
            logAuditEvent(
                eventType = AuditEventType.PROFILE_UPDATED,
                targetEntityId = trainingId,
                contextId = "training_approval",
                metadata = mapOf(
                    "adminId" to adminUser.id,
                    "status" to "APPROVED"
                )
            )
        }
        return result
    }

    companion object {
        internal fun buildCallableBackendSnapshot(
            trainingRepository: TrainingRepository,
            trustedNotificationBackend: com.example.data.backend.TrustedNotificationBackend?,
            isProductionMode: Boolean,
            featureFlags: FeatureFlags
        ): com.example.core.diagnostics.CallableBackendEndpointSnapshot {
            val trainingEndpoints = (trainingRepository as? FirestoreTrainingRepository)
                ?.configuredCallableEndpoints()
                .orEmpty()
            val notificationEndpoints = if (
                !(trustedNotificationBackend as? com.example.data.backend.HttpCallableNotificationBackend)
                    ?.resolveEndpointUrl()
                    .isNullOrBlank()
            ) {
                listOf("notifyCaseDiscussionMessage")
            } else {
                emptyList()
            }
            val configured = (trainingEndpoints + notificationEndpoints).distinct()
            return com.example.core.diagnostics.CallableBackendEndpointSnapshot(
                functionsRegion = com.example.core.diagnostics.FirebaseSessionDiagnosticModule.DEFAULT_FUNCTIONS_REGION,
                configuredEndpoints = configured,
                totalExpectedEndpoints = 4,
                isMockMode = !isProductionMode && !featureFlags.useRemoteBackend
            )
        }

        fun createProduction(
            backendConfig: BackendConfig = BackendConfig(environment = BackendEnvironment.PRODUCTION),
            featureFlags: FeatureFlags = FeatureFlags(initialState = FeatureFlagState(useRemoteBackend = true)),
            firebaseClient: com.example.data.auth.FirebaseAuthClient? = null
        ): VetoRepository {
            val syncMgr = DefaultSyncManager()
            val userRepo = FirestoreUserRepository(
                initialUser = User(),
                syncManager = syncMgr
            )
            val auditLog = DefaultAuditLogger()
            val tokenMgr = AuthTokenManager()
            val authRepo = com.example.data.auth.AuthRepositoryFactory.create(
                backendConfig = backendConfig,
                featureFlags = featureFlags,
                userRepository = userRepo,
                auditLogger = auditLog,
                tokenManager = tokenMgr,
                firebaseClient = firebaseClient
            )
            val productionEnrollmentUrl = "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining"
            val productionCompleteTrainingUrl = "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse"
            val productionUpdateCmeUrl = "https://us-central1-veto-c2548.cloudfunctions.net/updateCmeProgress"
            val productionNotifyCaseUrl = "https://us-central1-veto-c2548.cloudfunctions.net/notifyCaseDiscussionMessage"
            val trustedEnrollmentBackend = com.example.data.backend.HttpCallableEnrollmentBackend(
                customEndpointUrl = productionEnrollmentUrl,
                region = "us-central1"
            )
            val trustedCmeBackend = com.example.data.backend.HttpCallableCmeBackend(
                completeTrainingEndpointUrl = productionCompleteTrainingUrl,
                updateProgressEndpointUrl = productionUpdateCmeUrl,
                region = "us-central1"
            )
            val trustedNotificationBackend = com.example.data.backend.HttpCallableNotificationBackend(
                customEndpointUrl = productionNotifyCaseUrl,
                region = "us-central1"
            )
            val trustedBadgeBackend = com.example.data.backend.HttpCallableBadgeBackend(
                submitEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/submitBadgeApplication",
                reviewEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/reviewBadgeApplication",
                manageRoleEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/manageBadgeGovernanceRole",
                region = "us-central1"
            )
            return VetoRepository(
                authRepository = authRepo,
                userRepository = userRepo,
                verificationRepository = FirestoreVerificationRepository(),
                badgeRepository = FirestoreBadgeRepository(trustedBackend = trustedBadgeBackend),
                postRepository = FirestorePostRepository(
                    initialPosts = emptyList(),
                    initialFollowingUserIds = emptySet(),
                    syncManager = syncMgr
                ),
                marketplaceRepository = FirestoreMarketplaceRepository(
                    initialData = emptyList(),
                    initialSavedIds = emptySet(),
                    syncManager = syncMgr
                ),
                emergencyRepository = FirestoreEmergencyRepository(
                    initialCases = emptyList(),
                    initialSavedIds = emptySet(),
                    syncManager = syncMgr
                ),
                chatRepository = FirestoreChatRepository(
                    initialChats = emptyList(),
                    syncManager = syncMgr
                ),
                trainingRepository = FirestoreTrainingRepository(
                    initialTrainings = emptyList(),
                    initialEnrolledIds = emptySet(),
                    initialSavedIds = emptySet(),
                    initialCmeProgress = CmeProgress(),
                    syncManager = syncMgr,
                    trustedEnrollmentBackend = trustedEnrollmentBackend,
                    trustedCmeBackend = trustedCmeBackend
                ),
                mentorshipRepository = FirestoreMentorshipRepository(
                    initialMentors = emptyList(),
                    initialRequests = emptyList(),
                    syncManager = syncMgr
                ),
                learningCaseRepository = FirestoreLearningCaseRepository(
                    initialCases = emptyList(),
                    initialProgress = emptyMap()
                ),
                knowledgeRepository = FirestoreKnowledgeRepository(
                    initialArticles = emptyList(),
                    initialBookmarkedIds = emptySet()
                ),
                locationRepository = com.example.data.location.FirestoreLocationRepository(),
                clinicRepository = FirestoreClinicRepository(allowMockFallback = false),
                backendConfig = backendConfig,
                featureFlags = featureFlags,
                syncManager = syncMgr,
                auditLogger = auditLog,
                tokenManager = tokenMgr,
                clinicalCaseRepository = FirestoreClinicalCaseRepository(initialCases = emptyList()),
                notificationRepository = FirestoreNotificationRepository(initialNotifications = emptyList()),
                adminRepository = FirestoreAdminRepository(),
                profilePhotoStorage = FirebaseProfilePhotoStorage(),
                trustedNotificationBackend = trustedNotificationBackend,
                isProductionMode = true
            )
        }
    }
}
