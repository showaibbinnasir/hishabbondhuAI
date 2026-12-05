package com.example.ui.screens

import com.example.ui.tour.tourTarget
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AmountText
import com.example.ui.components.DashedRule
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InkIconTile
import com.example.ui.components.InkStamp
import com.example.ui.components.LedgerTabs
import com.example.ui.components.TransactionRowItem
import com.example.ui.components.VerticalRule
import com.example.ui.components.formatTaka
import com.example.ui.components.localDigits
import com.example.ui.components.t
import com.example.ui.theme.Khata
import com.example.platform.rememberSystemAnimationsEnabled
import com.example.viewmodel.HisabViewModel
import com.example.viewmodel.TimePeriod
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/*
 * Home screen in rickshaw-art style (রিকশা পেইন্ট).
 * Same লাল খাতা palette and the same sections as before. Motifs taken from rickshaw and
 * truck painting: polka-dot frame, notched centre panel with corner roses, half-sun fan
 * arcade, lotus-and-heart vine, scalloped fringe, sawtooth border, painted lettering.
 * Everything is drawn on Canvas, so no images or extra resources are needed.
 *
 * Motion: sections rise in one after another, money counts up, the lotus vine grows in;
 * fans sweep, lotuses and roses sway, a glint runs along the polka frame, fringe beads swing,
 * the mic breathes and tiles press in. All loops run in the draw phase only (no recomposition),
 * and everything is still when the system "Remove animations" setting is on.
 */

/** Text colour on the crimson panel. */
private val Cream = Color(0xFFFBEFD9)

@Composable
fun DashboardScreen(
    viewModel: HisabViewModel,
    onNavigateToTransactions: () -> Unit,
    onNavigateToCustomers: () -> Unit
) {
    val profile by viewModel.profile.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val selectedPeriod by viewModel.selectedPeriod.collectAsState()
    val summary = viewModel.getFilteredSummary(selectedPeriod, transactions)
    val c = Khata.colors
    val pulse = rememberLoopPhase(1600)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(top = 4.dp, bottom = 112.dp)
    ) {
        // ── Rickshaw back panel ────────────────────────────────────────────
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp).reveal(0)) {
                RickshawPanel(modifier = Modifier.fillMaxWidth().tourTarget("hero")) {
                    Column {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                PaintedTitle(
                                    text = profile?.businessName?.takeIf { it.isNotBlank() } ?: t("আমার ব্যবসা", "My business")
                                )
                                val meta = listOfNotNull(
                                    profile?.businessType?.takeIf { it.isNotBlank() },
                                    profile?.ownerName?.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = Cream.copy(alpha = 0.8f), maxLines = 1)
                                }
                            }
                            InkStamp(
                                text = selectedPeriod.label,
                                color = c.foil,
                                rotation = -5f,
                                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Text(t("নিট লাভ", "Net profit"), style = MaterialTheme.typography.labelMedium, color = Cream.copy(alpha = 0.85f))
                        CountUpAmount(target = summary.netProfit, color = Cream, fontSize = 34.sp)
                        Text(
                            text = t(
                                "মোট লাভ ${formatTaka(summary.grossProfit)} − খরচ ${formatTaka(summary.operatingExpenses)}",
                                "Gross ${formatTaka(summary.grossProfit)} − expenses ${formatTaka(summary.operatingExpenses)}"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Cream.copy(alpha = 0.7f)
                        )

                        Spacer(Modifier.height(14.dp))
                        DashedRule(color = c.foil.copy(alpha = 0.5f))
                        Spacer(Modifier.height(12.dp))

                        Row(verticalAlignment = Alignment.Bottom) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t("নগদ ব্যালেন্স", "Cash balance"), style = MaterialTheme.typography.labelSmall, color = Cream.copy(alpha = 0.8f))
                                AmountText(amount = summary.netCashBalance, color = c.foil, fontSize = 20.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(t("আদায়", "Cash in"), style = MaterialTheme.typography.labelSmall, color = Cream.copy(alpha = 0.8f))
                                AmountText(amount = summary.cashInflow, color = Cream, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Voice strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.2f))
                                .border(1.dp, c.foil.copy(alpha = 0.6f), RoundedCornerShape(50))
                                .clickable { viewModel.openVoiceDialog() }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .testTag("hero_voice_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .drawBehind {
                                        // ripple ring
                                        val p = pulse.value
                                        drawCircle(
                                            c.foil.copy(alpha = (1f - p) * 0.6f),
                                            radius = size.minDimension / 2f * (0.55f + p * 0.5f),
                                            style = Stroke(1.2.dp.toPx())
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = c.foil,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer {
                                            val s = 1f + 0.1f * sin(2f * PI.toFloat() * pulse.value)
                                            scaleX = s
                                            scaleY = s
                                        }
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t("বলুন, হিসাব হবে", "Speak, it's recorded"), style = MaterialTheme.typography.labelLarge, color = Cream)
                                Text(
                                    t("“করিম ভাই ৫০০ টাকা বাকিতে নিল”", "“Karim took 500 on credit”"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Cream.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                "→",
                                color = c.foil,
                                fontSize = 18.sp,
                                modifier = Modifier.graphicsLayer {
                                    translationX = sin(2f * PI.toFloat() * pulse.value) * 3.dp.toPx()
                                }
                            )
                        }
                    }
                }
                ScallopFringe(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(16.dp)
                )
            }
        }

        // ── Period tabs ────────────────────────────────────────────────────
        item {
            LedgerTabs(
                items = TimePeriod.values().map { it to it.label },
                selected = selectedPeriod,
                onSelect = { viewModel.setPeriod(it) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).reveal(1)
            )
        }

        // ── জমা | খরচ sheet with a painted border band ────────────────────
        item {
            val sheetShape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
            Column(
                modifier = Modifier
                    .reveal(2)
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(c.sheet)
                    .border(1.dp, c.rule, sheetShape)
            ) {
                SawtoothStrip(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                )
                LedgerSplitRow(
                    left = {
                        ColumnHeader(t("জমা", "In"), c.income)
                        Text(t("বিক্রয় আয়", "Sales revenue"), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                        CountUpAmount(target = summary.salesRevenue, color = c.income, fontSize = 22.sp)
                        Text(
                            localDigits(t("${summary.orderCount}টি বিক্রি", "${summary.orderCount} sales")),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkFaint
                        )
                    },
                    right = {
                        ColumnHeader(t("খরচ", "Out"), c.expense)
                        Text(t("পরিচালন খরচ", "Operating expenses"), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                        CountUpAmount(target = summary.operatingExpenses, color = c.expense, fontSize = 22.sp)
                        Text(t("দোকান ও অন্যান্য", "Shop & other"), style = MaterialTheme.typography.labelSmall, color = c.inkFaint)
                    }
                )
                DashedRule()
                LedgerSplitRow(
                    leftModifier = Modifier.clickable { onNavigateToCustomers() },
                    left = {
                        Text(t("পাওনা · কাস্টমার", "Receivable · customers"), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                        AmountText(amount = summary.totalCustomerDues, color = c.due, fontSize = 18.sp)
                        Text(t("বাকির খাতা →", "Dues ledger →"), style = MaterialTheme.typography.labelSmall, color = c.brand)
                    },
                    right = {
                        Text(t("দেনা · সাপ্লায়ার", "Payable · suppliers"), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                        AmountText(amount = summary.totalSupplierPayables, color = c.info, fontSize = 18.sp)
                        Text(t("পাইকারি দেনা", "Wholesale dues"), style = MaterialTheme.typography.labelSmall, color = c.inkFaint)
                    }
                )
            }
        }

        // ── Quick actions ──────────────────────────────────────────────────
        item {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 26.dp).reveal(3)) {
                FloralHeading(title = t("দ্রুত কাজ", "Quick actions"))
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().tourTarget("quick"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionItem(t("বিক্রি", "Sale"), Icons.Filled.Sell, c.income, Modifier.weight(1f)) { viewModel.openManualDialog() }
                    QuickActionItem(t("খরচ", "Expense"), Icons.Filled.Receipt, c.expense, Modifier.weight(1f)) { viewModel.openManualDialog() }
                    QuickActionItem(t("পণ্য/স্টক", "Stock"), Icons.Filled.Inventory2, c.info, Modifier.weight(1f)) { viewModel.openProductDialog() }
                    QuickActionItem(t("বাকির খাতা", "Dues"), Icons.AutoMirrored.Filled.MenuBook, c.due, Modifier.weight(1f)) { onNavigateToCustomers() }
                }
            }
        }

        // ── Lotus-vine divider ─────────────────────────────────────────────
        item {
            LotusVineDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 24.dp)
                    .height(40.dp)
            )
        }

        // ── Recent entries ─────────────────────────────────────────────────
        item {
            FloralHeading(
                title = t("সাম্প্রতিক এন্ট্রি", "Recent entries"),
                actionLabel = t("সব দেখুন", "See all"),
                onAction = onNavigateToTransactions,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp).reveal(4)
            )
        }

        val recent = transactions.take(5)
        item {
            if (recent.isEmpty()) {
                EmptyStateView(
                    iconEmoji = "🧾",
                    title = t("খাতা এখনো খালি", "Your khata is empty"),
                    description = t(
                        "নিচের লাল সিলে চেপে বাংলায় বলুন, অথবা “নতুন এন্ট্রি” চেপে প্রথম হিসাব লিখুন।",
                        "Tap the red seal below and speak in Bangla, or tap “New entry” to write your first record."
                    )
                )
            } else {
                Column(
                    modifier = Modifier
                        .reveal(5)
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, c.rule, RoundedCornerShape(8.dp))
                ) {
                    recent.forEachIndexed { i, tx ->
                        TransactionRowItem(
                            tx = tx,
                            onDelete = { viewModel.deleteTransaction(it) },
                            onClick = onNavigateToTransactions,
                            showDivider = i < recent.lastIndex
                        )
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Rickshaw-art pieces
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Painted panel:
 *  • outer gold frame studded with alternating red/blue polka dots
 *  • inner crimson panel with notched corners, outlined in cream
 *  • a painted rose in each notched corner
 *  • an arcade of half-sun fans along the top
 *  • a green lotus vine with heart-centred lotuses along the bottom
 */
@Composable
private fun RickshawPanel(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val c = Khata.colors
    val band = 12.dp
    val notch = 24.dp
    val phase = rememberLoopPhase(6000)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.foil)
            .drawBehind {
                val ph = phase.value
                val b = band.toPx()
                val n = notch.toPx()
                val w = size.width
                val h = size.height

                // Polka-dot frame
                drawPolkaFrame(inset = b / 2f, spacing = 13.dp.toPx(), radius = 3.6.dp.toPx(), colors = listOf(c.expense, c.info), glint = ph, glintColor = Cream)

                // Corner squares, each holding a rose
                val corners = listOf(
                    Offset(b, b), Offset(w - b - n, b),
                    Offset(b, h - b - n), Offset(w - b - n, h - b - n)
                )
                corners.forEachIndexed { idx, tl ->
                    drawRect(c.coverDeep, topLeft = tl, size = Size(n, n))
                    val rc = Offset(tl.x + n / 2f, tl.y + n / 2f)
                    rotate(degrees = sin(2f * PI.toFloat() * (ph + idx * 0.25f)) * 10f, pivot = rc) {
                        drawRose(rc, n * 0.38f, petal = c.expense, shade = c.cover, light = Cream, heart = c.foil)
                    }
                }

                // Notched inner panel
                val panel = notchedPanel(left = b, top = b, right = w - b, bottom = h - b, n = n)
                drawPath(panel, Brush.verticalGradient(listOf(c.cover, c.coverDeep)))
                drawPath(panel, Cream.copy(alpha = 0.85f), style = Stroke(1.5.dp.toPx()))

                // Scattered paint dots (like the dark background of a rickshaw panel)
                val dotColors = listOf(c.income, c.info, c.foil)
                var k = 0
                var dy = b + n + 18.dp.toPx()
                while (dy < h - b - 60.dp.toPx()) {
                    drawCircle(dotColors[k % 3].copy(alpha = 0.55f), 1.6.dp.toPx(), Offset(b + 8.dp.toPx(), dy))
                    drawCircle(dotColors[(k + 1) % 3].copy(alpha = 0.55f), 1.6.dp.toPx(), Offset(w - b - 8.dp.toPx(), dy + 9.dp.toPx()))
                    dy += 22.dp.toPx()
                    k++
                }

                // Half-sun fan arcade along the top edge
                drawFanArcade(
                    left = b + n + 4.dp.toPx(),
                    right = w - b - n - 4.dp.toPx(),
                    baseline = b + 20.dp.toPx(),
                    radius = 9.dp.toPx(),
                    fan = c.foil,
                    rays = c.cover,
                    dots = Cream,
                    spin = ph
                )

                // Lotus vine along the bottom edge
                drawLotusVine(
                    left = b + n + 2.dp.toPx(),
                    right = w - b - n - 2.dp.toPx(),
                    centerY = h - b - 19.dp.toPx(),
                    amplitude = 5.dp.toPx(),
                    wavelength = 64.dp.toPx(),
                    vine = c.income,
                    leaf = c.income,
                    petal = c.foil,
                    inner = c.expense,
                    heart = Cream,
                    sway = ph
                )
            }
            .padding(start = 26.dp, end = 26.dp, top = 40.dp, bottom = 58.dp),
        content = content
    )
}

/** Rectangle with square notches cut into each corner (the classic rickshaw centre panel). */
private fun notchedPanel(left: Float, top: Float, right: Float, bottom: Float, n: Float) = Path().apply {
    moveTo(left + n, top)
    lineTo(right - n, top)
    lineTo(right - n, top + n)
    lineTo(right, top + n)
    lineTo(right, bottom - n)
    lineTo(right - n, bottom - n)
    lineTo(right - n, bottom)
    lineTo(left + n, bottom)
    lineTo(left + n, bottom - n)
    lineTo(left, bottom - n)
    lineTo(left, top + n)
    lineTo(left + n, top + n)
    close()
}

/** Business name in painted block letters: a dark offset shadow under gold lettering. */
@Composable
private fun PaintedTitle(text: String) {
    val c = Khata.colors
    val style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
    Box {
        Text(
            text = text,
            style = style,
            color = Color.Black.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(x = 2.dp, y = 2.dp)
        )
        Text(text = text, style = style, color = c.foil, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Scalloped fringe hanging under the panel: orange scallops with cream dots, beads between. */
@Composable
private fun ScallopFringe(modifier: Modifier = Modifier) {
    val c = Khata.colors
    val phase = rememberLoopPhase(2400)
    Canvas(modifier = modifier) {
        val ph = phase.value
        val spacing = 18.dp.toPx()
        val count = (size.width / spacing).toInt().coerceAtLeast(1)
        val w = size.width / count
        val r = w / 2f
        drawRect(c.coverDeep, size = Size(size.width, 2.dp.toPx()))
        for (i in 0 until count) {
            val cx = w * i + r
            drawArc(
                color = c.due,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - r, 2.dp.toPx() - r * 0.9f),
                size = Size(r * 2f, r * 1.8f)
            )
            drawCircle(Cream, 1.8.dp.toPx(), Offset(cx, 2.dp.toPx() + r * 0.42f))
            if (i < count - 1) {
                val swing = sin(2f * PI.toFloat() * ph + i * 0.7f) * 1.6.dp.toPx()
                drawLine(c.coverDeep.copy(alpha = 0.5f), Offset(cx + r, 2.dp.toPx()), Offset(cx + r + swing, 2.dp.toPx() + r * 0.85f), 1f)
                drawCircle(c.expense, 2.dp.toPx(), Offset(cx + r + swing, 2.dp.toPx() + r * 1.05f))
            }
        }
    }
}

/** Sawtooth strip with a dotted line, like the outer border of a painted band. */
@Composable
private fun SawtoothStrip(modifier: Modifier = Modifier) {
    val c = Khata.colors
    Canvas(modifier = modifier) {
        val toothW = 10.dp.toPx()
        val toothH = size.height * 0.6f
        drawRect(c.cover, size = Size(size.width, size.height * 0.25f))
        val count = (size.width / toothW).toInt().coerceAtLeast(1)
        val w = size.width / count
        for (i in 0 until count) {
            val x = i * w
            val tooth = Path().apply {
                moveTo(x, size.height * 0.25f)
                lineTo(x + w, size.height * 0.25f)
                lineTo(x + w / 2f, size.height * 0.25f + toothH)
                close()
            }
            drawPath(tooth, if (i % 2 == 0) c.cover else c.due)
        }
        var dx = w
        while (dx < size.width) {
            drawCircle(c.foil, 1.3.dp.toPx(), Offset(dx, size.height * 0.25f + toothH * 0.55f))
            dx += w
        }
    }
}

/** A full-width lotus vine used as a divider between sections. */
@Composable
private fun LotusVineDivider(modifier: Modifier = Modifier) {
    val c = Khata.colors
    val motion = rememberMotionEnabled()
    val phase = rememberLoopPhase(5000)
    var grown by rememberSaveable { mutableStateOf(!motion) }
    val grow = remember { Animatable(if (grown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!grown) {
            delay(450)
            grow.animateTo(1f, tween(1300, easing = FastOutSlowInEasing))
            grown = true
        }
    }
    Canvas(modifier = modifier) {
        drawLine(
            c.cover.copy(alpha = 0.5f), Offset(0f, 2.dp.toPx()), Offset(size.width, 2.dp.toPx()), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
        )
        clipRect(right = size.width * grow.value) {
            drawLotusVine(
                left = 6.dp.toPx(),
                right = size.width - 6.dp.toPx(),
                centerY = size.height / 2f + 1.dp.toPx(),
                amplitude = 6.dp.toPx(),
                wavelength = 72.dp.toPx(),
                vine = c.income,
                leaf = c.income,
                petal = c.due,
                inner = c.expense,
                heart = c.expense,
                sway = phase.value
            )
        }
        drawLine(
            c.cover.copy(alpha = 0.5f), Offset(0f, size.height - 2.dp.toPx()), Offset(size.width, size.height - 2.dp.toPx()), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
        )
    }
}

/** Section title with a small heart-lotus and a red/blue polka underline. */
@Composable
private fun FloralHeading(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = Khata.colors
    val phase = rememberLoopPhase(4200)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(24.dp)) {
                    val base = Offset(size.width / 2f, size.height * 0.92f)
                    rotate(degrees = sin(2f * PI.toFloat() * phase.value) * 8f, pivot = base) {
                        drawLotus(
                            base = base,
                            height = size.height * 0.85f,
                            petal = c.due,
                            inner = c.expense,
                            heart = Cream
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = c.ink)
            }
            Canvas(
                Modifier
                    .padding(start = 2.dp, top = 3.dp)
                    .width(112.dp)
                    .height(6.dp)
            ) {
                val step = 9.dp.toPx()
                var x = 3.dp.toPx()
                var i = 0
                while (x < size.width) {
                    drawCircle(if (i % 2 == 0) c.expense else c.info, 2.4.dp.toPx(), Offset(x, size.height / 2f))
                    x += step
                    i++
                }
            }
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

// ── Drawing primitives ──────────────────────────────────────────────────────

/** Dots around a rectangle's perimeter, alternating colours. */
private fun DrawScope.drawPolkaFrame(
    inset: Float,
    spacing: Float,
    radius: Float,
    colors: List<Color>,
    glint: Float = -1f,
    glintColor: Color = Color.White
) {
    val w = size.width - inset * 2f
    val h = size.height - inset * 2f
    val nx = (w / spacing).toInt().coerceAtLeast(1)
    val ny = (h / spacing).toInt().coerceAtLeast(1)
    val sx = w / nx
    val sy = h / ny
    // A glint travels clockwise: along the top, down the right, back along the bottom, up the left.
    fun dot(col: Color, at: Offset, pos: Float) {
        var d = kotlin.math.abs(pos - glint)
        d = minOf(d, 1f - d)
        val lit = if (glint < 0f) 0f else (1f - d / 0.05f).coerceIn(0f, 1f)
        drawCircle(col, radius * (1f + 0.3f * lit), at)
        if (lit > 0f) drawCircle(glintColor.copy(alpha = 0.85f * lit), radius * 0.45f, at)
    }
    for (i in 0..nx) {
        val col = colors[i % colors.size]
        dot(col, Offset(inset + i * sx, inset), 0.25f * i / nx)
        dot(col, Offset(inset + i * sx, size.height - inset), 0.75f - 0.25f * i / nx)
    }
    for (j in 1 until ny) {
        val col = colors[j % colors.size]
        dot(col, Offset(inset, inset + j * sy), 1f - 0.25f * j / ny)
        dot(col, Offset(size.width - inset, inset + j * sy), 0.25f + 0.25f * j / ny)
    }
}

/** A stylised painted rose: five outer petals, a cupped centre and cream highlight strokes. */
private fun DrawScope.drawRose(center: Offset, radius: Float, petal: Color, shade: Color, light: Color, heart: Color) {
    for (i in 0 until 5) {
        val a = (2.0 * PI * i / 5 - PI / 2).toFloat()
        drawCircle(petal, radius * 0.45f, Offset(center.x + cos(a) * radius * 0.55f, center.y + sin(a) * radius * 0.55f))
    }
    drawCircle(shade, radius * 0.55f, center)
    val stroke = Stroke(width = radius * 0.12f)
    drawArc(light.copy(alpha = 0.9f), 200f, 150f, false, Offset(center.x - radius * 0.42f, center.y - radius * 0.42f), Size(radius * 0.84f, radius * 0.84f), style = stroke)
    drawArc(light.copy(alpha = 0.7f), 20f, 150f, false, Offset(center.x - radius * 0.26f, center.y - radius * 0.26f), Size(radius * 0.52f, radius * 0.52f), style = stroke)
    drawCircle(heart, radius * 0.13f, center)
}

/** Row of half-sun fans: gold half-discs with ray lines and a dot above each. */
private fun DrawScope.drawFanArcade(
    left: Float,
    right: Float,
    baseline: Float,
    radius: Float,
    fan: Color,
    rays: Color,
    dots: Color,
    spin: Float = 0f
) {
    if (right <= left) return
    val count = ((right - left) / (radius * 2.3f)).toInt().coerceAtLeast(1)
    val step = (right - left) / count
    for (i in 0 until count) {
        val cx = left + step * i + step / 2f
        drawArc(fan, 180f, 180f, true, Offset(cx - radius, baseline - radius), Size(radius * 2f, radius * 2f))
        for (r in 1..5) {
            // Rays sweep across the half-sun like a turning hand fan.
            val a = (PI + PI * (((r / 6.0) + spin) % 1.0)).toFloat()
            drawLine(
                rays,
                Offset(cx + cos(a) * radius * 0.3f, baseline + sin(a) * radius * 0.3f),
                Offset(cx + cos(a) * radius * 0.92f, baseline + sin(a) * radius * 0.92f),
                1.2.dp.toPx()
            )
        }
        drawArc(rays, 180f, 180f, true, Offset(cx - radius * 0.3f, baseline - radius * 0.3f), Size(radius * 0.6f, radius * 0.6f))
        drawCircle(dots, 1.4.dp.toPx(), Offset(cx, baseline - radius - 3.dp.toPx()))
    }
    drawLine(fan, Offset(left, baseline + 1.dp.toPx()), Offset(right, baseline + 1.dp.toPx()), 1.dp.toPx())
}

/** Heart shape whose point sits at the bottom. */
private fun DrawScope.drawHeart(center: Offset, s: Float, color: Color) {
    val heart = Path().apply {
        moveTo(center.x, center.y + s * 0.55f)
        cubicTo(center.x - s * 1.1f, center.y - s * 0.1f, center.x - s * 0.45f, center.y - s * 0.95f, center.x, center.y - s * 0.35f)
        cubicTo(center.x + s * 0.45f, center.y - s * 0.95f, center.x + s * 1.1f, center.y - s * 0.1f, center.x, center.y + s * 0.55f)
        close()
    }
    drawPath(heart, color)
}

/** Lotus (tulip-like) flower standing on [base]: three pointed petals and a heart in the middle. */
private fun DrawScope.drawLotus(base: Offset, height: Float, petal: Color, inner: Color, heart: Color) {
    val h = height
    fun petalPath(tipX: Float, tipY: Float, spread: Float) = Path().apply {
        moveTo(base.x, base.y)
        quadraticBezierTo(base.x + spread, base.y - h * 0.35f, tipX, tipY)
        quadraticBezierTo(base.x + spread * 0.2f, base.y - h * 0.45f, base.x, base.y)
        close()
    }
    // side petals
    drawPath(petalPath(base.x - h * 0.55f, base.y - h * 0.62f, -h * 0.55f), petal)
    drawPath(petalPath(base.x + h * 0.55f, base.y - h * 0.62f, h * 0.55f), petal)
    // centre petal
    val centre = Path().apply {
        moveTo(base.x, base.y)
        cubicTo(base.x - h * 0.42f, base.y - h * 0.45f, base.x - h * 0.15f, base.y - h * 0.8f, base.x, base.y - h)
        cubicTo(base.x + h * 0.15f, base.y - h * 0.8f, base.x + h * 0.42f, base.y - h * 0.45f, base.x, base.y)
        close()
    }
    drawPath(centre, petal)
    drawOval(inner, topLeft = Offset(base.x - h * 0.2f, base.y - h * 0.62f), size = Size(h * 0.4f, h * 0.55f))
    drawHeart(Offset(base.x, base.y - h * 0.36f), h * 0.14f, heart)
}

/** Wavy vine with alternating leaves and a lotus on every crest. */
private fun DrawScope.drawLotusVine(
    left: Float,
    right: Float,
    centerY: Float,
    amplitude: Float,
    wavelength: Float,
    vine: Color,
    leaf: Color,
    petal: Color,
    inner: Color,
    heart: Color,
    sway: Float = 0f
) {
    if (right <= left) return
    val k = (2.0 * PI / wavelength).toFloat()
    val path = Path()
    var x = left
    path.moveTo(x, centerY)
    while (x <= right) {
        path.lineTo(x, centerY + sin((x - left) * k) * amplitude)
        x += 2f
    }
    drawPath(path, vine, style = Stroke(width = 2.2.dp.toPx()))

    // Leaves in the troughs, lotuses on the crests
    var px = left + wavelength / 4f
    var crest = false
    var idx = 0
    while (px < right - 4.dp.toPx()) {
        val py = centerY + sin((px - left) * k) * amplitude
        val wave = sin(2f * PI.toFloat() * (sway + idx * 0.17f))
        if (crest) {
            rotate(degrees = wave * 7f, pivot = Offset(px, py)) {
                drawLotus(Offset(px, py), amplitude * 3.4f, petal, inner, heart)
            }
        } else {
            rotate(degrees = -30f + wave * 5f, pivot = Offset(px - 6.dp.toPx(), py)) {
                drawOval(leaf, topLeft = Offset(px - 13.dp.toPx(), py - 2.5.dp.toPx()), size = Size(11.dp.toPx(), 5.dp.toPx()))
            }
            rotate(degrees = 30f - wave * 5f, pivot = Offset(px + 6.dp.toPx(), py)) {
                drawOval(leaf, topLeft = Offset(px + 2.dp.toPx(), py - 2.5.dp.toPx()), size = Size(11.dp.toPx(), 5.dp.toPx()))
            }
        }
        crest = !crest
        idx++
        px += wavelength / 2f
    }
}

/** Polka strip helper for tiles. */
private fun DrawScope.drawPolkaStrip(top: Float, height: Float, colors: List<Color>, background: Color) {
    drawRect(background, topLeft = Offset(0f, top), size = Size(size.width, height))
    val r = height * 0.32f
    val step = r * 3f
    var x = step / 2f
    var i = 0
    while (x < size.width) {
        drawCircle(colors[i % colors.size], r, Offset(x, top + height / 2f))
        x += step
        i++
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Ledger layout helpers (unchanged structure)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun ColumnHeader(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = color,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

/** Two ledger columns separated by a vertical hairline, equal height. */
@Composable
private fun LedgerSplitRow(
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
    leftModifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(leftModifier)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) { left() }
        VerticalRule()
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) { right() }
    }
}

/** Quick-action tile: arched top with a mini half-sun, polka-dot strip at the base. */
@Composable
fun QuickActionItem(
    title: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = Khata.colors
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 600f),
        label = "tilePress"
    )
    val spin = rememberLoopPhase(3600)
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(c.sheet)
            .border(1.dp, c.rule, shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current) { onClick() }
            .drawBehind {
                val stripH = 8.dp.toPx()
                drawPolkaStrip(
                    top = size.height - stripH,
                    height = stripH,
                    colors = listOf(color, c.foil),
                    background = color.copy(alpha = 0.12f)
                )
                drawFanArcade(
                    left = size.width / 2f - 7.dp.toPx(),
                    right = size.width / 2f + 7.dp.toPx(),
                    baseline = 8.dp.toPx(),
                    radius = 5.dp.toPx(),
                    fan = c.foil,
                    rays = color,
                    dots = Color.Transparent,
                    spin = spin.value
                )
            }
            .padding(top = 14.dp, bottom = 16.dp, start = 4.dp, end = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        InkIconTile(icon = icon, color = color)
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = c.ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Motion helpers
// ═════════════════════════════════════════════════════════════════════════════

/** False when the user turned animations off (Developer options / Accessibility → Remove animations). */
@Composable
private fun rememberMotionEnabled(): Boolean = rememberSystemAnimationsEnabled()

/**
 * A 0→1 looping phase. Read `.value` inside draw / graphicsLayer lambdas so only the
 * draw phase runs each frame — no recomposition.
 */
@Composable
private fun rememberLoopPhase(durationMillis: Int): State<Float> {
    if (!rememberMotionEnabled()) return remember { mutableStateOf(0f) }
    val transition = rememberInfiniteTransition(label = "loop")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis, easing = LinearEasing)),
        label = "phase"
    )
}

/** Fade-and-rise entrance, staggered by [index]. Plays once (survives scrolling and rotation). */
private fun Modifier.reveal(index: Int): Modifier = composed {
    val motion = rememberMotionEnabled()
    var played by rememberSaveable { mutableStateOf(!motion) }
    val progress = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!played) {
            delay(index * 90L)
            progress.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
            played = true
        }
    }
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 26.dp.toPx()
    }
}

/** Money that counts up to its value whenever the value changes. */
@Composable
private fun CountUpAmount(target: Double, color: Color, fontSize: TextUnit) {
    val motion = rememberMotionEnabled()
    val anim = remember { Animatable(if (motion) 0f else target.toFloat()) }
    LaunchedEffect(target) {
        if (motion) anim.animateTo(target.toFloat(), tween(900, easing = FastOutSlowInEasing))
        else anim.snapTo(target.toFloat())
    }
    // Show the exact figure once the animation settles (Float can't hold every Double exactly).
    val shown = if (anim.isRunning) anim.value.toDouble() else target
    AmountText(amount = shown, color = color, fontSize = fontSize, fontWeight = FontWeight.SemiBold)
}
