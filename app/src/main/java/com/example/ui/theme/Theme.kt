package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

@Immutable
data class RecoveryExtendedColors(
    val isDark: Boolean,
    val mainBackground: Color,
    val secondaryBackground: Color,
    val cardBackground: Color,
    val primaryBlue: Color,
    val royalBlue: Color,
    val electricBlue: Color,
    val deepPurple: Color,
    val violet: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val border: Color,
    val glassOverlay: Color,
    val glassSurface: Color,
    val lavenderCardTint: Color,
    val glowBlue: Color,
    val glowPurple: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val photoStart: Color,
    val photoEnd: Color,
    val videoStart: Color,
    val videoEnd: Color,
    val documentStart: Color,
    val documentEnd: Color,
    val audioStart: Color,
    val audioEnd: Color,
    val whatsAppGreen: Color,
    val whatsAppGreenGlow: Color
) {
    val primaryGradient: Brush
        get() = Brush.linearGradient(colors = listOf(primaryBlue, deepPurple))

    val electricGradient: Brush
        get() = Brush.linearGradient(colors = listOf(electricBlue, violet))

    val cardHighlightGradient: Brush
        get() = Brush.verticalGradient(
            colors = listOf(
                if (isDark) Color(0x1FFFFFFF) else Color(0xB3FFFFFF),
                Color.Transparent
            )
        )

    val backgroundAtmosphereBrush: Brush
        get() = Brush.verticalGradient(
            colors = listOf(mainBackground, secondaryBackground, mainBackground)
        )
}

private val DarkExtendedColors = RecoveryExtendedColors(
    isDark = true,
    mainBackground = DarkMainBackground,
    secondaryBackground = DarkSecondaryBackground,
    cardBackground = DarkCardBackground,
    primaryBlue = DarkPrimaryBlue,
    royalBlue = DarkRoyalBlue,
    electricBlue = DarkElectricBlue,
    deepPurple = DarkDeepPurple,
    violet = DarkViolet,
    primaryText = DarkPrimaryText,
    secondaryText = DarkSecondaryText,
    border = DarkBorder,
    glassOverlay = DarkGlassOverlay,
    glassSurface = DarkGlassSurface,
    lavenderCardTint = DarkCardBackground,
    glowBlue = DarkGlowBlue,
    glowPurple = DarkGlowPurple,
    success = DarkSuccess,
    warning = DarkWarning,
    error = DarkError,
    photoStart = PhotoGradientStartDark,
    photoEnd = PhotoGradientEndDark,
    videoStart = VideoGradientStartDark,
    videoEnd = VideoGradientEndDark,
    documentStart = DocumentGradientStartDark,
    documentEnd = DocumentGradientEndDark,
    audioStart = AudioGradientStartDark,
    audioEnd = AudioGradientEndDark,
    whatsAppGreen = DarkWhatsAppGreen,
    whatsAppGreenGlow = DarkWhatsAppGlow
)

private val LightExtendedColors = RecoveryExtendedColors(
    isDark = false,
    mainBackground = LightMainBackground,
    secondaryBackground = LightSecondaryBackground,
    cardBackground = LightCardBackground,
    primaryBlue = LightPrimaryBlue,
    royalBlue = RoyalBlueAccent,
    electricBlue = LightElectricBlue,
    deepPurple = LightDeepPurple,
    violet = LightViolet,
    primaryText = LightPrimaryText,
    secondaryText = LightSecondaryText,
    border = LightBorder,
    glassOverlay = LightGlassOverlay,
    glassSurface = LightGlassSurface,
    lavenderCardTint = LightLavenderTint,
    glowBlue = LightGlowBlue,
    glowPurple = LightGlowPurple,
    success = LightSuccess,
    warning = LightWarning,
    error = LightError,
    photoStart = PhotoGradientStartLight,
    photoEnd = PhotoGradientEndLight,
    videoStart = VideoGradientStartLight,
    videoEnd = VideoGradientEndLight,
    documentStart = DocumentGradientStartLight,
    documentEnd = DocumentGradientEndLight,
    audioStart = AudioGradientStartLight,
    audioEnd = AudioGradientEndLight,
    whatsAppGreen = LightWhatsAppGreen,
    whatsAppGreenGlow = LightWhatsAppGlow
)

val LocalRecoveryColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = DarkCardBackground,
    onPrimaryContainer = DarkPrimaryText,
    secondary = DarkDeepPurple,
    onSecondary = Color.White,
    secondaryContainer = DarkSecondaryBackground,
    onSecondaryContainer = SoftLavender,
    tertiary = DarkViolet,
    onTertiary = Color.White,
    background = DarkMainBackground,
    onBackground = DarkPrimaryText,
    surface = DarkSecondaryBackground,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkCardBackground,
    onSurfaceVariant = DarkSecondaryText,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = DarkError,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = SoftLavenderMuted,
    onPrimaryContainer = LightPrimaryText,
    secondary = LightDeepPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EEFF),
    onSecondaryContainer = LightPrimaryText,
    tertiary = LightViolet,
    onTertiary = Color.White,
    background = LightMainBackground,
    onBackground = LightPrimaryText,
    surface = LightSecondaryBackground,
    onSurface = LightPrimaryText,
    surfaceVariant = LightCardBackground,
    onSurfaceVariant = LightSecondaryText,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = LightError,
    onError = Color.White
)

@Composable
fun DataRecoveryProTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val targetExtended = if (isDark) DarkExtendedColors else LightExtendedColors
    val animSpec = tween<Color>(durationMillis = 240)

    val mainBg by animateColorAsState(targetExtended.mainBackground, animSpec, label = "mainBg")
    val secondaryBg by animateColorAsState(targetExtended.secondaryBackground, animSpec, label = "secondaryBg")
    val cardBg by animateColorAsState(targetExtended.cardBackground, animSpec, label = "cardBg")
    val primaryBlue by animateColorAsState(targetExtended.primaryBlue, animSpec, label = "primaryBlue")
    val electricBlue by animateColorAsState(targetExtended.electricBlue, animSpec, label = "electricBlue")
    val deepPurple by animateColorAsState(targetExtended.deepPurple, animSpec, label = "deepPurple")
    val violet by animateColorAsState(targetExtended.violet, animSpec, label = "violet")
    val primaryText by animateColorAsState(targetExtended.primaryText, animSpec, label = "primaryText")
    val secondaryText by animateColorAsState(targetExtended.secondaryText, animSpec, label = "secondaryText")
    val border by animateColorAsState(targetExtended.border, animSpec, label = "border")

    val animatedExtended = targetExtended.copy(
        mainBackground = mainBg,
        secondaryBackground = secondaryBg,
        cardBackground = cardBg,
        primaryBlue = primaryBlue,
        electricBlue = electricBlue,
        deepPurple = deepPurple,
        violet = violet,
        primaryText = primaryText,
        secondaryText = secondaryText,
        border = border
    )

    val baseScheme = if (isDark) DarkColorScheme else LightColorScheme
    val colorScheme = baseScheme.copy(
        primary = primaryBlue,
        secondary = deepPurple,
        tertiary = violet,
        background = mainBg,
        surface = secondaryBg,
        surfaceVariant = cardBg,
        onBackground = primaryText,
        onSurface = primaryText,
        onSurfaceVariant = secondaryText,
        outline = border,
        outlineVariant = border
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalRecoveryColors provides animatedExtended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object RecoveryTheme {
    val colors: RecoveryExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRecoveryColors.current
}
