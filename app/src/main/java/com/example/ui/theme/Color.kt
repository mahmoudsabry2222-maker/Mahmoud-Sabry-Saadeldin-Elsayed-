package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.core.preferences.AppTheme

// Canonical Blue Theme Preview Swatches
val VetoBluePrimary = Color(0xFF176B87)
val VetoBluePrimaryDark = Color(0xFF0E4658)
val VetoBlueNavy = Color(0xFF04364A)
val VetoBlueSecondary = Color(0xFF64CCC5)
val VetoBlueBackgroundLight = Color(0xFFF5F7F9)

// Canonical Pink Theme Preview Swatches
val VetoPinkPrimary = Color(0xFFC45E8B)
val VetoPinkDeep = Color(0xFFA63E70)
val VetoPinkSecondary = Color(0xFFE9A4C1)
val VetoPinkBackgroundLight = Color(0xFFFFF5F8)

// Semantic Status & Distinction Tokens (consistent across Blue and Pink themes)
val VetoSuccess = Color(0xFF10B981)
val VetoWarning = Color(0xFFF59E0B)
val VetoError = Color(0xFFEF4444)
val VetoInfo = Color(0xFF0284C7)
val VetoVerifiedBlue = Color(0xFF0284C7)
val VetoPremiumGold = Color(0xFFC6A66A)
val VetoBadgeGold = VetoPremiumGold

// Legacy static dark tokens retained for direct references if needed
val VetoBackgroundDark = Color(0xFF0B131E)
val VetoSurfaceDark = Color(0xFF132030)
val VetoSurfaceVariantDark = Color(0xFF1B2E42)

@Immutable
data class VetoColorPalette(
    val primary: Color,
    val primaryDark: Color,
    val secondary: Color,
    val deepNavy: Color,
    val tertiary: Color,
    val tealAccent: Color,
    val primaryLight: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val surface: Color,
    val cardBackground: Color,
    val surfaceVariant: Color,
    val surfaceSubtle: Color,
    val iceTeal: Color,
    val outline: Color,
    val outlineVariant: Color,
    val border: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textHeading: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val bottomBarSurface: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val premiumGoldContainer: Color,
    val onPremiumGoldContainer: Color
)

val BlueLightVetoColorPalette = VetoColorPalette(
    primary = VetoBluePrimary,
    primaryDark = VetoBluePrimaryDark,
    secondary = VetoBlueNavy,
    deepNavy = VetoBlueNavy,
    tertiary = VetoBlueSecondary,
    tealAccent = Color(0xFF0E8388),
    primaryLight = Color(0xFF8ED8E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EEF5),
    onPrimaryContainer = VetoBlueNavy,
    secondaryContainer = Color(0xFFCCE4ED),
    onSecondaryContainer = Color(0xFF032230),
    tertiaryContainer = Color(0xFFBCEEE9),
    onTertiaryContainer = Color(0xFF00201F),
    background = VetoBlueBackgroundLight,
    surface = Color(0xFFFFFFFF),
    cardBackground = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8F1F3),
    surfaceSubtle = Color(0xFFF8FAFC),
    iceTeal = Color(0xFFE8F1F3),
    outline = Color(0xFFE2E8F0),
    outlineVariant = Color(0xFFF1F5F9),
    border = Color(0xFFE2E8F0),
    cardBorder = Color(0xFFF1F5F9),
    textPrimary = Color(0xFF0F172A),
    textHeading = Color(0xFF1E293B),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    textSubtle = Color(0xFF94A3B8),
    bottomBarSurface = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF92400E),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFFB91C1C),
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF166534),
    infoContainer = Color(0xFFE0F2FE),
    onInfoContainer = Color(0xFF0369A1),
    premiumGoldContainer = Color(0xFFF8F2E4),
    onPremiumGoldContainer = Color(0xFF6E5320)
)

val BlueDarkVetoColorPalette = VetoColorPalette(
    primary = Color(0xFF1F7FA0),
    primaryDark = VetoBluePrimaryDark,
    secondary = Color(0xFF0A435B),
    deepNavy = VetoBlueNavy,
    tertiary = VetoBlueSecondary,
    tealAccent = Color(0xFF289BA1),
    primaryLight = Color(0xFF8ED8E8),
    onPrimary = Color(0xFF003544),
    primaryContainer = VetoBluePrimaryDark,
    onPrimaryContainer = Color(0xFFD3EEF5),
    secondaryContainer = Color(0xFF173142),
    onSecondaryContainer = Color(0xFFCDE9F0),
    tertiaryContainer = Color(0xFF103F3D),
    onTertiaryContainer = Color(0xFFB5EAE6),
    background = Color(0xFF0B131E),
    surface = Color(0xFF132030),
    cardBackground = Color(0xFF162436),
    surfaceVariant = Color(0xFF1C2F45),
    surfaceSubtle = Color(0xFF101C2A),
    iceTeal = Color(0xFF173142),
    outline = Color(0xFF2D4056),
    outlineVariant = Color(0xFF1E3044),
    border = Color(0xFF283A4E),
    cardBorder = Color(0xFF23364B),
    textPrimary = Color(0xFFF1F5F9),
    textHeading = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    textSubtle = Color(0xFF7D90A5),
    bottomBarSurface = Color(0xFF111C2B),
    warningContainer = Color(0xFF3B2A12),
    onWarningContainer = Color(0xFFFCD34D),
    errorContainer = Color(0xFF3A181D),
    onErrorContainer = Color(0xFFFCA5A5),
    successContainer = Color(0xFF123326),
    onSuccessContainer = Color(0xFF6EE7B7),
    infoContainer = Color(0xFF123047),
    onInfoContainer = Color(0xFF7DD3FC),
    premiumGoldContainer = Color(0xFF2D2415),
    onPremiumGoldContainer = Color(0xFFE5C88B)
)

val PinkLightVetoColorPalette = VetoColorPalette(
    primary = VetoPinkPrimary,
    primaryDark = VetoPinkDeep,
    secondary = VetoPinkDeep,
    deepNavy = VetoPinkDeep,
    tertiary = VetoPinkSecondary,
    tealAccent = Color(0xFFB44B79),
    primaryLight = Color(0xFFF7CBE0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFBE1EC),
    onPrimaryContainer = Color(0xFF5D1839),
    secondaryContainer = Color(0xFFF5D0E0),
    onSecondaryContainer = Color(0xFF4A122C),
    tertiaryContainer = Color(0xFFFDEBF2),
    onTertiaryContainer = Color(0xFF5A1D39),
    background = VetoPinkBackgroundLight,
    surface = Color(0xFFFFFFFF),
    cardBackground = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFFCE7F0),
    surfaceSubtle = Color(0xFFFFF9FB),
    iceTeal = Color(0xFFFCE7F0),
    outline = Color(0xFFEED3DF),
    outlineVariant = Color(0xFFF7E5ED),
    border = Color(0xFFEBD0DC),
    cardBorder = Color(0xFFF7E4EC),
    textPrimary = Color(0xFF1F1219),
    textHeading = Color(0xFF2B1420),
    textSecondary = Color(0xFF59414D),
    textMuted = Color(0xFF755967),
    textSubtle = Color(0xFF8E7280),
    bottomBarSurface = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF92400E),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFFB91C1C),
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF166534),
    infoContainer = Color(0xFFE0F2FE),
    onInfoContainer = Color(0xFF0369A1),
    premiumGoldContainer = Color(0xFFF8F2E4),
    onPremiumGoldContainer = Color(0xFF6E5320)
)

val PinkDarkVetoColorPalette = VetoColorPalette(
    primary = VetoPinkPrimary,
    primaryDark = VetoPinkDeep,
    secondary = Color(0xFF8F315E),
    deepNavy = Color(0xFF6E2146),
    tertiary = VetoPinkSecondary,
    tealAccent = Color(0xFFD16D98),
    primaryLight = Color(0xFFF3B2CE),
    onPrimary = Color(0xFF4F1330),
    primaryContainer = Color(0xFF7D2750),
    onPrimaryContainer = Color(0xFFFDE4EE),
    secondaryContainer = Color(0xFF3E1C2D),
    onSecondaryContainer = Color(0xFFF9D8E6),
    tertiaryContainer = Color(0xFF54253B),
    onTertiaryContainer = Color(0xFFFCE7F0),
    background = Color(0xFF140B10),
    surface = Color(0xFF1E1118),
    cardBackground = Color(0xFF24151D),
    surfaceVariant = Color(0xFF2F1B26),
    surfaceSubtle = Color(0xFF190E14),
    iceTeal = Color(0xFF3B1D2C),
    outline = Color(0xFF522D40),
    outlineVariant = Color(0xFF381E2B),
    border = Color(0xFF472636),
    cardBorder = Color(0xFF3D202F),
    textPrimary = Color(0xFFFDF2F6),
    textHeading = Color(0xFFFFF5F8),
    textSecondary = Color(0xFFE4C5D3),
    textMuted = Color(0xFFBFA0AF),
    textSubtle = Color(0xFF9E7B8C),
    bottomBarSurface = Color(0xFF1A0E15),
    warningContainer = Color(0xFF3B2A12),
    onWarningContainer = Color(0xFFFCD34D),
    errorContainer = Color(0xFF3A181D),
    onErrorContainer = Color(0xFFFCA5A5),
    successContainer = Color(0xFF123326),
    onSuccessContainer = Color(0xFF6EE7B7),
    infoContainer = Color(0xFF123047),
    onInfoContainer = Color(0xFF7DD3FC),
    premiumGoldContainer = Color(0xFF2D2415),
    onPremiumGoldContainer = Color(0xFFE5C88B)
)

// Backward-compatible aliases
val LightVetoColorPalette = BlueLightVetoColorPalette
val DarkVetoColorPalette = BlueDarkVetoColorPalette

fun resolveVetoColorPalette(appTheme: AppTheme, darkTheme: Boolean): VetoColorPalette {
    return when (appTheme) {
        AppTheme.BLUE -> if (darkTheme) BlueDarkVetoColorPalette else BlueLightVetoColorPalette
        AppTheme.PINK -> if (darkTheme) PinkDarkVetoColorPalette else PinkLightVetoColorPalette
    }
}

val LocalVetoColors = staticCompositionLocalOf { BlueLightVetoColorPalette }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalAppTheme = staticCompositionLocalOf { AppTheme.BLUE }

val VetoPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.primary

val VetoPrimaryDark: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.primaryDark

val VetoSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.secondary

val VetoDeepNavy: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.deepNavy

val VetoTertiary: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.tertiary

val VetoTealAccent: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.tealAccent

val VetoPrimaryLight: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.primaryLight

val VetoPrimaryContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.primaryContainer

val VetoOnPrimaryContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.onPrimaryContainer

val VetoBackground: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.background

val VetoSurface: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.surface

val VetoCardBackground: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.cardBackground

val VetoSurfaceVariant: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.surfaceVariant

val VetoSurfaceSubtle: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.surfaceSubtle

val VetoIceTeal: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.iceTeal

val VetoOutline: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.outline

val VetoOutlineVariant: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.outlineVariant

val VetoBorder: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.border

val VetoCardBorder: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.cardBorder

val VetoTextPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.textPrimary

val VetoTextHeading: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.textHeading

val VetoTextSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.textSecondary

val VetoTextMuted: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.textMuted

val VetoTextSubtle: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.textSubtle

val VetoBottomBarSurface: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.bottomBarSurface

val VetoWarningContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.warningContainer

val VetoOnWarningContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.onWarningContainer

val VetoErrorContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.errorContainer

val VetoOnErrorContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.onErrorContainer

val VetoSuccessContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.successContainer

val VetoOnSuccessContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.onSuccessContainer

val VetoInfoContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.infoContainer

val VetoOnInfoContainer: Color
    @Composable @ReadOnlyComposable get() = LocalVetoColors.current.onInfoContainer
