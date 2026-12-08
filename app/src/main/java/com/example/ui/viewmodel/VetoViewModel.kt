package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.profile.ProfilePhotoProcessor
import com.example.core.security.RolePermissionMatrix
import com.example.core.ui.HomeFeedFilter
import com.example.core.verification.DocumentImageValidator
import com.example.core.verification.VerificationPipelineCoordinator
import com.example.data.VetoRepository
import com.example.data.remote.firebase.RepositorySyncState
import com.example.models.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class VetoTab(val label: String) {
    HOME("Home"),
    COMMUNITY("Community"),
    TRAINING("Training"),
    MARKETPLACE("Marketplace"),
    PROFILE("Profile")
}

enum class CommunitySubTab(val label: String) {
    LATEST("Latest"),
    CLINICAL_CASES("Clinical Cases"),
    TRENDING("Trending"),
    FOLLOWING("Following"),
    SAVED("Saved")
}

enum class MarketplaceTab(val label: String) {
    EXPLORE("Explore"),
    CATEGORIES("Categories"),
    SAVED("Saved"),
    MY_LISTINGS("My Listings")
}

enum class LearningHubSubTab(val label: String) {
    TRAININGS("Trainings & CME"),
    INTERACTIVE_CASES("Clinical Cases"),
    MENTORSHIP("Mentorship"),
    KNOWLEDGE_LIBRARY("Knowledge Base"),
    CME_PROGRESS("My CME & CPD")
}

enum class ChatListTab(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    DIRECT("Direct"),
    EMERGENCY("Emergency"),
    MARKETPLACE("Marketplace"),
    ARCHIVED("Archived")
}

enum class AuthScreenMode {
    LOGIN,
    REGISTER,
    FORGOT_PASSWORD
}

enum class SharedCasesFeedTab(val label: String) {
    ALL("All Clinical"),
    CASE_RECORDS("Case Records"),
    CLINICAL_POSTS("Clinical Posts"),
    ALL_POSTS("Community Posts"),
    BOOKMARKED("Saved")
}

enum class SharedCasesSort(val label: String) {
    NEWEST("Newest"),
    MOST_DISCUSSED("Most Discussed"),
    MOST_LIKED("Most Liked")
}

data class VetoUiState(
    val currentTab: VetoTab = VetoTab.HOME,
    val homeFeedFilter: HomeFeedFilter = HomeFeedFilter.FOR_YOU,
    val communitySubTab: CommunitySubTab = CommunitySubTab.LATEST,
    val marketplaceTab: MarketplaceTab = MarketplaceTab.EXPLORE,
    val learningHubSubTab: LearningHubSubTab = LearningHubSubTab.TRAININGS,
    val selectedChatTab: ChatListTab = ChatListTab.ALL,
    val chatListSearchQuery: String = "",
    val activeConversationSearchQuery: String = "",
    val replyingToMessage: Message? = null,
    val editingMessage: Message? = null,
    val reportMessageTarget: Message? = null,
    val messageActionTarget: Message? = null,
    val searchQuery: String = "",
    val selectedSpeciesFilter: Species? = null,
    val selectedHashtagFilter: String? = null,
    val selectedCategoryFilter: String? = null,
    val selectedMarketplaceCategory: MarketplaceCategory = MarketplaceCategory.ALL,
    val selectedMarketplaceCondition: EquipmentCondition? = null,
    val selectedMarketplaceSort: MarketplaceSortOption = MarketplaceSortOption.NEWEST,
    val selectedSellerTypeFilter: SellerType? = null,
    val marketplaceMinPrice: Double? = null,
    val marketplaceMaxPrice: Double? = null,
    val isMarketplaceFilterSheetOpen: Boolean = false,
    val selectedTrainingCategory: TrainingCategory = TrainingCategory.ALL,
    val selectedTrainingTypeFilter: TrainingType? = null,
    val selectedTrainingDifficultyFilter: TrainingDifficulty? = null,
    val isEnrolledTrainingsFilterActive: Boolean = false,
    val selectedKnowledgeCategoryFilter: KnowledgeCategory? = null,
    val knowledgeSearchQuery: String = "",
    val knowledgePeerReviewedOnly: Boolean = false,
    val knowledgeBookmarkedOnly: Boolean = false,
    val selectedTrainingForDetail: Training? = null,
    val selectedInteractiveCase: ClinicalLearningCase? = null,
    val selectedKnowledgeArticle: KnowledgeArticle? = null,
    val selectedMentorForDetail: MentorProfile? = null,
    val selectedCertificateForViewer: CmeCertificate? = null,
    val isRequestMentorshipDialogOpen: Boolean = false,
    val requestMentorshipTargetMentor: MentorProfile? = null,
    val requestMentorshipTarget: MentorProfile? = requestMentorshipTargetMentor,
    val selectedKnowledgeCategory: KnowledgeCategory? = selectedKnowledgeCategoryFilter,
    val selectedCase: ClinicalCase? = null,
    val selectedPostForDetails: Post? = null,
    val selectedListingForDetail: MarketplaceListing? = null,
    val inquiryListingTarget: MarketplaceListing? = null,
    val reportListingTarget: MarketplaceListing? = null,
    val editListingTarget: MarketplaceListing? = null,
    val confirmDeleteListingId: String? = null,
    val replyingToComment: Comment? = null,
    val reportDialogOpenForPost: Post? = null,
    val confirmBlockUser: User? = null,
    val confirmDeletePostId: String? = null,
    val selectedChat: Chat? = null,
    val authScreenMode: AuthScreenMode = AuthScreenMode.LOGIN,
    val isAuthLoading: Boolean = false,
    val authErrorMessage: String? = null,
    val isEditProfileOpen: Boolean = false,
    val isVerificationStatusOpen: Boolean = false,
    val isCreatePostOpen: Boolean = false,
    val isCreateCaseOpen: Boolean = false,
    val isCreateListingOpen: Boolean = false,
    val isChatListOpen: Boolean = false,
    val isNotificationsOpen: Boolean = false,
    val isAiAssistantOpen: Boolean = false,
    val isCalculatorsOpen: Boolean = false,
    val isMentorshipOpen: Boolean = false,
    val isCaseOfTheWeekOpen: Boolean = false,
    val isVerificationRequestOpen: Boolean = false,
    val reportingPostId: String? = null,
    val selectedEmergencyTab: EmergencyTab = EmergencyTab.ACTIVE,
    val selectedEmergencyCategoryFilter: EmergencyCategory? = null,
    val selectedEmergencySpeciesFilter: Species? = null,
    val selectedEmergencySort: EmergencySortOption = EmergencySortOption.PRIORITY_FIRST,
    val emergencySearchQuery: String = "",
    val isEmergencyHubOpen: Boolean = false,
    val selectedEmergencyCaseForDetail: EmergencyCase? = null,
    val isCreateEmergencyCaseOpen: Boolean = false,
    val reportEmergencyCaseTarget: EmergencyCase? = null,
    val confirmDeleteEmergencyCaseId: String? = null,
    val statusMessage: String? = null,
    // Phase 5B.3: Veterinary Location System & Clinic Directory State
    val isClinicDirectoryOpen: Boolean = false,
    val isVeterinaryMapOpen: Boolean = false,
    val isMapMode: Boolean = false,
    val clinicSearchQuery: String = "",
    val selectedGovernorateId: String? = null,
    val selectedCityId: String? = null,
    val selectedDistrictId: String? = null,
    val selectedFacilityTypeFilter: VeterinaryFacilityType? = null,
    val selectedClinicSpeciesFilter: Species? = null,
    val selectedClinicServiceFilter: String? = null,
    val isEmergencyClinicsOnlyFilter: Boolean = false,
    val isVerifiedClinicsOnlyFilter: Boolean = false,
    val selectedNearbyRadiusKm: Double? = null,
    val userLatitude: Double? = null,
    val userLongitude: Double? = null,
    val isUserLocationEnabled: Boolean = false,
    val selectedClinicForDetail: Clinic? = null,
    val isRegisterClinicOpen: Boolean = false,
    // Phase 5B.5: Training Registration & Discovery State
    val isRegisterTrainingOpen: Boolean = false,
    val trainingSearchQuery: String = "",
    val selectedTrainingFormatFilter: TrainingFormat? = null,
    val selectedTrainingSpecialtyFilter: String? = null,
    val selectedTrainingGovernorateFilter: String? = null,
    val selectedTrainingCityFilter: String? = null,
    val isFreeTrainingsOnlyFilter: Boolean = false,
    val isAvailableSeatsOnlyFilter: Boolean = false,
    val selectedTrainingDistanceRadiusKm: Double? = null,
    val selectedTrainingCategoryFilter: TrainingCategory = TrainingCategory.ALL,
    // AI Verification & Owner/Admin Governance Overlay
    val isOwnerDashboardOpen: Boolean = false,
    // Shared Clinical Cases Community Feed Screen
    val isSharedClinicalCasesOpen: Boolean = false,
    val sharedCasesFeedTab: SharedCasesFeedTab = SharedCasesFeedTab.ALL,
    val sharedCasesSpeciesFilter: Species? = null,
    val sharedCasesSort: SharedCasesSort = SharedCasesSort.NEWEST,
    val sharedCasesSearchQuery: String = "",
    // Dedicated Case Discussion Thread (strictly separate from general chats)
    val activeCaseDiscussionCaseId: String? = null,
    val activeCaseDiscussionChat: Conversation? = null,
    // Firebase Session & Security Rules Diagnostics
    val isDiagnosticsDialogOpen: Boolean = false,
    val isRunningDiagnostics: Boolean = false,
    val diagnosticReport: com.example.core.diagnostics.FirebaseSessionDiagnosticReport? = null,
    // Phase 5 Extension: Professional Identity & Distinction Badge System
    val isBadgeApplicationOpen: Boolean = false,
    val badgeApplicationInitialType: ProfessionalBadgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
    val badgeNominationTargetUser: User? = null,
    val selectedBadgeForDetails: Pair<User, ProfessionalBadge>? = null,
    val isVerificationCenterOpen: Boolean = false
)

data class VerificationPipelineUiState(
    val expectedDocumentType: SupportedDocumentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
    val previewBitmap: Bitmap? = null,
    val sanitizedJpegBytes: ByteArray? = null,
    val imageSha256: String? = null,
    val qualityAssessment: ImageQualityAssessment? = null,
    val isAnalyzing: Boolean = false,
    val analysis: AiVerificationAnalysis? = null,
    val blockingError: String? = null,
    val aiServiceError: String? = null,
    val isSubmitting: Boolean = false
)

data class ProfilePhotoUiState(
    val isDialogOpen: Boolean = false,
    val isProcessingSelection: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val processedJpegBytes: ByteArray? = null,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val isRemoving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class VetoViewModel(
    val repository: VetoRepository = VetoRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(VetoUiState())
    val uiState: StateFlow<VetoUiState> = _uiState.asStateFlow()

    val authState: StateFlow<AuthState> = repository.authState
    val currentUser = repository.currentUser
    val posts = repository.posts
    val clinicalCases = repository.clinicalCases
    val marketplaceListings = repository.marketplaceListings
    val trainings = repository.trainings
    val enrolledTrainingIds = repository.enrolledTrainingIds
    val savedTrainingIds = repository.savedTrainingIds
    val cmeProgress = repository.cmeProgress
    val mentors = repository.mentors
    val mentorshipRequests = repository.mentorshipRequests
    val learningCases = repository.learningCases
    val learningCaseProgress = repository.learningCaseProgress
    val knowledgeArticles = repository.knowledgeArticles
    val bookmarkedKnowledgeArticleIds = repository.bookmarkedKnowledgeArticleIds
    val chats = repository.chats
    val generalChats: StateFlow<List<Conversation>> = chats.map { list ->
        list.filter { it.type != ConversationType.CLINICAL_CASE }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val drugReferences: StateFlow<List<VeterinaryDrugReference>> = repository.drugReferences
    val notifications = repository.notifications
    val caseOfTheWeek = repository.caseOfTheWeek
    val blockedUserIds = repository.blockedUserIds
    val mutedUserIds = repository.mutedUserIds
    val followingUserIds = repository.followingUserIds
    val reportedPostIds = repository.reportedPostIds
    val draftPost = repository.draftPost
    val verificationSubmissions = repository.verificationSubmissions

    // Emergency Cases
    val emergencyCases = repository.emergencyCases
    val draftEmergencyCase = repository.draftEmergencyCase
    val emergencyReports = repository.emergencyReports
    val savedEmergencyCaseIds = repository.savedEmergencyCaseIds
    val emergencyNotificationEvents = repository.emergencyNotificationEvents

    // Phase 5A: Backend Foundation & Synchronization Observables
    val syncStatus = repository.syncStatus
    val pendingOperations = repository.pendingOperations
    val auditEvents = repository.auditEvents
    val featureFlags = repository.featureFlagState
    val postsSyncState: StateFlow<RepositorySyncState> = repository.postsSyncState
    val clinicalCasesSyncState: StateFlow<RepositorySyncState> = repository.clinicalCasesSyncState

    // Phase 5B.3: Veterinary Location System & Clinics
    val clinics: StateFlow<List<Clinic>> = repository.clinics

    // AI Verification Pipeline & Owner/Admin Governance State
    private val _verificationPipelineState = MutableStateFlow(VerificationPipelineUiState())
    val verificationPipelineState: StateFlow<VerificationPipelineUiState> = _verificationPipelineState.asStateFlow()

    // Profile Photo Upload / Remove State
    private val _profilePhotoState = MutableStateFlow(ProfilePhotoUiState())
    val profilePhotoState: StateFlow<ProfilePhotoUiState> = _profilePhotoState.asStateFlow()
    private var profilePhotoJob: Job? = null
    private var observedPhotoSessionUid: String = currentUser.value.id

    init {
        viewModelScope.launch {
            currentUser
                .map { it.id }
                .distinctUntilChanged()
                .collect { newUid ->
                    if (newUid != observedPhotoSessionUid) {
                        observedPhotoSessionUid = newUid
                        profilePhotoJob?.cancel()
                        profilePhotoJob = null
                        _profilePhotoState.value = ProfilePhotoUiState()
                    }
                }
        }
    }

    val adminStats = repository.adminStats
    val adminUsers = repository.adminUsers
    val adminVerificationQueue = repository.adminVerificationQueue
    val adminModerationReports = repository.adminModerationReports
    val adminAuditLogs = repository.adminAuditLogs
    val adminAppSettings = repository.adminAppSettings
    val isAdminLoading = repository.isAdminLoading

    // Phase 5 Extension: Professional Identity & Distinction Badge System
    val badgeApplications = repository.badgeApplications
    val badgeAuditLogs = repository.badgeAuditLogs
    val publicBadgeProfiles = repository.publicBadgeProfiles
    val isBadgeCenterLoading = repository.isBadgeCenterLoading

    val filteredClinics: StateFlow<List<Clinic>> = combine(
        clinics,
        _uiState
    ) { allClinics, state ->
        val userLat = state.userLatitude
        val userLon = state.userLongitude
        val hasUserLoc = userLat != null && userLon != null && com.example.core.location.GeoUtils.isValidCoordinate(userLat, userLon)

        allClinics.filter { clinic ->
            val matchesQuery = state.clinicSearchQuery.isBlank() ||
                    clinic.name.contains(state.clinicSearchQuery, ignoreCase = true) ||
                    clinic.nameAr.contains(state.clinicSearchQuery, ignoreCase = true) ||
                    clinic.description.contains(state.clinicSearchQuery, ignoreCase = true) ||
                    clinic.services.any { it.contains(state.clinicSearchQuery, ignoreCase = true) }

            val matchesGov = state.selectedGovernorateId.isNullOrBlank() ||
                    clinic.location.governorateId.equals(state.selectedGovernorateId, ignoreCase = true)

            val matchesCity = state.selectedCityId.isNullOrBlank() ||
                    clinic.location.cityId.equals(state.selectedCityId, ignoreCase = true)

            val matchesType = state.selectedFacilityTypeFilter == null ||
                    clinic.facilityType == state.selectedFacilityTypeFilter

            val matchesEmergency = !state.isEmergencyClinicsOnlyFilter ||
                    clinic.emergencyAvailable ||
                    clinic.facilityType == VeterinaryFacilityType.EMERGENCY_CENTER

            val matchesVerified = !state.isVerifiedClinicsOnlyFilter ||
                    clinic.verificationStatus == VerificationStatus.VERIFIED

            val matchesSpecies = state.selectedClinicSpeciesFilter == null ||
                    clinic.supportedSpecies.contains(state.selectedClinicSpeciesFilter)

            val matchesService = state.selectedClinicServiceFilter.isNullOrBlank() ||
                    clinic.services.any { it.contains(state.selectedClinicServiceFilter, ignoreCase = true) }

            matchesQuery && matchesGov && matchesCity && matchesType && matchesEmergency && matchesVerified && matchesSpecies && matchesService
        }.map { clinic ->
            if (hasUserLoc) {
                val dist = com.example.core.location.GeoUtils.calculateDistanceToClinic(userLat!!, userLon!!, clinic)
                clinic.copy(distanceKm = dist)
            } else {
                clinic
            }
        }.filter { clinic ->
            if (hasUserLoc && state.selectedNearbyRadiusKm != null) {
                (clinic.distanceKm ?: Double.MAX_VALUE) <= state.selectedNearbyRadiusKm
            } else {
                true
            }
        }.sortedWith(
            compareBy<Clinic> { it.distanceKm ?: Double.MAX_VALUE }
                .thenByDescending { it.verificationStatus == VerificationStatus.VERIFIED }
                .thenByDescending { it.emergencyAvailable }
                .thenByDescending { it.rating }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTrainings: StateFlow<List<Training>> = combine(
        trainings,
        _uiState,
        currentUser
    ) { allTrainings, state, user ->
        val userLat = state.userLatitude
        val userLon = state.userLongitude
        val hasUserLoc = userLat != null && userLon != null && com.example.core.location.GeoUtils.isValidCoordinate(userLat, userLon)

        allTrainings.filter { training ->
            val matchesQuery = state.trainingSearchQuery.isBlank() ||
                training.title.contains(state.trainingSearchQuery, ignoreCase = true) ||
                training.titleAr.contains(state.trainingSearchQuery, ignoreCase = true) ||
                training.description.contains(state.trainingSearchQuery, ignoreCase = true) ||
                training.specialty.contains(state.trainingSearchQuery, ignoreCase = true) ||
                training.organization.contains(state.trainingSearchQuery, ignoreCase = true)

            val matchesCategory = state.selectedTrainingCategoryFilter == TrainingCategory.ALL ||
                training.category == state.selectedTrainingCategoryFilter

            val matchesFormat = state.selectedTrainingFormatFilter == null ||
                training.format == state.selectedTrainingFormatFilter

            val matchesGov = state.selectedTrainingGovernorateFilter.isNullOrBlank() ||
                (training.locationDetail?.governorateId?.equals(state.selectedTrainingGovernorateFilter, ignoreCase = true) == true)

            val matchesCity = state.selectedTrainingCityFilter.isNullOrBlank() ||
                (training.locationDetail?.cityId?.equals(state.selectedTrainingCityFilter, ignoreCase = true) == true)

            val matchesSpecialty = state.selectedTrainingSpecialtyFilter.isNullOrBlank() ||
                training.specialty.contains(state.selectedTrainingSpecialtyFilter, ignoreCase = true)

            val matchesFree = !state.isFreeTrainingsOnlyFilter || training.price <= 0.0

            val matchesSeats = !state.isAvailableSeatsOnlyFilter || training.seatsLeft > 0

            val currentUserId = user.id
            val isProviderOwner = currentUserId.isNotBlank() && (training.providerUserId == currentUserId || training.trainer.id == currentUserId)
            val matchesApproval = training.approvalStatus == TrainingApprovalStatus.APPROVED || isProviderOwner

            matchesQuery && matchesCategory && matchesFormat && matchesGov && matchesCity && matchesSpecialty && matchesFree && matchesSeats && matchesApproval
        }.map { training ->
            if (hasUserLoc && training.locationDetail?.hasValidCoordinates == true) {
                val dist = com.example.core.location.GeoUtils.calculateDistanceKm(
                    userLat!!,
                    userLon!!,
                    training.locationDetail.latitude,
                    training.locationDetail.longitude
                )
                training.copy(distanceKm = dist)
            } else {
                training
            }
        }.filter { training ->
            if (hasUserLoc && state.selectedTrainingDistanceRadiusKm != null) {
                if (training.format == TrainingFormat.ONLINE) {
                    true
                } else {
                    (training.distanceKm ?: Double.MAX_VALUE) <= state.selectedTrainingDistanceRadiusKm
                }
            } else {
                true
            }
        }.sortedWith(
            compareBy<Training> { it.distanceKm ?: Double.MAX_VALUE }
                .thenByDescending { it.rating }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = notifications.map { list ->
        list.count { !it.isRead }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val unreadChatsCount: StateFlow<Int> = chats.map { list ->
        list.filter { it.type != ConversationType.CLINICAL_CASE }.sumOf { it.unreadCount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            repository.repositoryErrors.collect { errMsg ->
                _uiState.update { current ->
                    if (current.statusMessage == errMsg) current
                    else current.copy(statusMessage = errMsg)
                }
            }
        }
    }

    // Auth Actions
    fun setAuthScreenMode(mode: AuthScreenMode) {
        _uiState.update { it.copy(authScreenMode = mode, authErrorMessage = null) }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authErrorMessage = null) }
            val result = repository.authRepository.signIn(email, password)
            result.onSuccess { user ->
                repository.syncCurrentUserFromAuth(user)
                _uiState.update { it.copy(isAuthLoading = false, authErrorMessage = null) }
            }.onFailure { err ->
                _uiState.update { it.copy(isAuthLoading = false, authErrorMessage = err.message ?: "Sign in failed") }
            }
        }
    }

    fun signUp(params: RegisterParams) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authErrorMessage = null) }
            val result = repository.authRepository.signUp(params)
            result.onSuccess { user ->
                repository.syncCurrentUserFromAuth(user)
                _uiState.update { it.copy(isAuthLoading = false, authErrorMessage = null) }
            }.onFailure { err ->
                _uiState.update { it.copy(isAuthLoading = false, authErrorMessage = err.message ?: "Registration failed") }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _uiState.update {
                it.copy(
                    authScreenMode = AuthScreenMode.LOGIN,
                    currentTab = VetoTab.HOME,
                    selectedPostForDetails = null,
                    selectedCase = null,
                    selectedChat = null,
                    selectedListingForDetail = null,
                    selectedEmergencyCaseForDetail = null,
                    isChatListOpen = false,
                    isNotificationsOpen = false,
                    isEditProfileOpen = false,
                    isVerificationStatusOpen = false,
                    isVerificationRequestOpen = false,
                    isCaseOfTheWeekOpen = false,
                    isOwnerDashboardOpen = false,
                    isSharedClinicalCasesOpen = false,
                    activeCaseDiscussionCaseId = null,
                    activeCaseDiscussionChat = null,
                    isDiagnosticsDialogOpen = false,
                    isRunningDiagnostics = false,
                    diagnosticReport = null
                )
            }
            resetVerificationDraft()
            resetProfilePhotoState()
        }
    }

    fun retryProfileLoad() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authErrorMessage = null) }
            val result = repository.authRepository.retryProfileLoad()
            result.onSuccess { user ->
                if (user != null) {
                    repository.syncCurrentUserFromAuth(user)
                }
                _uiState.update { it.copy(isAuthLoading = false, authErrorMessage = null) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authErrorMessage = err.message ?: "Unable to load profile."
                    )
                }
            }
        }
    }

    fun retryCloudSync() {
        repository.retryCloudSync()
    }

    fun openSessionDiagnostics() {
        _uiState.update { it.copy(isDiagnosticsDialogOpen = true) }
        refreshSessionDiagnostics()
    }

    fun refreshSessionDiagnostics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningDiagnostics = true) }
            val report = try {
                repository.runSessionDiagnostics(printToLog = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
            _uiState.update {
                it.copy(
                    isRunningDiagnostics = false,
                    diagnosticReport = report ?: it.diagnosticReport
                )
            }
        }
    }

    fun closeSessionDiagnostics() {
        _uiState.update { it.copy(isDiagnosticsDialogOpen = false) }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authErrorMessage = null) }
            val result = repository.authRepository.sendPasswordReset(email)
            result.onSuccess {
                _uiState.update { it.copy(isAuthLoading = false, statusMessage = "Password reset instructions sent.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isAuthLoading = false, authErrorMessage = err.message ?: "Password reset failed") }
            }
        }
    }

    fun sendEmailVerification() {
        viewModelScope.launch {
            val result = repository.authRepository.sendEmailVerification()
            result.onSuccess {
                _uiState.update { it.copy(statusMessage = "Verification email dispatched.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Failed to send verification email.") }
            }
        }
    }

    fun reloadAuthUser() {
        viewModelScope.launch {
            val result = repository.authRepository.reloadUser()
            result.onSuccess { user ->
                if (user != null) {
                    repository.syncCurrentUserFromAuth(user)
                }
            }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authErrorMessage = null) }
            val result = repository.authRepository.deleteAccount()
            result.onSuccess {
                _uiState.update { it.copy(isAuthLoading = false, authScreenMode = AuthScreenMode.LOGIN, currentTab = VetoTab.HOME) }
            }.onFailure { err ->
                _uiState.update { it.copy(isAuthLoading = false, authErrorMessage = err.message ?: "Account deletion failed.") }
            }
        }
    }

    fun quickDemoLogin(email: String) {
        signIn(email, "veto123")
    }

    // Profile & Verification Sheet Toggles
    fun setEditProfileOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isEditProfileOpen = isOpen) }
    }

    fun setVerificationStatusOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isVerificationStatusOpen = isOpen) }
    }

    fun updateProfile(updatedUser: User) {
        repository.updateUserProfile(updatedUser)
        _uiState.update { it.copy(isEditProfileOpen = false, statusMessage = "Profile updated successfully.") }
    }

    // Navigation & Tabs
    fun selectTab(tab: VetoTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun setHomeFeedFilter(filter: HomeFeedFilter) {
        _uiState.update { it.copy(homeFeedFilter = filter) }
    }

    fun refreshHomeFeed() {
        repository.refreshSharedClinicalCasesFeed()
    }

    fun selectCommunitySubTab(subTab: CommunitySubTab) {
        _uiState.update { it.copy(communitySubTab = subTab) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSpeciesFilter(species: Species?) {
        _uiState.update { it.copy(selectedSpeciesFilter = if (it.selectedSpeciesFilter == species) null else species) }
    }

    fun setHashtagFilter(hashtag: String?) {
        val cleaned = hashtag?.replace("#", "")
        _uiState.update { it.copy(selectedHashtagFilter = if (it.selectedHashtagFilter == cleaned) null else cleaned) }
    }

    fun setCategoryFilter(category: String?) {
        _uiState.update { it.copy(selectedCategoryFilter = if (it.selectedCategoryFilter == category) null else category) }
    }

    fun clearAllCommunityFilters() {
        _uiState.update { it.copy(searchQuery = "", selectedSpeciesFilter = null, selectedHashtagFilter = null, selectedCategoryFilter = null) }
    }

    // Shared Clinical Cases Feed Actions
    fun openSharedClinicalCasesFeed() {
        _uiState.update { it.copy(isSharedClinicalCasesOpen = true) }
    }

    fun closeSharedClinicalCasesFeed() {
        _uiState.update { it.copy(isSharedClinicalCasesOpen = false) }
    }

    fun setSharedCasesFeedTab(tab: SharedCasesFeedTab) {
        _uiState.update { it.copy(sharedCasesFeedTab = tab) }
    }

    fun setSharedCasesSpeciesFilter(species: Species?) {
        _uiState.update {
            it.copy(sharedCasesSpeciesFilter = if (it.sharedCasesSpeciesFilter == species) null else species)
        }
    }

    fun setSharedCasesSort(sort: SharedCasesSort) {
        _uiState.update { it.copy(sharedCasesSort = sort) }
    }

    fun setSharedCasesSearchQuery(query: String) {
        _uiState.update { it.copy(sharedCasesSearchQuery = query) }
    }

    fun clearSharedCasesFilters() {
        _uiState.update {
            it.copy(
                sharedCasesFeedTab = SharedCasesFeedTab.ALL,
                sharedCasesSpeciesFilter = null,
                sharedCasesSort = SharedCasesSort.NEWEST,
                sharedCasesSearchQuery = ""
            )
        }
    }

    fun refreshSharedClinicalCasesFeed() {
        repository.refreshSharedClinicalCasesFeed()
    }

    // Modal Sheet Controls
    fun openPostDetails(post: Post) {
        repository.observePostComments(post.id)
        _uiState.update { it.copy(selectedPostForDetails = post, replyingToComment = null) }
    }

    fun closePostDetails() {
        _uiState.update { it.copy(selectedPostForDetails = null, replyingToComment = null) }
    }

    fun setReplyingToComment(comment: Comment?) {
        _uiState.update { it.copy(replyingToComment = comment) }
    }

    fun openReportDialog(post: Post) {
        _uiState.update { it.copy(reportDialogOpenForPost = post) }
    }

    fun closeReportDialog() {
        _uiState.update { it.copy(reportDialogOpenForPost = null) }
    }

    fun promptBlockUser(user: User) {
        _uiState.update { it.copy(confirmBlockUser = user) }
    }

    fun dismissBlockUserPrompt() {
        _uiState.update { it.copy(confirmBlockUser = null) }
    }

    fun promptDeletePost(postId: String) {
        _uiState.update { it.copy(confirmDeletePostId = postId) }
    }

    fun dismissDeletePostPrompt() {
        _uiState.update { it.copy(confirmDeletePostId = null) }
    }

    fun openCaseDetails(case: ClinicalCase) {
        repository.observeCaseComments(case.id)
        _uiState.update { it.copy(selectedCase = case) }
    }

    fun closeCaseDetails() {
        _uiState.update { it.copy(selectedCase = null) }
    }

    fun setChatListTab(tab: ChatListTab) {
        _uiState.update { it.copy(selectedChatTab = tab) }
    }

    fun setChatListSearchQuery(query: String) {
        _uiState.update { it.copy(chatListSearchQuery = query) }
    }

    fun setActiveConversationSearchQuery(query: String) {
        _uiState.update { it.copy(activeConversationSearchQuery = query) }
    }

    fun setReplyingToMessage(message: Message?) {
        _uiState.update { it.copy(replyingToMessage = message) }
    }

    fun setEditingMessage(message: Message?) {
        _uiState.update { it.copy(editingMessage = message) }
    }

    fun setReportMessageTarget(message: Message?) {
        _uiState.update { it.copy(reportMessageTarget = message) }
    }

    fun setMessageActionTarget(message: Message?) {
        _uiState.update { it.copy(messageActionTarget = message) }
    }

    fun openChat(chat: Conversation) {
        repository.observeChatMessages(chat.id)
        repository.markConversationRead(chat.id)
        val refreshed = repository.getConversation(chat.id) ?: chat
        _uiState.update {
            it.copy(
                selectedChat = refreshed,
                isChatListOpen = false,
                replyingToMessage = null,
                editingMessage = null,
                activeConversationSearchQuery = ""
            )
        }
    }

    fun openDirectChat(targetUser: User) {
        val conv = repository.createDirectConversation(targetUser)
        openChat(conv)
    }

    fun openMarketplaceChat(listing: MarketplaceListing, seller: User, initialMessage: String? = null) {
        val conv = repository.createOrGetContextualConversation(
            type = ConversationType.MARKETPLACE_INQUIRY,
            contextId = listing.id,
            title = "Equipment: ${listing.title}",
            subtitle = "Inquiry with ${seller.name}",
            participantUser = seller,
            initialMessage = initialMessage
        )
        openChat(conv)
    }

    fun openEmergencyChat(emergencyCase: EmergencyCase, initialMessage: String? = null) {
        val conv = repository.createOrGetContextualConversation(
            type = ConversationType.EMERGENCY,
            contextId = emergencyCase.id,
            title = "EMERGENCY: ${emergencyCase.species.displayName} ${emergencyCase.emergencyCategory.displayName}",
            subtitle = emergencyCase.chiefEmergency,
            participantUser = if (emergencyCase.authorId != currentUser.value.id) emergencyCase.author else null,
            initialMessage = initialMessage ?: "Emergency consultation channel initiated for ${emergencyCase.species.displayName} (${emergencyCase.chiefEmergency}). Priority: ${emergencyCase.priority.displayName}."
        )
        repository.linkEmergencyChat(emergencyCase.id, conv.id)
        openChat(conv)
    }

    fun openCaseChat(case: ClinicalCase) = openCaseDiscussion(case)

    fun openCaseDiscussion(case: ClinicalCase) {
        val result = repository.openCaseDiscussionChat(case)
        result.onSuccess { conv ->
            repository.observeChatMessages(conv.id)
            repository.markConversationRead(conv.id)
            val refreshed = repository.getConversation(conv.id) ?: conv
            _uiState.update {
                it.copy(
                    activeCaseDiscussionCaseId = case.id,
                    activeCaseDiscussionChat = refreshed
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusMessage = err.message ?: "Access to this case discussion is restricted.")
            }
        }
    }

    fun closeCaseDiscussion() {
        _uiState.update {
            it.copy(
                activeCaseDiscussionCaseId = null,
                activeCaseDiscussionChat = null
            )
        }
    }

    fun sendCaseDiscussionMessage(
        caseId: String,
        chatId: String,
        text: String,
        replyToMessageId: String? = null
    ) {
        val res = repository.sendCaseDiscussionMessage(caseId, chatId, text, replyToMessageId)
        res.onSuccess {
            val refreshed = repository.getConversation(chatId)
            _uiState.update {
                it.copy(activeCaseDiscussionChat = refreshed ?: it.activeCaseDiscussionChat)
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusMessage = err.message ?: "Unable to post discussion message.")
            }
        }
    }

    fun updateCaseDiscussionAccess(
        caseId: String,
        mode: DiscussionAccessMode,
        allowedUserIds: List<String>
    ) {
        val updated = repository.updateCaseDiscussionAccess(caseId, mode, allowedUserIds)
        if (updated) {
            clinicalCases.value.find { it.id == caseId }?.let { refreshedCase ->
                _uiState.update { state ->
                    state.copy(
                        selectedCase = if (state.selectedCase?.id == caseId) refreshedCase else state.selectedCase,
                        statusMessage = if (mode == DiscussionAccessMode.OPEN) {
                            "Case discussion is now open to verified colleagues."
                        } else {
                            "Case discussion restricted to owner and approved collaborators."
                        }
                    )
                }
            }
        } else {
            _uiState.update {
                it.copy(statusMessage = "Only the case owner can change discussion access settings.")
            }
        }
    }

    fun closeChat() {
        _uiState.update {
            it.copy(
                selectedChat = null,
                replyingToMessage = null,
                editingMessage = null,
                reportMessageTarget = null,
                messageActionTarget = null,
                activeConversationSearchQuery = ""
            )
        }
    }

    fun setChatListOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isChatListOpen = isOpen) }
    }

    fun setNotificationsOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isNotificationsOpen = isOpen) }
    }

    fun setAiAssistantOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isAiAssistantOpen = isOpen) }
    }

    fun setCalculatorsOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isCalculatorsOpen = isOpen) }
    }

    fun setMentorshipOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isMentorshipOpen = isOpen) }
    }

    fun setCaseOfTheWeekOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isCaseOfTheWeekOpen = isOpen) }
    }

    fun setVerificationRequestOpen(isOpen: Boolean) {
        if (!isOpen) {
            _verificationPipelineState.update { it.copy(blockingError = null, aiServiceError = null) }
        }
        _uiState.update { it.copy(isVerificationRequestOpen = isOpen) }
    }

    fun setOwnerDashboardOpen(isOpen: Boolean) {
        if (isOpen) {
            val actor = currentUser.value
            if (!RolePermissionMatrix.canAccessAdminDashboard(actor)) {
                _uiState.update { it.copy(statusMessage = "Access restricted to authorized Owner, Admin, or Moderator accounts.") }
                return
            }
            _uiState.update { it.copy(isOwnerDashboardOpen = true) }
            refreshAdminDashboard()
        } else {
            _uiState.update { it.copy(isOwnerDashboardOpen = false) }
        }
    }

    fun setCreatePostOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isCreatePostOpen = isOpen) }
    }

    fun setCreateCaseOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isCreateCaseOpen = isOpen) }
    }

    fun setCreateListingOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isCreateListingOpen = isOpen) }
    }

    fun setReportingPost(postId: String?) {
        _uiState.update { it.copy(reportingPostId = postId) }
    }

    fun setStatusMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    // Interactive Actions
    fun toggleLikePost(postId: String) {
        repository.toggleLikePost(postId)
        _uiState.value.selectedPostForDetails?.let { current ->
            if (current.id == postId) {
                val newLiked = !current.isLiked
                val newCount = if (newLiked) current.likesCount + 1 else (current.likesCount - 1).coerceAtLeast(0)
                _uiState.update { it.copy(selectedPostForDetails = current.copy(isLiked = newLiked, likesCount = newCount)) }
            }
        }
    }

    fun toggleSavePost(postId: String) {
        repository.toggleSavePost(postId)
        _uiState.value.selectedPostForDetails?.let { current ->
            if (current.id == postId) {
                val newSaved = !current.isSaved
                val newCount = if (newSaved) current.savesCount + 1 else (current.savesCount - 1).coerceAtLeast(0)
                _uiState.update { it.copy(selectedPostForDetails = current.copy(isSaved = newSaved, savesCount = newCount)) }
            }
        }
    }

    fun toggleFollowUser(userId: String) {
        repository.toggleFollowUser(userId)
        val isNowFollowing = repository.followingUserIds.value.contains(userId)
        val msg = if (isNowFollowing) "Following doctor's clinical updates" else "Unfollowed doctor"
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun votePoll(postId: String, optionId: String) = repository.votePoll(postId, optionId)
    fun votePollOption(postId: String, optionId: String) = repository.votePoll(postId, optionId)

    fun deletePost(postId: String) {
        repository.deletePost(postId)
        _uiState.update {
            it.copy(
                confirmDeletePostId = null,
                selectedPostForDetails = if (it.selectedPostForDetails?.id == postId) null else it.selectedPostForDetails,
                statusMessage = "Post deleted."
            )
        }
    }

    fun reportPost(postId: String, reason: ReportReason, details: String? = null) {
        repository.reportPost(postId, reason, details)
        _uiState.update {
            it.copy(
                reportDialogOpenForPost = null,
                reportingPostId = null,
                statusMessage = "Post reported for clinical & ethics review."
            )
        }
    }

    fun reportPost(postId: String, reason: String) {
        repository.reportPost(postId, reason)
        _uiState.update { it.copy(reportingPostId = null, statusMessage = "Post reported for clinical review.") }
    }

    fun blockUser(userId: String) {
        repository.blockUser(userId)
        _uiState.update {
            it.copy(
                confirmBlockUser = null,
                selectedPostForDetails = if (it.selectedPostForDetails?.author?.id == userId) null else it.selectedPostForDetails,
                statusMessage = "User blocked. You won't see their posts in your feed."
            )
        }
    }

    fun muteUser(userId: String) {
        repository.muteUser(userId)
        _uiState.update { it.copy(statusMessage = "User muted from your feed.") }
    }

    fun addCommentToPost(
        postId: String,
        text: String,
        parentCommentId: String? = null,
        references: List<Reference> = emptyList()
    ) {
        repository.addCommentToPost(postId, text, parentCommentId, references)
        _uiState.update { it.copy(replyingToComment = null) }
        // Update selected post detail view if open
        posts.value.find { it.id == postId }?.let { updated ->
            _uiState.update { it.copy(selectedPostForDetails = updated) }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        repository.deleteComment(postId, commentId)
        posts.value.find { it.id == postId }?.let { updated ->
            _uiState.update { it.copy(selectedPostForDetails = updated, statusMessage = "Comment deleted.") }
        }
    }

    fun toggleLikeComment(postId: String, commentId: String) {
        repository.toggleLikeComment(postId, commentId)
        posts.value.find { it.id == postId }?.let { updated ->
            _uiState.update { it.copy(selectedPostForDetails = updated) }
        }
    }

    fun saveDraftPost(
        title: String,
        content: String,
        category: String,
        postType: PostType,
        hashtags: List<String>,
        pollOptions: List<String>
    ) {
        val draft = DraftPost(
            title = title,
            content = content,
            category = category,
            postType = postType,
            hashtags = hashtags,
            pollOptions = pollOptions
        )
        repository.saveDraftPost(draft)
        _uiState.update { it.copy(statusMessage = "Draft saved locally.") }
    }

    fun clearDraftPost() {
        repository.clearDraftPost()
    }

    fun toggleLikeCase(caseId: String) {
        repository.toggleLikeCase(caseId)
        _uiState.value.selectedCase?.let { current ->
            if (current.id == caseId) {
                val newLiked = !current.isLiked
                val newCount = if (newLiked) current.likesCount + 1 else (current.likesCount - 1).coerceAtLeast(0)
                _uiState.update { it.copy(selectedCase = current.copy(isLiked = newLiked, likesCount = newCount)) }
            }
        }
    }

    fun toggleSaveCase(caseId: String) {
        repository.toggleSaveCase(caseId)
        _uiState.value.selectedCase?.let { current ->
            if (current.id == caseId) {
                val newSaved = !current.isSaved
                val newCount = if (newSaved) current.savesCount + 1 else (current.savesCount - 1).coerceAtLeast(0)
                _uiState.update { it.copy(selectedCase = current.copy(isSaved = newSaved, savesCount = newCount)) }
            }
        }
    }

    fun addCommentToCase(caseId: String, text: String, references: List<Reference> = emptyList()) {
        repository.addCommentToCase(caseId, text, references)
        clinicalCases.value.find { it.id == caseId }?.let { updated ->
            _uiState.update { it.copy(selectedCase = updated) }
        }
    }

    fun submitCaseOfTheWeekDiagnosis(differential: String, diagnosticPlan: String, treatment: String) {
        repository.submitDiagnosisToCaseOfTheWeek(differential, diagnosticPlan, treatment)
        _uiState.update { it.copy(statusMessage = "Differential submitted! +25 Reputation Points earned.") }
    }

    fun submitCaseOfTheWeekAnswer(differential: String, diagnosticPlan: String, treatment: String) =
        submitCaseOfTheWeekDiagnosis(differential, diagnosticPlan, treatment)

    fun submitVerificationRequest(
        type: VerificationType,
        fullNameOrEntity: String,
        licenseNumber: String,
        authority: String,
        year: String,
        notes: String
    ) {
        repository.submitVerificationRequest(type, fullNameOrEntity, licenseNumber, authority, year, notes)
        setVerificationRequestOpen(false)
        _uiState.update { it.copy(statusMessage = "Verification request submitted for credential review.") }
    }

    // Learning Hub Actions
    fun setLearningHubSubTab(tab: LearningHubSubTab) = selectLearningHubSubTab(tab)
    fun selectLearningHubSubTab(tab: LearningHubSubTab) {
        _uiState.update { it.copy(learningHubSubTab = tab) }
    }

    fun openTrainingDetails(training: Training) = openTrainingDetail(training)
    fun openTrainingDetail(training: Training) {
        _uiState.update { it.copy(selectedTrainingForDetail = training) }
    }

    fun closeTrainingDetails() = closeTrainingDetail()
    fun closeTrainingDetail() {
        _uiState.update { it.copy(selectedTrainingForDetail = null) }
    }

    fun openLearningCase(case: ClinicalLearningCase) = openInteractiveCase(case)
    fun openInteractiveCase(case: ClinicalLearningCase) {
        repository.startClinicalLearningCase(case.id)
        _uiState.update { it.copy(selectedInteractiveCase = case) }
    }

    fun closeInteractiveCase() {
        _uiState.update { it.copy(selectedInteractiveCase = null) }
    }

    fun openKnowledgeArticle(article: KnowledgeArticle) {
        _uiState.update { it.copy(selectedKnowledgeArticle = article) }
    }

    fun closeKnowledgeArticle() {
        _uiState.update { it.copy(selectedKnowledgeArticle = null) }
    }

    fun openMentorDetails(mentor: MentorProfile) = openMentorDetail(mentor)
    fun openMentorDetail(mentor: MentorProfile) {
        _uiState.update { it.copy(selectedMentorForDetail = mentor) }
    }

    fun closeMentorDetails() = closeMentorDetail()
    fun closeMentorDetail() {
        _uiState.update { it.copy(selectedMentorForDetail = null) }
    }

    fun openCertificateViewer(certificate: CmeCertificate) {
        _uiState.update { it.copy(selectedCertificateForViewer = certificate) }
    }

    fun closeCertificateViewer() {
        _uiState.update { it.copy(selectedCertificateForViewer = null) }
    }

    fun setKnowledgeCategory(category: KnowledgeCategory?) = setKnowledgeCategoryFilter(category)
    fun submitLearningCaseAnswer(caseId: String, stepId: String, selectedOptionId: String) = submitLearningCaseStepAnswer(caseId, stepId, selectedOptionId)
    fun progressLearningCaseNextStep(caseId: String) = moveToNextLearningCaseStep(caseId)

    fun setTrainingCategory(category: TrainingCategory) {
        _uiState.update { it.copy(selectedTrainingCategory = category) }
    }

    fun setTrainingTypeFilter(type: TrainingType?) {
        _uiState.update { it.copy(selectedTrainingTypeFilter = type) }
    }

    fun setTrainingDifficultyFilter(diff: TrainingDifficulty?) {
        _uiState.update { it.copy(selectedTrainingDifficultyFilter = diff) }
    }

    fun toggleEnrolledTrainingsFilter() {
        _uiState.update { it.copy(isEnrolledTrainingsFilterActive = !it.isEnrolledTrainingsFilterActive) }
    }

    fun setKnowledgeCategoryFilter(category: KnowledgeCategory?) {
        _uiState.update { it.copy(selectedKnowledgeCategoryFilter = category) }
    }

    fun setKnowledgeSearchQuery(query: String) {
        _uiState.update { it.copy(knowledgeSearchQuery = query) }
    }

    fun setKnowledgePeerReviewedOnly(enabled: Boolean) {
        _uiState.update { it.copy(knowledgePeerReviewedOnly = enabled) }
    }

    fun setKnowledgeBookmarkedOnly(enabled: Boolean) {
        _uiState.update { it.copy(knowledgeBookmarkedOnly = enabled) }
    }

    fun enrollInTraining(trainingId: String): Boolean {
        val success = repository.enrollInTraining(trainingId)
        val msg = if (success) "Seat reserved! Training added to your enrolled workshops." else "Could not reserve seat. Training may be full."
        _uiState.update { it.copy(statusMessage = msg) }
        return success
    }

    fun cancelTrainingEnrollment(trainingId: String): Boolean {
        val success = repository.cancelTrainingEnrollment(trainingId)
        if (success) {
            _uiState.update { it.copy(statusMessage = "Enrollment cancelled.") }
        }
        return success
    }

    fun completeTraining(trainingId: String): CmeCertificate? {
        if (repository.isProductionMode) {
            completeTrainingSecure(trainingId)
            return null
        }
        val cert = repository.completeTraining(trainingId)
        if (cert != null) {
            _uiState.update {
                it.copy(
                    selectedCertificateForViewer = cert,
                    statusMessage = "Training completed! +${cert.cpdPoints} CPD points awarded."
                )
            }
        }
        return cert
    }

    fun completeTrainingSecure(
        trainingId: String,
        onSuccess: (CmeCertificate) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            when (val result = repository.completeTrainingSecure(trainingId)) {
                is com.example.data.backend.BackendResult.Success -> {
                    val cert = result.data
                    _uiState.update {
                        it.copy(
                            selectedCertificateForViewer = cert,
                            statusMessage = "Training completed! +${cert.cpdPoints} CPD points awarded."
                        )
                    }
                    onSuccess(cert)
                }
                is com.example.data.backend.BackendResult.Error -> {
                    val friendly = result.error.userFriendlyMessage()
                    _uiState.update {
                        it.copy(statusMessage = "Completion failed: $friendly")
                    }
                    onError(friendly)
                }
                is com.example.data.backend.BackendResult.Loading -> {}
            }
        }
    }

    fun toggleBookTraining(trainingId: String) {
        val isAlreadyEnrolled = repository.enrolledTrainingIds.value.contains(trainingId)
        if (isAlreadyEnrolled) {
            repository.cancelTrainingEnrollment(trainingId)
            _uiState.update { it.copy(statusMessage = "Enrollment cancelled.") }
        } else if (repository.isProductionMode) {
            enrollInTrainingSecure(trainingId)
        } else {
            repository.toggleBookTraining(trainingId)
            val isNowEnrolled = repository.enrolledTrainingIds.value.contains(trainingId)
            val msg = if (isNowEnrolled) "Seat reserved! Added to My Enrolled Trainings." else "Could not reserve seat."
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun toggleSaveTraining(trainingId: String) {
        repository.toggleSaveTraining(trainingId)
        val isSaved = repository.savedTrainingIds.value.contains(trainingId)
        val msg = if (isSaved) "Training saved to your bookmarks." else "Training removed from bookmarks."
        _uiState.update { it.copy(statusMessage = msg) }
    }

    // Mentorship Actions
    fun openRequestMentorshipDialog(mentor: MentorProfile) {
        _uiState.update { it.copy(isRequestMentorshipDialogOpen = true, requestMentorshipTargetMentor = mentor) }
    }

    fun closeRequestMentorshipDialog() {
        _uiState.update { it.copy(isRequestMentorshipDialogOpen = false, requestMentorshipTargetMentor = null) }
    }

    fun sendMentorshipRequest(mentorId: String, topicArea: MentorshipArea, message: String): MentorshipRequest {
        val req = repository.sendMentorshipRequest(mentorId, topicArea, message)
        closeRequestMentorshipDialog()
        _uiState.update { it.copy(statusMessage = "Mentorship application submitted to specialist!") }
        return req
    }

    fun requestMentorship(mentorId: String, topicArea: MentorshipArea, message: String) =
        sendMentorshipRequest(mentorId, topicArea, message)

    fun acceptMentorshipRequest(requestId: String): MentorshipRequest? {
        val accepted = repository.acceptMentorshipRequest(requestId)
        if (accepted != null) {
            _uiState.update { it.copy(statusMessage = "Mentorship request accepted! Chat session initiated.") }
        }
        return accepted
    }

    fun rejectMentorshipRequest(requestId: String): Boolean {
        val rejected = repository.rejectMentorshipRequest(requestId)
        if (rejected) {
            _uiState.update { it.copy(statusMessage = "Mentorship request declined.") }
        }
        return rejected
    }

    fun cancelMentorshipRequest(requestId: String): Boolean {
        val cancelled = repository.cancelMentorshipRequest(requestId)
        if (cancelled) {
            _uiState.update { it.copy(statusMessage = "Mentorship request cancelled.") }
        }
        return cancelled
    }

    fun completeMentorshipSession(requestId: String): Boolean {
        val success = repository.completeMentorshipSession(requestId)
        if (success) {
            _uiState.update { it.copy(statusMessage = "Mentorship session completed! +4 CPD credits awarded.") }
        }
        return success
    }

    // Interactive Clinical Learning Cases
    fun startLearningCase(caseId: String): LearningCaseProgress =
        repository.startClinicalLearningCase(caseId)

    fun submitLearningCaseStepAnswer(
        caseId: String,
        stepId: String,
        selectedOptionId: String
    ): Pair<Boolean, LearningCaseProgress> {
        return repository.submitLearningCaseAnswer(caseId, stepId, selectedOptionId)
    }

    fun moveToNextLearningCaseStep(caseId: String): LearningCaseProgress {
        return repository.moveToNextLearningCaseStep(caseId)
    }

    fun completeLearningCase(caseId: String): Pair<Int, CmeCertificate?> {
        if (repository.isProductionMode) {
            viewModelScope.launch {
                val (score, backendResult) = repository.completeClinicalLearningCaseSecure(caseId)
                when (backendResult) {
                    is com.example.data.backend.BackendResult.Success -> {
                        val cert = backendResult.data
                        if (cert != null) {
                            _uiState.update {
                                it.copy(
                                    selectedCertificateForViewer = cert,
                                    statusMessage = "Case completed with $score% score! +${cert.cpdPoints} CPD credits awarded."
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(statusMessage = "Case completed with $score% score.")
                            }
                        }
                    }
                    is com.example.data.backend.BackendResult.Error -> {
                        _uiState.update {
                            it.copy(statusMessage = "Case completed ($score%), CME credit error: ${backendResult.error.userFriendlyMessage()}")
                        }
                    }
                    is com.example.data.backend.BackendResult.Loading -> {}
                }
            }
            return Pair(0, null)
        }

        val res = repository.completeClinicalLearningCase(caseId)
        val cert = res.second
        if (cert != null) {
            _uiState.update {
                it.copy(
                    selectedCertificateForViewer = cert,
                    statusMessage = "Case completed with ${res.first}% score! +${cert.cpdPoints} CPD credits awarded."
                )
            }
        } else {
            _uiState.update {
                it.copy(statusMessage = "Case completed with ${res.first}% score.")
            }
        }
        return res
    }

    fun resetLearningCase(caseId: String) {
        repository.resetClinicalLearningCase(caseId)
        _uiState.update { it.copy(statusMessage = "Case progress reset.") }
    }

    // Veterinary Knowledge Library Actions
    fun toggleBookmarkKnowledgeArticle(articleId: String) {
        repository.toggleBookmarkKnowledgeArticle(articleId)
        val isBookmarked = repository.bookmarkedKnowledgeArticleIds.value.contains(articleId)
        val msg = if (isBookmarked) "Article bookmarked." else "Bookmark removed."
        _uiState.update { it.copy(statusMessage = msg) }
    }


    fun setMarketplaceTab(tab: MarketplaceTab) {
        _uiState.update { it.copy(marketplaceTab = tab) }
    }

    fun setMarketplaceCategory(category: MarketplaceCategory) {
        _uiState.update { it.copy(selectedMarketplaceCategory = category) }
    }

    fun setMarketplaceConditionFilter(condition: EquipmentCondition?) {
        _uiState.update { it.copy(selectedMarketplaceCondition = condition) }
    }

    fun setMarketplaceSort(sortOption: MarketplaceSortOption) {
        _uiState.update { it.copy(selectedMarketplaceSort = sortOption) }
    }

    fun setMarketplaceSellerTypeFilter(sellerType: SellerType?) {
        _uiState.update { it.copy(selectedSellerTypeFilter = sellerType) }
    }

    fun setMarketplacePriceRange(min: Double?, max: Double?) {
        _uiState.update { it.copy(marketplaceMinPrice = min, marketplaceMaxPrice = max) }
    }

    fun setMarketplaceFilterSheetOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isMarketplaceFilterSheetOpen = isOpen) }
    }

    fun resetMarketplaceFilters() {
        _uiState.update {
            it.copy(
                selectedMarketplaceCategory = MarketplaceCategory.ALL,
                selectedMarketplaceCondition = null,
                selectedMarketplaceSort = MarketplaceSortOption.NEWEST,
                selectedSellerTypeFilter = null,
                marketplaceMinPrice = null,
                marketplaceMaxPrice = null
            )
        }
    }

    fun openListingDetails(listing: MarketplaceListing) {
        repository.recordMarketplaceListingView(listing.id)
        _uiState.update { it.copy(selectedListingForDetail = listing) }
    }

    fun closeListingDetails() {
        _uiState.update { it.copy(selectedListingForDetail = null) }
    }

    fun openInquirySheet(listing: MarketplaceListing) {
        _uiState.update { it.copy(inquiryListingTarget = listing) }
    }

    fun closeInquirySheet() {
        _uiState.update { it.copy(inquiryListingTarget = null) }
    }

    fun sendMarketplaceInquiry(
        listingId: String,
        message: String,
        offeredPrice: Double? = null,
        buyerPhone: String? = null,
        buyerEmail: String? = null
    ) {
        val listing = marketplaceListings.value.find { it.id == listingId }
        val title = listing?.title ?: "Equipment Listing"
        val sellerId = listing?.sellerId ?: ""
        repository.sendMarketplaceInquiry(
            listingId = listingId,
            listingTitle = title,
            sellerId = sellerId,
            message = message,
            offeredPrice = offeredPrice,
            buyerPhone = buyerPhone,
            buyerEmail = buyerEmail
        )
        closeInquirySheet()
        _uiState.update { it.copy(statusMessage = "Inquiry sent to seller! Check Chats for follow-up.") }
    }

    fun openReportListingDialog(listing: MarketplaceListing) {
        _uiState.update { it.copy(reportListingTarget = listing) }
    }

    fun closeReportListingDialog() {
        _uiState.update { it.copy(reportListingTarget = null) }
    }

    fun reportMarketplaceListing(
        listingId: String,
        reason: MarketplaceReportReason,
        details: String
    ) {
        repository.reportMarketplaceListing(listingId, reason, details)
        closeReportListingDialog()
        _uiState.update { it.copy(statusMessage = "Listing reported to trust & safety committee for review.") }
    }

    fun promptDeleteListing(listingId: String) {
        _uiState.update { it.copy(confirmDeleteListingId = listingId) }
    }

    fun dismissDeleteListingPrompt() {
        _uiState.update { it.copy(confirmDeleteListingId = null) }
    }

    fun deleteListing(listingId: String) {
        repository.deleteMarketplaceListing(listingId)
        dismissDeleteListingPrompt()
        if (_uiState.value.selectedListingForDetail?.id == listingId) {
            closeListingDetails()
        }
        _uiState.update { it.copy(statusMessage = "Equipment listing removed.") }
    }

    fun updateListingStatus(listingId: String, status: ListingStatus) {
        repository.setMarketplaceListingStatus(listingId, status)
        _uiState.update { it.copy(statusMessage = "Listing status updated to ${status.displayName}.") }
    }

    fun openEditListing(listing: MarketplaceListing) {
        _uiState.update { it.copy(editListingTarget = listing) }
    }

    fun closeEditListing() {
        _uiState.update { it.copy(editListingTarget = null) }
    }

    fun updateListing(listing: MarketplaceListing) {
        repository.updateMarketplaceListing(listing)
        closeEditListing()
        if (_uiState.value.selectedListingForDetail?.id == listing.id) {
            _uiState.update { it.copy(selectedListingForDetail = listing) }
        }
        _uiState.update { it.copy(statusMessage = "Listing updated successfully.") }
    }

    fun toggleSaveListing(listingId: String) = repository.toggleSaveListing(listingId)

    fun createMarketplaceListing(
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
        repository.addMarketplaceListing(
            title = title,
            description = description,
            price = price,
            condition = condition,
            category = category,
            location = location,
            brand = brand,
            model = model,
            manufacturingYear = manufacturingYear,
            isNegotiable = isNegotiable,
            isPriceOnRequest = isPriceOnRequest,
            sellerType = sellerType,
            brandModel = brandModel,
            contactPreference = contactPreference
        )
        setCreateListingOpen(false)
    }

    fun createPost(
        title: String,
        content: String,
        hashtags: List<String>,
        category: String,
        postType: PostType = PostType.TEXT,
        pollOptions: List<String> = emptyList(),
        references: List<Reference> = emptyList()
    ) {
        repository.addPost(title, content, hashtags, category, postType, pollOptions, references)
        setCreatePostOpen(false)
    }

    fun createClinicalCase(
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
        repository.addClinicalCase(
            title, species, breed, age, sex,
            chiefComplaint, medicalHistory, clinicalSigns,
            physicalExam, labResults, differentialDiagnosis,
            treatmentApproach, discussionQuestion, hashtags,
            weight, imagingFindings, finalDiagnosis, outcome, timeline, references
        )
        setCreateCaseOpen(false)
    }

    fun sendChatMessage(
        chatId: String,
        text: String,
        replyToMessageId: String? = null,
        type: MessageType = MessageType.TEXT,
        mediaReferences: List<String> = emptyList()
    ) {
        repository.sendChatMessage(chatId, text, replyToMessageId, type, mediaReferences)
        val refreshed = repository.getConversation(chatId)
        _uiState.update {
            it.copy(
                selectedChat = refreshed ?: it.selectedChat,
                replyingToMessage = null
            )
        }
    }

    fun replyToChatMessage(chatId: String, replyToId: String, text: String) {
        repository.replyToChatMessage(chatId, replyToId, text)
        val refreshed = repository.getConversation(chatId)
        _uiState.update {
            it.copy(
                selectedChat = refreshed ?: it.selectedChat,
                replyingToMessage = null
            )
        }
    }

    fun editChatMessage(chatId: String, messageId: String, newContent: String) {
        val success = repository.editChatMessage(chatId, messageId, newContent)
        if (success) {
            val refreshed = repository.getConversation(chatId)
            _uiState.update {
                it.copy(
                    selectedChat = refreshed ?: it.selectedChat,
                    editingMessage = null,
                    statusMessage = "Message updated"
                )
            }
        }
    }

    fun deleteChatMessage(chatId: String, messageId: String) {
        val success = repository.deleteChatMessage(chatId, messageId)
        if (success) {
            val refreshed = repository.getConversation(chatId)
            _uiState.update {
                it.copy(
                    selectedChat = refreshed ?: it.selectedChat,
                    messageActionTarget = null,
                    statusMessage = "Message deleted"
                )
            }
        }
    }

    fun archiveConversation(chatId: String) {
        repository.archiveConversation(chatId)
        val refreshed = repository.getConversation(chatId)
        _uiState.update {
            it.copy(
                selectedChat = refreshed ?: it.selectedChat,
                statusMessage = "Conversation archived"
            )
        }
    }

    fun unarchiveConversation(chatId: String) {
        repository.unarchiveConversation(chatId)
        val refreshed = repository.getConversation(chatId)
        _uiState.update {
            it.copy(
                selectedChat = refreshed ?: it.selectedChat,
                statusMessage = "Conversation unarchived"
            )
        }
    }

    fun muteConversation(chatId: String) {
        repository.muteConversation(chatId)
        val refreshed = repository.getConversation(chatId)
        _uiState.update {
            it.copy(
                selectedChat = refreshed ?: it.selectedChat,
                statusMessage = "Conversation muted"
            )
        }
    }

    fun unmuteConversation(chatId: String) {
        repository.unmuteConversation(chatId)
        val refreshed = repository.getConversation(chatId)
        _uiState.update {
            it.copy(
                selectedChat = refreshed ?: it.selectedChat,
                statusMessage = "Notifications unmuted"
            )
        }
    }

    fun saveChatDraft(chatId: String, draft: String) {
        repository.saveChatDraft(chatId, draft)
    }

    fun clearChatDraft(chatId: String) {
        repository.clearChatDraft(chatId)
    }

    fun reportChatMessage(messageId: String, conversationId: String, reason: MessageReportReason, details: String) {
        repository.reportChatMessage(messageId, conversationId, reason, details)
        _uiState.update {
            it.copy(
                reportMessageTarget = null,
                messageActionTarget = null,
                statusMessage = "Message reported for clinical and safety review."
            )
        }
    }

    fun markNotificationRead(id: String) = repository.markNotificationRead(id)
    fun markAllNotificationsRead() = repository.markAllNotificationsRead()

    // Emergency Case Actions
    fun setEmergencyTab(tab: EmergencyTab) {
        _uiState.update { it.copy(selectedEmergencyTab = tab) }
    }

    fun setEmergencyCategoryFilter(category: EmergencyCategory?) {
        _uiState.update { it.copy(selectedEmergencyCategoryFilter = category) }
    }

    fun setEmergencySpeciesFilter(species: Species?) {
        _uiState.update { it.copy(selectedEmergencySpeciesFilter = species) }
    }

    fun setEmergencySort(sort: EmergencySortOption) {
        _uiState.update { it.copy(selectedEmergencySort = sort) }
    }

    fun setEmergencySearchQuery(query: String) {
        _uiState.update { it.copy(emergencySearchQuery = query) }
    }

    fun openEmergencyHub() {
        _uiState.update { it.copy(isEmergencyHubOpen = true) }
    }

    fun closeEmergencyHub() {
        _uiState.update { it.copy(isEmergencyHubOpen = false) }
    }

    fun openEmergencyCaseDetail(case: EmergencyCase) {
        repository.observeEmergencyResponses(case.id)
        repository.recordEmergencyCaseView(case.id)
        _uiState.update { it.copy(selectedEmergencyCaseForDetail = case) }
    }

    fun closeEmergencyCaseDetail() {
        _uiState.update { it.copy(selectedEmergencyCaseForDetail = null) }
    }

    fun setCreateEmergencyCaseOpen(open: Boolean) {
        _uiState.update { it.copy(isCreateEmergencyCaseOpen = open) }
    }

    fun createEmergencyCase(
        species: Species,
        priority: EmergencyPriority,
        category: EmergencyCategory,
        chiefEmergency: String,
        briefHistory: String,
        helpRequested: String,
        clinicalSigns: String = "",
        breed: String? = null,
        age: String? = null,
        weight: String? = null,
        sex: String? = null,
        currentMedications: String? = null,
        allergies: String? = null,
        temperature: String? = null,
        heartRate: String? = null,
        respiratoryRate: String? = null,
        mucousMembranes: String? = null,
        hydrationStatus: String? = null,
        currentActions: String? = null,
        diagnosticSummary: String? = null,
        media: List<String> = emptyList(),
        redFlags: List<EmergencyRedFlag> = emptyList()
    ) {
        val user = currentUser.value
        val newCase = EmergencyCase(
            id = "emg_${java.util.UUID.randomUUID().toString().take(8)}",
            authorId = user.id,
            authorName = user.name,
            authorProfessionalTitle = user.title,
            authorVerificationStatus = user.verificationStatus,
            authorAvatarInitials = user.avatarInitials,
            authorLocation = user.location,
            createdAt = "Just now",
            updatedAt = "Just now",
            status = EmergencyStatus.ACTIVE,
            priority = priority,
            species = species,
            breed = breed?.takeIf { it.isNotBlank() },
            age = age?.takeIf { it.isNotBlank() },
            weight = weight?.takeIf { it.isNotBlank() },
            sex = sex?.takeIf { it.isNotBlank() },
            chiefEmergency = chiefEmergency.trim(),
            emergencyCategory = category,
            briefHistory = briefHistory.trim(),
            clinicalSigns = clinicalSigns.trim(),
            currentMedications = currentMedications?.takeIf { it.isNotBlank() },
            allergies = allergies?.takeIf { it.isNotBlank() },
            temperature = temperature?.takeIf { it.isNotBlank() },
            heartRate = heartRate?.takeIf { it.isNotBlank() },
            respiratoryRate = respiratoryRate?.takeIf { it.isNotBlank() },
            mucousMembranes = mucousMembranes?.takeIf { it.isNotBlank() },
            hydrationStatus = hydrationStatus?.takeIf { it.isNotBlank() },
            currentActions = currentActions?.takeIf { it.isNotBlank() },
            diagnosticSummary = diagnosticSummary?.takeIf { it.isNotBlank() },
            media = media,
            helpRequested = helpRequested.trim(),
            redFlags = redFlags,
            responsesCount = 0,
            viewsCount = 1,
            savesCount = 0,
            isSaved = false,
            responses = emptyList()
        )
        repository.createEmergencyCase(newCase)
        val created = repository.getEmergencyCase(newCase.id) ?: newCase
        setCreateEmergencyCaseOpen(false)
        openEmergencyCaseDetail(created)
    }

    fun escalateEmergencyCase(caseId: String, reason: String) {
        val success = repository.escalateEmergencyCase(caseId, reason, currentUser.value.name)
        if (success) {
            val updated = repository.getEmergencyCase(caseId)
            _uiState.update { state ->
                state.copy(
                    selectedEmergencyCaseForDetail = updated ?: state.selectedEmergencyCaseForDetail,
                    statusMessage = "Case escalated for urgent specialist intervention"
                )
            }
        }
    }

    fun resolveEmergencyCase(caseId: String, outcome: String) {
        val success = repository.resolveEmergencyCase(caseId, outcome, currentUser.value.name)
        if (success) {
            val updated = repository.getEmergencyCase(caseId)
            _uiState.update { state ->
                state.copy(
                    selectedEmergencyCaseForDetail = updated ?: state.selectedEmergencyCaseForDetail,
                    statusMessage = "Emergency case marked resolved"
                )
            }
        }
    }

    fun updateEmergencyStatus(caseId: String, status: EmergencyStatus) {
        val success = repository.updateEmergencyStatus(caseId, status, currentUser.value.id)
        if (success) {
            val updated = repository.getEmergencyCase(caseId)
            _uiState.update { state ->
                state.copy(
                    selectedEmergencyCaseForDetail = updated ?: state.selectedEmergencyCaseForDetail,
                    statusMessage = "Case status updated to ${status.displayName}"
                )
            }
        }
    }

    fun deleteEmergencyCase(caseId: String) {
        repository.deleteEmergencyCase(caseId)
        _uiState.update { state ->
            val updatedDetail = if (state.selectedEmergencyCaseForDetail?.id == caseId) null else state.selectedEmergencyCaseForDetail
            state.copy(
                selectedEmergencyCaseForDetail = updatedDetail,
                confirmDeleteEmergencyCaseId = null,
                statusMessage = "Emergency case removed"
            )
        }
    }

    fun promptDeleteEmergencyCase(caseId: String?) {
        _uiState.update { it.copy(confirmDeleteEmergencyCaseId = caseId) }
    }

    fun toggleSaveEmergencyCase(caseId: String) {
        repository.toggleSaveEmergencyCase(caseId)
        _uiState.update { state ->
            val detail = state.selectedEmergencyCaseForDetail
            if (detail?.id == caseId) {
                val newSaved = !detail.isSaved
                val newSavesCount = if (newSaved) detail.savesCount + 1 else (detail.savesCount - 1).coerceAtLeast(0)
                state.copy(selectedEmergencyCaseForDetail = detail.copy(isSaved = newSaved, savesCount = newSavesCount))
            } else state
        }
    }

    fun addEmergencyResponse(caseId: String, content: String, type: EmergencyResponseType) {
        val user = currentUser.value
        val response = EmergencyResponse(
            id = "resp_${java.util.UUID.randomUUID().toString().take(8)}",
            caseId = caseId,
            authorId = user.id,
            authorName = user.name,
            authorProfessionalTitle = user.title,
            authorVerificationStatus = user.verificationStatus,
            authorSpecialties = listOf(user.specialty),
            authorAvatarInitials = user.avatarInitials,
            createdAt = "Just now",
            responseType = type,
            content = content.trim(),
            helpfulVotes = 0,
            isMarkedHelpful = false,
            isVotedHelpfulByMe = false
        )
        repository.addEmergencyResponse(caseId, response)
        _uiState.update { state ->
            val detail = state.selectedEmergencyCaseForDetail
            if (detail?.id == caseId) {
                val updatedResponses = listOf(response) + detail.responses
                state.copy(
                    selectedEmergencyCaseForDetail = detail.copy(
                        responses = updatedResponses,
                        responsesCount = updatedResponses.size,
                        updatedAt = "Just now"
                    ),
                    statusMessage = "Emergency response published"
                )
            } else state
        }
    }

    fun toggleHelpfulEmergencyResponse(caseId: String, responseId: String) {
        repository.toggleHelpfulEmergencyResponse(caseId, responseId, currentUser.value.id)
        _uiState.update { state ->
            val detail = state.selectedEmergencyCaseForDetail
            if (detail?.id == caseId) {
                val updatedResponses = detail.responses.map { resp ->
                    if (resp.id == responseId) {
                        val newMarked = !resp.isMarkedHelpful
                        val newVotes = if (newMarked && !resp.isMarkedHelpful) resp.helpfulVotes + 1 else resp.helpfulVotes
                        resp.copy(isMarkedHelpful = newMarked, helpfulVotes = newVotes)
                    } else resp.copy(isMarkedHelpful = false)
                }
                state.copy(
                    selectedEmergencyCaseForDetail = detail.copy(
                        responses = updatedResponses.sortedWith(
                            compareByDescending<EmergencyResponse> { it.isMarkedHelpful }
                                .thenByDescending { it.authorVerificationStatus == VerificationStatus.VERIFIED }
                                .thenByDescending { it.responseType.priorityRank }
                                .thenByDescending { it.helpfulVotes }
                        )
                    )
                )
            } else state
        }
    }

    fun toggleVoteHelpfulEmergencyResponse(caseId: String, responseId: String) {
        repository.toggleVoteHelpfulEmergencyResponse(caseId, responseId)
        _uiState.update { state ->
            val detail = state.selectedEmergencyCaseForDetail
            if (detail?.id == caseId) {
                val updatedResponses = detail.responses.map { resp ->
                    if (resp.id == responseId) {
                        val isVoted = resp.isVotedHelpfulByMe
                        val newVotes = if (isVoted) (resp.helpfulVotes - 1).coerceAtLeast(0) else resp.helpfulVotes + 1
                        resp.copy(isVotedHelpfulByMe = !isVoted, helpfulVotes = newVotes)
                    } else resp
                }
                state.copy(
                    selectedEmergencyCaseForDetail = detail.copy(
                        responses = updatedResponses.sortedWith(
                            compareByDescending<EmergencyResponse> { it.isMarkedHelpful }
                                .thenByDescending { it.authorVerificationStatus == VerificationStatus.VERIFIED }
                                .thenByDescending { it.responseType.priorityRank }
                                .thenByDescending { it.helpfulVotes }
                        )
                    )
                )
            } else state
        }
    }

    fun openReportEmergencyCaseDialog(case: EmergencyCase) {
        _uiState.update { it.copy(reportEmergencyCaseTarget = case) }
    }

    fun closeReportEmergencyCaseDialog() {
        _uiState.update { it.copy(reportEmergencyCaseTarget = null) }
    }

    fun reportEmergencyCase(caseId: String, reason: EmergencyReportReason, details: String?) {
        repository.reportEmergencyCase(caseId, reason, details)
        _uiState.update { state ->
            val detail = state.selectedEmergencyCaseForDetail
            val updatedDetail = if (detail?.id == caseId) detail.copy(isReported = true) else detail
            state.copy(
                reportEmergencyCaseTarget = null,
                selectedEmergencyCaseForDetail = updatedDetail,
                statusMessage = "Report submitted to VETO Clinical Moderation"
            )
        }
    }

    fun blockEmergencyAuthor(authorId: String) {
        repository.blockEmergencyAuthor(authorId)
        _uiState.update { state ->
            val detail = state.selectedEmergencyCaseForDetail
            val updatedDetail = if (detail?.authorId == authorId) null else detail
            state.copy(
                selectedEmergencyCaseForDetail = updatedDetail,
                confirmBlockUser = null,
                statusMessage = "Practitioner blocked"
            )
        }
    }

    fun saveEmergencyDraft(draft: DraftEmergencyCase) {
        repository.saveEmergencyDraft(draft)
        _uiState.update { it.copy(statusMessage = "Emergency draft saved locally") }
    }

    fun clearEmergencyDraft() {
        repository.clearEmergencyDraft()
    }

    // Phase 5A: Backend Foundation Actions
    fun syncData() {
        viewModelScope.launch {
            repository.syncBackend()
        }
    }

    fun retrySync() {
        viewModelScope.launch {
            repository.retryBackendSync()
        }
    }

    fun setNetworkOnline(isOnline: Boolean) {
        repository.setNetworkConnectivity(isOnline)
    }

    fun logAuditEvent(
        eventType: com.example.core.audit.AuditEventType,
        targetEntityId: String? = null,
        contextId: String? = null,
        metadata: Map<String, String> = emptyMap()
    ) {
        repository.logAuditEvent(eventType, targetEntityId, contextId, metadata)
    }

    // Phase 5B.3: Veterinary Location System Actions
    fun setClinicDirectoryOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isClinicDirectoryOpen = isOpen) }
    }

    fun setVeterinaryMapOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isVeterinaryMapOpen = isOpen) }
    }

    fun toggleMapMode() {
        _uiState.update { it.copy(isMapMode = !it.isMapMode) }
    }

    fun setClinicSearchQuery(query: String) {
        _uiState.update { it.copy(clinicSearchQuery = query) }
    }

    fun selectGovernorate(govId: String?) {
        _uiState.update {
            it.copy(
                selectedGovernorateId = govId,
                selectedCityId = null,
                selectedDistrictId = null
            )
        }
    }

    fun selectCity(cityId: String?) {
        _uiState.update {
            it.copy(
                selectedCityId = cityId,
                selectedDistrictId = null
            )
        }
    }

    fun selectDistrict(districtId: String?) {
        _uiState.update { it.copy(selectedDistrictId = districtId) }
    }

    fun setFacilityTypeFilter(type: VeterinaryFacilityType?) {
        _uiState.update { it.copy(selectedFacilityTypeFilter = type) }
    }

    fun setClinicSpeciesFilter(species: Species?) {
        _uiState.update { it.copy(selectedClinicSpeciesFilter = species) }
    }

    fun setEmergencyClinicsOnly(only: Boolean) {
        _uiState.update { it.copy(isEmergencyClinicsOnlyFilter = only) }
    }

    fun setVerifiedClinicsOnly(only: Boolean) {
        _uiState.update { it.copy(isVerifiedClinicsOnlyFilter = only) }
    }

    fun setNearbyRadiusKm(radiusKm: Double?) {
        _uiState.update { it.copy(selectedNearbyRadiusKm = radiusKm) }
    }

    fun updateUserLocation(lat: Double?, lon: Double?) {
        _uiState.update {
            it.copy(
                userLatitude = lat,
                userLongitude = lon,
                isUserLocationEnabled = lat != null && lon != null
            )
        }
    }

    fun setSelectedClinicForDetail(clinic: Clinic?) {
        _uiState.update { it.copy(selectedClinicForDetail = clinic) }
    }

    fun clearAllClinicFilters() {
        _uiState.update {
            it.copy(
                clinicSearchQuery = "",
                selectedGovernorateId = null,
                selectedCityId = null,
                selectedDistrictId = null,
                selectedFacilityTypeFilter = null,
                selectedClinicSpeciesFilter = null,
                selectedClinicServiceFilter = null,
                isEmergencyClinicsOnlyFilter = false,
                isVerifiedClinicsOnlyFilter = false,
                selectedNearbyRadiusKm = null
            )
        }
    }

    fun openNearbyEmergencyClinics() {
        _uiState.update {
            it.copy(
                isClinicDirectoryOpen = true,
                isEmergencyClinicsOnlyFilter = true
            )
        }
    }

    // Phase 5B.4: Clinic Registration Actions
    fun setRegisterClinicOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isRegisterClinicOpen = isOpen) }
    }

    fun registerClinic(
        clinic: Clinic,
        onSuccess: (Clinic) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.registerClinic(clinic)
            when (result) {
                is com.example.data.backend.BackendResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isRegisterClinicOpen = false,
                            statusMessage = "Facility registered successfully: ${clinic.name}"
                        )
                    }
                    onSuccess(result.data)
                }
                is com.example.data.backend.BackendResult.Error -> {
                    _uiState.update {
                        it.copy(statusMessage = "Registration failed: ${result.error.message}")
                    }
                    onError(result.error.message)
                }
                is com.example.data.backend.BackendResult.Loading -> {
                    // No-op or loading state
                }
            }
        }
    }

    suspend fun registerClinicSync(clinic: Clinic): com.example.data.backend.BackendResult<Clinic> {
        val result = repository.registerClinic(clinic)
        if (result is com.example.data.backend.BackendResult.Success) {
            _uiState.update {
                it.copy(
                    isRegisterClinicOpen = false,
                    statusMessage = "Facility registered successfully: ${clinic.name}"
                )
            }
        }
        return result
    }

    // Phase 5B.5: Training Registration, Filtering & Secure Enrollment Actions
    fun setRegisterTrainingOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isRegisterTrainingOpen = isOpen) }
    }

    fun setTrainingSearchQuery(query: String) {
        _uiState.update { it.copy(trainingSearchQuery = query) }
    }

    fun setTrainingFormatFilter(format: TrainingFormat?) {
        _uiState.update { it.copy(selectedTrainingFormatFilter = format) }
    }

    fun setTrainingCategoryFilter(category: TrainingCategory) {
        _uiState.update { it.copy(selectedTrainingCategoryFilter = category) }
    }

    fun setTrainingSpecialtyFilter(specialty: String?) {
        _uiState.update { it.copy(selectedTrainingSpecialtyFilter = specialty) }
    }

    fun setTrainingGovernorateFilter(governorateId: String?) {
        _uiState.update {
            it.copy(
                selectedTrainingGovernorateFilter = governorateId,
                selectedTrainingCityFilter = null
            )
        }
    }

    fun setTrainingCityFilter(cityId: String?) {
        _uiState.update { it.copy(selectedTrainingCityFilter = cityId) }
    }

    fun setFreeTrainingsOnlyFilter(enabled: Boolean) {
        _uiState.update { it.copy(isFreeTrainingsOnlyFilter = enabled) }
    }

    fun setAvailableSeatsOnlyFilter(enabled: Boolean) {
        _uiState.update { it.copy(isAvailableSeatsOnlyFilter = enabled) }
    }

    fun setTrainingDistanceRadiusKm(radiusKm: Double?) {
        _uiState.update { it.copy(selectedTrainingDistanceRadiusKm = radiusKm) }
    }

    fun registerTraining(
        training: Training,
        onSuccess: (Training) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.registerTraining(training)
            when (result) {
                is com.example.data.backend.BackendResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isRegisterTrainingOpen = false,
                            statusMessage = "Training registered successfully: ${training.title}"
                        )
                    }
                    onSuccess(result.data)
                }
                is com.example.data.backend.BackendResult.Error -> {
                    _uiState.update {
                        it.copy(statusMessage = "Registration failed: ${result.error.message}")
                    }
                    onError(result.error.message)
                }
                is com.example.data.backend.BackendResult.Loading -> {}
            }
        }
    }

    suspend fun registerTrainingSync(training: Training): com.example.data.backend.BackendResult<Training> {
        val result = repository.registerTraining(training)
        if (result is com.example.data.backend.BackendResult.Success) {
            _uiState.update {
                it.copy(
                    isRegisterTrainingOpen = false,
                    statusMessage = "Training registered successfully: ${training.title}"
                )
            }
        }
        return result
    }

    fun enrollInTrainingSecure(
        trainingId: String,
        onSuccess: (TrainingEnrollment) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val user = repository.currentUser.value
            val result = repository.enrollInTrainingSecure(trainingId, user)
            when (result) {
                is com.example.data.backend.BackendResult.Success -> {
                    _uiState.update {
                        it.copy(statusMessage = "Enrolled successfully in training session!")
                    }
                    onSuccess(result.data)
                }
                is com.example.data.backend.BackendResult.Error -> {
                    val friendlyMsg = result.error.userFriendlyMessage()
                    _uiState.update {
                        it.copy(statusMessage = "Enrollment failed: $friendlyMsg")
                    }
                    onError(friendlyMsg)
                }
                is com.example.data.backend.BackendResult.Loading -> {}
            }
        }
    }

    suspend fun enrollInTrainingSecureSync(trainingId: String): com.example.data.backend.BackendResult<TrainingEnrollment> {
        val user = repository.currentUser.value
        return repository.enrollInTrainingSecure(trainingId, user)
    }

    fun approveTraining(
        trainingId: String,
        onSuccess: (Training) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val adminUser = repository.currentUser.value
            val result = repository.approveTraining(trainingId, adminUser)
            when (result) {
                is com.example.data.backend.BackendResult.Success -> {
                    _uiState.update {
                        it.copy(statusMessage = "Training session approved successfully!")
                    }
                    onSuccess(result.data)
                }
                is com.example.data.backend.BackendResult.Error -> {
                    val friendlyMsg = result.error.userFriendlyMessage()
                    _uiState.update {
                        it.copy(statusMessage = "Approval failed: $friendlyMsg")
                    }
                    onError(friendlyMsg)
                }
                is com.example.data.backend.BackendResult.Loading -> {}
            }
        }
    }

    // --- AI Professional Identity Verification Actions ---
    fun setExpectedDocumentType(docType: SupportedDocumentType) {
        _verificationPipelineState.update {
            it.copy(
                expectedDocumentType = docType,
                blockingError = null,
                aiServiceError = null
            )
        }
    }

    fun resetVerificationDraft() {
        _verificationPipelineState.value = VerificationPipelineUiState()
    }

    fun processVerificationDocumentBytes(rawBytes: ByteArray) {
        viewModelScope.launch {
            val expectedType = _verificationPipelineState.value.expectedDocumentType
            _verificationPipelineState.update {
                it.copy(
                    isAnalyzing = true,
                    blockingError = null,
                    aiServiceError = null,
                    analysis = null
                )
            }

            val validation = withContext(Dispatchers.Default) {
                DocumentImageValidator.sanitizeBytes(rawBytes)
            }

            if (validation.isFailure) {
                val msg = validation.exceptionOrNull()?.message ?: "Selected document image could not be processed."
                _verificationPipelineState.update {
                    it.copy(
                        isAnalyzing = false,
                        previewBitmap = null,
                        sanitizedJpegBytes = null,
                        imageSha256 = null,
                        qualityAssessment = null,
                        blockingError = msg
                    )
                }
                return@launch
            }

            val payload = validation.getOrThrow()
            _verificationPipelineState.update {
                it.copy(
                    previewBitmap = payload.bitmap,
                    sanitizedJpegBytes = payload.jpegBytes,
                    imageSha256 = payload.sha256Hex,
                    qualityAssessment = payload.assessment
                )
            }

            val outcome = repository.verificationPipeline.evaluateDocument(
                bitmap = payload.bitmap,
                qualityAssessment = payload.assessment,
                expectedDocumentType = expectedType
            )

            when (outcome) {
                is VerificationPipelineCoordinator.PipelineOutcome.ReadyForReviewConfirmation -> {
                    _verificationPipelineState.update {
                        it.copy(
                            isAnalyzing = false,
                            analysis = outcome.analysis,
                            blockingError = null,
                            aiServiceError = outcome.aiErrorNotice
                        )
                    }
                }
                is VerificationPipelineCoordinator.PipelineOutcome.RejectedBeforeSubmission -> {
                    _verificationPipelineState.update {
                        it.copy(
                            isAnalyzing = false,
                            analysis = outcome.analysis,
                            blockingError = outcome.blockingReason,
                            aiServiceError = null
                        )
                    }
                }
                is VerificationPipelineCoordinator.PipelineOutcome.ServiceFailure -> {
                    _verificationPipelineState.update {
                        it.copy(
                            isAnalyzing = false,
                            analysis = outcome.ocrAssistedAnalysis,
                            aiServiceError = outcome.errorMessage,
                            blockingError = if (outcome.ocrAssistedAnalysis?.documentType == SupportedDocumentType.UNKNOWN) {
                                outcome.errorMessage
                            } else null
                        )
                    }
                }
            }
        }
    }

    fun submitAiVerificationDocument(
        fullName: String,
        institution: String,
        registrationNumber: String,
        graduationYear: String,
        notes: String
    ) {
        viewModelScope.launch {
            val state = _verificationPipelineState.value
            val user = currentUser.value
            val docType = state.analysis?.documentType
                ?.takeIf { it != SupportedDocumentType.UNKNOWN }
                ?: state.expectedDocumentType.takeIf { it != SupportedDocumentType.UNKNOWN }
                ?: SupportedDocumentType.UNKNOWN

            if (docType == SupportedDocumentType.UNKNOWN) {
                _verificationPipelineState.update {
                    it.copy(blockingError = "Unsupported or unrecognized document cannot be submitted.")
                }
                return@launch
            }
            if (state.sanitizedJpegBytes == null || state.qualityAssessment?.isAcceptable != true) {
                _verificationPipelineState.update {
                    it.copy(blockingError = "Please upload or capture a clear photo of your ID document first.")
                }
                return@launch
            }

            _verificationPipelineState.update { it.copy(isSubmitting = true, blockingError = null) }

            val reqId = "verif_${UUID.randomUUID().toString().take(8)}"
            val regCategory = if (docType == SupportedDocumentType.VETERINARY_STUDENT_ID) {
                RegistrationCategory.STUDENT_REGISTRATION
            } else {
                RegistrationCategory.SYNDICATE_LICENSE
            }
            val submission = VerificationSubmission(
                id = reqId,
                userId = user.id,
                type = VerificationType.VETERINARIAN,
                fullNameOrEntity = fullName.trim().ifBlank { state.analysis?.extractedName.orEmpty() },
                licenseOrRegistrationNumber = registrationNumber.trim(),
                issuingAuthorityOrCountry = institution.trim().ifBlank { state.analysis?.institution.orEmpty() },
                graduationOrEstablishmentYear = graduationYear.trim(),
                notes = notes.trim(),
                status = VerificationStatus.PENDING,
                submittedTimestamp = "Just now",
                documentType = docType,
                suggestedRole = if (docType == SupportedDocumentType.VETERINARY_STUDENT_ID) AppRole.VETERINARY_STUDENT else AppRole.VETERINARIAN,
                confidenceScore = state.analysis?.confidenceScore ?: 0.0,
                imageQuality = state.analysis?.imageQuality ?: state.qualityAssessment.rating.name,
                detectedIssues = state.analysis?.detectedIssues ?: state.qualityAssessment.issues,
                documentVerificationStatus = DocumentVerificationStatus.PENDING,
                imageSha256 = state.imageSha256,
                submittedAtMillis = System.currentTimeMillis(),
                applicantEmail = user.email,
                registrationCategory = regCategory
            )

            val res = repository.submitAiVerifiedDocument(submission, state.sanitizedJpegBytes)
            res.onSuccess {
                _verificationPipelineState.value = VerificationPipelineUiState()
                _uiState.update {
                    it.copy(
                        isVerificationRequestOpen = false,
                        statusMessage = "ID submitted privately for Owner/Admin verification review."
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: "Failed to submit verification document."
                _verificationPipelineState.update {
                    it.copy(isSubmitting = false, blockingError = msg)
                }
            }
        }
    }

    // --- Owner / Admin / Moderator Governance Actions ---
    fun refreshSessionClaims() {
        viewModelScope.launch {
            repository.refreshSessionClaims().onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Unable to refresh permissions.") }
            }
        }
    }

    fun refreshAdminDashboard() {
        viewModelScope.launch {
            repository.refreshSessionClaims()
            val res = repository.refreshAdminDashboard()
            repository.refreshBadgeCenterData()
            res.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Unable to load admin console data.") }
            }
        }
    }

    suspend fun loadPrivateVerificationImage(storagePath: String): Result<ByteArray> =
        repository.loadPrivateVerificationImage(storagePath)

    // --- Phase 5 Extension: Professional Identity & Distinction Badge System Actions ---
    fun openBadgeDetails(owner: User, badge: ProfessionalBadge) {
        _uiState.update { it.copy(selectedBadgeForDetails = owner to badge) }
    }

    fun dismissBadgeDetails() {
        _uiState.update { it.copy(selectedBadgeForDetails = null) }
    }

    fun openBadgeApplication(initialType: ProfessionalBadgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY) {
        resetVerificationDraft()
        val expectedDoc = when (initialType) {
            ProfessionalBadgeType.VERIFIED_VETERINARIAN -> SupportedDocumentType.VETERINARY_SYNDICATE_CARD
            ProfessionalBadgeType.UNIVERSITY_FACULTY -> SupportedDocumentType.UNIVERSITY_STAFF_ID
            ProfessionalBadgeType.VERIFIED_SPECIALIST -> SupportedDocumentType.SPECIALTY_BOARD_CERTIFICATE
            ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL -> SupportedDocumentType.DISTINCTION_ACHIEVEMENT_PORTFOLIO
        }
        setExpectedDocumentType(expectedDoc)
        _uiState.update {
            it.copy(
                isBadgeApplicationOpen = true,
                badgeApplicationInitialType = initialType,
                badgeNominationTargetUser = null
            )
        }
    }

    fun openDistinguishedNomination(targetColleague: User) {
        resetVerificationDraft()
        setExpectedDocumentType(SupportedDocumentType.DISTINCTION_ACHIEVEMENT_PORTFOLIO)
        _uiState.update {
            it.copy(
                isBadgeApplicationOpen = true,
                badgeApplicationInitialType = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
                badgeNominationTargetUser = targetColleague
            )
        }
    }

    fun dismissBadgeApplication() {
        resetVerificationDraft()
        _uiState.update {
            it.copy(
                isBadgeApplicationOpen = false,
                badgeNominationTargetUser = null
            )
        }
    }

    fun openVerificationCenter() {
        _uiState.update { it.copy(isVerificationCenterOpen = true) }
        refreshBadgeCenterData()
    }

    fun dismissVerificationCenter() {
        _uiState.update { it.copy(isVerificationCenterOpen = false) }
    }

    fun refreshBadgeCenterData() {
        viewModelScope.launch {
            repository.refreshSessionClaims()
            repository.refreshBadgeCenterData().onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Unable to refresh badge verification center.") }
            }
        }
    }

    fun resolvePublicBadgesForUser(user: User, nowMillis: Long = System.currentTimeMillis()): List<ProfessionalBadge> {
        val directoryBadges = publicBadgeProfiles.value[user.id]?.badges
        val source = if (!directoryBadges.isNullOrEmpty()) directoryBadges else user.professionalBadges
        return BadgeSanitizer.filterActivePublicBadges(source, nowMillis)
    }

    fun submitBadgeApplication(
        badgeType: ProfessionalBadgeType,
        applicationKind: BadgeApplicationKind,
        targetUid: String,
        targetName: String,
        institution: String,
        faculty: String,
        department: String,
        academicPosition: String,
        specialty: String,
        achievementSummary: String,
        nominationRationale: String,
        credentialNumberOrCode: String
    ) {
        viewModelScope.launch {
            val state = _verificationPipelineState.value
            val actor = currentUser.value
            val isEvidenceRequired = badgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL ||
                applicationKind == BadgeApplicationKind.SELF_APPLICATION

            if (isEvidenceRequired && (state.sanitizedJpegBytes == null || state.qualityAssessment?.isAcceptable != true)) {
                _verificationPipelineState.update {
                    it.copy(blockingError = "Please upload or capture a clear supporting document image first.")
                }
                return@launch
            }
            if (state.analysis?.isSuspectedFabricated == true) {
                _verificationPipelineState.update {
                    it.copy(blockingError = "Submitted document flagged for potential tampering or synthetic artifacts.")
                }
                return@launch
            }
            if (badgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST &&
                BadgeSanitizer.isOverbroadSpecialtyClaim(specialty.ifBlank { state.analysis?.verifiedSpecialty.orEmpty() })
            ) {
                _verificationPipelineState.update {
                    it.copy(blockingError = "Specify a recognized narrow veterinary specialty (overbroad claims are blocked).")
                }
                return@launch
            }

            _verificationPipelineState.update { it.copy(isSubmitting = true, blockingError = null) }
            val appId = "badgeapp_${UUID.randomUUID().toString().take(8)}"
            val docType = state.analysis?.documentType
                ?.takeIf { it != SupportedDocumentType.UNKNOWN }
                ?: state.expectedDocumentType
            val clampedAiStatus = com.example.core.verification.VeterinaryDocumentClassifier.enforceVerificationStatusGuard(
                documentType = docType,
                qualityAcceptable = state.qualityAssessment?.isAcceptable ?: !isEvidenceRequired,
                confidence = state.analysis?.confidenceScore ?: if (!isEvidenceRequired) 0.75 else 0.0,
                extractedName = state.analysis?.extractedName?.takeIf { it.isNotBlank() } ?: targetName.ifBlank { actor.name },
                extractedNumber = credentialNumberOrCode.trim().ifBlank { state.analysis?.membershipOrStudentNumber.orEmpty() },
                categoryMatched = state.analysis?.categoryMatched ?: true,
                isSuspectedFabricated = state.analysis?.isSuspectedFabricated == true
            )

            val app = BadgeApplication(
                id = appId,
                targetUid = targetUid.ifBlank { actor.id },
                targetName = targetName.ifBlank { actor.name },
                applicantUid = actor.id,
                nominatorUid = if (applicationKind == BadgeApplicationKind.NOMINATION) actor.id else null,
                nominatorName = if (applicationKind == BadgeApplicationKind.NOMINATION) actor.name else null,
                applicationKind = applicationKind,
                badgeType = badgeType,
                status = ProfessionalBadgeStatus.PENDING,
                submittedDocumentType = docType.name,
                declaredInstitution = institution.trim(),
                declaredFaculty = faculty.trim(),
                declaredDepartment = department.trim(),
                declaredAcademicPosition = academicPosition.trim(),
                declaredSpecialty = specialty.trim(),
                achievementSummary = achievementSummary.trim(),
                nominationRationale = nominationRationale.trim(),
                aiExtractedName = state.analysis?.extractedName.orEmpty(),
                aiExtractedInstitution = state.analysis?.institution.orEmpty(),
                aiExtractedFaculty = state.analysis?.faculty.orEmpty(),
                aiExtractedDepartment = state.analysis?.department.orEmpty(),
                aiExtractedAcademicPosition = state.analysis?.academicPosition.orEmpty(),
                aiExtractedSpecialty = state.analysis?.verifiedSpecialty.orEmpty(),
                aiConfidenceScore = state.analysis?.confidenceScore ?: 0.0,
                aiPreCheckStatus = if (clampedAiStatus == DocumentVerificationStatus.NEEDS_RESUBMISSION) "NEEDS_RESUBMISSION" else "PENDING",
                aiDetectedIssues = state.analysis?.detectedIssues.orEmpty(),
                isSuspectedFabricated = state.analysis?.isSuspectedFabricated == true,
                evidenceSha256 = state.imageSha256.orEmpty()
            )

            val res = repository.submitBadgeApplication(
                application = app,
                sanitizedJpegBytes = state.sanitizedJpegBytes,
                submittedDocumentNumberOrCardCode = credentialNumberOrCode.trim(),
                aiExtractedRawSummary = state.analysis?.achievementSummary.orEmpty(),
                tamperFlags = state.analysis?.tamperOrFabricationWarnings.orEmpty()
            )

            res.onSuccess {
                _verificationPipelineState.value = VerificationPipelineUiState()
                _uiState.update {
                    it.copy(
                        isBadgeApplicationOpen = false,
                        badgeNominationTargetUser = null,
                        statusMessage = if (applicationKind == BadgeApplicationKind.NOMINATION) {
                            "Peer distinction nomination submitted to the Distinguished Committee."
                        } else {
                            "Badge application submitted for human reviewer verification."
                        }
                    )
                }
            }.onFailure { err ->
                _verificationPipelineState.update {
                    it.copy(isSubmitting = false, blockingError = err.message ?: "Failed to submit badge application.")
                }
            }
        }
    }

    fun reviewBadgeApplication(
        applicationId: String?,
        targetUid: String,
        badgeType: ProfessionalBadgeType,
        badgeId: String? = null,
        operation: BadgeLifecycleOperation,
        reason: String = "",
        overrides: com.example.data.backend.BadgeFieldOverrides = com.example.data.backend.BadgeFieldOverrides(),
        expiresAtMillis: Long? = null,
        expectedReviewVersion: Long? = null,
        internalReviewerNotes: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.reviewOrManageBadge(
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
            res.onSuccess { badge ->
                _uiState.update {
                    it.copy(statusMessage = "${badge.publicTitleEn} updated to ${badge.status.labelEn}.")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = err.message ?: "Failed to update badge status.")
                }
            }
        }
    }

    fun manageBadgeGovernanceRole(
        targetUid: String,
        badgeReviewer: Boolean?,
        distinguishedCommittee: Boolean?
    ) {
        viewModelScope.launch {
            val res = repository.manageBadgeGovernanceRole(targetUid, badgeReviewer, distinguishedCommittee)
            res.onSuccess {
                _uiState.update {
                    it.copy(statusMessage = "Updated separated badge governance role claims.")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = err.message ?: "Failed to update badge governance role.")
                }
            }
        }
    }

    suspend fun getPrivateBadgeEvidenceForApplication(applicationId: String): Result<PrivateBadgeEvidenceRef?> =
        repository.getPrivateBadgeEvidenceForApplication(applicationId)

    suspend fun loadPrivateBadgeEvidenceImage(storagePath: String): Result<ByteArray> =
        repository.loadPrivateBadgeEvidenceImage(storagePath)

    fun reviewVerificationRequest(
        submission: VerificationSubmission,
        decision: DocumentVerificationStatus,
        rejectionReason: String?
    ) {
        viewModelScope.launch {
            val res = repository.reviewVerificationRequest(submission, decision, rejectionReason)
            res.onSuccess {
                _uiState.update {
                    it.copy(statusMessage = "Verification marked as ${decision.displayName}.")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = err.message ?: "Failed to update verification status.")
                }
            }
        }
    }

    fun suspendUserAccount(target: User, reason: String) {
        viewModelScope.launch {
            val res = repository.suspendUserAccount(target, reason)
            res.onSuccess {
                _uiState.update { it.copy(statusMessage = "Account ${target.name} suspended.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Failed to suspend account.") }
            }
        }
    }

    fun reactivateUserAccount(target: User) {
        viewModelScope.launch {
            val res = repository.reactivateUserAccount(target)
            res.onSuccess {
                _uiState.update { it.copy(statusMessage = "Account ${target.name} reactivated.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Failed to reactivate account.") }
            }
        }
    }

    fun assignUserRole(target: User, newRole: AppRole) {
        viewModelScope.launch {
            val res = repository.assignUserRole(target, newRole)
            res.onSuccess {
                _uiState.update { it.copy(statusMessage = "Assigned ${newRole.displayName} role to ${target.name}.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Failed to assign user role.") }
            }
        }
    }

    fun moderateReportedContent(report: ModerationReportItem, removeContent: Boolean, note: String = "") {
        viewModelScope.launch {
            val res = repository.moderateReportedContent(report, removeContent, note)
            res.onSuccess {
                _uiState.update {
                    it.copy(statusMessage = if (removeContent) "Reported content removed." else "Report dismissed.")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Moderation action failed.") }
            }
        }
    }

    fun updateAdminSettings(settings: AdminAppSettings) {
        viewModelScope.launch {
            val res = repository.updateAdminSettings(settings)
            res.onSuccess {
                _uiState.update { it.copy(statusMessage = "Governance settings saved.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Unable to save settings.") }
            }
        }
    }

    // --- Profile Photo Upload, Change & Remove Lifecycle ---
    fun resetProfilePhotoState() {
        profilePhotoJob?.cancel()
        profilePhotoJob = null
        _profilePhotoState.value = ProfilePhotoUiState()
    }

    fun openProfilePhotoEditor() {
        _profilePhotoState.update {
            it.copy(
                isDialogOpen = true,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun closeProfilePhotoEditor() {
        profilePhotoJob?.cancel()
        profilePhotoJob = null
        _profilePhotoState.value = ProfilePhotoUiState()
    }

    fun clearProfilePhotoSelection() {
        _profilePhotoState.update {
            it.copy(
                previewBitmap = null,
                processedJpegBytes = null,
                errorMessage = null,
                isProcessingSelection = false
            )
        }
    }

    fun clearProfilePhotoFeedback() {
        _profilePhotoState.update {
            it.copy(errorMessage = null, successMessage = null)
        }
    }

    fun onProfilePhotoSelected(context: Context, uri: Uri?) {
        if (uri == null) {
            // User cancelled system Photo Picker cleanly
            _profilePhotoState.update { it.copy(isProcessingSelection = false) }
            return
        }
        profilePhotoJob?.cancel()
        profilePhotoJob = viewModelScope.launch {
            _profilePhotoState.update {
                it.copy(
                    isProcessingSelection = true,
                    errorMessage = null,
                    successMessage = null
                )
            }
            val result = withContext(Dispatchers.IO) {
                ProfilePhotoProcessor.readAndProcessFromUri(context, uri)
            }
            result.onSuccess { processed ->
                _profilePhotoState.update {
                    it.copy(
                        isProcessingSelection = false,
                        previewBitmap = processed.bitmap,
                        processedJpegBytes = processed.jpegBytes,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _profilePhotoState.update {
                    it.copy(
                        isProcessingSelection = false,
                        previewBitmap = null,
                        processedJpegBytes = null,
                        errorMessage = err.message ?: "Could not process the selected image."
                    )
                }
            }
        }
    }

    fun processProfilePhotoBytes(rawBytes: ByteArray, declaredMimeType: String? = null) {
        profilePhotoJob?.cancel()
        profilePhotoJob = viewModelScope.launch {
            _profilePhotoState.update {
                it.copy(
                    isProcessingSelection = true,
                    errorMessage = null,
                    successMessage = null
                )
            }
            val result = withContext(Dispatchers.Default) {
                ProfilePhotoProcessor.processBytes(rawBytes, declaredMimeType)
            }
            result.onSuccess { processed ->
                _profilePhotoState.update {
                    it.copy(
                        isProcessingSelection = false,
                        previewBitmap = processed.bitmap,
                        processedJpegBytes = processed.jpegBytes,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _profilePhotoState.update {
                    it.copy(
                        isProcessingSelection = false,
                        previewBitmap = null,
                        processedJpegBytes = null,
                        errorMessage = err.message ?: "Invalid profile image selected."
                    )
                }
            }
        }
    }

    fun saveSelectedProfilePhoto(successText: String = "Profile photo updated.") {
        val currentState = _profilePhotoState.value
        if (currentState.isUploading || currentState.isRemoving) return
        val bytes = currentState.processedJpegBytes
        if (bytes == null) {
            _profilePhotoState.update {
                it.copy(errorMessage = "Please select a valid photo first.")
            }
            return
        }

        profilePhotoJob?.cancel()
        profilePhotoJob = viewModelScope.launch {
            _profilePhotoState.update {
                it.copy(
                    isUploading = true,
                    uploadProgress = 0.05f,
                    errorMessage = null,
                    successMessage = null
                )
            }
            val res = repository.uploadAndSaveProfilePhoto(bytes) { progress ->
                _profilePhotoState.update { state ->
                    if (state.isUploading) state.copy(uploadProgress = progress) else state
                }
            }
            res.onSuccess {
                _profilePhotoState.value = ProfilePhotoUiState(
                    isDialogOpen = false,
                    successMessage = successText
                )
                _uiState.update { it.copy(statusMessage = successText) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _profilePhotoState.update {
                    it.copy(
                        isUploading = false,
                        uploadProgress = 0f,
                        errorMessage = err.message ?: "Failed to upload profile photo. Please try again."
                    )
                }
            }
        }
    }

    fun removeCurrentProfilePhoto(successText: String = "Profile photo removed.") {
        val currentState = _profilePhotoState.value
        if (currentState.isUploading || currentState.isRemoving) return

        profilePhotoJob?.cancel()
        profilePhotoJob = viewModelScope.launch {
            _profilePhotoState.update {
                it.copy(
                    isRemoving = true,
                    errorMessage = null,
                    successMessage = null
                )
            }
            val res = repository.removeProfilePhoto()
            res.onSuccess {
                _profilePhotoState.value = ProfilePhotoUiState(
                    isDialogOpen = false,
                    successMessage = successText
                )
                _uiState.update { it.copy(statusMessage = successText) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _profilePhotoState.update {
                    it.copy(
                        isRemoving = false,
                        errorMessage = err.message ?: "Failed to remove profile photo. Please try again."
                    )
                }
            }
        }
    }
}


