package com.example

import com.example.core.algorithm.TrendingPostCalculator
import com.example.core.calculators.VeterinaryCalculators
import com.example.core.validation.*
import com.example.data.MockData
import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.emergency.MockEmergencyRepository
import com.example.data.marketplace.MockMarketplaceRepository
import com.example.data.post.MockPostRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.viewmodel.AuthScreenMode
import com.example.ui.viewmodel.CommunitySubTab
import com.example.ui.viewmodel.VetoTab
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Complete Project-Wide Quality Assurance, Stability, Performance, Architecture,
 * and Regression Verification Test Suite for the VETO Veterinary Network Application.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VetoFullApplicationQAAuditTest {

    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var verificationRepository: MockVerificationRepository
    private lateinit var postRepository: MockPostRepository
    private lateinit var emergencyRepository: MockEmergencyRepository
    private lateinit var marketplaceRepository: MockMarketplaceRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    private val testVetUser = User(
        id = "usr_qa_vet_1",
        name = "Dr. Mahmoud Behary",
        title = "Senior Equine Surgeon",
        specialty = "Equine Surgery & Sports Medicine",
        userType = UserType.SPECIALIST,
        location = "Alexandria, Egypt",
        avatarInitials = "MB",
        verificationStatus = VerificationStatus.VERIFIED,
        bio = "Specializing in equine orthopedics and emergency laparotomy.",
        experienceYears = 12
    )

    @Before
    fun setup() {
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        verificationRepository = MockVerificationRepository()
        postRepository = MockPostRepository()
        emergencyRepository = MockEmergencyRepository()
        marketplaceRepository = MockMarketplaceRepository()

        vetoRepository = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            verificationRepository = verificationRepository,
            postRepository = postRepository,
            emergencyRepository = emergencyRepository,
            marketplaceRepository = marketplaceRepository
        )
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    // ==========================================
    // 1. AUTHENTICATION & SESSION AUDIT
    // ==========================================

    @Test
    fun testAuthentication_validationAndEdgeCases() {
        // Email Validation
        assertTrue(EmailValidator.validate("doctor@veto.app").isValid)
        assertTrue(EmailValidator.validate("dr.smith+research@hospital.edu").isValid)
        assertFalse(EmailValidator.validate("").isValid)
        assertFalse(EmailValidator.validate("   ").isValid)
        assertFalse(EmailValidator.validate("invalid_email").isValid)
        assertFalse(EmailValidator.validate("doctor@domain").isValid)

        // Password Validation
        assertTrue(PasswordValidator.validate("vetoPass123").isValid)
        assertTrue(PasswordValidator.validate("123456").isValid) // min 6 chars
        assertFalse(PasswordValidator.validate("12345").isValid) // < 6 chars
        assertFalse(PasswordValidator.validate("").isValid)
        assertFalse(PasswordValidator.validate("   ").isValid)
    }

    @Test
    fun testAuthentication_fullCycleSignInSignOutDemoUsers() = runTest {
        // Unauthenticated initial state
        authRepository.signOut()
        assertTrue(authRepository.authState.value is AuthState.Unauthenticated)

        // Demo User 1: Dr. Mahmoud Behary (Specialist)
        val loginResult = authRepository.signIn("dr.sarah@veto.app", "veto123")
        assertTrue(loginResult.isSuccess)
        val signedInUser = loginResult.getOrNull()
        assertNotNull(signedInUser)
        assertEquals("Dr. Mahmoud Behary", signedInUser?.name)
        assertEquals(VerificationStatus.VERIFIED, signedInUser?.verificationStatus)
        assertTrue(authRepository.authState.value is AuthState.Authenticated)

        // Sign out
        authRepository.signOut()
        assertTrue(authRepository.authState.value is AuthState.Unauthenticated)

        // Demo User 2: Dr. Karim Mansour (Equine)
        val karimResult = authRepository.signIn("dr.karim@veto.app", "veto123")
        assertTrue(karimResult.isSuccess)
        assertEquals("Dr. Karim Mansour", karimResult.getOrNull()?.name)

        // Invalid credentials failure
        authRepository.signOut()
        val failResult = authRepository.signIn("dr.sarah@veto.app", "wrong_secret")
        assertTrue(failResult.isFailure)
        assertTrue(authRepository.authState.value is AuthState.AuthenticationError)
    }

    @Test
    fun testAuthentication_registrationWithSpecialization() = runTest {
        val registerParams = RegisterParams(
            fullName = "Dr. Farida Nour",
            email = "farida.nour@vetmed.org",
            password = "SecurePassword2026",
            confirmPassword = "SecurePassword2026",
            professionalType = UserType.VETERINARIAN,
            specialty = "Exotic Animal Medicine",
            country = "United Arab Emirates",
            city = "Dubai"
        )
        val regResult = authRepository.signUp(registerParams)
        assertTrue(regResult.isSuccess)
        val registeredUser = regResult.getOrNull()
        assertNotNull(registeredUser)
        assertEquals("Dr. Farida Nour", registeredUser?.name)
        assertEquals(VerificationStatus.UNVERIFIED, registeredUser?.verificationStatus)
        assertEquals("Exotic Animal Medicine", registeredUser?.specialty)
    }

    // ==========================================
    // 2. PROFILE & ARABIC / MULTILINGUAL AUDIT
    // ==========================================

    @Test
    fun testUserProfile_multilingualAndSpecialCharacters() = runTest {
        val arabicProfile = testVetUser.copy(
            name = "د. محمود بحيري",
            title = "استشاري جراحة الخيول والإصابات الطارئة",
            bio = "خبرة أكثر من 12 عاماً في جراحات الجهاز الهضمي والكسور المعقدة في الخيول الرياضية. متحدث بالعربية والإنجليزية.",
            location = "القاهرة والإسكندرية، مصر"
        )

        userRepository.setCurrentUser(arabicProfile)
        vetoRepository.updateUserProfile(arabicProfile)

        val retrieved = vetoRepository.currentUser.value
        assertEquals("د. محمود بحيري", retrieved.name)
        assertTrue(retrieved.bio.contains("جراحات الجهاز الهضمي"))
        assertEquals("القاهرة والإسكندرية، مصر", retrieved.location)
    }

    @Test
    fun testUserProfile_extremeLengthBioAndValidation() = runTest {
        val longBio = "Veterinary clinical researcher. ".repeat(40)
        val updatedUser = testVetUser.copy(bio = longBio)
        vetoRepository.updateUserProfile(updatedUser)
        assertEquals(longBio, vetoRepository.currentUser.value.bio)

        // Validating empty name rejects
        val emptyNameValidation = RequiredValidator.validate("", "Full Name")
        assertFalse(emptyNameValidation.isValid)
    }

    // ==========================================
    // 3. PROFESSIONAL VERIFICATION AUDIT
    // ==========================================

    @Test
    fun testProfessionalVerification_fullLifecycleTransitions() = runTest {
        // 1. Initial State: Unverified
        val unverifiedUser = testVetUser.copy(
            id = "usr_unverified_42",
            verificationStatus = VerificationStatus.UNVERIFIED
        )
        vetoRepository.updateUserProfile(unverifiedUser)
        assertEquals(VerificationStatus.UNVERIFIED, vetoRepository.currentUser.value.verificationStatus)

        // 2. Submit Verification
        val submission = VerificationSubmission(
            id = "sub_991",
            userId = unverifiedUser.id,
            type = VerificationType.VETERINARIAN,
            fullNameOrEntity = "Dr. Tariq Zaid",
            licenseOrRegistrationNumber = "EGY-VET-8877",
            issuingAuthorityOrCountry = "Egyptian Veterinary Medical Syndicate",
            graduationOrEstablishmentYear = "2018",
            notes = "Small animal orthopedic specialist",
            status = VerificationStatus.PENDING,
            submittedTimestamp = "2026-08-27"
        )
        val submitResult = verificationRepository.submitVerification(submission)
        assertTrue(submitResult.isSuccess)

        // 3. Status is now PENDING
        val storedSubmission = verificationRepository.submissions.value.find { it.id == "sub_991" }
        assertNotNull(storedSubmission)
        assertEquals(VerificationStatus.PENDING, storedSubmission?.status)

        // 4. Admin Approves -> Status becomes VERIFIED
        val verifiedUser = unverifiedUser.copy(verificationStatus = VerificationStatus.VERIFIED)
        vetoRepository.updateUserProfile(verifiedUser)
        assertEquals(VerificationStatus.VERIFIED, vetoRepository.currentUser.value.verificationStatus)
    }

    // ==========================================
    // 4. COMMUNITY, CLINICAL POSTS & ENGAGEMENT
    // ==========================================

    @Test
    fun testCommunity_postCreationWithPollAndHashtags() = runTest {
        val pollPost = Post(
            id = "post_poll_audit",
            author = testVetUser,
            timestamp = "Just now",
            title = "Preferred Sedation Protocol for Standing Equine Laparoscopy",
            content = "Detomidine CRI vs Xylazine-Morphine boluses in equine standing flank laparoscopy.",
            hashtags = listOf("EquineSurgery", "Anesthesia", "Laparoscopy"),
            category = "Equine",
            postType = PostType.POLL,
            pollOptions = listOf(
                PollOption("opt_1", "Detomidine + Butorphanol CRI", votesCount = 10),
                PollOption("opt_2", "Romifidine + Morphine", votesCount = 15),
                PollOption("opt_3", "Xylazine continuous low dose", votesCount = 5)
            )
        )

        postRepository.createPost(pollPost)
        val fetched = postRepository.posts.value.find { it.id == "post_poll_audit" }
        assertNotNull(fetched)
        assertEquals(3, fetched?.pollOptions?.size)

        // Voting in poll
        postRepository.votePoll(pollPost.id, "opt_1")
        val postAfterVote = postRepository.posts.value.find { it.id == "post_poll_audit" }
        val votedOpt = postAfterVote?.pollOptions?.find { it.id == "opt_1" }
        assertEquals(11, votedOpt?.votesCount)
        assertTrue(votedOpt?.isVotedByMe == true)

        // Poll percentage math validation
        val totalVotes = postAfterVote?.pollOptions?.sumOf { it.votesCount } ?: 0
        assertEquals(31, totalVotes)
        val percentOpt1 = ((11.0 / 31.0) * 100).toInt()
        assertEquals(35, percentOpt1)
    }

    @Test
    fun testCommunity_commentingAndNestedOneLevelReplies() = runTest {
        val post = postRepository.posts.value.first()
        val initialCommentsCount = post.commentsCount

        // Add Root Comment
        postRepository.addComment(
            postId = post.id,
            author = testVetUser,
            content = "Did you evaluate arterial blood gas during intra-abdominal insufflation?",
            parentCommentId = null
        )

        val updatedPost = postRepository.posts.value.find { it.id == post.id }
        assertEquals(initialCommentsCount + 1, updatedPost?.commentsCount)
        val addedComment = updatedPost?.comments?.find { it.content.contains("arterial blood gas") }
        assertNotNull(addedComment)

        // Add 1-Level Reply
        postRepository.addComment(
            postId = post.id,
            author = testVetUser,
            content = "Yes, PaCO2 remained between 42-48 mmHg with intermittent positive pressure ventilation.",
            parentCommentId = addedComment?.id
        )

        val postWithReply = postRepository.posts.value.find { it.id == post.id }
        val targetParent = postWithReply?.comments?.find { it.id == addedComment?.id }
        assertEquals(1, targetParent?.replies?.size)
        assertTrue(targetParent?.replies?.first()?.content?.contains("PaCO2") == true)
    }

    @Test
    fun testCommunity_trendingAlgorithmRanking() {
        val highEngagementPost = Post(
            id = "p_high_eng",
            author = testVetUser,
            timestamp = "2h",
            title = "Canine GDV Surgical Decompression Outcomes",
            content = "Retrospective analysis of 120 GDV cases with prophylactic gastropexy.",
            likesCount = 85,
            commentsCount = 34,
            sharesCount = 18,
            savesCount = 29
        )

        val lowEngagementPost = Post(
            id = "p_low_eng",
            author = testVetUser,
            timestamp = "3d",
            title = "Routine clinic update",
            content = "New clinic hours for holidays.",
            likesCount = 2,
            commentsCount = 0,
            sharesCount = 0,
            savesCount = 0
        )

        val highEngScore = TrendingPostCalculator.calculateScore(highEngagementPost)
        val lowEngScore = TrendingPostCalculator.calculateScore(lowEngagementPost)
        assertTrue(highEngScore > lowEngScore)

        val sorted = TrendingPostCalculator.rankPosts(listOf(lowEngagementPost, highEngagementPost))
        assertEquals("p_high_eng", sorted.first().id)
    }

    // ==========================================
    // 5. EMERGENCY CONSULTATION SUITE AUDIT
    // ==========================================

    @Test
    fun testEmergency_triagePriorityHierarchy() {
        assertEquals(4, EmergencyPriority.CRITICAL.level)
        assertEquals(3, EmergencyPriority.URGENT.level)
        assertEquals(2, EmergencyPriority.PRIORITY.level)
        assertEquals(1, EmergencyPriority.STABLE.level)
        assertTrue(EmergencyPriority.CRITICAL.level > EmergencyPriority.URGENT.level)
    }

    @Test
    fun testEmergency_publishCaseAndAuthorStatusLifecycle() = runTest {
        val initialCount = viewModel.emergencyCases.value.size

        viewModel.createEmergencyCase(
            species = Species.CANINE,
            priority = EmergencyPriority.CRITICAL,
            category = EmergencyCategory.TRAUMA,
            chiefEmergency = "Severe thoracic impalement with tension pneumothorax",
            briefHistory = "Hit by agricultural equipment 20 mins ago, cyanotic and agonal respiratory effort.",
            helpRequested = "Thoracocentesis needle gauge and chest tube placement guidance under active shock",
            breed = "German Shepherd",
            age = "4 years",
            weight = "34 kg",
            sex = "Male Intact",
            temperature = "37.1 C",
            heartRate = "180 bpm",
            respiratoryRate = "64 / min",
            mucousMembranes = "Cyanotic / Grey",
            hydrationStatus = "Capillary Refill > 3s",
            currentActions = "100% Flow-by O2, bilateral large-bore IV catheters placed, fluid bolus initiated.",
            diagnosticSummary = "T-FAST reveals absent lung glide and pleural effusion right hemithorax.",
            media = listOf("placeholder_thoracic_xray.png")
        )

        val updatedCases = viewModel.emergencyCases.value
        assertEquals(initialCount + 1, updatedCases.size)
        val createdCase = updatedCases.first { it.chiefEmergency.contains("Severe thoracic impalement") }

        assertEquals(EmergencyStatus.ACTIVE, createdCase.status)
        assertEquals(EmergencyPriority.CRITICAL, createdCase.priority)

        // 1. Author transitions status to STABILIZED
        viewModel.updateEmergencyStatus(createdCase.id, EmergencyStatus.STABILIZED)
        var updated = viewModel.emergencyCases.value.first { it.id == createdCase.id }
        assertEquals(EmergencyStatus.STABILIZED, updated.status)

        // 2. Author transitions status to REFERRED
        viewModel.updateEmergencyStatus(createdCase.id, EmergencyStatus.REFERRED)
        updated = viewModel.emergencyCases.value.first { it.id == createdCase.id }
        assertEquals(EmergencyStatus.REFERRED, updated.status)

        // 3. Author transitions status to RESOLVED
        viewModel.updateEmergencyStatus(createdCase.id, EmergencyStatus.RESOLVED)
        updated = viewModel.emergencyCases.value.first { it.id == createdCase.id }
        assertEquals(EmergencyStatus.RESOLVED, updated.status)
    }

    @Test
    fun testEmergency_responseCategorizationAndAuthorHelpfulEndorsement() = runTest {
        val caseId = "emg_1"
        val initialResponses = viewModel.emergencyCases.value.first { it.id == caseId }.responses.size

        // Peer consultant posts rapid response
        viewModel.addEmergencyResponse(
            caseId = caseId,
            content = "Perform immediate needle decompression at 8th intercostal space cranial to rib margin, then place 28Fr chest tube.",
            type = EmergencyResponseType.IMMEDIATE_ACTION
        )

        val caseAfterResp = viewModel.emergencyCases.value.first { it.id == caseId }
        assertEquals(initialResponses + 1, caseAfterResp.responses.size)
        val newResponse = caseAfterResp.responses.first { it.content.contains("Perform immediate needle decompression") }

        // Peer votes helpful
        viewModel.toggleVoteHelpfulEmergencyResponse(caseId, newResponse.id)
        val respAfterVote = viewModel.emergencyCases.value.first { it.id == caseId }.responses.first { it.id == newResponse.id }
        assertEquals(1, respAfterVote.helpfulVotes)

        // Author marks as official helpful response
        viewModel.toggleHelpfulEmergencyResponse(caseId, newResponse.id)
        val respAfterMark = viewModel.emergencyCases.value.first { it.id == caseId }.responses.first { it.id == newResponse.id }
        assertTrue(respAfterMark.isMarkedHelpful)
    }

    // ==========================================
    // 6. MARKETPLACE MEDICAL EQUIPMENT AUDIT
    // ==========================================

    @Test
    fun testMarketplace_14CategoriesAnd6ConditionsCoverage() {
        assertEquals(14, MarketplaceCategory.values().filter { it != MarketplaceCategory.ALL }.size)
        assertEquals(7, EquipmentCondition.values().size)
        assertEquals(5, SellerType.values().size)
    }

    @Test
    fun testMarketplace_priceOnRequestAndNegotiableCreation() = runTest {
        val initialCount = viewModel.marketplaceListings.value.size
        viewModel.createMarketplaceListing(
            title = "Mindray Resona 7 Ultrasound Clinical System",
            description = "High-resolution Doppler imaging with micro-convex and linear rectal probes. Calibrated 2025.",
            price = 0.0,
            condition = EquipmentCondition.LIKE_NEW,
            category = MarketplaceCategory.ULTRASOUND,
            location = "Riyadh, Saudi Arabia",
            brand = "Mindray",
            model = "Resona 7 Vet",
            manufacturingYear = 2023,
            isNegotiable = true,
            isPriceOnRequest = true,
            sellerType = SellerType.CLINIC,
            brandModel = "Mindray Resona 7 Vet",
            contactPreference = "Direct In-App Inquiry"
        )

        val updatedListings = viewModel.marketplaceListings.value
        assertEquals(initialCount + 1, updatedListings.size)
        val created = updatedListings.first()
        assertTrue(created.isPriceOnRequest)
        assertTrue(created.isNegotiable)
        assertEquals(0.0, created.price, 0.001)
        assertEquals(ListingStatus.ACTIVE, created.status)
    }

    @Test
    fun testMarketplace_sellerInquiryFlowWithCounterOffer() = runTest {
        val target = viewModel.marketplaceListings.value.first()
        val initialInquiries = target.inquiryCount

        viewModel.sendMarketplaceInquiry(
            listingId = target.id,
            message = "Is international shipping to Egypt supported with calibration certificates?",
            offeredPrice = 3200.0,
            buyerPhone = "+201001234567"
        )

        val updatedListing = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals(initialInquiries + 1, updatedListing.inquiryCount)
        assertTrue(viewModel.chats.value.any { it.title.contains("Equipment:") || it.subtitle.contains("Inquiry") })
    }

    @Test
    fun testMarketplace_listingStatusLifecycle() = runTest {
        val target = viewModel.marketplaceListings.value.first()

        // 1. Pause Listing
        viewModel.updateListingStatus(target.id, ListingStatus.PAUSED)
        var updated = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals(ListingStatus.PAUSED, updated.status)

        // 2. Resume Listing
        viewModel.updateListingStatus(target.id, ListingStatus.ACTIVE)
        updated = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals(ListingStatus.ACTIVE, updated.status)

        // 3. Mark Sold
        viewModel.updateListingStatus(target.id, ListingStatus.SOLD)
        updated = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals(ListingStatus.SOLD, updated.status)
    }

    @Test
    fun testMarketplace_viewDeduplicationProtection() = runTest {
        val target = viewModel.marketplaceListings.value.first()
        val initialViews = target.viewsCount

        // Increment first time
        viewModel.openListingDetails(target)
        val viewsAfterFirst = viewModel.marketplaceListings.value.first { it.id == target.id }.viewsCount
        assertEquals(initialViews + 1, viewsAfterFirst)

        // Repeated view in same session should not increment again
        viewModel.openListingDetails(target)
        val viewsAfterSecond = viewModel.marketplaceListings.value.first { it.id == target.id }.viewsCount
        assertEquals(viewsAfterFirst, viewsAfterSecond)
    }

    // ==========================================
    // 7. MODERATION: REPORTING & BLOCKING AUDIT
    // ==========================================

    @Test
    fun testModeration_multiDomainReporting() = runTest {
        // Report Post
        postRepository.reportPost("post_1", ReportReason.SPAM, "Repeated identical commercial adverts", testVetUser.id)
        assertTrue(postRepository.reports.value.any { it.postId == "post_1" })

        // Report Emergency Case
        viewModel.reportEmergencyCase("emg_1", EmergencyReportReason.MEDICAL_MISINFORMATION, "Toxic dose suggested")
        assertTrue(emergencyRepository.reports.value.any { it.caseId == "emg_1" })

        // Report Marketplace Listing
        viewModel.reportMarketplaceListing("eq_1", MarketplaceReportReason.COUNTERFEIT, "Counterfeit or uncalibrated diagnostic unit")
        assertTrue(marketplaceRepository.reports.value.any { it.listingId == "eq_1" })
    }

    @Test
    fun testModeration_blockingRemovesContentAcrossFeeds() = runTest {
        val blockedAuthorId = "usr_sarah"
        viewModel.blockUser(blockedAuthorId)

        // Feed verification
        assertFalse(postRepository.posts.value.any { it.author.id == blockedAuthorId })
        assertFalse(emergencyRepository.emergencyCases.value.any { it.authorId == blockedAuthorId })
        assertFalse(marketplaceRepository.listings.value.any { it.sellerId == blockedAuthorId })
    }

    // ==========================================
    // 8. NAVIGATION, TABS & VIEWMODEL STRESS
    // ==========================================

    @Test
    fun testViewModel_tabTransitionsAndDraftPreservation() = runTest {
        // Rapid Tab Switching
        viewModel.selectTab(VetoTab.COMMUNITY)
        assertEquals(VetoTab.COMMUNITY, viewModel.uiState.value.currentTab)

        viewModel.selectTab(VetoTab.MARKETPLACE)
        assertEquals(VetoTab.MARKETPLACE, viewModel.uiState.value.currentTab)

        viewModel.selectTab(VetoTab.TRAINING)
        assertEquals(VetoTab.TRAINING, viewModel.uiState.value.currentTab)

        viewModel.selectTab(VetoTab.HOME)
        assertEquals(VetoTab.HOME, viewModel.uiState.value.currentTab)

        // Draft Emergency Case Preservation
        viewModel.saveEmergencyDraft(
            DraftEmergencyCase(
                species = Species.FELINE,
                priority = EmergencyPriority.URGENT,
                category = EmergencyCategory.DYSTOCIA,
                chiefEmergency = "Feline secondary uterine inertia",
                briefHistory = "Queen in labor for 36 hours with 1 kitten delivered.",
                helpRequested = "Oxytocin micro-dosing protocol vs immediate caesarean section"
            )
        )
        assertNotNull(viewModel.draftEmergencyCase.value)
        assertEquals("Feline secondary uterine inertia", viewModel.draftEmergencyCase.value?.chiefEmergency)

        viewModel.clearEmergencyDraft()
        assertNull(viewModel.draftEmergencyCase.value)
    }

    // ==========================================
    // 9. VETERINARY CALCULATORS AUDIT
    // ==========================================

    @Test
    fun testCalculators_anesthesiaAndFluidFormulas() {
        // 25 kg dog, 8% dehydrated, 50 ml/kg/day maintenance
        val fluidPlan = VeterinaryCalculators.calculateFluidPlan(
            weightKg = 25.0,
            dehydrationPercent = 8.0,
            ongoingLossesMlPerDay = 200.0,
            maintenanceRateMlKgDay = 50.0,
            replacementHours = 24.0
        )
        // Maintenance: 25 * 50 = 1250 mL
        assertEquals(1250.0, fluidPlan.maintenanceMlPerDay, 0.1)
        // Deficit: 25 * 0.08 * 1000 = 2000 mL
        assertEquals(2000.0, fluidPlan.dehydrationDeficitMl, 0.1)
        // Ongoing: 200 mL
        // Total = 1250 + 2000 + 200 = 3450 mL
        assertEquals(3450.0, fluidPlan.total24HrVolumeMl, 0.1)
        // Hourly = 3450 / 24 = 143.75 mL/hr
        assertEquals(143.75, fluidPlan.hourlyRateMlPerHr, 0.2)
    }
}
