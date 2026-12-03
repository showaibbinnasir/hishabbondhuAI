package com.example.ui.theme

import com.example.platform.SystemBarsEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = Indigo,
    onPrimary = PaperSheet,
    primaryContainer = Color(0xFFDCE0F5),
    onPrimaryContainer = Color(0xFF0E1540),
    secondary = KhataRed,
    onSecondary = PaperSheet,
    secondaryContainer = Color(0xFFF6DAD3),
    onSecondaryContainer = KhataRedDeep,
    tertiary = Haldi,
    onTertiary = PaperSheet,
    tertiaryContainer = Color(0xFFF7E6C0),
    onTertiaryContainer = Color(0xFF3B2600),
    background = Paper,
    onBackground = Ink,
    surface = PaperSheet,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkSoft,
    surfaceTint = PaperSheet,
    surfaceContainerLowest = PaperSheet,
    surfaceContainerLow = PaperSheet,
    surfaceContainer = PaperSheet,
    surfaceContainerHigh = Color(0xFFFAF5EA),
    surfaceContainerHighest = PaperDeep,
    inverseSurface = Ink,
    inverseOnSurface = PaperSheet,
    outline = InkFaint,
    outlineVariant = PaperRule,
    error = RedInk,
    onError = PaperSheet,
    errorContainer = Color(0xFFF9DED7),
    onErrorContainer = Color(0xFF5C1408),
    scrim = Color(0xFF0B0C16)
)

private val DarkColorScheme = darkColorScheme(
    primary = NightIndigo,
    onPrimary = Color(0xFF111845),
    primaryContainer = Color(0xFF2C366F),
    onPrimaryContainer = Color(0xFFDCE0FF),
    secondary = Color(0xFFF08A7E),
    onSecondary = NightKhataRedDeep,
    secondaryContainer = NightKhataRed,
    onSecondaryContainer = Color(0xFFFFDAD4),
    tertiary = NightHaldi,
    onTertiary = Color(0xFF3B2600),
    tertiaryContainer = Color(0xFF5A3F00),
    onTertiaryContainer = Color(0xFFFFE1A6),
    background = NightDesk,
    onBackground = NightInk,
    surface = NightSheet,
    onSurface = NightInk,
    surfaceVariant = NightDeep,
    onSurfaceVariant = NightInkSoft,
    surfaceTint = NightSheet,
    surfaceContainerLowest = NightDesk,
    surfaceContainerLow = NightSheet,
    surfaceContainer = NightSheet,
    surfaceContainerHigh = Color(0xFF22242E),
    surfaceContainerHighest = NightDeep,
    inverseSurface = NightInk,
    inverseOnSurface = NightDesk,
    outline = NightInkFaint,
    outlineVariant = NightRule,
    error = NightRed,
    onError = Color(0xFF5C1408),
    errorContainer = Color(0xFF7A2415),
    onErrorContainer = Color(0xFFFFDAD4),
    scrim = Color(0xFF000000)
)

/** Paper isn't round: small, crisp corners everywhere (dialogs, sheets, fields, chips). */
val KhataShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(5.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp)
)


@Composable
fun HisabBondhuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val khataColors = if (darkTheme) DarkKhataColors else LightKhataColors

    // Edge-to-edge: dark status-bar icons on paper, light icons at night.
    SystemBarsEffect(darkTheme)

    CompositionLocalProvider(LocalKhataColors provides khataColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = khataTypography(),
            shapes = KhataShapes,
            content = content
        )
    }
}
