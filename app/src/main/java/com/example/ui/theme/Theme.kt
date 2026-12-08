package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import com.example.core.preferences.AppTheme

private fun buildLightColorScheme(palette: VetoColorPalette): ColorScheme = lightColorScheme(
    primary = palette.primary,
    onPrimary = palette.onPrimary,
    primaryContainer = palette.primaryContainer,
    onPrimaryContainer = palette.onPrimaryContainer,
    secondary = palette.secondary,
    onSecondary = Color.White,
    secondaryContainer = palette.secondaryContainer,
    onSecondaryContainer = palette.onSecondaryContainer,
    tertiary = palette.tertiary,
    onTertiary = palette.onTertiaryContainer,
    tertiaryContainer = palette.tertiaryContainer,
    onTertiaryContainer = palette.onTertiaryContainer,
    background = palette.background,
    onBackground = palette.textPrimary,
    surface = palette.surface,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.surfaceVariant,
    onSurfaceVariant = palette.textSecondary,
    outline = palette.outline,
    outlineVariant = palette.outlineVariant,
    error = VetoError,
    onError = Color.White,
    errorContainer = palette.errorContainer,
    onErrorContainer = palette.onErrorContainer
)

private fun buildDarkColorScheme(palette: VetoColorPalette): ColorScheme = darkColorScheme(
    primary = palette.primaryLight,
    onPrimary = palette.onPrimary,
    primaryContainer = palette.primaryContainer,
    onPrimaryContainer = palette.onPrimaryContainer,
    secondary = palette.tertiary,
    onSecondary = palette.onTertiaryContainer,
    secondaryContainer = palette.secondaryContainer,
    onSecondaryContainer = palette.onSecondaryContainer,
    tertiary = palette.tertiary,
    onTertiary = palette.onTertiaryContainer,
    tertiaryContainer = palette.tertiaryContainer,
    onTertiaryContainer = palette.onTertiaryContainer,
    background = palette.background,
    onBackground = palette.textPrimary,
    surface = palette.surface,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.surfaceVariant,
    onSurfaceVariant = palette.textSecondary,
    outline = palette.outline,
    outlineVariant = palette.outlineVariant,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF690005),
    errorContainer = palette.errorContainer,
    onErrorContainer = palette.onErrorContainer
)

private val BlueLightColorScheme = buildLightColorScheme(BlueLightVetoColorPalette)
private val BlueDarkColorScheme = buildDarkColorScheme(BlueDarkVetoColorPalette)
private val PinkLightColorScheme = buildLightColorScheme(PinkLightVetoColorPalette)
private val PinkDarkColorScheme = buildDarkColorScheme(PinkDarkVetoColorPalette)

fun resolveColorScheme(appTheme: AppTheme, darkTheme: Boolean): ColorScheme {
    return when (appTheme) {
        AppTheme.BLUE -> if (darkTheme) BlueDarkColorScheme else BlueLightColorScheme
        AppTheme.PINK -> if (darkTheme) PinkDarkColorScheme else PinkLightColorScheme
    }
}

@Composable
fun VetoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appTheme: AppTheme = AppTheme.BLUE,
    content: @Composable () -> Unit
) {
    val colorScheme = resolveColorScheme(appTheme = appTheme, darkTheme = darkTheme)
    val palette = resolveVetoColorPalette(appTheme = appTheme, darkTheme = darkTheme)
    val configuration = LocalConfiguration.current
    val primaryLocale = configuration.locales[0]
    val isArabic = primaryLocale?.language?.equals("ar", ignoreCase = true) == true
    val typography = vetoTypography(isArabic = isArabic)

    CompositionLocalProvider(
        LocalVetoColors provides palette,
        LocalIsDarkTheme provides darkTheme,
        LocalAppTheme provides appTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography
        ) {
            Surface(color = colorScheme.background) {
                content()
            }
        }
    }
}

// Keep alias for compatibility
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appTheme: AppTheme = AppTheme.BLUE,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    VetoTheme(darkTheme = darkTheme, appTheme = appTheme, content = content)
}
