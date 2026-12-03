package com.example.ui.screens

import com.example.platform.LightSystemBarsWhileVisible
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import com.example.ui.components.KhataCover
import com.example.ui.components.toBanglaDigits
import com.example.ui.theme.Khata
import com.example.viewmodel.HisabViewModel
import kotlinx.coroutines.delay

@Composable
fun AppLockScreen(viewModel: HisabViewModel) {
    val profile by viewModel.profile.collectAsState()
    val isBangla = profile?.language != "EN"

    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSettingUpNewPin by remember { mutableStateOf(!viewModel.pinSecurityManager.hasPin()) }
    var confirmPinStep by remember { mutableStateOf(false) }
    var firstPinDraft by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var lockoutSeconds by remember { mutableStateOf(0) }

    // Lockout countdown timer
    LaunchedEffect(Unit) {
        while (true) {
            val remaining = viewModel.getRemainingLockoutSeconds()
            lockoutSeconds = remaining
            delay(1000L)
        }
    }

    var isVerifying by remember { mutableStateOf(false) }
    var isWiping by remember { mutableStateOf(false) }
    val savedPinLength = viewModel.savedPinLength
    val minLen = com.example.security.PinSecurityManager.MIN_PIN_LENGTH
    val maxLen = com.example.security.PinSecurityManager.MAX_PIN_LENGTH

    fun submitVerification(pin: String) {
        if (isVerifying) return
        isVerifying = true
        viewModel.verifyPin(pin) { success ->
            isVerifying = false
            if (!success) {
                val remaining = viewModel.getRemainingLockoutSeconds()
                if (remaining > 0) {
                    lockoutSeconds = remaining
                    errorMessage = if (isBangla) "অনেকবার ভুল পিন দেওয়া হয়েছে। $remaining সেকেন্ড অপেক্ষা করুন।" else "Too many failed attempts. Wait $remaining seconds."
                } else {
                    errorMessage = if (isBangla) "ভুল পিন! আবার চেষ্টা করুন।" else "Incorrect PIN! Try again."
                }
                enteredPin = ""
            }
        }
    }

    fun submitNewPinStep() {
        if (enteredPin.length !in minLen..maxLen) {
            errorMessage = if (isBangla) "পিন ৪ থেকে ৬ ডিজিটের হতে হবে।" else "PIN must be 4 to 6 digits."
            return
        }
        if (!confirmPinStep) {
            firstPinDraft = enteredPin
            enteredPin = ""
            confirmPinStep = true
        } else if (enteredPin == firstPinDraft) {
            viewModel.savePin(enteredPin)
            isSettingUpNewPin = false
            confirmPinStep = false
            firstPinDraft = ""
            enteredPin = ""
            viewModel.unlockApp()
        } else {
            errorMessage = if (isBangla) "পিন মিলেনি! আবার প্রথম থেকে শুরু করুন।" else "PINs do not match! Start over."
            firstPinDraft = ""
            enteredPin = ""
            confirmPinStep = false
        }
    }

    /** ✓ key: submits a PIN of any valid length (needed for 5/6-digit PINs and PINs from older versions). */
    fun onConfirmClick() {
        if (lockoutSeconds > 0 || isVerifying) return
        if (isSettingUpNewPin) {
            submitNewPinStep()
        } else if (enteredPin.length in minLen..maxLen) {
            submitVerification(enteredPin)
        } else {
            errorMessage = if (isBangla) "পিন ৪ থেকে ৬ ডিজিটের হতে হবে।" else "PIN must be 4 to 6 digits."
        }
    }

    fun onNumberClick(digit: String) {
        if (lockoutSeconds > 0 || isVerifying) return
        if (enteredPin.length >= maxLen) return
        enteredPin += digit
        errorMessage = null

        if (isSettingUpNewPin) {
            // While confirming, auto-submit once the same length as the first entry is typed.
            if (confirmPinStep && enteredPin.length == firstPinDraft.length) submitNewPinStep()
            else if (!confirmPinStep && enteredPin.length == maxLen) submitNewPinStep()
        } else if (savedPinLength in minLen..maxLen && enteredPin.length == savedPinLength) {
            // Auto-check only at the real length of the saved PIN (fixes 5/6-digit PIN lock-out).
            submitVerification(enteredPin)
        }
    }

    fun onDeleteClick() {
        if (enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)
            errorMessage = null
        }
    }

    val kc = Khata.colors
    val cream = Color(0xFFFBEFD9)

    // Light system-bar icons on the dark cloth; restore whatever was there on unlock.
    LightSystemBarsWhileVisible()

    KhataCover(
        modifier = Modifier.fillMaxSize(),
        shape = RectangleShape,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Foil seal with lock
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.18f))
                    .border(1.5.dp, kc.foil, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .border(1.dp, kc.foil.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = kc.foil,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = if (isBangla) "হিসাববন্ধু" else "HisabBondhu",
                style = MaterialTheme.typography.headlineMedium,
                color = kc.foil
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (isSettingUpNewPin) {
                    if (confirmPinStep) (if (isBangla) "নতুন পিন নিশ্চিত করুন" else "Confirm New PIN")
                    else (if (isBangla) "নতুন পিন তৈরি করুন (৪–৬ ডিজিট, তারপর ✓)" else "Create New PIN (4–6 digits, then ✓)")
                } else {
                    if (isBangla) "আপনার খাতা তালাবদ্ধ" else "Your khata is locked"
                },
                style = MaterialTheme.typography.titleMedium,
                color = cream,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (lockoutSeconds > 0) {
                    if (isBangla) "সিকিউরিটি লকআউট: $lockoutSeconds সেকেন্ড" else "Security Lockout: $lockoutSeconds s"
                } else {
                    if (isSettingUpNewPin) {
                        if (confirmPinStep) (if (isBangla) "একই পিন আবার লিখুন" else "Re-enter the same PIN")
                        else (if (isBangla) "আপনার সিকিউরিটি পিন সেট করুন" else "Set your app security PIN")
                    } else {
                        if (savedPinLength in minLen..maxLen) {
                            if (isBangla) "খাতা খুলতে পিন দিন" else "Enter your PIN to continue"
                        } else {
                            if (isBangla) "পিন দিয়ে ✓ চাপুন" else "Enter your PIN, then tap ✓"
                        }
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (lockoutSeconds > 0) Color(0xFFFFC9BD) else cream.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(26.dp))

            // PIN dots — foil studs
            val dotCount = when {
                isSettingUpNewPin && confirmPinStep -> firstPinDraft.length
                !isSettingUpNewPin && savedPinLength in minLen..maxLen -> savedPinLength
                else -> maxOf(minLen, enteredPin.length)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until dotCount) {
                    val isFilled = i < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (isFilled) kc.foil else Color.Transparent)
                            .border(1.5.dp, kc.foil.copy(alpha = if (isFilled) 1f else 0.55f), CircleShape)
                    )
                }
            }

            Box(modifier = Modifier.height(34.dp), contentAlignment = Alignment.Center) {
                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = Color(0xFFFFC9BD),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Keypad — paper keys on the cloth cover
            val buttons = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("ok", "0", "delete")
            )
            val keyShape = RoundedCornerShape(10.dp)

            buttons.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(vertical = 7.dp)
                ) {
                    row.forEach { item ->
                        when (item) {
                            "delete" -> {
                                Box(
                                    modifier = Modifier
                                        .size(width = 78.dp, height = 58.dp)
                                        .clip(keyShape)
                                        .clickable { onDeleteClick() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Delete",
                                        tint = cream,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            "ok" -> {
                                val okEnabled = lockoutSeconds == 0 && !isVerifying && enteredPin.length >= minLen
                                Box(
                                    modifier = Modifier
                                        .size(width = 78.dp, height = 58.dp)
                                        .clip(keyShape)
                                        .border(1.5.dp, kc.foil.copy(alpha = if (okEnabled) 1f else 0.35f), keyShape)
                                        .clickable(enabled = okEnabled) { onConfirmClick() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = if (isBangla) "নিশ্চিত" else "Confirm",
                                        tint = kc.foil.copy(alpha = if (okEnabled) 1f else 0.4f),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            else -> {
                                val keyEnabled = lockoutSeconds == 0
                                Box(
                                    modifier = Modifier
                                        .size(width = 78.dp, height = 58.dp)
                                        .clip(keyShape)
                                        .background(cream.copy(alpha = if (keyEnabled) 1f else 0.5f))
                                        .clickable(enabled = keyEnabled) { onNumberClick(item) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isBangla) item.toBanglaDigits() else item,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color(0xFF1C1F3A)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isSettingUpNewPin) {
                Spacer(modifier = Modifier.height(14.dp))
                TextButton(onClick = { showResetDialog = true }) {
                    Text(
                        text = if (isBangla) "পিন ভুলে গেছেন? রিসেট করুন" else "Forgot PIN? Reset Security",
                        style = MaterialTheme.typography.bodySmall,
                        color = cream.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { if (!isWiping) showResetDialog = false },
            title = { Text(if (isBangla) "সিকিউরিটি রিসেট করতে চান?" else "Reset App Lock Security?") },
            text = {
                Text(
                    if (isBangla) "পিন উদ্ধার করা সম্ভব নয়। রিসেট করলে আপনার সকল লেনদেন, কাস্টমার, সাপ্লায়ার ও পণ্যের তথ্য স্থায়ীভাবে মুছে যাবে এবং আপনি নতুন পিন সেট করতে পারবেন।"
                    else "The PIN cannot be recovered. Resetting will permanently erase ALL transactions, customers, suppliers and products, then let you set a new PIN."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isWiping,
                    onClick = {
                        isWiping = true
                        viewModel.resetSecurityAndWipeData {
                            isWiping = false
                            showResetDialog = false
                            enteredPin = ""
                            errorMessage = null
                            lockoutSeconds = 0
                            isSettingUpNewPin = true
                        }
                    }
                ) {
                    Text(if (isBangla) "হ্যাঁ, সব মুছে রিসেট করুন" else "Yes, erase all & reset", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !isWiping, onClick = { showResetDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
