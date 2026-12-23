package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SecurityNavy,
    onPrimary = Color.White,
    primaryContainer = SecurityNavyContainer,
    onPrimaryContainer = OnSecurityNavyContainer,
    secondary = MedicalTeal,
    onSecondary = Color.White,
    secondaryContainer = MedicalTealContainer,
    onSecondaryContainer = OnMedicalTealContainer,
    tertiary = PatrolAmber,
    onTertiary = Color.White,
    tertiaryContainer = PatrolAmberContainer,
    onTertiaryContainer = OnPatrolAmberContainer,
    error = FireCrimson,
    onError = Color.White,
    errorContainer = FireCrimsonContainer,
    onErrorContainer = OnFireCrimsonContainer,
    background = SurfaceSlate,
    onBackground = InkDark,
    surface = SurfaceCardWhite,
    onSurface = InkDark,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkMuted,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFFE2E8F0)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFE2EEFF),
    secondary = DarkSecondary,
    onSecondary = Color(0xFF032A29),
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF422006),
    tertiaryContainer = Color(0xFF643207),
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = DarkError,
    onError = Color(0xFF470606),
    errorContainer = DarkErrorContainer,
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E293B)
)

val SatpamShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SatpamRsmppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SatpamShapes,
        content = content
    )
}
