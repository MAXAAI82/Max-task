package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MaxTaskLightScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = IceBlueTint,
    onPrimaryContainer = DeepBlue,
    secondary = DeepBlack,
    onSecondary = PureWhite,
    secondaryContainer = SurfaceGrey,
    onSecondaryContainer = DeepBlack,
    tertiary = RoyalBlue,
    onTertiary = PureWhite,
    tertiaryContainer = IceBlueTint,
    onTertiaryContainer = RoyalBlue,
    background = PureWhite,
    onBackground = DeepBlack,
    surface = PureWhite,
    onSurface = DeepBlack,
    surfaceVariant = SoftWhite,
    onSurfaceVariant = DarkGrey,
    outline = BorderGrey,
    outlineVariant = BorderBlueSubtle,
    error = DeepBlack,
    onError = PureWhite,
    errorContainer = SurfaceGrey,
    onErrorContainer = DeepBlack
)

val MaxTaskShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MaxTaskTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MaxTaskLightScheme,
        typography = Typography,
        shapes = MaxTaskShapes,
        content = content
    )
}
