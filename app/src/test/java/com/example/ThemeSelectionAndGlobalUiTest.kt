package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.preferences.AppTheme
import com.example.core.preferences.AppearanceMode
import com.example.core.preferences.AppearancePreferencesStore
import com.example.models.MarketplaceCategory
import com.example.models.MarketplaceSortOption
import com.example.models.Species
import com.example.models.User
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.example.ui.components.VetoBottomNavigation
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TrainingScreen
import com.example.ui.screens.auth.LoginScreen
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalVetoColors
import com.example.ui.theme.VetoBlueBackgroundLight
import com.example.ui.theme.VetoBlueNavy
import com.example.ui.theme.VetoBluePrimary
import com.example.ui.theme.VetoBlueSecondary
import com.example.ui.theme.VetoPinkBackgroundLight
import com.example.ui.theme.VetoPinkDeep
import com.example.ui.theme.VetoPinkPrimary
import com.example.ui.theme.VetoPinkSecondary
import com.example.ui.theme.VetoPrimary
import com.example.ui.theme.VetoTheme
import com.example.ui.viewmodel.CommunitySubTab
import com.example.ui.viewmodel.MarketplaceTab
import com.example.ui.viewmodel.VetoTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ThemeSelectionAndGlobalUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testUser = User(
        id = "usr_theme_tester",
        name = "Dr. Nadia Hassan",
        title = "Small Animal Veterinarian",
        specialty = "Internal Medicine",
        userType = UserType.VETERINARIAN,
        location = "Cairo, Egypt",
        avatarInitials = "NH",
        verificationStatus = VerificationStatus.VERIFIED
    )

    @Test
    fun vetoTheme_defaultsToBlueThemeTokens() {
        var resolvedTheme: AppTheme? = null
        var primaryColor: Color? = null
        var backgroundColor: Color? = null

        composeTestRule.setContent {
            VetoTheme {
                resolvedTheme = LocalAppTheme.current
                primaryColor = VetoPrimary
                backgroundColor = MaterialTheme.colorScheme.background
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(AppTheme.BLUE, resolvedTheme)
        assertEquals(VetoBluePrimary, primaryColor)
        assertEquals(VetoBlueBackgroundLight, backgroundColor)
    }

    @Test
    fun vetoTheme_appliesAllFourThemeAndBrightnessCombinations() {
        var selectedTheme by mutableStateOf(AppTheme.BLUE)
        var darkMode by mutableStateOf(false)

        var observedTheme: AppTheme? = null
        var observedDark: Boolean? = null
        var observedPrimary: Color? = null
        var observedSecondary: Color? = null
        var observedTertiary: Color? = null
        var observedBackground: Color? = null

        composeTestRule.setContent {
            VetoTheme(darkTheme = darkMode, appTheme = selectedTheme) {
                observedTheme = LocalAppTheme.current
                observedDark = LocalIsDarkTheme.current
                observedPrimary = LocalVetoColors.current.primary
                observedSecondary = LocalVetoColors.current.secondary
                observedTertiary = LocalVetoColors.current.tertiary
                observedBackground = LocalVetoColors.current.background
            }
        }

        // 1. Blue + Light
        composeTestRule.waitForIdle()
        assertEquals(AppTheme.BLUE, observedTheme)
        assertEquals(false, observedDark)
        assertEquals(VetoBluePrimary, observedPrimary)
        assertEquals(VetoBlueNavy, observedSecondary)
        assertEquals(VetoBlueSecondary, observedTertiary)
        assertEquals(VetoBlueBackgroundLight, observedBackground)

        // 2. Blue + Dark
        darkMode = true
        composeTestRule.waitForIdle()
        assertEquals(AppTheme.BLUE, observedTheme)
        assertEquals(true, observedDark)
        val blueDarkBg = observedBackground
        assertNotEquals(VetoBlueBackgroundLight, blueDarkBg)

        // 3. Pink + Light
        selectedTheme = AppTheme.PINK
        darkMode = false
        composeTestRule.waitForIdle()
        assertEquals(AppTheme.PINK, observedTheme)
        assertEquals(false, observedDark)
        assertEquals(VetoPinkPrimary, observedPrimary)
        assertEquals(VetoPinkDeep, observedSecondary)
        assertEquals(VetoPinkSecondary, observedTertiary)
        assertEquals(VetoPinkBackgroundLight, observedBackground)

        // 4. Pink + Dark
        darkMode = true
        composeTestRule.waitForIdle()
        assertEquals(AppTheme.PINK, observedTheme)
        assertEquals(true, observedDark)
        assertNotEquals(VetoPinkBackgroundLight, observedBackground)
        assertNotEquals(blueDarkBg, observedBackground)
    }

    @Test
    fun profileScreen_switchesBetweenBlueAndPinkImmediatelyWithPreviewAndSelectedState() {
        var currentTheme by mutableStateOf(AppTheme.BLUE)
        var observedPrimaryColor: Color? = null

        composeTestRule.setContent {
            VetoTheme(darkTheme = false, appTheme = currentTheme) {
                observedPrimaryColor = VetoPrimary
                ProfileScreen(
                    user = testUser,
                    cases = emptyList(),
                    posts = emptyList(),
                    onCaseClick = {},
                    onLikePost = {},
                    onSavePost = {},
                    onLikeCase = {},
                    onSaveCase = {},
                    appearanceMode = AppearanceMode.LIGHT,
                    appTheme = currentTheme,
                    onAppThemeSelected = { currentTheme = it }
                )
            }
        }

        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasTestTag("appearance_theme_selector"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("app_theme_BLUE").assertIsDisplayed().assertIsSelected()
        composeTestRule.onNodeWithTag("app_theme_PINK").assertIsDisplayed().assertIsNotSelected()
        composeTestRule.onNodeWithTag("app_theme_preview_BLUE", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_theme_preview_PINK", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_theme_selected_icon_BLUE", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(VetoBluePrimary, observedPrimaryColor)

        // Tap Pink Theme -> updates immediately without restart
        composeTestRule.onNodeWithTag("app_theme_PINK").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppTheme.PINK, currentTheme)
        assertEquals(VetoPinkPrimary, observedPrimaryColor)
        composeTestRule.onNodeWithTag("app_theme_PINK").assertIsSelected()
        composeTestRule.onNodeWithTag("app_theme_BLUE").assertIsNotSelected()
        composeTestRule.onNodeWithTag("app_theme_selected_icon_PINK", useUnmergedTree = true).assertIsDisplayed()

        // Tap Blue Theme -> restores Blue immediately
        composeTestRule.onNodeWithTag("app_theme_BLUE").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppTheme.BLUE, currentTheme)
        assertEquals(VetoBluePrimary, observedPrimaryColor)
        composeTestRule.onNodeWithTag("app_theme_BLUE").assertIsSelected()
        composeTestRule.onNodeWithTag("app_theme_PINK").assertIsNotSelected()
    }

    @Test
    fun persistedPinkTheme_isRestoredAcrossUiRecreation() {
        val restoredTheme = runBlocking {
            val prefsFile = tempFolder.newFile("ui_restore_theme.preferences_pb")
            val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { prefsFile })
            val store1 = AppearancePreferencesStore(ds1)
            store1.setAppTheme(AppTheme.PINK)
            scope1.cancel()

            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { prefsFile })
            val restoredStore = AppearancePreferencesStore(ds2)
            val theme = restoredStore.appThemeFlow.first()
            scope2.cancel()
            theme
        }

        var observedPrimary: Color? = null
        composeTestRule.setContent {
            VetoTheme(darkTheme = false, appTheme = restoredTheme) {
                observedPrimary = VetoPrimary
                ProfileScreen(
                    user = testUser,
                    cases = emptyList(),
                    posts = emptyList(),
                    onCaseClick = {},
                    onLikePost = {},
                    onSavePost = {},
                    onLikeCase = {},
                    onSaveCase = {},
                    appTheme = restoredTheme
                )
            }
        }
        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasTestTag("appearance_theme_selector"))
        composeTestRule.waitForIdle()

        assertEquals(AppTheme.PINK, restoredTheme)
        assertEquals(VetoPinkPrimary, observedPrimary)
        composeTestRule.onNodeWithTag("app_theme_PINK").assertIsSelected()
    }

    @Test
    fun arabicRtl_profileDisplaysLocalizedBlueAndPinkThemeSelectors() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val arConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("ar"))
        }
        val arContext = baseContext.createConfigurationContext(arConfig)
        var selectedTheme by mutableStateOf(AppTheme.BLUE)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides arContext,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                VetoTheme(appTheme = selectedTheme) {
                    ProfileScreen(
                        user = testUser,
                        cases = emptyList(),
                        posts = emptyList(),
                        onCaseClick = {},
                        onLikePost = {},
                        onSavePost = {},
                        onLikeCase = {},
                        onSaveCase = {},
                        appTheme = selectedTheme,
                        onAppThemeSelected = { selectedTheme = it }
                    )
                }
            }
        }

        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasTestTag("appearance_theme_selector"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("المظهر الأزرق", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("المظهر الوردي", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("app_theme_PINK").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppTheme.PINK, selectedTheme)
    }

    @Test
    fun allCoreScreensAndSixBottomNavTabs_renderCleanlyInPinkLightAndDarkModes() {
        var activeTheme by mutableStateOf(AppTheme.PINK)
        var activeDark by mutableStateOf(false)
        var activeScreen by mutableStateOf("bottom_nav")

        composeTestRule.setContent {
            VetoTheme(darkTheme = activeDark, appTheme = activeTheme) {
                when (activeScreen) {
                    "bottom_nav" -> VetoBottomNavigation(
                        currentTab = VetoTab.HOME,
                        onTabSelected = {},
                        onAiAssistantClick = {}
                    )
                    "home" -> HomeScreen(
                        currentUser = testUser,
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
                        onSaveCase = {}
                    )
                    "community" -> CommunityScreen(
                        subTab = CommunitySubTab.LATEST,
                        onSubTabSelected = {},
                        selectedSpecies = null,
                        onSpeciesSelected = {},
                        selectedHashtag = null,
                        onHashtagSelected = {},
                        selectedCategory = null,
                        onCategorySelected = {},
                        posts = emptyList(),
                        clinicalCases = emptyList(),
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
                    "training" -> TrainingScreen(trainings = emptyList())
                    "marketplace" -> MarketplaceScreen(
                        listings = emptyList(),
                        currentUserId = testUser.id,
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
                    "login" -> LoginScreen(
                        isLoading = false,
                        errorMessage = null,
                        onLoginSubmit = { _, _ -> },
                        onNavigateToRegister = {},
                        onNavigateToForgotPassword = {},
                        onQuickDemoLogin = {}
                    )
                }
            }
        }

        // Verify all 6 bottom navigation tabs render in Pink Light & Dark
        listOf(false, true).forEach { isDark ->
            activeDark = isDark
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
            composeTestRule.onNodeWithTag("bottom_nav_community").assertIsDisplayed()
            composeTestRule.onNodeWithTag("bottom_nav_training").assertIsDisplayed()
            composeTestRule.onNodeWithTag("bottom_nav_veto_ai").assertIsDisplayed()
            composeTestRule.onNodeWithTag("bottom_nav_marketplace").assertIsDisplayed()
            composeTestRule.onNodeWithTag("bottom_nav_profile").assertIsDisplayed()
        }

        // Verify Home, Community, Training, Marketplace, and Login render cleanly in Pink Light & Dark
        listOf("home", "community", "training", "marketplace", "login").forEach { screen ->
            activeScreen = screen
            activeDark = false
            composeTestRule.waitForIdle()
            activeDark = true
            composeTestRule.waitForIdle()
        }
    }
}
