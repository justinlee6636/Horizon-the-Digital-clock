package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.ThemeMode

private val HorizonDarkColorScheme = darkColorScheme(
    primary = SolarGold,
    onPrimary = MidnightDeep,
    primaryContainer = SolarGoldContainer,
    onPrimaryContainer = SolarGold,
    secondary = GlacialCyan,
    onSecondary = MidnightDeep,
    secondaryContainer = GlacialCyanContainer,
    onSecondaryContainer = GlacialCyan,
    tertiary = AuroraMint,
    onTertiary = MidnightDeep,
    background = MidnightDeep,
    onBackground = MistWhite,
    surface = MidnightSurface,
    onSurface = MistWhite,
    surfaceVariant = MidnightSurfaceElevated,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightSurfaceElevated,
    surfaceContainerHigh = MidnightSurfaceHighest,
    outline = MidnightOutline,
    outlineVariant = MidnightOutline.copy(alpha = 0.6f)
)

private val HorizonLightColorScheme = lightColorScheme(
    primary = HorizonAmber,
    onPrimary = Color.White,
    primaryContainer = HorizonAmberContainer,
    onPrimaryContainer = Color(0xFF451A03),
    secondary = HorizonCobalt,
    onSecondary = Color.White,
    secondaryContainer = HorizonCobaltContainer,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = HorizonEmerald,
    onTertiary = Color.White,
    background = CloudCanvas,
    onBackground = InkDeep,
    surface = CloudSurface,
    onSurface = InkDeep,
    surfaceVariant = CloudSurfaceElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLow = CloudSurface,
    surfaceContainer = CloudSurfaceElevated,
    surfaceContainerHigh = CloudSurfaceHighest,
    outline = CloudOutline,
    outlineVariant = CloudOutline.copy(alpha = 0.7f)
)

@Composable
private fun animateColor(target: Color): Color =
    animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 420),
        label = "themeColor"
    ).value

@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme = ColorScheme(
    primary = animateColor(target.primary),
    onPrimary = animateColor(target.onPrimary),
    primaryContainer = animateColor(target.primaryContainer),
    onPrimaryContainer = animateColor(target.onPrimaryContainer),
    inversePrimary = animateColor(target.inversePrimary),
    secondary = animateColor(target.secondary),
    onSecondary = animateColor(target.onSecondary),
    secondaryContainer = animateColor(target.secondaryContainer),
    onSecondaryContainer = animateColor(target.onSecondaryContainer),
    tertiary = animateColor(target.tertiary),
    onTertiary = animateColor(target.onTertiary),
    tertiaryContainer = animateColor(target.tertiaryContainer),
    onTertiaryContainer = animateColor(target.onTertiaryContainer),
    background = animateColor(target.background),
    onBackground = animateColor(target.onBackground),
    surface = animateColor(target.surface),
    onSurface = animateColor(target.onSurface),
    surfaceVariant = animateColor(target.surfaceVariant),
    onSurfaceVariant = animateColor(target.onSurfaceVariant),
    surfaceTint = animateColor(target.surfaceTint),
    inverseSurface = animateColor(target.inverseSurface),
    inverseOnSurface = animateColor(target.inverseOnSurface),
    error = animateColor(target.error),
    onError = animateColor(target.onError),
    errorContainer = animateColor(target.errorContainer),
    onErrorContainer = animateColor(target.onErrorContainer),
    outline = animateColor(target.outline),
    outlineVariant = animateColor(target.outlineVariant),
    scrim = animateColor(target.scrim),
    surfaceBright = animateColor(target.surfaceBright),
    surfaceDim = animateColor(target.surfaceDim),
    surfaceContainer = animateColor(target.surfaceContainer),
    surfaceContainerHigh = animateColor(target.surfaceContainerHigh),
    surfaceContainerHighest = animateColor(target.surfaceContainerHighest),
    surfaceContainerLow = animateColor(target.surfaceContainerLow),
    surfaceContainerLowest = animateColor(target.surfaceContainerLowest),
)

@Composable
fun HorizonTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val targetScheme = if (isDark) HorizonDarkColorScheme else HorizonLightColorScheme
    val animatedScheme = animatedColorScheme(targetScheme)

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = HorizonTypography,
        content = content
    )
}
