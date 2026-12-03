package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TransactionEntity
import com.example.ui.theme.Khata
import com.example.ui.theme.KhataColors
import com.example.platform.DateLocale
import com.example.platform.formatDate
import com.example.platform.groupThousands

fun formatTaka(amount: Double): String {
    val formatted = groupThousands(amount.toLong())
    return "৳$formatted"
}

/** Converts Bangla digits (০-৯) to ASCII 0-9 so Bangla-keyboard input can be parsed. */
fun normalizeBanglaDigits(input: String): String = buildString(input.length) {
    for (c in input) append(if (c in '০'..'৯') '0' + (c - '০') else c)
}

/**
 * Parses an amount typed by the user: accepts Bangla digits, thousands separators
 * ("1,500") and surrounding spaces. Returns null for anything else.
 */
fun parseAmountInput(input: String): Double? =
    normalizeBanglaDigits(input).replace(",", "").replace("৳", "").replace("টাকা", "").trim()
        .takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it.isFinite() }

fun formatDateTime(timestamp: Long): String {
    return formatDate(timestamp, "dd MMM, hh:mm a", DateLocale.DEVICE)
}

// ─────────────────────────────────────────────────────────────────────────────
//  Transaction type → ink colour, label, icon
// ─────────────────────────────────────────────────────────────────────────────

data class TxMeta(val color: Color, val label: String, val icon: ImageVector, val isIncoming: Boolean)

fun txMeta(type: String, c: KhataColors): TxMeta = when (type) {
    "SALE" -> TxMeta(c.income, t("বিক্রি", "Sale"), Icons.Filled.Sell, true)
    "EXPENSE" -> TxMeta(c.expense, t("খরচ", "Expense"), Icons.Filled.Receipt, false)
    "PURCHASE" -> TxMeta(c.info, t("ক্রয়", "Purchase"), Icons.Filled.ShoppingBag, false)
    "CUSTOMER_PAYMENT" -> TxMeta(c.customerPayment, t("বাকি আদায়", "Due collected"), Icons.Filled.Savings, true)
    "SUPPLIER_PAYMENT" -> TxMeta(c.supplierPayment, t("দেনা শোধ", "Supplier paid"), Icons.Filled.LocalShipping, false)
    else -> TxMeta(c.due, type, Icons.Filled.Payments, false)
}

/** Short payment-method name: "বিকাশ (bKash)" → "বিকাশ" / "bKash". */
fun shortPaymentMethod(raw: String): String {
    val open = raw.indexOf('(')
    val close = raw.indexOf(')')
    if (open <= 0 || close <= open) return raw.trim()
    return if (AppLanguage.isBangla) raw.substring(0, open).trim() else raw.substring(open + 1, close).trim()
}

// ─────────────────────────────────────────────────────────────────────────────
//  Stat block (kept for any screen that still wants a single figure tile)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun FintechStatCard(
    title: String,
    amount: Double,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    LedgerCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = Khata.colors.inkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        AmountText(amount = amount, color = Khata.colors.ink, fontSize = 20.sp)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accentColor)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  One line in the khata
// ─────────────────────────────────────────────────────────────────────────────

/**
 * A ledger line. Rows are flat and stack into one continuous paper sheet:
 * time in the left margin column, the entry in the middle, money on the right.
 *
 * @param showDate show the day above the time (off when rows are already grouped by day).
 */
@Composable
fun TransactionRowItem(
    tx: TransactionEntity,
    onDelete: (TransactionEntity) -> Unit,
    onClick: () -> Unit = {},
    showDate: Boolean = true,
    showDivider: Boolean = true
) {
    val c = Khata.colors
    val meta = txMeta(tx.type, c)
    val due = if (tx.type == "SALE") tx.amount - tx.paidAmount else 0.0
    val isBangla = AppLanguage.isBangla

    val title = tx.customerOrSupplierName.ifBlank { tx.productName.ifBlank { tx.category } }
    val subtitle = tx.description.ifBlank { tx.productName.ifBlank { tx.category } }
        .takeIf { it != title }

    val time = formatDate(tx.timestamp, "hh:mm", DateLocale.US)
    val ampm = formatDate(tx.timestamp, "a", DateLocale.US)
    val day = formatDate(tx.timestamp, "dd MMM", if (isBangla) DateLocale.BANGLA else DateLocale.ENGLISH)
    val marginColor = c.cover.copy(alpha = if (c.isDark) 0.6f else 0.35f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.sheet)
            .clickable { onClick() }
            .testTag("tx_item_${tx.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind { drawLedgerMargin(marginColor, 58.dp.toPx()) }
                .padding(start = 10.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Margin column: when
            Column(modifier = Modifier.width(44.dp), horizontalAlignment = Alignment.Start) {
                if (showDate) {
                    Text(day, style = MaterialTheme.typography.labelSmall, color = c.inkSoft, maxLines = 1)
                }
                MonoCaption(localDigits(time), color = c.ink, fontSize = 12.sp)
                MonoCaption(ampm, color = c.inkFaint, fontSize = 9.sp)
            }

            Spacer(Modifier.width(18.dp))

            // Entry
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(meta.icon, contentDescription = null, tint = meta.color, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    InkStamp(text = meta.label, color = meta.color)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = shortPaymentMethod(tx.paymentMethod),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            // Money
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 72.dp)) {
                AmountText(
                    amount = tx.amount,
                    sign = if (meta.isIncoming) "+" else "−",
                    color = if (meta.isIncoming) c.income else c.expense,
                    fontSize = 15.sp
                )
                if (due > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("বাকি ", "Due "), style = MaterialTheme.typography.labelSmall, color = c.due)
                        AmountText(amount = due, color = c.due, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                IconButton(onClick = { onDelete(tx) }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = t("মুছুন", "Delete"),
                        tint = c.inkFaint,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
        if (showDivider) DashedRule(color = c.rule)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Empty page
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun EmptyStateView(
    iconEmoji: String = "📝",
    title: String,
    description: String,
    actionButtonText: String? = null,
    onActionClick: () -> Unit = {}
) {
    val c = Khata.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // A blank, ruled page waiting for its first entry
        Box(
            modifier = Modifier
                .size(width = 86.dp, height = 104.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(c.sheet)
                .ruledLines(c.rule, spacing = 14.dp, topOffset = 22.dp)
                .drawBehind {
                    drawLedgerMargin(c.cover.copy(alpha = 0.4f), 14.dp.toPx())
                    drawRoundRect(
                        color = c.inkFaint.copy(alpha = 0.6f),
                        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(text = iconEmoji, fontSize = 30.sp)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = c.ink,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkSoft,
            textAlign = TextAlign.Center
        )
        if (actionButtonText != null) {
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(onClick = onActionClick, shape = MaterialTheme.shapes.small) {
                Text(actionButtonText)
            }
        }
    }
}

/** Small round-cornered square icon tile with inked outline. */
@Composable
fun InkIconTile(icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}
