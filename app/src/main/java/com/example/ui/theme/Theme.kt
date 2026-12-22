package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

@Immutable
data class TinyTapColors(
    val oledSurface: Color,
    val oledTextPrimary: Color,
    val oledTextMuted: Color,
    val recAccent: Color,
    val recContainer: Color,
    val playAccent: Color,
    val playContainer: Color,
    val timingAccent: Color,
    val timingContainer: Color,
    val hairline: Color,
)

val LocalTinyTapColors = staticCompositionLocalOf {
    TinyTapColors(
        oledSurface = GraphiteOled,
        oledTextPrimary = DarkTextPrimary,
        oledTextMuted = DarkTextSecondary,
        recAccent = RecCrimsonDark,
        recContainer = RecCrimsonContainerDark,
        playAccent = PlayEmeraldDark,
        playContainer = PlayEmeraldContainerDark,
        timingAccent = TimingAmberDark,
        timingContainer = TimingAmberContainerDark,
        hairline = GraphiteOutline,
    )
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = RecCrimsonDark,
    onPrimary = Color(0xFF1A0706),
    primaryContainer = RecCrimsonContainerDark,
    onPrimaryContainer = Color(0xFFFFD6D3),
    secondary = PlayEmeraldDark,
    onSecondary = Color(0xFF042217),
    secondaryContainer = PlayEmeraldContainerDark,
    onSecondaryContainer = Color(0xFFB5F9DD),
    tertiary = TimingAmberDark,
    onTertiary = Color(0xFF281800),
    tertiaryContainer = TimingAmberContainerDark,
    onTertiaryContainer = Color(0xFFFFE5B8),
    background = GraphiteBg,
    onBackground = DarkTextPrimary,
    surface = GraphiteSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = GraphiteSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = GraphiteOled,
    surfaceContainerLow = GraphiteBg,
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = GraphiteSurfaceHigh,
    surfaceContainerHighest = GraphiteSurfaceHighest,
    outline = GraphiteOutline,
    outlineVariant = GraphiteOutlineSubtle,
)

private val StudioLightColorScheme = lightColorScheme(
    primary = RecCrimsonLight,
    onPrimary = Color.White,
    primaryContainer = RecCrimsonContainerLight,
    onPrimaryContainer = Color(0xFF5D0E0A),
    secondary = PlayEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = PlayEmeraldContainerLight,
    onSecondaryContainer = Color(0xFF003B26),
    tertiary = TimingAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = TimingAmberContainerLight,
    onTertiaryContainer = Color(0xFF4A2100),
    background = PaperBg,
    onBackground = LightTextPrimary,
    surface = PaperSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBg,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceHigh,
    surfaceContainerHighest = PaperSurfaceHighest,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSubtle,
)

val TinyTapShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TinyTapTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = if (useDark) StudioDarkColorScheme else StudioLightColorScheme
    val customColors = if (useDark) {
        TinyTapColors(
            oledSurface = GraphiteOled,
            oledTextPrimary = DarkTextPrimary,
            oledTextMuted = DarkTextSecondary,
            recAccent = RecCrimsonDark,
            recContainer = RecCrimsonContainerDark,
            playAccent = PlayEmeraldDark,
            playContainer = PlayEmeraldContainerDark,
            timingAccent = TimingAmberDark,
            timingContainer = TimingAmberContainerDark,
            hairline = GraphiteOutline,
        )
    } else {
        TinyTapColors(
            oledSurface = PaperOled,
            oledTextPrimary = DarkTextPrimary,
            oledTextMuted = DarkTextSecondary,
            recAccent = RecCrimsonLight,
            recContainer = RecCrimsonContainerLight,
            playAccent = PlayEmeraldLight,
            playContainer = PlayEmeraldContainerLight,
            timingAccent = TimingAmberLight,
            timingContainer = TimingAmberContainerLight,
            hairline = PaperOutline,
        )
    }

    CompositionLocalProvider(LocalTinyTapColors provides customColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TinyTapTypography,
            shapes = TinyTapShapes,
            content = content,
        )
    }
}

object TinyTapThemeExtras {
    val colors: TinyTapColors
        @Composable get() = LocalTinyTapColors.current
}
