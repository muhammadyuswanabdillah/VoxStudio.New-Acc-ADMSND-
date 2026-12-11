package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class StudioThemeOption(
    val key: String,
    val displayName: String,
    val subtitle: String,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewBackground: Color
) {
    SYSTEM(
        key = "system",
        displayName = "Ikuti Sistem",
        subtitle = "Otomatis siang & malam",
        previewPrimary = StudioCoral,
        previewSecondary = DaylightMint,
        previewBackground = StudioRack
    ),
    MIDNIGHT_DESK(
        key = "midnight_desk",
        displayName = "Midnight Desk",
        subtitle = "Gelap • Coral & Mint",
        previewPrimary = StudioCoral,
        previewSecondary = StudioMint,
        previewBackground = StudioObsidian
    ),
    DAYLIGHT_BOOTH(
        key = "daylight_booth",
        displayName = "Daylight Booth",
        subtitle = "Terang • Bersih & Cerah",
        previewPrimary = DaylightCoral,
        previewSecondary = DaylightMint,
        previewBackground = DaylightPaper
    ),
    CYBER_NEON(
        key = "cyber_neon",
        displayName = "Cyber Neon",
        subtitle = "Gelap • Cyan & Magenta",
        previewPrimary = CyberCyan,
        previewSecondary = CyberMagenta,
        previewBackground = CyberVoid
    ),
    WARM_ANALOG(
        key = "warm_analog",
        displayName = "Warm Analog",
        subtitle = "Gelap • Emas & Tembaga",
        previewPrimary = AnalogGold,
        previewSecondary = AnalogCopper,
        previewBackground = AnalogEspresso
    ),
    EMERALD_STAGE(
        key = "emerald_stage",
        displayName = "Emerald Stage",
        subtitle = "Gelap • Zamrud & Langit",
        previewPrimary = EmeraldVivid,
        previewSecondary = EmeraldSky,
        previewBackground = EmeraldNight
    );

    companion object {
        fun fromKey(key: String?): StudioThemeOption {
            return entries.firstOrNull { it.key == key } ?: MIDNIGHT_DESK
        }
    }
}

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
    surfaceContainerHigh = DaylightTrackElevated,
    outline = DaylightOutline,
    outlineVariant = DaylightOutline.copy(alpha = 0.6f),
    error = Color(0xFFD92D20),
    onError = Color.White,
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF55110C)
)

private val CyberNeonColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = CyberVoid,
    primaryContainer = CyberCyanContainer,
    onPrimaryContainer = CyberOnCyanContainer,
    secondary = CyberMagenta,
    onSecondary = Color.White,
    secondaryContainer = CyberMagentaContainer,
    onSecondaryContainer = CyberOnMagentaContainer,
    tertiary = CyberViolet,
    onTertiary = CyberVoid,
    tertiaryContainer = CyberVioletContainer,
    onTertiaryContainer = CyberOnVioletContainer,
    background = CyberVoid,
    onBackground = CyberInk,
    surface = CyberDeck,
    onSurface = CyberInk,
    surfaceVariant = CyberCard,
    onSurfaceVariant = CyberMuted,
    surfaceContainerLowest = CyberVoid,
    surfaceContainerLow = CyberDeck,
    surfaceContainer = CyberCard,
    surfaceContainerHigh = CyberCardElevated,
    outline = CyberOutline,
    outlineVariant = CyberOutline.copy(alpha = 0.6f),
    error = StudioError,
    onError = Color.White,
    errorContainer = StudioErrorContainer,
    onErrorContainer = Color(0xFFFFDADA)
)

private val WarmAnalogColorScheme = darkColorScheme(
    primary = AnalogGold,
    onPrimary = AnalogEspresso,
    primaryContainer = AnalogGoldContainer,
    onPrimaryContainer = AnalogOnGoldContainer,
    secondary = AnalogCopper,
    onSecondary = Color.White,
    secondaryContainer = AnalogCopperContainer,
    onSecondaryContainer = AnalogOnCopperContainer,
    tertiary = AnalogTeal,
    onTertiary = AnalogEspresso,
    tertiaryContainer = AnalogTealContainer,
    onTertiaryContainer = AnalogOnTealContainer,
    background = AnalogEspresso,
    onBackground = AnalogCream,
    surface = AnalogConsole,
    onSurface = AnalogCream,
    surfaceVariant = AnalogRack,
    onSurfaceVariant = AnalogMuted,
    surfaceContainerLowest = AnalogEspresso,
    surfaceContainerLow = AnalogConsole,
    surfaceContainer = AnalogRack,
    surfaceContainerHigh = AnalogRackElevated,
    outline = AnalogOutline,
    outlineVariant = AnalogOutline.copy(alpha = 0.6f),
    error = StudioError,
    onError = Color.White,
    errorContainer = StudioErrorContainer,
    onErrorContainer = Color(0xFFFFDADA)
)

private val EmeraldStageColorScheme = darkColorScheme(
    primary = EmeraldVivid,
    onPrimary = EmeraldNight,
    primaryContainer = EmeraldVividContainer,
    onPrimaryContainer = EmeraldOnVividContainer,
    secondary = EmeraldSky,
    onSecondary = EmeraldNight,
    secondaryContainer = EmeraldSkyContainer,
    onSecondaryContainer = EmeraldOnSkyContainer,
    tertiary = EmeraldAmber,
    onTertiary = EmeraldNight,
    tertiaryContainer = EmeraldAmberContainer,
    onTertiaryContainer = EmeraldOnAmberContainer,
    background = EmeraldNight,
    onBackground = EmeraldText,
    surface = EmeraldDeck,
    onSurface = EmeraldText,
    surfaceVariant = EmeraldCard,
    onSurfaceVariant = EmeraldMuted,
    surfaceContainerLowest = EmeraldNight,
    surfaceContainerLow = EmeraldDeck,
    surfaceContainer = EmeraldCard,
    surfaceContainerHigh = EmeraldCardElevated,
    outline = EmeraldOutline,
    outlineVariant = EmeraldOutline.copy(alpha = 0.6f),
    error = StudioError,
    onError = Color.White,
    errorContainer = StudioErrorContainer,
    onErrorContainer = Color(0xFFFFDADA)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun VoxStudioTheme(
    selectedTheme: StudioThemeOption = StudioThemeOption.MIDNIGHT_DESK,
    systemInDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val resolved: Pair<ColorScheme, Boolean> = when (selectedTheme) {
        StudioThemeOption.SYSTEM -> if (systemInDarkTheme) {
            StudioDarkColorScheme to true
        } else {
            StudioLightColorScheme to false
        }
        StudioThemeOption.MIDNIGHT_DESK -> StudioDarkColorScheme to true
        StudioThemeOption.DAYLIGHT_BOOTH -> StudioLightColorScheme to false
        StudioThemeOption.CYBER_NEON -> CyberNeonColorScheme to true
        StudioThemeOption.WARM_ANALOG -> WarmAnalogColorScheme to true
        StudioThemeOption.EMERALD_STAGE -> EmeraldStageColorScheme to true
    }

    val (colorScheme, isDark) = resolved
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, isDark) {
            val window = view.context.findActivity()?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val lightBars = !isDark
            if (controller.isAppearanceLightStatusBars != lightBars) {
                controller.isAppearanceLightStatusBars = lightBars
            }
            if (controller.isAppearanceLightNavigationBars != lightBars) {
                controller.isAppearanceLightNavigationBars = lightBars
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content
    )
}
