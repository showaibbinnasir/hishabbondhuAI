package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmountStyle
import com.example.ui.theme.Khata
import com.example.ui.theme.LedgerMono
import com.example.ui.theme.HindSiliguri
import kotlin.math.abs
import com.example.platform.currentTimeMillis
import com.example.platform.firstGraphemeOf
import com.example.platform.groupThousands
import com.example.platform.localDateParts

// ═════════════════════════════════════════════════════════════════════════════
//  Numbers & dates
// ═════════════════════════════════════════════════════════════════════════════

/** "1,250" → "১,২৫০" */
fun String.toBanglaDigits(): String = buildString(length) {
    for (c in this@toBanglaDigits) append(if (c in '0'..'9') '০' + (c - '0') else c)
}

/** Bangla digits in Bangla mode, ASCII in English mode. */
fun localDigits(s: String): String = if (AppLanguage.isBangla) s.toBanglaDigits() else s

/** A date in the Bangla calendar (বঙ্গাব্দ) as officially used in Bangladesh (2019 revision). */
data class BongabdoDate(val day: Int, val monthIndex: Int, val year: Int) {
    val monthBn: String get() = BN_MONTHS[monthIndex]
    val monthEn: String get() = EN_MONTHS[monthIndex]

    companion object {
        val BN_MONTHS = listOf(
            "বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন",
            "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র"
        )
        val EN_MONTHS = listOf(
            "Boishakh", "Joishtho", "Asharh", "Srabon", "Bhadro", "Ashwin",
            "Kartik", "Agrahayan", "Poush", "Magh", "Falgun", "Choitro"
        )
    }
}

/** Days since 1970-01-01 for a Gregorian date ([month] 0-based). Pure arithmetic, same result as GregorianCalendar(UTC). */
private fun epochDay(year: Int, month: Int, day: Int): Long {
    val m = month + 1
    val y = if (m <= 2) year - 1 else year
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val mp = (m + 9) % 12
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097L + doe - 719_468L
}

private const val APRIL = 3

private fun isGregorianLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

/**
 * Revised Bangla calendar (Bangladesh, 2019): 1 Boishakh = 14 April; Boishakh–Ashwin have
 * 31 days, Kartik–Magh and Choitro 30, Falgun 29 (30 when that February is a leap year).
 */
fun bongabdoOf(timestamp: Long = currentTimeMillis()): BongabdoDate {
    val d = localDateParts(timestamp)
    val y = d.year
    val today = epochDay(y, d.month, d.day)
    val thisNewYear = epochDay(y, APRIL, 14)
    val startYear = if (today >= thisNewYear) y else y - 1
    var offset = (today - epochDay(startYear, APRIL, 14)).toInt()
    val lengths = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, if (isGregorianLeap(startYear + 1)) 30 else 29, 30)
    var m = 0
    while (m < 11 && offset >= lengths[m]) {
        offset -= lengths[m]
        m++
    }
    return BongabdoDate(day = offset + 1, monthIndex = m, year = startYear - 593)
}

private val BN_WEEKDAYS = listOf("রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার")
private val EN_WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

/** "১৬ অগ্রহায়ণ ১৪৩৩ · মঙ্গলবার" or "Tuesday · 16 Agrahayan 1433" */
fun headerDateLine(timestamp: Long = currentTimeMillis()): String {
    val b = bongabdoOf(timestamp)
    val dow = localDateParts(timestamp).dayOfWeek - 1
    return if (AppLanguage.isBangla) {
        "${b.day} ${b.monthBn} ${b.year}".toBanglaDigits() + " · " + BN_WEEKDAYS[dow]
    } else {
        "${EN_WEEKDAYS[dow]} · ${b.day} ${b.monthEn} ${b.year}"
    }
}

private fun groupedNumber(value: Double): String = groupThousands(abs(value).toLong())

// ═════════════════════════════════════════════════════════════════════════════
//  Typography helpers
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Money, receipt-style: ৳ in Hind Siliguri, digits in tabular mono.
 * Negative amounts get a true minus sign. [sign] forces a prefix such as "+" or "−".
 */
@Composable
fun AmountText(
    amount: Double,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 16.sp,
    sign: String? = null,
    fontWeight: FontWeight = FontWeight.SemiBold
) {
    val prefix = sign ?: if (amount < 0) "−" else ""
    // Shrink (never wrap) when a big figure doesn't fit its column; draw only once it fits.
    var scaledSize by remember(amount, fontSize, prefix) { mutableStateOf(fontSize) }
    var fits by remember(amount, fontSize, prefix) { mutableStateOf(false) }
    Text(
        text = buildAnnotatedString {
            if (prefix.isNotEmpty()) append(prefix)
            withStyle(SpanStyle(fontFamily = HindSiliguri, fontWeight = FontWeight.SemiBold)) { append("৳") }
            append(groupedNumber(amount))
        },
        style = AmountStyle.copy(fontSize = scaledSize, fontWeight = fontWeight, lineHeight = scaledSize * 1.2f),
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if (result.didOverflowWidth && scaledSize.value > 9f) {
                scaledSize = scaledSize * 0.9f
            } else {
                fits = true
            }
        },
        modifier = modifier.drawWithContent { if (fits) drawContent() }
    )
}

/** Serif section title with a short red-ink underline; optional "see all →" action. */
@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = Khata.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Text(text = title, style = MaterialTheme.typography.titleLarge, color = c.ink)
            Box(
                Modifier
                    .padding(top = 1.dp)
                    .width(26.dp)
                    .height(2.dp)
                    .background(c.cover)
            )
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = "$actionLabel  →",
                style = MaterialTheme.typography.labelLarge,
                color = c.brand,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onAction() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Paper, rules & stamps
// ═════════════════════════════════════════════════════════════════════════════

/** The double red margin line of a ledger page. */
fun DrawScope.drawLedgerMargin(color: Color, x: Float) {
    val gap = 3.dp.toPx()
    val w = 1.dp.toPx()
    drawLine(color, Offset(x, 0f), Offset(x, size.height), w)
    drawLine(color, Offset(x + gap, 0f), Offset(x + gap, size.height), w)
}

/**
 * Rickshaw-art card edge (same motif as the dashboard's polka frame): a gold band down the left
 * side with alternating red/blue polka dots, a crimson border and small sawtooth teeth.
 */
fun DrawScope.drawRickshawEdge(band: Color, border: Color, dots: List<Color>, width: Float) {
    drawRect(band, size = Size(width, size.height))
    drawLine(border, Offset(width, 0f), Offset(width, size.height), 1.5.dp.toPx())

    val r = width * 0.27f
    val step = r * 3.6f
    val count = (size.height / step).toInt().coerceAtLeast(1)
    val start = (size.height - (count - 1) * step) / 2f
    val tooth = 3.dp.toPx()
    for (i in 0 until count) {
        val y = start + i * step
        drawCircle(dots[i % dots.size], r, Offset(width / 2f, y))
        // sawtooth tooth pointing into the card, between two dots
        if (i < count - 1) {
            val ty = y + step / 2f
            val teeth = Path().apply {
                moveTo(width, ty - tooth)
                lineTo(width + tooth, ty)
                lineTo(width, ty + tooth)
                close()
            }
            drawPath(teeth, border)
        }
    }
}

/** Horizontal ruled lines, like an exercise/ledger book page. */
fun Modifier.ruledLines(color: Color, spacing: Dp = 30.dp, topOffset: Dp = 30.dp): Modifier = drawBehind {
    val step = spacing.toPx()
    var y = topOffset.toPx()
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
}

/**
 * A sheet from the khata: warm paper, hairline edge and the double red margin on the left.
 * Content sits to the right of the margin.
 */
@Composable
fun LedgerCard(
    modifier: Modifier = Modifier,
    showMargin: Boolean = true,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val c = Khata.colors
    val shape = RoundedCornerShape(8.dp)
    val edgeDots = listOf(c.expense, c.info)
    Column(
        modifier = modifier
            .clip(shape)
            .background(c.sheet)
            .border(1.dp, c.rule, shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .then(
                if (showMargin) Modifier.drawBehind {
                    drawRickshawEdge(band = c.foil, border = c.cover, dots = edgeDots, width = 11.dp.toPx())
                } else Modifier
            )
            .padding(start = if (showMargin) 20.dp else 0.dp)
            .padding(contentPadding),
        content = content
    )
}

/** Rubber-stamp label: inked outline, uppercase-ish, optionally tilted. */
@Composable
fun InkStamp(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    rotation: Float = 0f,
    filled: Boolean = false
) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier = modifier
            .rotate(rotation)
            .border(1.2.dp, color.copy(alpha = 0.8f), shape)
            .background(if (filled) color.copy(alpha = 0.10f) else Color.Transparent, shape)
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
            color = color,
            maxLines = 1
        )
    }
}

/** Perforation / tear line. */
@Composable
fun DashedRule(
    modifier: Modifier = Modifier,
    color: Color = Khata.colors.rule,
    dash: Dp = 5.dp,
    gap: Dp = 4.dp,
    thickness: Dp = 1.dp
) {
    Canvas(modifier = modifier.fillMaxWidth().height(thickness)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = size.height,
            pathEffect = if (gap.value <= 0f) null else PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()))
        )
    }
}

/** Vertical hairline, e.g. between the জমা and খরচ columns. */
@Composable
fun VerticalRule(modifier: Modifier = Modifier, color: Color = Khata.colors.rule) {
    Box(
        modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(color)
    )
}

/** Receipt-paper outline: square top, saw-tooth bottom edge. */
class ReceiptShape(
    private val tooth: Dp = 12.dp,
    private val depth: Dp = 6.dp
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val t = with(density) { tooth.toPx() }
        val d = with(density) { depth.toPx() }
        val count = (size.width / t).toInt().coerceAtLeast(1)
        val w = size.width / count
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - d)
            var x = size.width
            repeat(count) {
                lineTo(x - w / 2f, size.height)
                lineTo(x - w, size.height - d)
                x -= w
            }
            close()
        }
        return Outline.Generic(path)
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  The cover, the seal, the index tabs
// ═════════════════════════════════════════════════════════════════════════════

/** Crimson cloth with a woven texture and a gold-foil double frame with corner diamonds. */
@Composable
fun KhataCover(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val c = Khata.colors
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.cover, c.coverDeep)))
            .drawBehind {
                // Cloth weave
                val step = 5.dp.toPx()
                val weave = Color.Black.copy(alpha = 0.07f)
                var x = -size.height
                while (x < size.width) {
                    drawLine(weave, Offset(x, 0f), Offset(x + size.height, size.height), 1f)
                    x += step
                }
                // Foil frame
                val inset = 7.dp.toPx()
                val inner = inset + 3.dp.toPx()
                drawRoundRect(
                    color = c.foil.copy(alpha = 0.8f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                    style = Stroke(1.2.dp.toPx())
                )
                drawRoundRect(
                    color = c.foil.copy(alpha = 0.35f),
                    topLeft = Offset(inner, inner),
                    size = Size(size.width - inner * 2, size.height - inner * 2),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                    style = Stroke(0.8.dp.toPx())
                )
                // Corner diamonds
                val r = 3.5.dp.toPx()
                listOf(
                    Offset(inset, inset), Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset), Offset(size.width - inset, size.height - inset)
                ).forEach { p ->
                    val diamond = Path().apply {
                        moveTo(p.x, p.y - r); lineTo(p.x + r, p.y); lineTo(p.x, p.y + r); lineTo(p.x - r, p.y); close()
                    }
                    drawPath(diamond, c.foil)
                }
            }
            .padding(contentPadding),
        content = content
    )
}

/** Wax-seal style round button (used for voice entry). */
@Composable
fun SealButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 62.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val c = Khata.colors
    Box(
        modifier = modifier
            .size(size)
            .shadow(8.dp, CircleShape, ambientColor = c.coverDeep, spotColor = c.coverDeep)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(c.cover, c.coverDeep)))
            .clickable { onClick() }
            .drawBehind {
                val outer = this.size.minDimension / 2f - 4.dp.toPx()
                drawCircle(c.foil.copy(alpha = 0.9f), radius = outer, style = Stroke(1.4.dp.toPx()))
                drawCircle(
                    c.foil.copy(alpha = 0.5f),
                    radius = outer - 4.dp.toPx(),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.5.dp.toPx()))
                    )
                )
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** Monogram in a seal ring — used as an avatar for customers and suppliers. */
@Composable
fun MonogramSeal(name: String, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.09f))
            .border(1.dp, color.copy(alpha = 0.55f), CircleShape)
            .drawBehind {
                drawCircle(
                    color.copy(alpha = 0.35f),
                    radius = this.size.minDimension / 2f - 3.dp.toPx(),
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 4f)))
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = firstGrapheme(name),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = (size.value * 0.42f).sp, lineHeight = (size.value * 0.5f).sp),
            color = color
        )
    }
}

/** First user-perceived character (keeps Bangla conjuncts like "শ্রী" intact). */
fun firstGrapheme(text: String): String {
    val s = text.trim()
    if (s.isEmpty()) return "?"
    return firstGraphemeOf(s).uppercase()
}

/**
 * Book index tabs: the selected tab is inked and stands taller than the others,
 * all sitting on one ruled baseline.
 */
@Composable
fun <T> LedgerTabs(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val c = Khata.colors
    val onBrand = MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(c.brand.copy(alpha = 0.6f), Offset(0f, size.height - 0.75f), Offset(size.width, size.height - 0.75f), 1.5f)
            }
            .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        items.forEach { (key, label) ->
            val isSelected = key == selected
            Box(
                modifier = Modifier
                    .then(if (!scrollable) Modifier.weight(1f) else Modifier)
                    .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                    .background(if (isSelected) c.brand else c.sheetDeep)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 14.dp, vertical = if (isSelected) 9.dp else 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) onBrand else c.inkSoft,
                    maxLines = 1
                )
            }
        }
    }
}

/** A row of "label ........ value" with dotted leaders, like a printed receipt. */
@Composable
fun ReceiptLine(
    label: String,
    amount: Double,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    emphasize: Boolean = false,
    sign: String? = null
) {
    val c = Khata.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = if (emphasize) 6.dp else 4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (emphasize) c.ink else c.inkSoft,
            maxLines = 2,
            modifier = Modifier.weight(1f, fill = false)
        )
        Canvas(
            Modifier
                .weight(1f)
                .height(10.dp)
                .padding(horizontal = 6.dp)
        ) {
            drawLine(
                color = c.inkFaint.copy(alpha = 0.6f),
                start = Offset(0f, size.height - 2f),
                end = Offset(size.width, size.height - 2f),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 5f))
            )
        }
        AmountText(
            amount = amount,
            color = color,
            fontSize = if (emphasize) 18.sp else 14.sp,
            sign = sign,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium
        )
    }
}

/** Small mono caption (times, counts, codes). */
@Composable
fun MonoCaption(text: String, color: Color, modifier: Modifier = Modifier, fontSize: TextUnit = 11.sp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = LedgerMono, fontSize = fontSize, letterSpacing = 0.sp),
        color = color,
        modifier = modifier,
        maxLines = 1
    )
}
