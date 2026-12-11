package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MaxTaskColors(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasMid: Color,
    val canvasBottom: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val inputSurface: Color,
    val subtleSurface: Color,
    val iconContainer: Color,
    val border: Color,
    val borderStrong: Color,
    val divider: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentGlowStart: Color,
    val accentGlowEnd: Color,
    val onAccentButton: Color,
    val accentTint: Color,
    val accentBorder: Color,
    val badgeFill: Color,
    val badgeBorder: Color,
    val badgeText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val pillBarBg: Color,
    val pillBarBorder: Color,
    val statusPositiveFg: Color,
    val statusPositiveBg: Color,
    val statusWarningFg: Color,
    val statusWarningBg: Color,
    val statusNegativeFg: Color,
    val statusNegativeBg: Color,
    val statusNeutralFg: Color,
    val statusNeutralBg: Color
)

private val DarkExtraColors = MaxTaskColors(
    isDark = true,
    canvasTop = NavyBgTop,
    canvasMid = NavyBgMid,
    canvasBottom = NavyBgBottom,
    cardSurface = NavyCardSurface,
    cardElevated = NavyCardElevated,
    inputSurface = NavyInputSurface,
    subtleSurface = NavySubtleSurface,
    iconContainer = CyanIconContainer,
    border = CyanBorderSubtle,
    borderStrong = CyanBorderStrong,
    divider = CyanBorderSubtle,
    accent = CyanHighlight,
    accentSecondary = CyanGlowEnd,
    accentGlowStart = CyanGlowStart,
    accentGlowEnd = CyanGlowEnd,
    onAccentButton = DeepNavyInk,
    accentTint = CyanBadgeFill,
    accentBorder = CyanBadgeBorder.copy(alpha = 0.55f),
    badgeFill = CyanBadgeFill,
    badgeBorder = CyanBadgeBorder,
    badgeText = CyanBadgeText,
    textPrimary = PureWhite,
    textSecondary = CoolGreySubtitle,
    textMuted = CoolGreyMuted,
    pillBarBg = NavBarNavy,
    pillBarBorder = NavBarBorder,
    statusPositiveFg = EmeraldVerified,
    statusPositiveBg = Color(0x1F2EE59D),
    statusWarningFg = AmberPending,
    statusWarningBg = Color(0x22FBBF24),
    statusNegativeFg = RoseAlert,
    statusNegativeBg = Color(0x24FF5C72),
    statusNeutralFg = CoolGreySubtitle,
    statusNeutralBg = NavySubtleSurface
)

private val LightExtraColors = MaxTaskColors(
    isDark = false,
    canvasTop = SoftWhite,
    canvasMid = Color(0xFFF0F5FA),
    canvasBottom = Color(0xFFEDF2F8),
    cardSurface = PureWhite,
    cardElevated = PureWhite,
    inputSurface = Color(0xFFF1F5F9),
    subtleSurface = SurfaceGrey,
    iconContainer = Color(0xFFE0F4FC),
    border = BorderGrey,
    borderStrong = BorderGreyStrong,
    divider = BorderGrey,
    accent = DeepBlue,
    accentSecondary = CyanGlowEnd,
    accentGlowStart = CyanGlowStart,
    accentGlowEnd = CyanGlowEnd,
    onAccentButton = DeepNavyInk,
    accentTint = Color(0x1A1CB5E0),
    accentBorder = Color(0x4D1CB5E0),
    badgeFill = Color(0xFFE6F7FD),
    badgeBorder = CyanGlowEnd,
    badgeText = DeepBlue,
    textPrimary = DeepBlack,
    textSecondary = DarkGrey,
    textMuted = Color(0xFF7B879B),
    pillBarBg = LightPillBar,
    pillBarBorder = BorderGrey,
    statusPositiveFg = Color(0xFF15803D),
    statusPositiveBg = Color(0x1A22C55E),
    statusWarningFg = Color(0xFFB45309),
    statusWarningBg = Color(0x1FF59E0B),
    statusNegativeFg = Color(0xFFDC2626),
    statusNegativeBg = Color(0x1AEF4444),
    statusNeutralFg = DarkGrey,
    statusNeutralBg = SurfaceGrey
)

val LocalMaxTaskColors = staticCompositionLocalOf { DarkExtraColors }

private val MaxTaskDarkScheme = darkColorScheme(
    primary = CyanHighlight,
    onPrimary = DeepNavyInk,
    primaryContainer = CyanBadgeFill,
    onPrimaryContainer = CyanBadgeText,
    secondary = CyanGlowEnd,
    onSecondary = DeepNavyInk,
    secondaryContainer = NavySubtleSurface,
    onSecondaryContainer = PureWhite,
    tertiary = CyanGlowStart,
    onTertiary = DeepNavyInk,
    tertiaryContainer = NavyCardElevated,
    onTertiaryContainer = CyanBadgeText,
    background = NavyBgTop,
    onBackground = PureWhite,
    surface = NavyCardSurface,
    onSurface = PureWhite,
    surfaceVariant = NavySubtleSurface,
    onSurfaceVariant = CoolGreySubtitle,
    outline = CyanBorderSubtle,
    outlineVariant = CyanBorderStrong,
    error = RoseAlert,
    onError = PureWhite,
    errorContainer = Color(0x26FF5C72),
    onErrorContainer = Color(0xFFFFB4BE)
)

private val MaxTaskLightScheme = lightColorScheme(
    primary = DeepBlue,
    onPrimary = PureWhite,
    primaryContainer = Color(0x1F1CB5E0),
    onPrimaryContainer = DeepBlue,
    secondary = CyanGlowEnd,
    onSecondary = PureWhite,
    secondaryContainer = SurfaceGrey,
    onSecondaryContainer = DeepBlack,
    tertiary = CyanGlowEnd,
    onTertiary = PureWhite,
    tertiaryContainer = Color(0x1F36E2FF),
    onTertiaryContainer = DeepBlue,
    background = SoftWhite,
    onBackground = DeepBlack,
    surface = PureWhite,
    onSurface = DeepBlack,
    surfaceVariant = SurfaceGrey,
    onSurfaceVariant = DarkGrey,
    outline = BorderGrey,
    outlineVariant = BorderGreyStrong,
    error = RoseAlert,
    onError = PureWhite,
    errorContainer = Color(0x1AEF4444),
    onErrorContainer = Color(0xFFB91C1C)
)

val MaxTaskShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object MaxTaskTheme {
    val colors: MaxTaskColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMaxTaskColors.current
}

object ThemePreferenceStore {
    private const val PREFS_NAME = "maxtask_ui_prefs"
    private const val KEY_DARK_MODE = "dark_mode_enabled"

    fun isDarkModeEnabled(context: Context): Boolean {
        // Official MAX TASK visual identity uses the deep dark-navy theme across all user screens
        return true
    }

    fun setDarkModeEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DARK_MODE, true)
                .apply()
        }
    }
}

@Composable
fun MaxTaskTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MaxTaskDarkScheme else MaxTaskLightScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalMaxTaskColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = MaxTaskShapes,
            content = content
        )
    }
}
