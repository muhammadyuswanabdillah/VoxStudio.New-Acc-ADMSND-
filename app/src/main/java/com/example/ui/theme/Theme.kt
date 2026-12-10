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

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioCoral,
    onPrimary = Color.White,
    primaryContainer = StudioCoralContainer,
    onPrimaryContainer = StudioOnCoralContainer,
    secondary = StudioMint,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioMintContainer,
    onSecondaryContainer = StudioOnMintContainer,
    tertiary = StudioAmber,
    onTertiary = StudioObsidian,
    tertiaryContainer = StudioAmberContainer,
    onTertiaryContainer = StudioOnAmberContainer,
    background = StudioObsidian,
    onBackground = StudioIvory,
    surface = StudioConsole,
    onSurface = StudioIvory,
    surfaceVariant = StudioRack,
    onSurfaceVariant = StudioSlateMuted,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioConsole,
    surfaceContainer = StudioRack,
    surfaceContainerHigh = StudioRackElevated,
    outline = StudioOutline,
    outlineVariant = StudioOutline.copy(alpha = 0.55f),
    error = StudioError,
    onError = Color.White,
    errorContainer = StudioErrorContainer,
    onErrorContainer = Color(0xFFFFDADA)
)

private val StudioLightColorScheme = lightColorScheme(
    primary = DaylightCoral,
    onPrimary = Color.White,
    primaryContainer = DaylightCoralContainer,
    onPrimaryContainer = Color(0xFF470D00),
    secondary = DaylightMint,
    onSecondary = Color.White,
    secondaryContainer = DaylightMintContainer,
    onSecondaryContainer = Color(0xFF003320),
    tertiary = Color(0xFFC47A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEAC2),
    onTertiaryContainer = Color(0xFF3A2200),
    background = DaylightPaper,
    onBackground = DaylightInk,
    surface = DaylightSurface,
    onSurface = DaylightInk,
    surfaceVariant = DaylightTrack,
    onSurfaceVariant = DaylightMuted,
    surfaceContainerLowest = DaylightPaper,
    surfaceContainerLow = DaylightSurface,
    surfaceContainer = DaylightTrack,
    surfaceContainerHigh = Color(0xFFE2E5EE),
    outline = DaylightOutline,
    outlineVariant = DaylightOutline.copy(alpha = 0.6f),
    error = Color(0xFFD92D20),
    onError = Color.White,
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF55110C)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VoxStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content
    )
}
