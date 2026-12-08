package com.example

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.models.User
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.VetoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BrandingAndIconVerificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleUser = User(
        id = "usr_brand_test",
        name = "Dr. Sarah Ahmed",
        title = "Small Animal Surgeon",
        specialty = "Soft Tissue Surgery",
        userType = UserType.SPECIALIST,
        location = "Cairo, Egypt",
        avatarInitials = "SA",
        verificationStatus = VerificationStatus.VERIFIED
    )

    @Test
    fun launcher_icon_resources_resolve_as_adaptive_icons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val launcherDrawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val roundLauncherDrawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        val fgDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
        val bgDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)
        val mascotDrawable = ContextCompat.getDrawable(context, R.drawable.veto_mascot_icon_1794778361848)

        assertNotNull(launcherDrawable)
        assertNotNull(roundLauncherDrawable)
        assertNotNull(fgDrawable)
        assertNotNull(bgDrawable)
        assertNotNull(mascotDrawable)
        assertTrue(launcherDrawable is AdaptiveIconDrawable)
        assertTrue(roundLauncherDrawable is AdaptiveIconDrawable)
    }

    @Test
    fun branding_strings_preserve_exact_credit_in_english_and_arabic() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Veto", context.getString(R.string.app_name))
        assertEquals("by Dr. Mahmoud Sabry", context.getString(R.string.app_credit_author))

        val arConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("ar"))
        }
        val arContext = context.createConfigurationContext(arConfig)
        assertEquals("Veto", arContext.getString(R.string.app_name))
        assertEquals("by Dr. Mahmoud Sabry", arContext.getString(R.string.app_credit_author))
        assertEquals("حول تطبيق VETO", arContext.getString(R.string.about_veto_title))
    }

    @Test
    fun home_screen_displays_subtle_footer_branding_credit() {
        composeTestRule.setContent {
            VetoTheme {
                HomeScreen(
                    currentUser = sampleUser,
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
            }
        }

        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasTestTag("home_branding_credit"))

        composeTestRule.onNodeWithTag("home_branding_credit")
            .assertIsDisplayed()
            .assertTextEquals("by Dr. Mahmoud Sabry")
    }

    @Test
    fun profile_screen_displays_about_veto_card_with_branding_credit() {
        composeTestRule.setContent {
            VetoTheme {
                ProfileScreen(
                    user = sampleUser,
                    cases = emptyList(),
                    posts = emptyList(),
                    onCaseClick = {},
                    onLikePost = {},
                    onSavePost = {},
                    onLikeCase = {},
                    onSaveCase = {}
                )
            }
        }

        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasTestTag("about_branding_credit"))

        composeTestRule.onNodeWithText("About VETO").assertIsDisplayed()
        composeTestRule.onNodeWithTag("about_branding_credit")
            .assertIsDisplayed()
            .assertTextEquals("by Dr. Mahmoud Sabry")
    }
}
