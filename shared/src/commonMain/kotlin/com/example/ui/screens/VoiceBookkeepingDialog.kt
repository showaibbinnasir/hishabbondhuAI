package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.ui.theme.Khata
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.text.input.KeyboardType
import com.example.ai.BanglaVoiceParser
import com.example.ui.components.LocalIsBangla
import com.example.ui.components.parseAmountInput
import com.example.ui.components.t
import com.example.ai.ExtractedTransactionDraft
import com.example.data.model.TransactionType
import com.example.ui.components.formatTaka
import com.example.ui.theme.GoldInk
import com.example.ui.theme.DueInk
import com.example.ui.theme.BrandInk
import com.example.ui.theme.ExpenseInk
import com.example.ui.theme.IncomeInk
import com.example.viewmodel.HisabViewModel
import com.example.ai.rememberMicPermission
import com.example.ai.rememberVoiceRecognizer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceBookkeepingDialog(viewModel: HisabViewModel) {
    val currentDraft by viewModel.currentDraft.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var speechText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var speechError by remember { mutableStateOf<String?>(null) }

    val speechManager = rememberVoiceRecognizer()
    val isSaving by viewModel.isSaving.collectAsState()
    val isBangla = LocalIsBangla.current
    // Release the microphone/recognizer when the sheet closes.
    DisposableEffect(Unit) { onDispose { speechManager.stopListening() } }
    val msgMicPermission = t("ভয়েস রেকর্ড করার অনুমতি প্রয়োজন।", "Microphone permission is needed for voice entry.")

    val permissionLauncher = rememberMicPermission { isGranted ->
        if (isGranted) {
            isListening = true
            speechError = null
            speechManager.startListening(
                language = "bn-BD",
                onResult = { result ->
                    speechText = result
                    isListening = false
                    viewModel.parseVoiceOrTextInput(result)
                },
                onError = { err ->
                    speechError = err
                    isListening = false
                },
                onListeningStateChange = { isListening = it }
            )
        } else {
            speechError = msgMicPermission
        }
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeVoiceDialog() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = t("স্মার্ট ভয়েস হিসাব", "Smart Voice Entry"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = t("“বলুন, হিসাব হয়ে যাবে।”", "“Just say it — it's recorded.”"),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = BrandInk,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                IconButton(onClick = { viewModel.closeVoiceDialog() }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = t("বন্ধ করুন", "Close"))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Wax-seal mic. While listening, ink rings ripple outward from the seal.
            val kc = Khata.colors
            val ripple = rememberInfiniteTransition(label = "mic")
            val ripplePhase by ripple.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
                label = "ripplePhase"
            )
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .drawBehind {
                        if (isListening) {
                            val base = 45.dp.toPx()
                            for (k in 0..1) {
                                val p = (ripplePhase + k * 0.5f) % 1f
                                drawCircle(
                                    color = kc.cover.copy(alpha = (1f - p) * 0.45f),
                                    radius = base + p * 20.dp.toPx(),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            if (isListening) listOf(kc.gold, kc.cover) else listOf(kc.cover, kc.coverDeep)
                        )
                    )
                    .drawBehind {
                        val r = size.minDimension / 2f - 5.dp.toPx()
                        drawCircle(kc.foil.copy(alpha = 0.9f), radius = r, style = Stroke(1.6.dp.toPx()))
                        drawCircle(
                            kc.foil.copy(alpha = 0.5f),
                            radius = r - 5.dp.toPx(),
                            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
                        )
                    }
                    .clickable {
                        val hasPermission = permissionLauncher.isGranted()

                        if (hasPermission) {
                            if (isListening) {
                                speechManager.stopListening()
                                isListening = false
                            } else {
                                speechError = null
                                speechManager.startListening(
                                    language = "bn-BD",
                                    onResult = { result ->
                                        speechText = result
                                        isListening = false
                                        viewModel.parseVoiceOrTextInput(result)
                                    },
                                    onError = { err ->
                                        speechError = err
                                        isListening = false
                                    },
                                    onListeningStateChange = { isListening = it }
                                )
                            }
                        } else {
                            permissionLauncher.request()
                        }
                    }
                    .testTag("voice_record_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = t("বলুন", "Speak"),
                    tint = kc.foil,
                    modifier = Modifier.size(42.dp)
                )
            }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isListening) t("শুনছি...লেনদেনটি বলুন", "Listening… say the transaction") else t("মাইক্রোফোনে ট্যাপ করে কথা বলুন", "Tap the microphone and speak"),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (isListening) GoldInk else MaterialTheme.colorScheme.onSurface
            )

            if (speechError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = speechError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = ExpenseInk
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Text input fallback
            OutlinedTextField(
                value = speechText,
                onValueChange = {
                    speechText = it
                    if (it.isNotBlank()) {
                        viewModel.parseVoiceOrTextInput(it)
                    }
                },
                placeholder = { Text(t("অথবা এখানে লিখুন...", "Or type it here ...")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_manual_text_input"),
                shape = RoundedCornerShape(8.dp),
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Preset Samples for 1-Tap Testing
            Text(
                text = t("নমুনা উদাহরণ (ট্যাপ করে পরীক্ষা করুন):", "Examples (tap to try):"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val samples = listOf(
                    Pair(
                        "আজ পাঁচটা টি-শার্ট বিক্রি করেছি দুই হাজার টাকায়। কেনা দাম বারোশো টাকা ছিল।",
                        "I sold five T-shirts today for 2,000 taka. The purchase cost was 1,200 taka."
                    ),
                    Pair(
                        "আজ দোকান ভাড়া পাঁচ হাজার টাকা দিয়েছি।",
                        "I paid 5,000 taka for shop rent today."
                    ),
                    Pair(
                        "করিম ভাই বাকির ১৫০০ টাকা জমা দিয়েছে।",
                        "Karim has paid 1,500 taka towards his outstanding balance."
                    ),
                    Pair(
                        "ইসলামপুর থেকে দশটা শাড়ি কিনেছি আট হাজার টাকায় পাইকারি।",
                        "I bought ten sarees wholesale from Islampur for 8,000 taka."
                    ),
                    Pair(
                        "বিকাশে ডেলিভারি চার্জ ১৫০ টাকা খরচ।",
                        "Spent 150 taka on delivery charges through bKash."
                    )
                )

                samples.forEach { (banglaSample, englishSample) ->

                    val sample = t(banglaSample, englishSample)

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.clickable {
                            speechText = sample
                            viewModel.parseVoiceOrTextInput(sample)
                        }
                    ) {
                        Text(
                            text = sample.take(24) + "...",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = 6.dp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Extracted Draft Verification Card (Mandatory: User confirms before saving!)
            if (currentDraft != null) {
                val draft = currentDraft!!
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandInk.copy(alpha = 0.08f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extracted_draft_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = t("এআই প্রস্তুতকৃত ড্রাফট (যাচাই করুন)", "AI draft — please check"),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = BrandInk
                                )
                            )

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (draft.needsClarification) DueInk.copy(alpha = 0.2f) else IncomeInk.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (draft.needsClarification) t("স্পষ্টীকরণ প্রয়োজন", "Needs checking")
                                        else confidenceLabel(draft.confidence, isBangla),
                                    color = if (draft.needsClarification) DueInk else IncomeInk,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (draft.clarificationPrompt != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Warning, contentDescription = t("সতর্কতা", "Warning"), tint = DueInk, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = draft.clarificationPrompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DueInk
                                )
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 10.dp))

                        // Draft Fields (Editable) — the user can correct anything the parser guessed wrong.
                        Text(t("লেনদেনের ধরণ", "Type"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                TransactionType.SALE, TransactionType.EXPENSE, TransactionType.PURCHASE,
                                TransactionType.CUSTOMER_PAYMENT, TransactionType.SUPPLIER_PAYMENT
                            ).forEach { type ->
                                FilterChip(
                                    selected = draft.type == type,
                                    onClick = { viewModel.updateDraft(draft.withType(type)) },
                                    label = { Text(if (isBangla) type.bnLabel else type.enLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandInk,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        // Text fields are keyed on the spoken sentence so a new parse refreshes them.
                        var amountText by remember(draft.description) { mutableStateOf(if (draft.amount > 0) draft.amount.toLong().toString() else "") }
                        var paidText by remember(draft.description) { mutableStateOf(draft.paidAmount.toLong().toString()) }
                        var partyText by remember(draft.description) { mutableStateOf(draft.customerOrSupplierName) }
                        val isTrade = draft.type == TransactionType.SALE || draft.type == TransactionType.PURCHASE

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { v ->
                                    amountText = v
                                    val amt = parseAmountInput(v) ?: 0.0
                                    val wasFullyPaid = draft.paidAmount >= draft.amount
                                    // A fully paid draft stays fully paid; a partial payment can't exceed the new total.
                                    val paid = if (wasFullyPaid) amt else draft.paidAmount.coerceAtMost(amt)
                                    if (wasFullyPaid) paidText = amt.toLong().toString()
                                    viewModel.updateDraft(
                                        draft.copy(
                                            amount = amt,
                                            paidAmount = paid,
                                            needsClarification = amt <= 0.0,
                                            clarificationPrompt = if (amt > 0.0) null else draft.clarificationPrompt
                                        )
                                    )
                                },
                                label = { Text(t("পরিমাণ (টাকা)", "Amount (৳)")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (isTrade) {
                                OutlinedTextField(
                                    value = paidText,
                                    onValueChange = { v ->
                                        paidText = v
                                        val paid = (parseAmountInput(v) ?: 0.0).coerceIn(0.0, draft.amount)
                                        val method = when {
                                            paid < draft.amount && draft.paymentMethod == BanglaVoiceParser.METHOD_CASH -> BanglaVoiceParser.METHOD_DUE
                                            paid >= draft.amount && draft.paymentMethod == BanglaVoiceParser.METHOD_DUE -> BanglaVoiceParser.METHOD_CASH
                                            else -> draft.paymentMethod
                                        }
                                        viewModel.updateDraft(draft.copy(paidAmount = paid, paymentMethod = method))
                                    },
                                    label = { Text(if (draft.type == TransactionType.SALE) t("জমা/পেয়েছি", "Received") else t("পরিশোধ", "Paid")) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (isTrade && draft.paidAmount < draft.amount) {
                            Text(
                                text = if (draft.type == TransactionType.SALE)
                                    t("বাকি থাকবে: ", "Due: ") + formatTaka(draft.amount - draft.paidAmount)
                                else
                                    t("দেনা থাকবে: ", "Payable: ") + formatTaka(draft.amount - draft.paidAmount),
                                style = MaterialTheme.typography.labelMedium,
                                color = DueInk
                            )
                        }

                        if (draft.type != TransactionType.EXPENSE) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = partyText,
                                onValueChange = { v ->
                                    partyText = v
                                    viewModel.updateDraft(draft.copy(customerOrSupplierName = v))
                                },
                                label = {
                                    Text(
                                        when (draft.type) {
                                            TransactionType.PURCHASE, TransactionType.SUPPLIER_PAYMENT -> t("সাপ্লায়ারের নাম", "Supplier name")
                                            else -> t("কাস্টমারের নাম", "Customer name")
                                        }
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (draft.type == TransactionType.SALE && draft.costOfGoodsSold > 0.0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(t("কেনা খরচ (COGS): ", "Cost (COGS): ") + formatTaka(draft.costOfGoodsSold), style = MaterialTheme.typography.bodySmall)
                                Text(
                                    t("মোট লাভ: ", "Gross profit: ") + formatTaka(draft.amount - draft.costOfGoodsSold),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = IncomeInk)
                                )
                            }
                        }

                        if (draft.productName.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(t("পণ্য: ", "Product: ") + "${draft.productName} (${draft.quantity} " + t("পিস", "pcs") + ")", style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            t("পেমেন্ট মাধ্যম: ", "Payment: ") + draft.paymentMethod + " • " + t("খাত: ", "Category: ") + draft.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Save Confirmation Button
                        Button(
                            onClick = { viewModel.saveDraft(draft) },
                            enabled = draft.amount > 0 && !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("confirm_and_save_draft_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = t("নিশ্চিত", "Confirm"))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(t("যাচাই শেষে নিশ্চিত ও সংরক্ষণ করুন", "Checked — confirm & save"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/** Shows the parser's real confidence instead of a fixed "98%". */
private fun confidenceLabel(confidence: Float, isBangla: Boolean): String {
    val pct = (confidence * 100).toInt().coerceIn(0, 99)
    if (!isBangla) return "$pct% sure"
    val bn = pct.toString().map { '০' + (it - '0') }.joinToString("")
    return "$bn% নিশ্চিত"
}

/** Changes the draft's type and resets the fields that only make sense for the old type. */
private fun ExtractedTransactionDraft.withType(newType: TransactionType): ExtractedTransactionDraft {
    val isTrade = newType == TransactionType.SALE || newType == TransactionType.PURCHASE
    return copy(
        type = newType,
        category = when (newType) {
            TransactionType.SALE -> "পণ্য বিক্রয়"
            TransactionType.PURCHASE -> "মাল ক্রয়"
            TransactionType.CUSTOMER_PAYMENT -> "কাস্টমার বকেয়া পরিশোধ"
            TransactionType.SUPPLIER_PAYMENT -> "দেনা পরিশোধ"
            TransactionType.EXPENSE -> if (type == TransactionType.EXPENSE) category else "অন্যান্য খরচ"
            else -> category
        },
        paidAmount = if (isTrade) paidAmount else amount,
        paymentMethod = if (!isTrade && paymentMethod == BanglaVoiceParser.METHOD_DUE) BanglaVoiceParser.METHOD_CASH else paymentMethod,
        costOfGoodsSold = if (newType == TransactionType.SALE) costOfGoodsSold else 0.0,
        needsClarification = amount <= 0.0,
        clarificationPrompt = null
    )
}
