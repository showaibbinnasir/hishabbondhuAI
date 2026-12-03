package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.ui.components.LocalIsBangla
import com.example.ui.components.parseAmountInput
import com.example.ui.components.t
import com.example.ui.theme.BrandInk
import com.example.viewmodel.HisabViewModel

private const val METHOD_CASH = "নগদ (Cash)"
private const val METHOD_BKASH = "বিকাশ (bKash)"
private const val METHOD_NAGAD = "নগদ ওয়ালেট (Nagad)"
private const val METHOD_CARD = "কার্ড (Card)"
private const val METHOD_ROCKET = "রকেট (Rocket)"
private const val METHOD_BANK = "ব্যাংক (Bank)"
private const val METHOD_DUE = "বাকি (Credit/Due)"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEntryDialog(viewModel: HisabViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val products by viewModel.products.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val suppliers by viewModel.suppliers.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val isBangla = LocalIsBangla.current

    var selectedType by remember { mutableStateOf(TransactionType.SALE) }
    var amountText by remember { mutableStateOf("") }
    var cogsText by remember { mutableStateOf("") }
    var paidAmountText by remember { mutableStateOf("") }
    /** Once the user edits "paid" by hand we stop auto-filling it from the amount. */
    var paidEditedByUser by remember { mutableStateOf(false) }
    var partyName by remember { mutableStateOf("") }
    var productName by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("1") }
    var selectedMethod by remember { mutableStateOf(METHOD_CASH) }
    var categoryText by remember { mutableStateOf("পণ্য বিক্রয়") }
    var descriptionText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val methods = listOf(METHOD_CASH, METHOD_BKASH, METHOD_NAGAD, METHOD_CARD, METHOD_ROCKET, METHOD_BANK, METHOD_DUE)
    val hasPaidField = selectedType == TransactionType.SALE || selectedType == TransactionType.PURCHASE
    val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    fun typeLabel(type: TransactionType) = if (isBangla) type.bnLabel else type.enLabel

    // Live stock check for sales
    val qtyPreview = parseAmountInput(quantityText)?.toInt() ?: 1
    val matchedProduct = products.firstOrNull { productName.isNotBlank() && it.name.equals(productName.trim(), ignoreCase = true) }
    val stockWarning = if (selectedType == TransactionType.SALE && matchedProduct != null && qtyPreview > matchedProduct.currentStock) {
        t("স্টকে আছে মাত্র ${matchedProduct.currentStock} পিস", "Only ${matchedProduct.currentStock} in stock")
    } else null

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeManualDialog() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t("নতুন লেনদেন এন্ট্রি", "New Transaction"),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = { viewModel.closeManualDialog() }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = t("বন্ধ করুন", "Close"))
                }
            }

            // Transaction Type Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TransactionType.SALE,
                    TransactionType.EXPENSE,
                    TransactionType.PURCHASE,
                    TransactionType.CUSTOMER_PAYMENT,
                    TransactionType.SUPPLIER_PAYMENT
                ).forEach { type ->
                    val isSelected = selectedType == type
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedType = type
                            errorText = null
                            categoryText = when (type) {
                                TransactionType.SALE -> "পণ্য বিক্রয়"
                                TransactionType.EXPENSE -> "দোকান খরচ"
                                TransactionType.PURCHASE -> "মাল ক্রয়"
                                TransactionType.CUSTOMER_PAYMENT -> "বকেয়া আদায়"
                                TransactionType.SUPPLIER_PAYMENT -> "দেনা পরিশোধ"
                                else -> "সাধারণ"
                            }
                        },
                        label = { Text(typeLabel(type)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandInk,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            // Amount field
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorText = null
                    if (!paidEditedByUser) {
                        paidAmountText = if (selectedMethod == METHOD_DUE) "0" else it
                    }
                },
                label = { Text(t("টাকার পরিমাণ (৳)", "Amount (৳)")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_entry_amount"),
                keyboardOptions = numberKeyboard,
                singleLine = true
            )

            // Sale / Purchase: paid now (rest becomes due/payable)
            if (hasPaidField) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (selectedType == TransactionType.SALE) {
                        OutlinedTextField(
                            value = cogsText,
                            onValueChange = { cogsText = it },
                            label = { Text(t("কেনা দাম/COGS (৳)", "Cost/COGS (৳)")) },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = numberKeyboard,
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = paidAmountText,
                        onValueChange = {
                            paidAmountText = it
                            paidEditedByUser = true
                            errorText = null
                        },
                        label = { Text(if (selectedType == TransactionType.SALE) t("জমা টাকা (৳)", "Received (৳)") else t("পরিশোধ করা (৳)", "Paid (৳)")) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = numberKeyboard,
                        singleLine = true
                    )
                }
                val amtPreview = parseAmountInput(amountText) ?: 0.0
                val paidPreview = parseAmountInput(paidAmountText) ?: amtPreview
                if (amtPreview > 0 && paidPreview < amtPreview) {
                    Text(
                        text = if (selectedType == TransactionType.SALE)
                            t("বাকি থাকবে: ৳${(amtPreview - paidPreview).toLong()}", "Due: ৳${(amtPreview - paidPreview).toLong()}")
                        else
                            t("দেনা থাকবে: ৳${(amtPreview - paidPreview).toLong()}", "Payable: ৳${(amtPreview - paidPreview).toLong()}"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Product & Quantity for Sale / Purchase
            if (hasPaidField) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = productName,
                        onValueChange = { productName = it },
                        label = { Text(t("পণ্যের নাম", "Product name")) },
                        modifier = Modifier.weight(2f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text(t("পরিমাণ", "Qty")) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
                if (stockWarning != null) {
                    Text(stockWarning, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }
            }

            // Customer or Supplier name
            val needsParty = selectedType == TransactionType.CUSTOMER_PAYMENT || selectedType == TransactionType.SUPPLIER_PAYMENT
            OutlinedTextField(
                value = partyName,
                onValueChange = { partyName = it; errorText = null },
                label = {
                    Text(
                        when (selectedType) {
                            TransactionType.SALE -> t("কাস্টমারের নাম (ঐচ্ছিক)", "Customer name (optional)")
                            TransactionType.CUSTOMER_PAYMENT -> t("কাস্টমারের নাম (আবশ্যক)", "Customer name (required)")
                            TransactionType.PURCHASE -> t("মহাজন বা সাপ্লায়ারের নাম (ঐচ্ছিক)", "Supplier name (optional)")
                            TransactionType.SUPPLIER_PAYMENT -> t("সাপ্লায়ারের নাম (আবশ্যক)", "Supplier name (required)")
                            else -> t("প্রাপক / ব্যক্তি (ঐচ্ছিক)", "Paid to (optional)")
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            // Quick-pick existing names so payments match the ledger card
            val suggestions = when (selectedType) {
                TransactionType.SALE, TransactionType.CUSTOMER_PAYMENT -> customers.map { it.name }
                TransactionType.PURCHASE, TransactionType.SUPPLIER_PAYMENT -> suppliers.map { it.name }
                else -> emptyList()
            }.filter { partyName.isBlank() || it.contains(partyName.trim(), ignoreCase = true) }
                .filter { !it.equals(partyName.trim(), ignoreCase = true) }
                .take(6)
            if (suggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestions.forEach { name ->
                        FilterChip(selected = false, onClick = { partyName = name }, label = { Text(name) })
                    }
                }
            }

            // Payment Methods Row
            Text(t("পেমেন্ট মাধ্যম:", "Payment method:"), style = MaterialTheme.typography.labelSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                methods.forEach { method ->
                    FilterChip(
                        selected = selectedMethod == method,
                        onClick = {
                            selectedMethod = method
                            // Credit means nothing is paid now (user can still type a partial payment).
                            if (hasPaidField && !paidEditedByUser) {
                                paidAmountText = if (method == METHOD_DUE) "0" else amountText
                            }
                        },
                        label = { Text(method) }
                    )
                }
            }

            // Description / Note
            OutlinedTextField(
                value = descriptionText,
                onValueChange = { descriptionText = it },
                label = { Text(t("বিবরণ বা নোট", "Description / note")) },
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Text(errorText ?: "", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(10.dp))

            val msgAmount = t("সঠিক টাকার পরিমাণ লিখুন (০ এর বেশি)।", "Enter a valid amount greater than 0.")
            val msgPaid = t("জমা/পরিশোধের টাকা মোট টাকার বেশি বা ঋণাত্মক হতে পারবে না।", "Paid amount can't be negative or more than the total.")
            val msgQty = t("পরিমাণ অন্তত ১ হতে হবে।", "Quantity must be at least 1.")
            val msgCogs = t("কেনা দাম ঋণাত্মক হতে পারবে না।", "Cost can't be negative.")
            val msgParty = t("নাম লিখুন — না হলে খাতায় কারো হিসাব কমবে না।", "Enter the name — otherwise no ledger balance is updated.")

            // Submit Button
            Button(
                enabled = !isSaving,
                onClick = {
                    val amt = parseAmountInput(amountText)
                    val cogs = if (cogsText.isBlank()) 0.0 else parseAmountInput(cogsText)
                    val paid = when {
                        !hasPaidField -> amt
                        paidAmountText.isBlank() -> if (selectedMethod == METHOD_DUE) 0.0 else amt
                        else -> parseAmountInput(paidAmountText)
                    }
                    val qty = if (quantityText.isBlank()) 1 else parseAmountInput(quantityText)?.toInt()

                    errorText = when {
                        amt == null || amt <= 0.0 -> msgAmount
                        paid == null || paid < 0.0 || paid > amt -> msgPaid
                        cogs == null || cogs < 0.0 -> msgCogs
                        hasPaidField && (qty == null || qty < 1) -> msgQty
                        needsParty && partyName.isBlank() -> msgParty
                        else -> null
                    }
                    if (errorText == null && amt != null && paid != null && cogs != null) {
                        val tx = TransactionEntity(
                            type = selectedType.name,
                            amount = amt,
                            costOfGoodsSold = cogs,
                            paidAmount = paid,
                            customerOrSupplierName = partyName.trim(),
                            productName = productName.trim(),
                            quantity = if (hasPaidField) (qty ?: 1) else 1,
                            paymentMethod = selectedMethod,
                            category = categoryText,
                            description = descriptionText.trim().ifEmpty { "${productName.trim()} $categoryText".trim() },
                            notes = ""
                        )
                        viewModel.addManualTransaction(tx)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_manual_tx_button"),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
            ) {
                Text(t("লেনদেন সংরক্ষণ করুন", "Save transaction"), fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
