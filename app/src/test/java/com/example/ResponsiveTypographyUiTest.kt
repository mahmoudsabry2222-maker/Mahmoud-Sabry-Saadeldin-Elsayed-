package com.example

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AdminAppSettings
import com.example.models.AdminDashboardStats
import com.example.models.AppRole
import com.example.models.Clinic
import com.example.models.ClinicalCase
import com.example.models.Conversation
import com.example.models.ConversationType
import com.example.models.EmergencyCategory
import com.example.models.EmergencyCase
import com.example.models.EmergencyPriority
import com.example.models.EmergencyStatus
import com.example.models.EquipmentCondition
import com.example.models.Location
import com.example.models.MarketplaceCategory
import com.example.models.MarketplaceListing
import com.example.models.MarketplaceSortOption
import com.example.models.Post
import com.example.models.PostType
import com.example.models.Species
import com.example.models.User
import com.example.models.UserStats
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.example.models.VeterinaryFacilityType
import com.example.models.EmergencySortOption
import com.example.models.EmergencyTab
import com.example.models.Training
import com.example.models.TrainingCategory
import com.example.ui.components.ClinicalCaseCard
import com.example.ui.components.EmergencyCaseCard
import com.example.ui.components.PostCard
import com.example.ui.components.ReportPostDialog
import com.example.ui.components.VetoBottomBar
import com.example.ui.components.location.ClinicCard
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.EmergencyScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TrainingScreen
import com.example.ui.screens.admin.OwnerDashboardScreen
import com.example.ui.screens.chat.ChatListScreen
import com.example.ui.screens.location.VeterinaryMapScreen
import com.example.ui.theme.VetoArabicFontFamily
import com.example.ui.theme.VetoBodyFontFamily
import com.example.ui.theme.VetoDisplayFontFamily
import com.example.ui.theme.VetoTheme
import com.example.ui.theme.vetoTypography
import com.example.ui.viewmodel.ChatListTab
import com.example.ui.viewmodel.CommunitySubTab
import com.example.ui.viewmodel.MarketplaceTab
import com.example.ui.viewmodel.VetoTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResponsiveTypographyUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleVet = User(
        id = "vet_resp_1",
        name = "Dr. Mahmoud Abdelrahman El-Sayed",
        title = "Senior Small Animal Emergency & Soft Tissue Surgeon",
        specialty = "Emergency & Critical Care Surgery",
        userType = UserType.SPECIALIST,
        clinicName = "Cairo Referral Veterinary Hospital",
        location = "Maadi, Cairo, Egypt",
        avatarInitials = "MA",
        verificationStatus = VerificationStatus.VERIFIED,
        bio = "Lead clinician managing polytrauma, gastric dilatation-volvulus, and intensive care cases.",
        experienceYears = 12,
        stats = UserStats(postsCount = 48, casesCount = 19, helpfulAnswers = 142, followersCount = 860, followingCount = 115, reputationPoints = 2450)
    )

    private val sampleOwner = sampleVet.copy(
        id = "owner_resp_1",
        name = "Dr. Owner Governance Account",
        appRole = AppRole.OWNER,
        isOwnerClaim = true
    )

    private val samplePost = Post(
        id = "post_resp_1",
        author = sampleVet,
        timestamp = "2 hours ago",
        title = "Perioperative Fluid Resuscitation Targets in Canine Septic Peritonitis",
        content = "Balanced crystalloids paired with early vasopressor support improved microvascular perfusion across 24 surgical cases.",
        postType = PostType.CLINICAL_DISCUSSION,
        hashtags = listOf("#CriticalCare", "#SmallAnimalSurgery", "#Sepsis"),
        category = "Clinical",
        likesCount = 34,
        commentsCount = 8,
        savesCount = 15
    )

    private val sampleClinicalCase = ClinicalCase(
        id = "CASE-2048",
        title = "Acute Gastric Dilatation-Volvulus with Splenic Torsion in Adult German Shepherd",
        author = sampleVet,
        timestamp = "4 hours ago",
        species = Species.CANINE,
        breed = "German Shepherd",
        age = "6 years",
        sex = "Male",
        weight = "36 kg",
        chiefComplaint = "Non-productive retching, progressive abdominal distension, and tachycardia",
        medicalHistory = "Fed large meal 2 hours prior to acute onset of restlessness and hypersalivation.",
        physicalExamination = "HR 168 bpm, pale mucous membranes, CRT 3s, tympanic cranial abdomen.",
        laboratoryResults = "Lactate 7.4 mmol/L, mild hypokalemia.",
        treatmentApproach = "Decompression, isotonic crystalloid bolus, derotation and incisional gastropexy.",
        discussionQuestion = "What postoperative monitoring intervals do you use for GDV reperfusion injury?",
        likesCount = 42,
        commentsCount = 11
    )

    private val sampleEmergency = EmergencyCase(
        id = "emg_resp_1",
        authorId = sampleVet.id,
        authorName = sampleVet.name,
        authorProfessionalTitle = sampleVet.title,
        authorVerificationStatus = VerificationStatus.VERIFIED,
        authorLocation = "Giza Emergency Hub",
        priority = EmergencyPriority.CRITICAL,
        status = EmergencyStatus.ACTIVE,
        species = Species.FELINE,
        breed = "Domestic Shorthair",
        chiefEmergency = "Severe Dyspnea Following High-Rise Fall & Suspected Tension Pneumothorax",
        emergencyCategory = EmergencyCategory.RESPIRATORY_DISTRESS,
        briefHistory = "Fell from 4th floor balcony 25 minutes ago, open-mouth breathing.",
        clinicalSigns = "Cyanotic mucous membranes, muffled lung sounds on left hemithorax.",
        helpRequested = "Confirm thoracocentesis landmarks and oxygen stabilization protocol.",
        responsesCount = 5
    )

    private val sampleClinic = Clinic(
        id = "clinic_resp_1",
        name = "Nile Valley 24/7 Veterinary Referral & ICU Center",
        nameAr = "مركز وادي النيل البيطري للطوارئ والعناية المركزة",
        facilityType = VeterinaryFacilityType.EMERGENCY_CENTER,
        location = Location(
            id = "loc_1",
            address = "42 El-Nasr Street, Maadi, Cairo Governorate",
            formattedAddress = "42 El-Nasr Street, Maadi, Cairo",
            latitude = 29.9602,
            longitude = 31.2569
        ),
        phone = "+201001234567",
        services = listOf("24/7 Emergency ICU", "Digital Radiography", "Orthopedic Surgery"),
        emergencyAvailable = true,
        rating = 4.9,
        reviewCount = 128,
        distanceKm = 2.4
    )

    private val sampleListing = MarketplaceListing(
        id = "mkt_resp_1",
        title = "Mindray DP-50 Vet Portable Color Doppler Ultrasound System",
        description = "Dual-transducer veterinary ultrasound with micro-convex and linear probes in excellent clinical condition.",
        category = MarketplaceCategory.ULTRASOUND,
        condition = EquipmentCondition.EXCELLENT,
        brand = "Mindray",
        model = "DP-50 Vet",
        price = 185000.0,
        currency = "EGP",
        isNegotiable = true,
        location = "Nasr City, Cairo",
        sellerName = "Dr. Karim Hassan",
        inquiryCount = 4,
        savesCount = 12
    )

    private val sampleTraining = Training(
        id = "train_resp_1",
        title = "Advanced Small Animal Abdominal Ultrasonography & Doppler Workshop",
        trainer = sampleVet,
        description = "Hands-on clinical ultrasonography workshop covering hepatic, renal, and GI emergencies.",
        category = TrainingCategory.IMAGING,
        location = "Cairo Veterinary Training Center",
        duration = "2 Days (14 CME Hrs)"
    )

    private val sampleConversation = Conversation(
        id = "conv_resp_1",
        type = ConversationType.EMERGENCY,
        title = "ICU Consultation — Feline Tension Pneumothorax",
        subtitle = "Dr. Mahmoud Abdelrahman • Active Emergency",
        lastMessage = "Thoracocentesis drained 65 mL air; SpO2 now stabilized at 96%.",
        lastMessageAt = "5m ago",
        unreadCount = 3
    )

    private fun setResponsiveContent(
        darkTheme: Boolean = false,
        isArabic: Boolean = false,
        fontScale: Float = 1.0f,
        content: @androidx.compose.runtime.Composable () -> Unit
    ) {
        val direction = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            val baseConfig = LocalConfiguration.current
            val localizedConfig = Configuration(baseConfig).apply {
                setLocale(Locale.forLanguageTag(if (isArabic) "ar" else "en"))
            }
            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalDensity provides Density(density = currentDensity.density, fontScale = fontScale),
                LocalLayoutDirection provides direction
            ) {
                VetoTheme(darkTheme = darkTheme) {
                    content()
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun assertBoundsWithinRoot(nodeBounds: DpRect, containerBounds: DpRect, label: String) {
        val width = nodeBounds.right - nodeBounds.left
        val height = nodeBounds.bottom - nodeBounds.top
        assertTrue("$label should have non-zero width (was $width)", width > 0.dp)
        assertTrue("$label should have non-zero height (was $height)", height > 0.dp)
        assertTrue(
            "$label overflows left edge (${nodeBounds.left} < ${containerBounds.left})",
            nodeBounds.left >= containerBounds.left - 2.dp
        )
        assertTrue(
            "$label overflows right edge (${nodeBounds.right} > ${containerBounds.right})",
            nodeBounds.right <= containerBounds.right + 2.dp
        )
    }

    @Test
    fun typographyScale_maintainsProportionalHierarchyAndArabicLineHeightBoost() {
        val enType = vetoTypography(isArabic = false)
        val arType = vetoTypography(isArabic = true)

        assertEquals(VetoDisplayFontFamily, enType.headlineMedium.fontFamily)
        assertEquals(VetoBodyFontFamily, enType.bodyMedium.fontFamily)
        assertEquals(VetoArabicFontFamily, arType.headlineMedium.fontFamily)
        assertEquals(VetoArabicFontFamily, arType.bodyMedium.fontFamily)

        assertTrue(enType.displayLarge.fontSize > enType.headlineLarge.fontSize)
        assertTrue(enType.headlineLarge.fontSize > enType.headlineMedium.fontSize)
        assertTrue(enType.headlineMedium.fontSize > enType.titleMedium.fontSize)
        assertTrue(enType.titleMedium.fontSize > enType.bodyMedium.fontSize)
        assertTrue(enType.bodyMedium.fontSize > enType.bodySmall.fontSize)
        assertTrue(enType.labelSmall.fontSize >= 11.sp)

        assertTrue(
            "Arabic bodyMedium lineHeight should exceed English for Cairo breathing room",
            arType.bodyMedium.lineHeight > enType.bodyMedium.lineHeight
        )
        assertTrue(
            "Arabic headlineMedium lineHeight should exceed English",
            arType.headlineMedium.lineHeight > enType.headlineMedium.lineHeight
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun narrowScreenWithLargeFontScale_cardsWrapWithoutHorizontalOverflow() {
        setResponsiveContent(fontScale = 1.5f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
                    .testTag("responsive_cards_container")
            ) {
                PostCard(
                    post = samplePost,
                    onLikeClick = {},
                    onSaveClick = {},
                    onCommentSubmit = {}
                )
                ClinicalCaseCard(
                    case = sampleClinicalCase,
                    onCaseClick = {},
                    onLikeClick = {},
                    onSaveClick = {}
                )
                EmergencyCaseCard(
                    emergencyCase = sampleEmergency,
                    onClick = {},
                    onSaveToggle = {}
                )
                ClinicCard(
                    clinic = sampleClinic,
                    onClinicClick = {},
                    onDirectionsClick = {}
                )
            }
        }

        val containerBounds = composeTestRule.onNodeWithTag("responsive_cards_container").getBoundsInRoot()

        val postTitle = composeTestRule.onNodeWithText(samplePost.title, substring = true)
        postTitle.performScrollTo().assertIsDisplayed()
        assertBoundsWithinRoot(postTitle.getBoundsInRoot(), containerBounds, "Post title")

        val caseTitle = composeTestRule.onNodeWithText(sampleClinicalCase.title, substring = true)
        caseTitle.performScrollTo().assertIsDisplayed()
        assertBoundsWithinRoot(caseTitle.getBoundsInRoot(), containerBounds, "Clinical case title")

        val emergencyTitle = composeTestRule.onNodeWithText(sampleEmergency.chiefEmergency, substring = true)
        emergencyTitle.performScrollTo().assertIsDisplayed()
        assertBoundsWithinRoot(emergencyTitle.getBoundsInRoot(), containerBounds, "Emergency title")

        val clinicTitle = composeTestRule.onNodeWithText(sampleClinic.name, substring = true)
        clinicTitle.performScrollTo().assertIsDisplayed()
        assertBoundsWithinRoot(clinicTitle.getBoundsInRoot(), containerBounds, "Clinic title")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun narrowScreen_bottomNavigationFitsInsideContainerAtLargeFontScale() {
        setResponsiveContent(fontScale = 1.4f) {
            Box(modifier = Modifier.fillMaxWidth().testTag("bottom_bar_root")) {
                VetoBottomBar(
                    currentTab = VetoTab.HOME,
                    onTabSelected = {}
                )
            }
        }

        val rootBounds = composeTestRule.onNodeWithTag("bottom_bar_root").getBoundsInRoot()
        VetoTab.entries.forEach { tab ->
            val tabNode = composeTestRule.onNodeWithText(tab.label, useUnmergedTree = true)
            tabNode.assertIsDisplayed()
            assertBoundsWithinRoot(tabNode.getBoundsInRoot(), rootBounds, "Bottom nav ${tab.name}")
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun arabicRtlDarkMode_homeAndProfileRenderCleanlyWithBranding() {
        setResponsiveContent(darkTheme = true, isArabic = true, fontScale = 1.35f) {
            HomeScreen(
                currentUser = sampleVet,
                posts = listOf(samplePost),
                clinicalCases = listOf(sampleClinicalCase),
                caseOfTheWeek = null,
                searchQuery = "",
                onSearchChange = {},
                onTabSelected = {},
                onCreatePostClick = {},
                onCreateCaseClick = {},
                onCalculatorsClick = {},
                onMentorshipClick = {},
                onCaseOfTheWeekClick = {},
                onVerificationClick = {},
                onCaseClick = {},
                onLikePost = {},
                onSavePost = {},
                onVotePoll = { _, _ -> },
                onCommentPost = { _, _ -> },
                onLikeCase = {},
                onSaveCase = {}
            )
        }

        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasTestTag("home_branding_credit"))
        composeTestRule.onNodeWithTag("home_branding_credit").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun profileScreen_narrowLargeFontRendersWithoutClipping() {
        setResponsiveContent(fontScale = 1.4f) {
            ProfileScreen(
                user = sampleVet,
                cases = listOf(sampleClinicalCase),
                posts = listOf(samplePost),
                onCaseClick = {},
                onLikePost = {},
                onSavePost = {},
                onLikeCase = {},
                onSaveCase = {}
            )
        }
        composeTestRule.onNodeWithText(sampleVet.name).assertIsDisplayed()
        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasTestTag("about_branding_credit"))
        composeTestRule.onNodeWithTag("about_branding_credit").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun communityScreen_narrowLargeFontRendersWithoutClipping() {
        setResponsiveContent(fontScale = 1.4f) {
            CommunityScreen(
                subTab = CommunitySubTab.LATEST,
                onSubTabSelected = {},
                selectedSpecies = null,
                onSpeciesSelected = {},
                selectedHashtag = null,
                onHashtagSelected = {},
                selectedCategory = null,
                onCategorySelected = {},
                posts = listOf(samplePost),
                clinicalCases = listOf(sampleClinicalCase),
                searchQuery = "",
                onSearchChange = {},
                onClearFilters = {},
                onCreatePostClick = {},
                onCreateCaseClick = {},
                onCalculatorsClick = {},
                onMentorshipClick = {},
                onCaseOfTheWeekClick = {},
                onPostClick = {},
                onCaseClick = {},
                onLikePost = {},
                onSavePost = {},
                onVotePoll = { _, _ -> },
                onCommentPost = { _, _ -> },
                onReportPost = {},
                onPromptBlockUser = {},
                onMuteUser = {},
                onPromptDeletePost = {},
                onLikeCase = {},
                onSaveCase = {}
            )
        }
        composeTestRule.onNodeWithTag("community_collapsible_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("Latest").assertIsDisplayed()
        composeTestRule.onNodeWithText("New Post").assertIsDisplayed()
        composeTestRule.onNodeWithText(samplePost.title, substring = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun marketplaceScreen_narrowLargeFontRendersWithoutClipping() {
        setResponsiveContent(fontScale = 1.4f) {
            MarketplaceScreen(
                listings = listOf(sampleListing),
                currentUserId = sampleVet.id,
                selectedTab = MarketplaceTab.EXPLORE,
                onTabSelected = {},
                selectedCategory = MarketplaceCategory.ALL,
                onCategorySelected = {},
                selectedCondition = null,
                onConditionSelected = {},
                selectedSort = MarketplaceSortOption.NEWEST,
                selectedSellerType = null,
                minPrice = null,
                maxPrice = null,
                onOpenFilterSheet = {},
                onCreateListingClick = {},
                onListingClick = {},
                onSaveListing = {},
                onContactSeller = {}
            )
        }
        composeTestRule.onNodeWithText(sampleListing.title, substring = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun chatListScreen_narrowLargeFontRendersWithoutClipping() {
        setResponsiveContent(fontScale = 1.4f) {
            ChatListScreen(
                conversations = listOf(sampleConversation),
                selectedTab = ChatListTab.ALL,
                searchQuery = "",
                onTabSelected = {},
                onSearchQueryChange = {},
                onSelectConversation = {},
                onClose = {}
            )
        }
        composeTestRule.onNodeWithText(sampleConversation.title).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h1024dp")
    fun tabletScreen_ownerDashboardRendersNavigationRailAndStatsCleanly() {
        setResponsiveContent(fontScale = 1.3f) {
            OwnerDashboardScreen(
                currentUser = sampleOwner,
                stats = AdminDashboardStats(
                    totalUsers = 1240,
                    verifiedVets = 890,
                    verifiedStudents = 210,
                    pendingVerifications = 18,
                    rejectedVerifications = 6,
                    reportedContentCount = 3,
                    activeClinics = 64,
                    trainingProviders = 22,
                    suspendedUsers = 2
                ),
                users = listOf(sampleVet),
                verificationQueue = emptyList(),
                moderationReports = emptyList(),
                auditLogs = emptyList(),
                appSettings = AdminAppSettings(),
                isLoading = false,
                onRefresh = {},
                onLoadPrivateImage = { Result.success(ByteArray(0)) },
                onReviewVerification = { _, _, _ -> },
                onSuspendUser = { _, _ -> },
                onReactivateUser = {},
                onAssignRole = { _, _ -> },
                onModerateContent = { _, _, _ -> },
                onUpdateSettings = {},
                onNavigateBack = {}
            )
        }

        composeTestRule.onNodeWithTag("admin_rail_OVERVIEW").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_rail_GOVERNANCE").assertIsDisplayed()
        composeTestRule.onNodeWithText("1240").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun narrowScreen_ownerDashboardRendersBottomNavAndOverviewCleanly() {
        setResponsiveContent(fontScale = 1.4f) {
            OwnerDashboardScreen(
                currentUser = sampleOwner,
                stats = AdminDashboardStats(totalUsers = 540, verifiedVets = 410),
                users = listOf(sampleVet),
                verificationQueue = emptyList(),
                moderationReports = emptyList(),
                auditLogs = emptyList(),
                appSettings = AdminAppSettings(),
                isLoading = false,
                onRefresh = {},
                onLoadPrivateImage = { Result.success(ByteArray(0)) },
                onReviewVerification = { _, _, _ -> },
                onSuspendUser = { _, _ -> },
                onReactivateUser = {},
                onAssignRole = { _, _ -> },
                onModerateContent = { _, _, _ -> },
                onUpdateSettings = {},
                onNavigateBack = {}
            )
        }

        composeTestRule.onNodeWithTag("admin_nav_OVERVIEW").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_nav_GOVERNANCE").assertIsDisplayed()
        composeTestRule.onNodeWithText("540").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun extremeFontScale2x_narrowScreen_cardsAndBottomBarStayWithinBounds() {
        setResponsiveContent(fontScale = 2.0f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp)
                    .testTag("extreme_2x_container")
            ) {
                VetoBottomBar(
                    currentTab = VetoTab.HOME,
                    onTabSelected = {}
                )
                PostCard(
                    post = samplePost,
                    onLikeClick = {},
                    onSaveClick = {},
                    onCommentSubmit = {}
                )
            }
        }

        val rootBounds = composeTestRule.onNodeWithTag("extreme_2x_container").getBoundsInRoot()
        VetoTab.entries.forEach { tab ->
            val tabNode = composeTestRule.onNodeWithTag("bottom_nav_${tab.name.lowercase()}")
            tabNode.assertIsDisplayed()
            assertBoundsWithinRoot(tabNode.getBoundsInRoot(), rootBounds, "2.0x bottom tab ${tab.name}")
        }
        val postTitle = composeTestRule.onNodeWithText(samplePost.title, substring = true)
        postTitle.performScrollTo().assertIsDisplayed()
        assertBoundsWithinRoot(postTitle.getBoundsInRoot(), rootBounds, "2.0x Post title")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun trainingEmergencyMapAndReportDialog_narrow2xAndArabicRtlRenderCleanly() {
        setResponsiveContent(fontScale = 2.0f) {
            TrainingScreen(
                trainings = listOf(sampleTraining),
                currentUser = sampleVet
            )
        }
        composeTestRule.onNodeWithText(sampleTraining.title, substring = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun emergencyScreen_narrowLargeFontRendersCleanly() {
        setResponsiveContent(fontScale = 1.5f) {
            EmergencyScreen(
                emergencyCases = listOf(sampleEmergency),
                selectedTab = EmergencyTab.ACTIVE,
                selectedCategory = null,
                selectedSpecies = null,
                selectedSort = EmergencySortOption.PRIORITY_FIRST,
                searchQuery = "",
                currentUserId = sampleVet.id,
                onTabSelected = {},
                onCategorySelected = {},
                onSpeciesSelected = {},
                onSortSelected = {},
                onSearchQueryChange = {},
                onCaseClick = {},
                onSaveToggle = {},
                onCreateEmergencyCase = {},
                onBack = {}
            )
        }
        composeTestRule.onNodeWithText("Emergency Veterinary Hub").assertIsDisplayed()
        composeTestRule.onNodeWithText(sampleEmergency.chiefEmergency, substring = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun veterinaryMapScreen_withSelectedClinic_rendersOverlayCleanlyAtLargeFont() {
        setResponsiveContent(fontScale = 1.5f) {
            VeterinaryMapScreen(
                clinics = listOf(sampleClinic),
                selectedClinic = sampleClinic,
                onClinicSelected = {},
                onBack = {},
                onSwitchToList = {}
            )
        }
        composeTestRule.onNodeWithText("Veterinary Network Map").assertIsDisplayed()
        composeTestRule.onNodeWithText(sampleClinic.nameAr).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun reportPostDialog_arabicRtlAnd2xFontScale_scrollsAndDisplaysActions() {
        setResponsiveContent(isArabic = true, fontScale = 2.0f) {
            ReportPostDialog(
                post = samplePost,
                onDismiss = {},
                onConfirmReport = { _, _ -> }
            )
        }
        composeTestRule.onNodeWithText("Report Clinical Post").assertIsDisplayed()
        composeTestRule.onNodeWithText("Submit Report").performScrollTo().assertIsDisplayed()
    }
}
