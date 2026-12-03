package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.generated.resources.Res
import com.example.generated.resources.hind_siliguri_bold
import com.example.generated.resources.hind_siliguri_medium
import com.example.generated.resources.hind_siliguri_regular
import com.example.generated.resources.hind_siliguri_semibold
import com.example.generated.resources.ibm_plex_mono_medium
import com.example.generated.resources.ibm_plex_mono_semibold
import org.jetbrains.compose.resources.Font

/**
 * Two voices:
 *  • Hind Siliguri — the only Bangla font: headings, body, labels (Bangla + Latin)
 *  • IBM Plex Mono — tabular figures for money, like a receipt printer
 * All fonts are bundled (OFL) so the look is identical offline and on every device.
 * They live in composeResources/font so Android and iOS load the same files.
 */
val HindSiliguri: FontFamily
    @Composable get() = FontFamily(
    Font(Res.font.hind_siliguri_regular, FontWeight.Normal),
    Font(Res.font.hind_siliguri_medium, FontWeight.Medium),
    Font(Res.font.hind_siliguri_semibold, FontWeight.SemiBold),
    Font(Res.font.hind_siliguri_bold, FontWeight.Bold)
)

val LedgerMono: FontFamily
    @Composable get() = FontFamily(
    Font(Res.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(Res.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
    // Requests for Bold map onto SemiBold — the receipt look stays crisp, not heavy.
    Font(Res.font.ibm_plex_mono_semibold, FontWeight.Bold)
)

/** Headings: Hind Siliguri SemiBold. */
private fun heading(family: FontFamily, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = family, fontWeight = FontWeight.SemiBold,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp
)

private fun sans(family: FontFamily, size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = family, fontWeight = weight,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp
)

/** App typography (needs composition because fonts are loaded as Compose resources). */
@Composable
fun khataTypography(): Typography {
    val f = HindSiliguri
    return Typography(
    displayLarge = heading(f, 52, 60, -0.5),
    displayMedium = heading(f, 42, 50, -0.25),
    displaySmall = heading(f, 34, 42),
    headlineLarge = heading(f, 30, 38),
    headlineMedium = heading(f, 26, 34),
    headlineSmall = heading(f, 23, 30),
    titleLarge = heading(f, 21, 28),
    titleMedium = sans(f, 16, 23, FontWeight.SemiBold, 0.1),
    titleSmall = sans(f, 14, 20, FontWeight.SemiBold, 0.1),
    bodyLarge = sans(f, 16, 24, FontWeight.Normal, 0.2),
    bodyMedium = sans(f, 14, 21, FontWeight.Normal, 0.15),
    bodySmall = sans(f, 12, 17, FontWeight.Normal, 0.2),
    labelLarge = sans(f, 14, 20, FontWeight.SemiBold, 0.2),
    labelMedium = sans(f, 12, 16, FontWeight.SemiBold, 0.3),
    labelSmall = sans(f, 11, 15, FontWeight.Medium, 0.4)
    )
}

/** Money figures. Use via [com.example.ui.components.AmountText]. */
val AmountStyle: TextStyle
    @Composable get() = TextStyle(
    fontFamily = LedgerMono,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.3).sp
)
