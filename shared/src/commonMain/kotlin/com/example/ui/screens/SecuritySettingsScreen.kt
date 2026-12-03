package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandInk
import com.example.viewmodel.HisabViewModel

@Composable
fun SecuritySettingsScreen(viewModel: HisabViewModel) {
    val profile by viewModel.profile.collectAsState()
    val isBangla = profile?.language != "EN"

    val isAppLockEnabled by viewModel.isAppLockEnabled.collectAsState()
    val autoLockTimeout by viewModel.autoLockTimeout.collectAsState()

    var showPinDialog by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isBangla) "অ্যাপ লক ও সিকিউরিটি" else "App Lock & Security",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )

        // 1. App Lock Switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isBangla) "অ্যাপ লক সক্রিয় করুন" else "Enable App Lock", fontWeight = FontWeight.SemiBold)
                Text(
                    if (isBangla) "অ্যাপ খুলতে সিকিউরিটি পিন প্রয়োজন হবে" else "Require security PIN when opening app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            Switch(
                checked = isAppLockEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && !viewModel.pinSecurityManager.hasPin()) {
                        showPinDialog = true
                    } else {
                        viewModel.setAppLockEnabled(enabled)
                    }
                },
                colors = SwitchDefaults.colors(checkedThumbColor = BrandInk)
            )
        }

        if (isAppLockEnabled) {
            // 2. Change PIN Button
            OutlinedButton(
                onClick = { showPinDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (isBangla) "পিন কোড পরিবর্তন করুন / সেট করুন" else "Set / Change Security PIN")
            }

            // 3. Auto Lock Timeout Selection
            Text(text = if (isBangla) "অটো লক টাইমআউট" else "Auto Lock Timeout", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val timeouts = listOf(
                    "IMMEDIATE" to (if (isBangla) "অবিলম্বে" else "Immediate"),
                    "30_SEC" to "30s",
                    "1_MIN" to "1m",
                    "5_MIN" to "5m"
                )
                timeouts.forEach { (key, label) ->
                    FilterChip(
                        selected = autoLockTimeout == key,
                        onClick = { viewModel.setAutoLockTimeout(key) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isBangla) "নতুন পিন সেট করুন (৪-৬ ডিজিট)" else "Set Security PIN (4-6 Digits)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { newPinInput = sanitizePinInput(it) },
                        label = { Text(if (isBangla) "নতুন পিন দিন" else "Enter PIN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation()
                    )
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = { confirmPinInput = sanitizePinInput(it) },
                        label = { Text(if (isBangla) "পিন নিশ্চিত করুন" else "Confirm PIN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (pinError != null) {
                        Text(text = pinError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (com.example.security.PinSecurityManager.isValidPin(newPinInput) && newPinInput == confirmPinInput) {
                            viewModel.savePin(newPinInput)
                            showPinDialog = false
                            newPinInput = ""
                            confirmPinInput = ""
                            pinError = null
                        } else {
                            pinError = if (isBangla) "পিন ৪ থেকে ৬ ডিজিটের হতে হবে এবং মিল থাকতে হবে।" else "PIN must be 4-6 digits and match."
                        }
                    }
                ) {
                    Text(if (isBangla) "সংরক্ষণ করুন" else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPinDialog = false
                        newPinInput = ""
                        confirmPinInput = ""
                        pinError = null
                    }
                ) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

/** Keeps only digits (Bangla digits are converted to 0-9) and at most 6 of them. */
private fun sanitizePinInput(raw: String): String =
    com.example.ui.components.normalizeBanglaDigits(raw).filter { it in '0'..'9' }.take(6)
