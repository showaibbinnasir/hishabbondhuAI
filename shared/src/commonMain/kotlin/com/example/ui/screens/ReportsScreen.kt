package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AmountText
import com.example.ui.components.AppLanguage
import com.example.ui.components.DashedRule
import com.example.ui.components.InkStamp
import com.example.ui.components.LedgerCard
import com.example.ui.components.LedgerTabs
import com.example.ui.components.ReceiptLine
import com.example.ui.components.ReceiptShape
import com.example.ui.components.SectionHeading
import com.example.ui.components.formatTaka
import com.example.ui.components.localDigits
import com.example.ui.components.t
import com.example.ui.theme.Khata
import com.example.platform.DateLocale
import com.example.platform.currentTimeMillis
import com.example.platform.formatDate
import com.example.platform.localDateParts
import com.example.platform.rememberTextSharer
import com.example.platform.startOfDay
import com.example.viewmodel.HisabViewModel
import com.example.viewmodel.TimePeriod

@Composable
fun ReportsScreen(viewModel: HisabViewModel) {
    val shareText = rememberTextSharer()
    val transactions by viewModel.transactions.collectAsState()
    val products by viewModel.products.collectAsState()
    val profile by viewModel.profile.collectAsState()
    val c = Khata.colors

    // Sales per calendar day for the last 7 days (oldest first), labelled with the real weekday.
    val last7Days: List<Pair<String, Double>> = remember(transactions, AppLanguage.isBangla) {
        val bnDays = listOf("রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি")
        val enDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val now = currentTimeMillis()
        (6 downTo 0).map { daysAgo ->
            val start = startOfDay(now, daysAgo)
            val dow = localDateParts(start).dayOfWeek - 1
            val end = startOfDay(now, daysAgo - 1)
            val total = transactions.filter { it.type == "SALE" && it.timestamp >= start && it.timestamp < end }.sumOf { it.amount }
            (if (AppLanguage.isBangla) bnDays[dow] else enDays[dow]) to total
        }
    }

    var selectedPeriod by remember { mutableStateOf(TimePeriod.THIS_MONTH) }
    val summary = viewModel.getFilteredSummary(selectedPeriod, transactions)

    // Calculate Stock Valuation
    val totalStockValue = products.sumOf { it.purchaseCost * it.currentStock }

    val grossMarginPct = if (summary.salesRevenue > 0) ((summary.grossProfit / summary.salesRevenue) * 100).toInt() else 0
    val netMarginPct = if (summary.salesRevenue > 0) ((summary.netProfit / summary.salesRevenue) * 100).toInt() else 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LedgerTabs(
                items = TimePeriod.values().map { it to it.label },
                selected = selectedPeriod,
                onSelect = { selectedPeriod = it }
            )
        }

        // ── Profit & loss — a printed receipt ─────────────────────────────
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ReceiptShape())
                    .background(c.sheet)
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 26.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("লাভ-ক্ষতির হিসাব", "Profit & loss"), style = MaterialTheme.typography.titleLarge, color = c.ink)
                        Text(
                            profile?.businessName?.takeIf { it.isNotBlank() } ?: t("আমার ব্যবসা", "My business"),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkFaint
                        )
                    }
                    InkStamp(text = selectedPeriod.label, color = c.cover, rotation = -6f)
                }
                Spacer(Modifier.height(12.dp))
                DashedRule()
                Spacer(Modifier.height(8.dp))

                ReceiptLine(t("বিক্রয় আয়", "Sales revenue"), summary.salesRevenue)
                ReceiptLine(t("পণ্যের ক্রয়মূল্য", "Cost of goods"), summary.costOfGoodsSold, color = c.expense, sign = "−")
                ReceiptLine(
                    localDigits(t("মোট লাভ · $grossMarginPct%", "Gross profit · $grossMarginPct%")),
                    summary.grossProfit,
                    color = c.income,
                    emphasize = true
                )
                ReceiptLine(t("পরিচালন খরচ", "Operating expenses"), summary.operatingExpenses, color = c.expense, sign = "−")

                Spacer(Modifier.height(8.dp))
                // Double rule — the accountant's "final total" line
                DashedRule(color = c.ink.copy(alpha = 0.5f), dash = 100.dp, gap = 0.dp)
                Spacer(Modifier.height(2.dp))
                DashedRule(color = c.ink.copy(alpha = 0.5f), dash = 100.dp, gap = 0.dp)
                Spacer(Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("নিট লাভ", "Net profit"), style = MaterialTheme.typography.titleLarge, color = c.ink)
                        Text(
                            localDigits(t("মার্জিন $netMarginPct%", "Margin $netMarginPct%")),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkFaint
                        )
                    }
                    AmountText(
                        amount = summary.netProfit,
                        color = if (summary.netProfit >= 0) c.income else c.expense,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ── Cash & balance sheet ───────────────────────────────────────────
        item {
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeading(t("নগদ ও স্থিতি", "Cash & balances"))
                Spacer(Modifier.height(10.dp))
                ReceiptLine(t("আদায় (নগদ/বিকাশ)", "Cash/MFS in"), summary.cashInflow, color = c.income, sign = "+")
                ReceiptLine(t("প্রদান", "Cash out"), summary.cashOutflow, color = c.expense, sign = "−")
                ReceiptLine(t("নিট নগদ", "Net cash"), summary.netCashBalance, color = c.brand, emphasize = true)
                Spacer(Modifier.height(8.dp))
                DashedRule()
                Spacer(Modifier.height(6.dp))
                ReceiptLine(t("কাস্টমারের কাছে পাওনা", "Customer dues"), summary.totalCustomerDues, color = c.due)
                ReceiptLine(t("সাপ্লায়ারের দেনা", "Supplier payables"), summary.totalSupplierPayables, color = c.info)
                ReceiptLine(t("স্টকের মূল্য (ক্রয়দামে)", "Stock value (at cost)"), totalStockValue, color = c.gold)
            }
        }

        // ── 7-day sales, hand-inked ────────────────────────────────────────
        item {
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeading(t("গত ৭ দিনের বিক্রি", "Sales · last 7 days"))
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("মোট ", "Total "), style = MaterialTheme.typography.labelMedium, color = c.inkFaint)
                    AmountText(amount = last7Days.sumOf { it.second }, color = c.ink, fontSize = 13.sp)
                }
                Spacer(Modifier.height(14.dp))
                SalesBars(values = last7Days.map { it.second })
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    last7Days.forEachIndexed { i, (day, _) ->
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (i == last7Days.lastIndex) c.cover else c.inkFaint,
                            fontWeight = if (i == last7Days.lastIndex) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // ── Share ──────────────────────────────────────────────────────────
        item {
            Button(
                onClick = {
                    val dateStr = formatDate(currentTimeMillis(), "dd-MM-yyyy", DateLocale.DEVICE)
                    val businessName = profile?.businessName ?: "হিসাববন্ধু"
                    val reportTitle = t("$businessName — আর্থিক হিসাব প্রতিবেদন", "$businessName — Financial Report")
                    val dateLabel = t("তারিখ", "Date")
                    val periodLabel = t("সময়কাল", "Period")
                    val salesLabel = t("১. মোট বিক্রয় রাজস্ব", "1. Total Sales Revenue")
                    val cogsLabel = t("২. পণ্যের কেনা দাম (COGS)", "2. Cost of Goods Sold (COGS)")
                    val grossProfitLabel = t("৩. মোট লাভ (Gross Profit)", "3. Gross Profit")
                    val marginLabel = t("মার্জিন", "Margin")
                    val opExpensesLabel = t("৪. মোট পরিচালনা খরচ", "4. Operating Expenses")
                    val netProfitLabel = t("নিট লাভ (Net Profit)", "Net Profit")
                    val cashBalLabel = t("ক্যাশ ব্যালেন্স", "Cash Balance")
                    val customerDuesLabel = t("কাস্টমারদের কাছে মোট বাকি পাওনা", "Total Customer Dues")
                    val supplierPayablesLabel = t("সাপ্লায়ার বাকি", "Supplier Payables")
                    val inventoryStockLabel = t("ইনভেন্টরি স্টক মূল্য", "Inventory Stock Value")
                    val footerLabel = t("হিসাববন্ধু এআই মোবাইল অ্যাপ দ্বারা প্রস্তুতকৃত", "Generated by HisabBondhu AI Mobile App")

                    val reportText = """
                        ======================================
                        $reportTitle
                        $dateLabel: $dateStr | $periodLabel: ${selectedPeriod.label}
                        ======================================
                        $salesLabel: ${formatTaka(summary.salesRevenue)}
                        $cogsLabel: ${formatTaka(summary.costOfGoodsSold)}
                        $grossProfitLabel: ${formatTaka(summary.grossProfit)} ($marginLabel: $grossMarginPct%)
                        $opExpensesLabel: ${formatTaka(summary.operatingExpenses)}
                        --------------------------------------
                        $netProfitLabel: ${formatTaka(summary.netProfit)} ($marginLabel: $netMarginPct%)
                        --------------------------------------
                        • $cashBalLabel: ${formatTaka(summary.netCashBalance)}
                        • $customerDuesLabel: ${formatTaka(summary.totalCustomerDues)}
                        • $supplierPayablesLabel: ${formatTaka(summary.totalSupplierPayables)}
                        • $inventoryStockLabel: ${formatTaka(totalStockValue)}
                        ======================================
                        $footerLabel
                    """.trimIndent()

                    shareText(reportText, t("আর্থিক প্রতিবেদন শেয়ার বা এক্সপোর্ট করুন", "Share / export financial report"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.brand)
            ) {
                Icon(imageVector = Icons.Filled.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(t("রিপোর্ট শেয়ার করুন (টেক্সট)", "Share report (text)"), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Bars drawn like ink on ruled paper: hatched fill, solid cap, today in khata red. */
@Composable
private fun SalesBars(values: List<Double>) {
    val c = Khata.colors
    val ink = c.brand
    val today = c.cover
    val rule = c.rule
    val peak = values.maxOrNull() ?: 0.0
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Ruled guide lines
            val guides = 4
            for (g in 0..guides) {
                val y = size.height * g / guides
                drawLine(
                    rule, Offset(0f, y), Offset(size.width, y), 1f,
                    pathEffect = if (g == guides) null else PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                )
            }
            val slot = size.width / values.size
            val barW = slot * 0.46f
            values.forEachIndexed { i, v ->
                val ratio = if (peak > 0.0) (v / peak).toFloat().coerceIn(0.03f, 1f) else 0.03f
                val h = size.height * 0.92f * ratio
                val x = slot * i + (slot - barW) / 2f
                val y = size.height - h
                val color = if (i == values.lastIndex) today else ink
                // Hatching
                clipRect(left = x, top = y, right = x + barW, bottom = size.height) {
                    val step = 5.dp.toPx()
                    var hx = x - h
                    while (hx < x + barW) {
                        drawLine(color.copy(alpha = 0.55f), Offset(hx, size.height), Offset(hx + h, y), 1.4f)
                        hx += step
                    }
                }
                // Outline + solid cap
                drawRect(color, topLeft = Offset(x, y), size = Size(barW, h), style = Stroke(1.5f))
                drawRect(color, topLeft = Offset(x, y), size = Size(barW, 3.dp.toPx()))
            }
        }
    }
}
