package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.ui.screens.auth.LoginScreen
import com.example.ui.theme.VetoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoginScreenUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun renderLoginScreen(
        isLoading: Boolean = false,
        errorMessage: String? = null,
        darkTheme: Boolean = false,
        fontScale: Float = 1.0f,
        onLoginSubmit: (String, String) -> Unit = { _, _ -> },
        onNavigateToRegister: () -> Unit = {},
        onNavigateToForgotPassword: () -> Unit = {}
    ) {
        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density,
                    fontScale = fontScale
                )
            ) {
                VetoTheme(darkTheme = darkTheme) {
                    LoginScreen(
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        onLoginSubmit = onLoginSubmit,
                        onNavigateToRegister = onNavigateToRegister,
                        onNavigateToForgotPassword = onNavigateToForgotPassword,
                        onQuickDemoLogin = {},
                        showDemoAccounts = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun assertAllCoreLoginElementsReadableAndUnclipped() {
        composeTestRule.onNodeWithText("VETO").assertIsDisplayed()
        composeTestRule.onNodeWithText("Veterinary Professional Network").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sign In to Your Account").assertIsDisplayed()

        val emailNode = composeTestRule.onNodeWithTag("login_email_field")
        emailNode.performScrollTo().assertIsDisplayed()
        val emailBounds = emailNode.getBoundsInRoot()
        assertTrue("Email field width should be >= 180.dp", (emailBounds.right - emailBounds.left) >= 180.dp)
        assertTrue("Email field height should be >= 52.dp", (emailBounds.bottom - emailBounds.top) >= 52.dp)

        val passwordNode = composeTestRule.onNodeWithTag("login_password_field")
        passwordNode.performScrollTo().assertIsDisplayed()
        val passwordBounds = passwordNode.getBoundsInRoot()
        assertTrue("Password field width should be >= 180.dp", (passwordBounds.right - passwordBounds.left) >= 180.dp)
        assertTrue("Password field height should be >= 52.dp", (passwordBounds.bottom - passwordBounds.top) >= 52.dp)

        composeTestRule.onNodeWithText("Email Address", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Password", useUnmergedTree = true).assertIsDisplayed()

        val forgotNode = composeTestRule.onNodeWithTag("login_forgot_password_button")
        forgotNode.performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Forgot Password?", useUnmergedTree = true).assertIsDisplayed()

        val submitNode = composeTestRule.onNodeWithTag("login_submit_button")
        submitNode.performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Sign In", useUnmergedTree = true).assertIsDisplayed()

        val registerNode = composeTestRule.onNodeWithTag("login_register_button")
        registerNode.performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Create an Account", useUnmergedTree = true).assertIsDisplayed()

        val brandingNode = composeTestRule.onNodeWithTag("login_branding_credit")
        brandingNode.performScrollTo().assertIsDisplayed()
        brandingNode.assertTextEquals("By Dr. Mahmoud Sabry")

        val brandingBounds = brandingNode.getBoundsInRoot()
        val submitBounds = submitNode.getBoundsInRoot()
        assertTrue(
            "Branding must appear below Sign In button at bottom of screen",
            brandingBounds.top > submitBounds.bottom
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun standardPhone_displaysAllTextAndBottomBrandingAtBottom() {
        renderLoginScreen()
        assertAllCoreLoginElementsReadableAndUnclipped()

        val scrollBounds = composeTestRule.onNodeWithTag("login_scroll_container").getBoundsInRoot()
        val brandingBounds = composeTestRule.onNodeWithTag("login_branding_credit").getBoundsInRoot()
        assertTrue(
            "On standard phone, bottom branding should anchor near bottom of screen",
            brandingBounds.bottom >= scrollBounds.bottom - 48.dp
        )
        // Verify horizontal centering
        val leftMargin = brandingBounds.left - scrollBounds.left
        val rightMargin = scrollBounds.right - brandingBounds.right
        val delta = kotlin.math.abs((leftMargin - rightMargin).value)
        assertTrue("Branding should be horizontally centered (delta=$delta)", delta < 2f)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp")
    fun smallCompactPhone_keepsAllInputsLabelsButtonAndBrandingVisible() {
        renderLoginScreen()
        assertAllCoreLoginElementsReadableAndUnclipped()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w640dp-h360dp-land")
    fun landscapeShortScreen_scrollsCleanlySoNothingIsCutOff() {
        renderLoginScreen()
        assertAllCoreLoginElementsReadableAndUnclipped()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h1024dp")
    fun tabletScreen_centersCardAndAnchorsBrandingAtBottom() {
        renderLoginScreen()
        assertAllCoreLoginElementsReadableAndUnclipped()

        val emailBounds = composeTestRule.onNodeWithTag("login_email_field").getBoundsInRoot()
        val width = emailBounds.right - emailBounds.left
        assertTrue("Tablet login card should constrain max width for readability (width=$width)", width <= 460.dp)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun darkThemeAndLargeFontScale_preserveVisibilityAndValidationFlow() {
        var submittedEmail: String? = null
        var submittedPass: String? = null
        var forgotClicked = false
        var registerClicked = false

        renderLoginScreen(
            darkTheme = true,
            fontScale = 1.4f,
            errorMessage = "Invalid veterinary credentials. Please try again.",
            onLoginSubmit = { email, pass ->
                submittedEmail = email
                submittedPass = pass
            },
            onNavigateToForgotPassword = { forgotClicked = true },
            onNavigateToRegister = { registerClicked = true }
        )

        composeTestRule.onNodeWithTag("login_error_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Invalid veterinary credentials. Please try again.").assertIsDisplayed()

        assertAllCoreLoginElementsReadableAndUnclipped()

        // Test validation errors on empty submit
        composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Email address is required", substring = true).assertIsDisplayed()

        // Enter valid email & password and verify input text + submission
        composeTestRule.onNodeWithTag("login_email_field").performScrollTo().performTextInput("  dr.mahmoud@veto.app ")
        composeTestRule.onNodeWithTag("login_password_field").performScrollTo().performTextInput("VetSecure123")
        composeTestRule.onNodeWithTag("login_password_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("  dr.mahmoud@veto.app ", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("dr.mahmoud@veto.app", submittedEmail)
        assertEquals("VetSecure123", submittedPass)

        composeTestRule.onNodeWithTag("login_forgot_password_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("login_register_button").performScrollTo().performClick()
        assertTrue(forgotClicked)
        assertTrue(registerClicked)
    }
}
