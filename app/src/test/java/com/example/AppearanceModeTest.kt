package com.example

import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.core.preferences.AppTheme
import com.example.core.preferences.AppearanceMode
import com.example.core.preferences.AppearancePreferencesStore
import com.example.core.preferences.resolveIsDarkTheme
import com.example.ui.theme.VetoBadgeGold
import com.example.ui.theme.VetoBlueBackgroundLight
import com.example.ui.theme.VetoBlueNavy
import com.example.ui.theme.VetoBluePrimary
import com.example.ui.theme.VetoBlueSecondary
import com.example.ui.theme.VetoError
import com.example.ui.theme.VetoInfo
import com.example.ui.theme.VetoPinkBackgroundLight
import com.example.ui.theme.VetoPinkDeep
import com.example.ui.theme.VetoPinkPrimary
import com.example.ui.theme.VetoPinkSecondary
import com.example.ui.theme.VetoPremiumGold
import com.example.ui.theme.VetoSuccess
import com.example.ui.theme.VetoVerifiedBlue
import com.example.ui.theme.VetoWarning
import com.example.ui.theme.resolveColorScheme
import com.example.ui.theme.resolveVetoColorPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppearanceModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun fromStorageValue_parsesKnownValuesCaseInsensitively() {
        assertEquals(AppearanceMode.LIGHT, AppearanceMode.fromStorageValue("light"))
        assertEquals(AppearanceMode.LIGHT, AppearanceMode.fromStorageValue(" LIGHT "))
        assertEquals(AppearanceMode.DARK, AppearanceMode.fromStorageValue("dark"))
        assertEquals(AppearanceMode.DARK, AppearanceMode.fromStorageValue("DARK"))
        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromStorageValue("system"))
        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromStorageValue("SYSTEM"))
    }

    @Test
    fun fromStorageValue_defaultsNullBlankAndInvalidToSystem() {
        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromStorageValue(null))
        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromStorageValue(""))
        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromStorageValue("   "))
        assertEquals(AppearanceMode.SYSTEM, AppearanceMode.fromStorageValue("oled_night"))
    }

    @Test
    fun appTheme_fromStorageValue_parsesKnownValuesAndDefaultsToBlue() {
        assertEquals(AppTheme.BLUE, AppTheme.fromStorageValue("blue"))
        assertEquals(AppTheme.BLUE, AppTheme.fromStorageValue(" BLUE "))
        assertEquals(AppTheme.PINK, AppTheme.fromStorageValue("pink"))
        assertEquals(AppTheme.PINK, AppTheme.fromStorageValue("PINK"))

        assertEquals(AppTheme.BLUE, AppTheme.fromStorageValue(null))
        assertEquals(AppTheme.BLUE, AppTheme.fromStorageValue(""))
        assertEquals(AppTheme.BLUE, AppTheme.fromStorageValue("   "))
        assertEquals(AppTheme.BLUE, AppTheme.fromStorageValue("purple"))
    }

    @Test
    fun resolveIsDarkTheme_respectsLightDarkAndSystemDefault() {
        assertFalse(resolveIsDarkTheme(AppearanceMode.LIGHT, isSystemDark = false))
        assertFalse(resolveIsDarkTheme(AppearanceMode.LIGHT, isSystemDark = true))

        assertTrue(resolveIsDarkTheme(AppearanceMode.DARK, isSystemDark = false))
        assertTrue(resolveIsDarkTheme(AppearanceMode.DARK, isSystemDark = true))

        assertFalse(resolveIsDarkTheme(AppearanceMode.SYSTEM, isSystemDark = false))
        assertTrue(resolveIsDarkTheme(AppearanceMode.SYSTEM, isSystemDark = true))
    }

    @Test
    fun resolveVetoColorPalette_returnsSpecTokensForAllFourCombinations() {
        val blueLight = resolveVetoColorPalette(AppTheme.BLUE, darkTheme = false)
        assertEquals(VetoBluePrimary, blueLight.primary)
        assertEquals(VetoBlueNavy, blueLight.secondary)
        assertEquals(VetoBlueSecondary, blueLight.tertiary)
        assertEquals(VetoBlueBackgroundLight, blueLight.background)

        val pinkLight = resolveVetoColorPalette(AppTheme.PINK, darkTheme = false)
        assertEquals(VetoPinkPrimary, pinkLight.primary)
        assertEquals(VetoPinkDeep, pinkLight.secondary)
        assertEquals(VetoPinkSecondary, pinkLight.tertiary)
        assertEquals(VetoPinkBackgroundLight, pinkLight.background)

        val blueDark = resolveVetoColorPalette(AppTheme.BLUE, darkTheme = true)
        val pinkDark = resolveVetoColorPalette(AppTheme.PINK, darkTheme = true)
        assertNotEquals(blueLight.background, blueDark.background)
        assertNotEquals(pinkLight.background, pinkDark.background)
        assertNotEquals(blueDark.primary, pinkDark.primary)
        assertNotEquals(blueDark.background, pinkDark.background)

        val blueLightScheme = resolveColorScheme(AppTheme.BLUE, darkTheme = false)
        val pinkLightScheme = resolveColorScheme(AppTheme.PINK, darkTheme = false)
        val blueDarkScheme = resolveColorScheme(AppTheme.BLUE, darkTheme = true)
        val pinkDarkScheme = resolveColorScheme(AppTheme.PINK, darkTheme = true)
        assertEquals(VetoBluePrimary, blueLightScheme.primary)
        assertEquals(VetoPinkPrimary, pinkLightScheme.primary)
        assertNotEquals(blueDarkScheme.background, pinkDarkScheme.background)
        assertNotEquals(blueDarkScheme.primary, pinkDarkScheme.primary)

        // Semantic status & gold tokens stay unchanged
        assertEquals(Color(0xFF10B981), VetoSuccess)
        assertEquals(Color(0xFFF59E0B), VetoWarning)
        assertEquals(Color(0xFFEF4444), VetoError)
        assertEquals(Color(0xFF0284C7), VetoInfo)
        assertEquals(Color(0xFF0284C7), VetoVerifiedBlue)
        assertEquals(Color(0xFFC6A66A), VetoPremiumGold)
        assertEquals(VetoPremiumGold, VetoBadgeGold)
    }

    @Test
    fun appearancePreferencesStore_persistsAppThemeAndRestoresAcrossStoreInstances() = runBlocking {
        val prefsFile = tempFolder.newFile("veto_theme_test.preferences_pb")
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore1 = PreferenceDataStoreFactory.create(
            scope = scope1,
            produceFile = { prefsFile }
        )
        val store1 = AppearancePreferencesStore(dataStore1)

        // Default is BLUE + SYSTEM
        assertEquals(AppTheme.BLUE, store1.appThemeFlow.first())
        assertEquals(AppearanceMode.SYSTEM, store1.appearanceModeFlow.first())

        // Switch to PINK + DARK independently
        store1.setAppTheme(AppTheme.PINK)
        store1.setAppearanceMode(AppearanceMode.DARK)
        assertEquals(AppTheme.PINK, store1.appThemeFlow.first())
        assertEquals(AppearanceMode.DARK, store1.appearanceModeFlow.first())

        scope1.cancel()

        // Simulate app restart with a fresh DataStore + AppearancePreferencesStore pointing at same file
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore2 = PreferenceDataStoreFactory.create(
            scope = scope2,
            produceFile = { prefsFile }
        )
        val store2 = AppearancePreferencesStore(dataStore2)
        assertEquals(AppTheme.PINK, store2.appThemeFlow.first())
        assertEquals(AppearanceMode.DARK, store2.appearanceModeFlow.first())

        // Switch back to BLUE without altering Brightness mode
        store2.setAppTheme(AppTheme.BLUE)
        assertEquals(AppTheme.BLUE, store2.appThemeFlow.first())
        assertEquals(AppearanceMode.DARK, store2.appearanceModeFlow.first())

        scope2.cancel()
    }
}
