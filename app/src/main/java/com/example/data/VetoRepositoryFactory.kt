package com.example.data

import com.example.core.audit.DefaultAuditLogger
import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlags
import com.example.core.security.AuthTokenManager
import com.example.data.admin.FirestoreAdminRepository
import com.example.data.admin.MockAdminRepository
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.cases.FirestoreClinicalCaseRepository
import com.example.data.cases.MockClinicalCaseRepository
import com.example.data.chat.FirestoreChatRepository
import com.example.data.chat.MockChatRepository
import com.example.data.emergency.FirestoreEmergencyRepository
import com.example.data.emergency.MockEmergencyRepository
import com.example.data.knowledge.FirestoreKnowledgeRepository
import com.example.data.knowledge.MockKnowledgeRepository
import com.example.data.learning.FirestoreLearningCaseRepository
import com.example.data.learning.MockLearningCaseRepository
import com.example.data.marketplace.FirestoreMarketplaceRepository
import com.example.data.marketplace.MockMarketplaceRepository
import com.example.data.mentorship.FirestoreMentorshipRepository
import com.example.data.mentorship.MockMentorshipRepository
import com.example.data.notification.FirestoreNotificationRepository
import com.example.data.notification.MockNotificationRepository
import com.example.data.post.FirestorePostRepository
import com.example.data.post.MockPostRepository
import com.example.data.sync.DefaultSyncManager
import com.example.data.training.FirestoreTrainingRepository
import com.example.data.training.MockTrainingRepository
import com.example.data.user.FirestoreUserRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.FirestoreVerificationRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.CmeProgress
import com.example.models.User

/**
 * Factory for creating VetoRepository instances across Development (Mock),
 * Staging (Clinical QA with Firestore), and Production environments.
 */
object VetoRepositoryFactory {

    private const val PRODUCTION_ENROLLMENT_URL =
        "https://us-central1-veto-c2548.cloudfunctions.net/enrollInTraining"
    private const val PRODUCTION_COMPLETE_TRAINING_URL =
        "https://us-central1-veto-c2548.cloudfunctions.net/completeTrainingCourse"
    private const val PRODUCTION_UPDATE_CME_URL =
        "https://us-central1-veto-c2548.cloudfunctions.net/updateCmeProgress"
    private const val PRODUCTION_NOTIFY_CASE_DISCUSSION_URL =
        "https://us-central1-veto-c2548.cloudfunctions.net/notifyCaseDiscussionMessage"
    private const val PRODUCTION_SUBMIT_BADGE_URL =
        "https://us-central1-veto-c2548.cloudfunctions.net/submitBadgeApplication"
    private const val PRODUCTION_REVIEW_BADGE_URL =
        "https://us-central1-veto-c2548.cloudfunctions.net/reviewBadgeApplication"
    private const val PRODUCTION_MANAGE_BADGE_ROLE_URL =
        "https://us-central1-veto-c2548.cloudfunctions.net/manageBadgeGovernanceRole"

    fun create(
        backendConfig: BackendConfig = BackendConfig(),
        featureFlags: FeatureFlags = FeatureFlags(),
        useFirestore: Boolean = (backendConfig.environment != BackendEnvironment.DEVELOPMENT) || featureFlags.useRemoteBackend
    ): VetoRepository {
        val syncManager = DefaultSyncManager()
        val auditLogger = DefaultAuditLogger()
        val tokenManager = AuthTokenManager()

        if (useFirestore) {
            val firestoreUserRepo = FirestoreUserRepository(
                initialUser = User(),
                syncManager = syncManager
            )
            val authRepo = FirebaseAuthRepository(
                userRepository = firestoreUserRepo,
                auditLogger = auditLogger,
                tokenManager = tokenManager
            )
            val trustedEnrollmentBackend = com.example.data.backend.HttpCallableEnrollmentBackend(
                customEndpointUrl = PRODUCTION_ENROLLMENT_URL,
                region = "us-central1"
            )
            val trustedCmeBackend = com.example.data.backend.HttpCallableCmeBackend(
                completeTrainingEndpointUrl = PRODUCTION_COMPLETE_TRAINING_URL,
                updateProgressEndpointUrl = PRODUCTION_UPDATE_CME_URL,
                region = "us-central1"
            )
            val trustedNotificationBackend = com.example.data.backend.HttpCallableNotificationBackend(
                customEndpointUrl = PRODUCTION_NOTIFY_CASE_DISCUSSION_URL,
                region = "us-central1"
            )
            val trustedBadgeBackend = com.example.data.backend.HttpCallableBadgeBackend(
                submitEndpointUrl = PRODUCTION_SUBMIT_BADGE_URL,
                reviewEndpointUrl = PRODUCTION_REVIEW_BADGE_URL,
                manageRoleEndpointUrl = PRODUCTION_MANAGE_BADGE_ROLE_URL,
                region = "us-central1"
            )

            return VetoRepository(
                authRepository = authRepo,
                userRepository = firestoreUserRepo,
                verificationRepository = FirestoreVerificationRepository(),
                badgeRepository = com.example.data.badge.FirestoreBadgeRepository(
                    trustedBackend = trustedBadgeBackend
                ),
                postRepository = FirestorePostRepository(
                    initialPosts = emptyList(),
                    initialFollowingUserIds = emptySet(),
                    syncManager = syncManager
                ),
                marketplaceRepository = FirestoreMarketplaceRepository(
                    initialData = emptyList(),
                    initialSavedIds = emptySet(),
                    syncManager = syncManager
                ),
                emergencyRepository = FirestoreEmergencyRepository(
                    initialCases = emptyList(),
                    initialSavedIds = emptySet(),
                    syncManager = syncManager
                ),
                chatRepository = FirestoreChatRepository(
                    initialChats = emptyList(),
                    syncManager = syncManager
                ),
                trainingRepository = FirestoreTrainingRepository(
                    initialTrainings = emptyList(),
                    initialEnrolledIds = emptySet(),
                    initialSavedIds = emptySet(),
                    initialCmeProgress = CmeProgress(),
                    syncManager = syncManager,
                    trustedEnrollmentBackend = trustedEnrollmentBackend,
                    trustedCmeBackend = trustedCmeBackend
                ),
                mentorshipRepository = FirestoreMentorshipRepository(
                    initialMentors = emptyList(),
                    initialRequests = emptyList(),
                    syncManager = syncManager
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
                clinicRepository = com.example.data.clinic.FirestoreClinicRepository(
                    allowMockFallback = false
                ),
                backendConfig = backendConfig,
                featureFlags = featureFlags,
                syncManager = syncManager,
                auditLogger = auditLogger,
                tokenManager = tokenManager,
                clinicalCaseRepository = FirestoreClinicalCaseRepository(initialCases = emptyList()),
                notificationRepository = FirestoreNotificationRepository(initialNotifications = emptyList()),
                adminRepository = FirestoreAdminRepository(),
                profilePhotoStorage = com.example.data.user.FirebaseProfilePhotoStorage(),
                trustedNotificationBackend = trustedNotificationBackend,
                isProductionMode = true
            )
        } else {
            return VetoRepository(
                authRepository = MockAuthRepository(),
                userRepository = MockUserRepository(),
                verificationRepository = MockVerificationRepository(),
                badgeRepository = com.example.data.badge.MockBadgeRepository(),
                postRepository = MockPostRepository(),
                marketplaceRepository = MockMarketplaceRepository(),
                emergencyRepository = MockEmergencyRepository(),
                chatRepository = MockChatRepository(),
                trainingRepository = MockTrainingRepository(),
                mentorshipRepository = MockMentorshipRepository(),
                learningCaseRepository = MockLearningCaseRepository(),
                knowledgeRepository = MockKnowledgeRepository(),
                backendConfig = backendConfig,
                featureFlags = featureFlags,
                syncManager = syncManager,
                auditLogger = auditLogger,
                tokenManager = tokenManager,
                clinicalCaseRepository = MockClinicalCaseRepository(),
                notificationRepository = MockNotificationRepository(),
                adminRepository = MockAdminRepository(),
                isProductionMode = false
            )
        }
    }
}
