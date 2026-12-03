package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TransactionEntity
import com.example.ui.components.AmountText
import com.example.ui.components.AppLanguage
import com.example.ui.components.DashedRule
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InkStamp
import com.example.ui.components.LedgerTabs
import com.example.ui.components.ReceiptLine
import com.example.ui.components.ReceiptShape
import com.example.ui.components.TransactionRowItem
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatTaka
import com.example.ui.components.localDigits
import com.example.ui.components.shortPaymentMethod
import com.example.ui.components.t
import com.example.ui.components.txMeta
import com.example.ui.theme.Khata
import com.example.viewmodel.HisabViewModel
import com.example.platform.DateLocale
import com.example.platform.currentTimeMillis
import com.example.platform.formatDate
import com.example.platform.startOfDay

private val INCOMING = listOf("SALE", "CUSTOMER_PAYMENT")
private val OUTGOING = listOf("EXPENSE", "PURCHASE", "SUPPLIER_PAYMENT")

@Composable
fun TransactionsScreen(viewModel: HisabViewModel) {
    val transactions by viewModel.transactions.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("ALL") }
    var txToDelete by remember { mutableStateOf<TransactionEntity?>(null) }
    var selectedTxDetail by remember { mutableStateOf<TransactionEntity?>(null) }
    val c = Khata.colors

    val filteredTransactions = transactions.filter { tx ->
        val matchesType = selectedTypeFilter == "ALL" || tx.type == selectedTypeFilter
        val query = searchQuery.trim().lowercase()
        val matchesSearch = query.isEmpty() ||
                tx.description.lowercase().contains(query) ||
                tx.customerOrSupplierName.lowercase().contains(query) ||
                tx.productName.lowercase().contains(query) ||
                tx.category.lowercase().contains(query) ||
                tx.paymentMethod.lowercase().contains(query)
        matchesType && matchesSearch
    }

    val totalIncome = filteredTransactions.filter { it.type in INCOMING }.sumOf { it.amount }
    val totalExpense = filteredTransactions.filter { it.type in OUTGOING }.sumOf { it.amount }

    // One "page" per calendar day, newest first (list order is preserved by groupBy).
    val pages = remember(filteredTransactions) {
        filteredTransactions.groupBy { dayKeyOf(it.timestamp) }.toList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("transactions_screen")
    ) {
        // Search
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("tx_search_input"),
            placeholder = { Text(t("নাম, পণ্য বা বিবরণ খুঁজুন…", "Search name, product or note…")) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = c.inkSoft) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = t("মুছুন", "Clear"), tint = c.inkSoft)
                    }
                }
            },
            shape = RoundedCornerShape(8.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.sheet,
                unfocusedContainerColor = c.sheet,
                focusedBorderColor = c.brand,
                unfocusedBorderColor = c.rule
            )
        )

        // Type filter as index tabs
        LedgerTabs(
            items = listOf(
                "ALL" to t("সব", "All"),
                "SALE" to t("বিক্রি", "Sales"),
                "EXPENSE" to t("খরচ", "Expenses"),
                "PURCHASE" to t("ক্রয়", "Purchases"),
                "CUSTOMER_PAYMENT" to t("বাকি আদায়", "Collections"),
                "SUPPLIER_PAYMENT" to t("দেনা শোধ", "Supplier paid")
            ),
            selected = selectedTypeFilter,
            onSelect = { selectedTypeFilter = it },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
        )

        // Receipt-strip summary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(ReceiptShape(tooth = 10.dp, depth = 5.dp))
                .background(c.sheet)
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = localDigits(t("${filteredTransactions.size}টি এন্ট্রি", "${filteredTransactions.size} entries")),
                style = MaterialTheme.typography.labelLarge,
                color = c.ink,
                modifier = Modifier.weight(1f)
            )
            AmountText(amount = totalIncome, sign = "+", color = c.income, fontSize = 14.sp)
            Spacer(Modifier.width(12.dp))
            AmountText(amount = totalExpense, sign = "−", color = c.expense, fontSize = 14.sp)
        }

        if (filteredTransactions.isEmpty()) {
            EmptyStateView(
                iconEmoji = "🔍",
                title = t("কিছু পাওয়া যায়নি", "Nothing found"),
                description = t("অন্য নাম লিখে খুঁজুন বা ফিল্টার বদলান।", "Try a different search or filter.")
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(pages, key = { it.first }) { (key, dayTxs) ->
                    DayPage(
                        label = dayLabel(key, dayTxs.first().timestamp),
                        transactions = dayTxs,
                        onDelete = { txToDelete = it },
                        onOpen = { selectedTxDetail = it }
                    )
                }
            }
        }
    }

    // Delete confirmation
    txToDelete?.let { target ->
        val meta = txMeta(target.type, c)
        AlertDialog(
            onDismissRequest = { txToDelete = null },
            containerColor = c.sheet,
            title = { Text(t("এন্ট্রি কেটে দেবেন?", "Strike out this entry?")) },
            text = {
                Text(
                    t(
                        "${meta.label} ${formatTaka(target.amount)} — এই এন্ট্রি স্থায়ীভাবে মুছে যাবে, আর স্টক ও খাতার ব্যালেন্স আগের অবস্থায় ফিরবে।",
                        "${meta.label} ${formatTaka(target.amount)} — this entry will be permanently deleted, and stock and ledger balances will be adjusted back automatically."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteTransaction(target)
                    txToDelete = null
                }) {
                    Text(t("হ্যাঁ, মুছুন", "Yes, delete"), color = c.expense, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { txToDelete = null }) { Text(t("বাতিল", "Cancel")) }
            }
        )
    }

    // Detail — shown as a printed receipt
    selectedTxDetail?.let { dt ->
        val meta = txMeta(dt.type, c)
        AlertDialog(
            onDismissRequest = { selectedTxDetail = null },
            containerColor = c.sheet,
            title = {
                Column {
                    InkStamp(text = meta.label, color = meta.color, rotation = -4f, filled = true)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        dt.customerOrSupplierName.ifBlank { dt.productName.ifBlank { dt.category } },
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(formatDateTime(dt.timestamp), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ReceiptLine(t("পরিমাণ", "Amount"), dt.amount, color = meta.color, emphasize = true)
                    if (dt.type == "SALE") {
                        ReceiptLine(t("ক্রয়মূল্য (COGS)", "Cost of goods"), dt.costOfGoodsSold)
                        ReceiptLine(t("মোট লাভ", "Gross profit"), dt.amount - dt.costOfGoodsSold, color = c.income)
                        if (dt.amount > dt.paidAmount) {
                            ReceiptLine(t("বাকি পাওনা", "Due"), dt.amount - dt.paidAmount, color = c.due)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    DashedRule()
                    Spacer(Modifier.height(6.dp))
                    if (dt.productName.isNotBlank()) {
                        DetailLine(t("পণ্য", "Product"), "${dt.productName} × ${localDigits(dt.quantity.toString())}")
                    }
                    DetailLine(t("মাধ্যম", "Paid via"), shortPaymentMethod(dt.paymentMethod))
                    DetailLine(t("খাত", "Category"), dt.category)
                    DetailLine(t("বিবরণ", "Note"), dt.description.ifEmpty { "—" })
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTxDetail = null }) { Text(t("ঠিক আছে", "OK")) }
            }
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val c = Khata.colors
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.inkFaint, modifier = Modifier.width(76.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = c.ink)
    }
}

/** Calendar-day key in the device time zone, e.g. "20261203". */
private fun dayKeyOf(timestamp: Long): String = formatDate(timestamp, "yyyyMMdd", DateLocale.US)

/** "আজ", "গতকাল" or a full date in the current language. [sample] is any time on that day. */
private fun dayLabel(key: String, sample: Long): String {
    val now = currentTimeMillis()
    val today = dayKeyOf(now)
    val yesterday = dayKeyOf(startOfDay(now, 1))
    return when (key) {
        today -> t("আজ", "Today")
        yesterday -> t("গতকাল", "Yesterday")
        else -> formatDate(sample, "d MMMM, EEEE", if (AppLanguage.isBangla) DateLocale.BANGLA else DateLocale.ENGLISH)
    }
}

/** One day's page: a tab-like heading with the day's জমা/খরচ, then the entries. */
@Composable
private fun DayPage(
    label: String,
    transactions: List<TransactionEntity>,
    onDelete: (TransactionEntity) -> Unit,
    onOpen: (TransactionEntity) -> Unit
) {
    val c = Khata.colors
    val dayIn = transactions.filter { it.type in INCOMING }.sumOf { it.amount }
    val dayOut = transactions.filter { it.type in OUTGOING }.sumOf { it.amount }
    val shape = RoundedCornerShape(8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, c.rule, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.sheetDeep)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
            AmountText(amount = dayIn, sign = "+", color = c.income, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(10.dp))
            AmountText(amount = dayOut, sign = "−", color = c.expense, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        transactions.forEachIndexed { i, tx ->
            TransactionRowItem(
                tx = tx,
                onDelete = onDelete,
                onClick = { onOpen(tx) },
                showDate = false,
                showDivider = i < transactions.lastIndex
            )
        }
    }
}
