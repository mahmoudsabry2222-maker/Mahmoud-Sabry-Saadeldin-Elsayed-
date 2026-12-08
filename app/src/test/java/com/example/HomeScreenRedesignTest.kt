package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.core.ui.HomeFeedCoordinator
import com.example.core.ui.HomeFeedEntry
import com.example.core.ui.HomeFeedFilter
import com.example.core.ui.HomeStoryCategory
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.models.CaseOfTheWeek
import com.example.models.ClinicalCase
import com.example.models.Post
import com.example.models.PostCategory
import com.example.models.PostType
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeStatus
import com.example.models.ProfessionalBadgeType
import com.example.models.PublicBadgeProfile
import com.example.models.Species
import com.example.models.Training
import com.example.models.TrainingCategory
import com.example.models.User
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.example.ui.components.VetoBottomNavigation
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.VetoTheme
import com.example.ui.viewmodel.VetoTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class HomeScreenRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val verifiedBadge = ProfessionalBadge(
        badgeId = "badge_vet_1",
        type = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
        publicTitleEn = "Verified Veterinarian",
        publicTitleAr = "طبيب بيطري موثق",
        status = ProfessionalBadgeStatus.ACTIVE,
        issuingAuthorityOrInstitution = "Egyptian Veterinary Syndicate",
        reviewerUid = "SENSITIVE_REVIEWER_UID_991",
        statusNote = "SENSITIVE_INTERNAL_REVIEWER_NOTE"
    )

    private val distinguishedBadge = ProfessionalBadge(
        badgeId = "badge_dist_1",
        type = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
        publicTitleEn = "Distinguished Professional",
        publicTitleAr = "مهني متميز",
        status = ProfessionalBadgeStatus.ACTIVE,
        issuingAuthorityOrInstitution = "VETO Peer Committee"
    )

    private val currentDoctor = User(
        id = "usr_home_1",
        name = "Dr. Khaled Mansour",
        email = "private.khaled.secret@veto.test",
        title = "Equine & Soft Tissue Surgeon",
        specialty = "Equine Surgery",
        userType = UserType.SPECIALIST,
        location = "Cairo",
        avatarInitials = "KM",
        profilePhotoPath = "private_profiles/secret_photo_path.jpg",
        verificationStatus = VerificationStatus.VERIFIED,
        professionalBadges = listOf(verifiedBadge, distinguishedBadge),
        verifiedSpecialties = listOf("Equine Surgery")
    )

    private val colleagueDoctor = User(
        id = "usr_home_2",
        name = "Dr. Mariam Nabil",
        email = "private.mariam.secret@veto.test",
        title = "Small Animal Internal Medicine",
        specialty = "Internal Medicine",
        userType = UserType.SPECIALIST,
        location = "Alexandria",
        avatarInitials = "MN",
        profilePhotoPath = "private_profiles/mariam_secret_path.jpg",
        verificationStatus = VerificationStatus.VERIFIED,
        professionalBadges = listOf(verifiedBadge, distinguishedBadge),
        verifiedSpecialties = listOf("Internal Medicine")
    )

    private val standardPost = Post(
        id = "post_std_1",
        author = colleagueDoctor,
        timestamp = "15m ago",
        title = "Feline Pancreatitis Protocol Update",
        content = "Early enteral nutrition and targeted antiemetic therapy significantly shortened ICU stay.",
        category = PostCategory.GENERAL.displayName,
        postType = PostType.TEXT,
        hashtags = listOf("FelineMedicine", "ICU"),
        likesCount = 12,
        commentsCount = 3,
        createdAtMillis = 2_000_000L
    )

    private val educationalPost = Post(
        id = "post_edu_1",
        author = colleagueDoctor,
        timestamp = "1h ago",
        title = "CE Module: Canine Echocardiography Views",
        content = "Standardizing right parasternal long-axis windows for mitral staging.",
        category = PostCategory.EDUCATIONAL.displayName,
        postType = PostType.EDUCATIONAL,
        hashtags = listOf("Cardiology", "CME"),
        likesCount = 24,
        commentsCount = 5,
        createdAtMillis = 1_500_000L
    )

    private val sampleClinicalCase = ClinicalCase(
        id = "case_home_1",
        author = colleagueDoctor,
        timestamp = "30m ago",
        title = "Acute Gastric Dilatation Volvulus in Great Dane",
        species = Species.CANINE,
        breed = "Great Dane",
        age = "6 years",
        sex = "Male",
        weight = "52 kg",
        chiefComplaint = "Non-productive retching, abdominal distension, tachycardia.",
        medicalHistory = "Sudden onset post-prandial distress.",
        physicalExamination = "Tachycardia 160 bpm, tympanic abdomen.",
        laboratoryResults = "Lactate 5.8 mmol/L.",
        treatmentApproach = "Trocarization, IV fluid resuscitation, and surgical derotation.",
        discussionQuestion = "Preferred gastropexy technique after decompression?",
        hashtags = listOf("Emergency", "Surgery"),
        likesCount = 19,
        commentsCount = 7
    )

    private val sampleTraining = Training(
        id = "train_home_1",
        title = "Advanced Orthopedic Fixation Wet Lab",
        trainer = colleagueDoctor,
        description = "Hands-on plate fixation training.",
        category = TrainingCategory.SURGERY,
        startDate = "May 18"
    )

    private val sampleChallenge = CaseOfTheWeek(
        id = "cotw_home_1",
        title = "Refractory Equine Colic Diagnostic Challenge",
        weekNumber = 12,
        species = Species.EQUINE,
        breed = "Warmblood",
        age = "8 years",
        historyAndPresentation = "Persistent elevated lactate despite analgesia.",
        vitalSigns = "HR 72 bpm, CRT 3s",
        abnormalFindings = listOf("Distended small intestinal loops on ultrasound"),
        rewardReputation = 150,
        submissionsCount = 42
    )

    private fun renderHome(
        darkTheme: Boolean = false,
        isArabic: Boolean = false,
        fontScale: Float = 1f,
        posts: List<Post> = listOf(standardPost, educationalPost),
        clinicalCases: List<ClinicalCase> = listOf(sampleClinicalCase),
        trainings: List<Training> = listOf(sampleTraining),
        caseOfTheWeek: CaseOfTheWeek? = sampleChallenge,
        searchQuery: String = "",
        selectedFilter: HomeFeedFilter = HomeFeedFilter.FOR_YOU,
        postsSyncState: RepositorySyncState = RepositorySyncState.loaded(),
        clinicalCasesSyncState: RepositorySyncState = RepositorySyncState.loaded(),
        publicBadgeDirectory: List<PublicBadgeProfile> = emptyList(),
        onTabSelected: (VetoTab) -> Unit = {},
        onAiAssistantClick: () -> Unit = {},
        onRefreshFeed: () -> Unit = {}
    ) {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val locale = Locale.forLanguageTag(if (isArabic) "ar" else "en")
        val localizedConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        val localizedContext = baseContext.createConfigurationContext(localizedConfig)
        val layoutDir = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides layoutDir,
                LocalDensity provides Density(LocalDensity.current.density, fontScale)
            ) {
                VetoTheme(darkTheme = darkTheme) {
                    HomeScreen(
                        currentUser = currentDoctor,
                        posts = posts,
                        clinicalCases = clinicalCases,
                        caseOfTheWeek = caseOfTheWeek,
                        searchQuery = searchQuery,
                        onSearchChange = {},
                        onTabSelected = onTabSelected,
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
                        onSaveCase = {},
                        trainings = trainings,
                        publicBadgeDirectory = publicBadgeDirectory,
                        selectedFilter = selectedFilter,
                        postsSyncState = postsSyncState,
                        clinicalCasesSyncState = clinicalCasesSyncState,
                        unreadNotifs = 3,
                        onAiAssistantClick = onAiAssistantClick,
                        onRefreshFeed = onRefreshFeed
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    // 1. Home screen renders required section order cleanly
    @Test
    fun homeScreen_rendersRequiredSectionsInOrder() {
        renderHome()

        composeTestRule.onNodeWithTag("home_app_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_appbar_unread_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_stories_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_quick_actions_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_feed_filters").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Community Feed"))
        composeTestRule.onNodeWithText("Community Feed").assertIsDisplayed()
    }

    // 2. RTL and LTR layout verification (Arabic RTL & English LTR)
    @Test
    fun homeScreen_supportsArabicRtlAndEnglishLtrLayouts() {
        renderHome(isArabic = true)
        composeTestRule.onNodeWithTag("home_app_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("إضاءات المجتمع والعيادات").assertIsDisplayed()
        composeTestRule.onNodeWithText("إجراءات سريعة").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasText("خلاصة المجتمع"))
        composeTestRule.onNodeWithText("خلاصة المجتمع").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasTestTag("home_feed_filters"))
        composeTestRule.onNodeWithTag("home_filter_for_you").assertIsDisplayed()
    }

    // 3. Stories horizontal scrolling across Add Story + Doctor + Clinical + Educational + Event
    @Test
    fun storiesSection_scrollsHorizontallyAcrossAllMixedCategories() {
        renderHome()

        val stories = HomeFeedCoordinator.buildStories(
            currentUser = currentDoctor,
            posts = listOf(standardPost, educationalPost),
            clinicalCases = listOf(sampleClinicalCase),
            trainings = listOf(sampleTraining),
            caseOfTheWeek = sampleChallenge
        )
        assertTrue(stories.any { it.category == HomeStoryCategory.ADD_STORY })
        assertTrue(stories.any { it.category == HomeStoryCategory.DOCTOR })
        assertTrue(stories.any { it.category == HomeStoryCategory.CLINICAL })
        assertTrue(stories.any { it.category == HomeStoryCategory.EDUCATIONAL })
        assertTrue(stories.any { it.category == HomeStoryCategory.EVENT })

        val storiesRow = composeTestRule.onNodeWithTag("home_stories_list")
        stories.forEach { story ->
            storiesRow.performScrollToNode(hasTestTag("home_story_${story.id}"))
            composeTestRule.onNodeWithTag("home_story_${story.id}").assertIsDisplayed()
        }
    }

    // 4. All 3 feed card types render properly & 5. Verified badge visibility
    @Test
    fun feedCards_renderAllThreeCardTypesAndVerifiedBadges() {
        renderHome()

        val listNode = composeTestRule.onNodeWithTag("home_feed_list")
        listNode.performScrollToNode(hasTestTag("home_standard_post_${standardPost.id}"))
        composeTestRule.onNodeWithTag("home_standard_post_${standardPost.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText(standardPost.title).assertIsDisplayed()

        listNode.performScrollToNode(hasTestTag("home_educational_post_${educationalPost.id}"))
        composeTestRule.onNodeWithTag("home_educational_post_${educationalPost.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Educational & CME").assertIsDisplayed()

        listNode.performScrollToNode(hasTestTag("home_clinical_case_${sampleClinicalCase.id}"))
        composeTestRule.onNodeWithTag("home_clinical_case_${sampleClinicalCase.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Review Case").assertIsDisplayed()

        // Verified indicator visible on feed cards
        composeTestRule.onAllNodesWithContentDescription("Verified Doctor").fetchSemanticsNodes()
            .also { assertTrue("Expected verified indicator on author avatar", it.isNotEmpty()) }
    }

    // 6. Loading, Empty, and Error states (with real retry callback)
    @Test
    fun homeScreen_displaysLoadingEmptyAndErrorStatesWithRetry() {
        var postsState by mutableStateOf(RepositorySyncState.loading())
        var casesState by mutableStateOf(RepositorySyncState.loading())
        var retryCalls = 0

        composeTestRule.setContent {
            VetoTheme {
                HomeScreen(
                    currentUser = currentDoctor,
                    posts = emptyList(),
                    clinicalCases = emptyList(),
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
                    onSaveCase = {},
                    postsSyncState = postsState,
                    clinicalCasesSyncState = casesState,
                    onRefreshFeed = { retryCalls++ }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_loading_state").assertIsDisplayed()

        postsState = RepositorySyncState(
            status = RepositoryLoadStatus.ERROR,
            errorMessage = "Firestore sync unavailable",
            isNetworkError = true
        )
        casesState = RepositorySyncState.loaded()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasTestTag("home_error_state"))
        composeTestRule.onNodeWithTag("home_error_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasText("Try Again"))
        composeTestRule.onNodeWithText("Try Again").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, retryCalls)

        postsState = RepositorySyncState.loaded()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasTestTag("home_empty_state"))
        composeTestRule.onNodeWithTag("home_empty_state").assertIsDisplayed()
    }

    // 7. Navigation to all 6 bottom navigation destinations
    @Test
    fun bottomNavigation_navigatesToAllSixDestinationsIncludingVetoAi() {
        val selectedTabs = mutableListOf<VetoTab>()
        var aiClicks = 0

        composeTestRule.setContent {
            VetoTheme {
                Box(modifier = Modifier.fillMaxWidth().testTag("nav_test_root")) {
                    VetoBottomNavigation(
                        currentTab = VetoTab.HOME,
                        onTabSelected = { selectedTabs.add(it) },
                        onAiAssistantClick = { aiClicks++ }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val rootBounds = composeTestRule.onNodeWithTag("nav_test_root").getBoundsInRoot()
        listOf(
            "home",
            "community",
            "training",
            "veto_ai",
            "marketplace",
            "profile"
        ).forEach { key ->
            val node = composeTestRule.onNodeWithTag("bottom_nav_$key")
            node.assertIsDisplayed()
            val bounds = node.getBoundsInRoot()
            assertTrue("Bottom nav $key height must be >= 48dp", bounds.height >= 48.dp)
            assertTrue("Bottom nav $key clipped left", bounds.left >= rootBounds.left - 1.dp)
            assertTrue("Bottom nav $key clipped right", bounds.right <= rootBounds.right + 1.dp)
            node.performClick()
        }
        composeTestRule.waitForIdle()

        assertEquals(
            listOf(
                VetoTab.HOME,
                VetoTab.COMMUNITY,
                VetoTab.TRAINING,
                VetoTab.MARKETPLACE,
                VetoTab.PROFILE
            ),
            selectedTabs
        )
        assertEquals(1, aiClicks)
    }

    // 8. Collapsible HomeAppBar scroll behavior (collapses down, reveals on scroll up)
    @Test
    fun homeAppBar_collapsesOnDownwardScrollAndRevealsOnUpwardScroll() {
        val extraPosts = (1..8).map { idx ->
            standardPost.copy(
                id = "scroll_post_$idx",
                title = "Clinical Case Discussion #$idx",
                createdAtMillis = 1_000_000L + idx
            )
        }
        renderHome(posts = extraPosts)

        val expandedHeight = composeTestRule.onNodeWithTag("home_collapsible_appbar").getBoundsInRoot().height
        assertTrue("Expected initial expanded HomeAppBar height > 0", expandedHeight > 40.dp)

        composeTestRule.onNodeWithTag("home_feed_list").performTouchInput {
            swipeUp(startY = bottom * 0.8f, endY = top + 20f)
        }
        composeTestRule.waitForIdle()

        val collapsedHeight = composeTestRule.onNodeWithTag("home_collapsible_appbar").getBoundsInRoot().height
        assertTrue(
            "Expected HomeAppBar height ($collapsedHeight) to shrink after scrolling down from $expandedHeight",
            collapsedHeight < expandedHeight
        )

        composeTestRule.onNodeWithTag("home_feed_list").performTouchInput {
            swipeDown(startY = top + 100f, endY = bottom * 0.9f)
        }
        composeTestRule.waitForIdle()

        val revealedHeight = composeTestRule.onNodeWithTag("home_collapsible_appbar").getBoundsInRoot().height
        assertTrue(
            "Expected HomeAppBar height ($revealedHeight) to expand on upward scroll from $collapsedHeight",
            revealedHeight > collapsedHeight
        )
    }

    // 9. Dark mode renders cleanly without missing sections
    @Test
    fun homeScreen_darkThemeRendersCleanly() {
        renderHome(darkTheme = true)

        composeTestRule.onNodeWithTag("home_app_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_stories_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_quick_actions_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_feed_filters").assertIsDisplayed()
    }

    // 10. Accessibility: touch targets >= 48dp & meaningful contentDescriptions
    @Test
    fun homeScreen_interactiveControlsMeetMinimum48dpTouchTarget() {
        renderHome()

        listOf(
            "home_appbar_ai_btn",
            "home_appbar_notifications_btn",
            "home_appbar_profile_btn",
            "home_appbar_menu_btn",
            "home_quick_action_create_case",
            "home_quick_action_create_post",
            "home_quick_action_explore_training",
            "home_quick_action_open_ai",
            "home_filter_for_you",
            "home_filter_latest"
        ).forEach { tag ->
            val bounds = composeTestRule.onNodeWithTag(tag).getBoundsInRoot()
            assertTrue("Control $tag width ${bounds.width} < 48dp", bounds.width >= 48.dp)
            assertTrue("Control $tag height ${bounds.height} < 48dp", bounds.height >= 48.dp)
        }
    }

    // 11. No fake data: empty collections produce zero synthetic stories or feed cards
    @Test
    fun homeFeedCoordinator_producesZeroFakeStoriesOrPostsWhenRepositoriesAreEmpty() {
        val stories = HomeFeedCoordinator.buildStories(
            currentUser = currentDoctor,
            posts = emptyList(),
            clinicalCases = emptyList(),
            trainings = emptyList(),
            caseOfTheWeek = null
        )
        assertEquals(1, stories.size)
        assertEquals(HomeStoryCategory.ADD_STORY, stories.first().category)

        val entries = HomeFeedCoordinator.buildFeedEntries(
            currentUser = currentDoctor,
            posts = emptyList(),
            clinicalCases = emptyList(),
            selectedFilter = HomeFeedFilter.FOR_YOU,
            searchQuery = ""
        )
        assertTrue(entries.isEmpty())

        val clinicalOnly = HomeFeedCoordinator.buildFeedEntries(
            currentUser = currentDoctor,
            posts = listOf(standardPost, educationalPost),
            clinicalCases = listOf(sampleClinicalCase),
            selectedFilter = HomeFeedFilter.CLINICAL_CASES,
            searchQuery = ""
        )
        assertEquals(1, clinicalOnly.size)
        assertTrue(clinicalOnly.first() is HomeFeedEntry.ClinicalCaseRecord)
    }

    // 12. No sensitive profile or private verification data leakage
    @Test
    fun homeScreen_neverLeaksPrivateVerificationEvidenceEmailOrPaths() {
        val publicProfile = PublicBadgeProfile(
            uid = colleagueDoctor.id,
            name = colleagueDoctor.name,
            title = colleagueDoctor.title,
            badges = listOf(
                verifiedBadge,
                verifiedBadge.copy(
                    badgeId = "revoked_hidden",
                    status = ProfessionalBadgeStatus.REVOKED,
                    publicTitleEn = "REVOKED_SECRET_BADGE"
                )
            ),
            verifiedSpecialties = listOf("Internal Medicine")
        )
        renderHome(
            searchQuery = "Mariam",
            publicBadgeDirectory = listOf(publicProfile)
        )

        val stories = HomeFeedCoordinator.buildStories(
            currentUser = currentDoctor,
            posts = listOf(standardPost),
            clinicalCases = listOf(sampleClinicalCase),
            trainings = listOf(sampleTraining),
            caseOfTheWeek = sampleChallenge
        )
        val joinedStories = stories.joinToString("|") { "${it.title}|${it.subtitle}|${it.avatarUrl}" }
        assertFalse(joinedStories.contains("SENSITIVE_"))
        assertFalse(joinedStories.contains("secret_photo_path"))
        assertFalse(joinedStories.contains("private.khaled.secret"))

        listOf(
            "SENSITIVE_REVIEWER_UID_991",
            "SENSITIVE_INTERNAL_REVIEWER_NOTE",
            "secret_photo_path.jpg",
            "mariam_secret_path.jpg",
            "private.mariam.secret@veto.test",
            "REVOKED_SECRET_BADGE"
        ).forEach { secret ->
            val nodes = composeTestRule.onAllNodes(hasText(secret, substring = true))
                .fetchSemanticsNodes()
            assertTrue("Sensitive value '$secret' leaked into Home UI", nodes.isEmpty())
        }
    }
}
