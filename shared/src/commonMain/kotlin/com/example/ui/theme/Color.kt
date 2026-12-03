package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  "লাল খাতা" design language
 *
 *  Inspired by the red cloth-bound ledger (lal khata) used in Bangladeshi shops and
 *  the Pohela Boishakh hal-khata tradition: warm ruled paper, blue-black ink, red ink
 *  for outgoing money, a crimson cloth cover with gold foil, and rubber-stamp labels.
 * ─────────────────────────────────────────────────────────────────────────────
 */

// ── Raw palette — light ("day paper") ───────────────────────────────────────
internal val Paper = Color(0xFFF4EEE1)          // page background
internal val PaperSheet = Color(0xFFFFFCF5)     // cards / sheets
internal val PaperDeep = Color(0xFFEAE1CE)      // pressed / variant surface
internal val PaperRule = Color(0xFFE2D6BE)       // ruled lines, hairlines
internal val Ink = Color(0xFF1C1F3A)            // main text (blue-black ink)
internal val InkSoft = Color(0xFF55586E)        // secondary text
internal val InkFaint = Color(0xFF8D887A)       // captions, outlines
internal val Indigo = Color(0xFF26326E)         // primary action ink
internal val KhataRed = Color(0xFF9E1B18)       // cover cloth
internal val KhataRedDeep = Color(0xFF6B100E)
internal val Foil = Color(0xFFE2B85A)           // gold foil on the cover
internal val Haldi = Color(0xFFB97C0A)          // turmeric — highlights on paper
internal val GreenInk = Color(0xFF1F7A4D)       // money in
internal val RedInk = Color(0xFFC0391F)         // money out
internal val AmberInk = Color(0xFFB36A00)       // dues / receivables
internal val BlueInk = Color(0xFF2D5BA8)        // purchases / info
internal val TealInk = Color(0xFF12756E)        // customer payments
internal val RustInk = Color(0xFF8A4B12)        // supplier payments

// ── Raw palette — dark ("ledger by lantern light") ──────────────────────────
internal val NightDesk = Color(0xFF131419)
internal val NightSheet = Color(0xFF1C1E27)
internal val NightDeep = Color(0xFF272A35)
internal val NightRule = Color(0xFF30333F)
internal val NightInk = Color(0xFFEFE7D6)        // paper-coloured text
internal val NightInkSoft = Color(0xFFB7B0A0)
internal val NightInkFaint = Color(0xFF7F7A6E)
internal val NightIndigo = Color(0xFFB4BEFF)
internal val NightKhataRed = Color(0xFF7E1613)
internal val NightKhataRedDeep = Color(0xFF4A0B09)
internal val NightFoil = Color(0xFFEBC46E)
internal val NightHaldi = Color(0xFFF2C46B)
internal val NightGreen = Color(0xFF6FD39C)
internal val NightRed = Color(0xFFFF8A72)
internal val NightAmber = Color(0xFFF5B550)
internal val NightBlue = Color(0xFF93B4FF)
internal val NightTeal = Color(0xFF5FD0C4)
internal val NightRust = Color(0xFFE5A46A)

/** Colours that Material's ColorScheme has no slot for. */
@Immutable
data class KhataColors(
    val paper: Color,
    val sheet: Color,
    val sheetDeep: Color,
    val rule: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val brand: Color,
    val cover: Color,
    val coverDeep: Color,
    val foil: Color,
    val gold: Color,
    val income: Color,
    val expense: Color,
    val due: Color,
    val info: Color,
    val customerPayment: Color,
    val supplierPayment: Color,
    val isDark: Boolean
)

internal val LightKhataColors = KhataColors(
    paper = Paper, sheet = PaperSheet, sheetDeep = PaperDeep, rule = PaperRule,
    ink = Ink, inkSoft = InkSoft, inkFaint = InkFaint, brand = Indigo,
    cover = KhataRed, coverDeep = KhataRedDeep, foil = Foil, gold = Haldi,
    income = GreenInk, expense = RedInk, due = AmberInk, info = BlueInk,
    customerPayment = TealInk, supplierPayment = RustInk, isDark = false
)

internal val DarkKhataColors = KhataColors(
    paper = NightDesk, sheet = NightSheet, sheetDeep = NightDeep, rule = NightRule,
    ink = NightInk, inkSoft = NightInkSoft, inkFaint = NightInkFaint, brand = NightIndigo,
    cover = NightKhataRed, coverDeep = NightKhataRedDeep, foil = NightFoil, gold = NightHaldi,
    income = NightGreen, expense = NightRed, due = NightAmber, info = NightBlue,
    customerPayment = NightTeal, supplierPayment = NightRust, isDark = true
)

val LocalKhataColors = staticCompositionLocalOf { LightKhataColors }

/** Access point: `Khata.colors.income` */
object Khata {
    val colors: KhataColors
        @Composable @ReadOnlyComposable get() = LocalKhataColors.current
}

// ── Semantic shortcuts used across screens (theme-aware, light & dark) ──────
val BrandInk: Color @Composable @ReadOnlyComposable get() = LocalKhataColors.current.brand
val GoldInk: Color @Composable @ReadOnlyComposable get() = LocalKhataColors.current.gold
val IncomeInk: Color @Composable @ReadOnlyComposable get() = LocalKhataColors.current.income
val ExpenseInk: Color @Composable @ReadOnlyComposable get() = LocalKhataColors.current.expense
val DueInk: Color @Composable @ReadOnlyComposable get() = LocalKhataColors.current.due
val InfoInk: Color @Composable @ReadOnlyComposable get() = LocalKhataColors.current.info
