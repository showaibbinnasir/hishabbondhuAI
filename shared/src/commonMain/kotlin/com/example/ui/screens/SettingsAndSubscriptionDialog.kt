package com.example.ui.screens

import androidx.compose.material.icons.filled.Explore
import com.example.ui.tour.LocalAppTour
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandInk
import com.example.ui.theme.ExpenseInk
import com.example.viewmodel.HisabViewModel
import com.example.ui.components.t
import com.example.ui.components.AppUpdateChecker
import com.example.ui.components.LocalAppUpdateChecker
import com.example.ui.components.UpdateCheckStatus
import com.example.ui.components.localDigits
import com.example.ui.theme.IncomeInk
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndSubscriptionDialog(viewModel: HisabViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val profile by viewModel.profile.collectAsState()

    var businessName by remember { mutableStateOf(profile?.businessName ?: "") }
    var businessType by remember { mutableStateOf(profile?.businessType ?: "") }
    var phone by remember { mutableStateOf(profile?.phone ?: "") }
    var monthlyBudget by remember { mutableStateOf(profile?.monthlyBudget?.toString() ?: "") }
    var showResetDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeSettingsDialog() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t("সেটিংস ও প্রোফাইল", "Settings & Profile"),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = { viewModel.closeSettingsDialog() }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Business Profile Fields
            Text(
                text = t("ব্যবসার তথ্য", "Business details"),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )

            OutlinedTextField(
                value = businessName,
                onValueChange = { businessName = it },
                label = { Text(t("ব্যবসার নাম", "Business name")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = businessType,
                onValueChange = { businessType = it },
                label = { Text(t("ব্যবসার ধরণ (পোশাক, ফেসবুক শপ, রিটেইল...)", "Business type (clothing, Facebook shop, retail...)")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(t("মোবাইল নম্বর", "Mobile number")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = monthlyBudget,
                onValueChange = { monthlyBudget = it },
                label = { Text(t("মাসিক বাজেটের লক্ষ্য (৳)", "Monthly budget target (৳)")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Button(
                onClick = {
                    viewModel.updateBusinessProfile(
                        name = businessName,
                        type = businessType,
                        phone = phone,
                        budget = monthlyBudget.toDoubleOrNull() ?: 50000.0
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
            ) {
                Text(t("তথ্য আপডেট করুন", "Update details"), fontWeight = FontWeight.Bold)
            }

            Divider(modifier = Modifier.padding(vertical = 6.dp))

            // Security Settings Section
            SecuritySettingsScreen(viewModel = viewModel)

            Divider(modifier = Modifier.padding(vertical = 6.dp))

            // Language Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(t("ভাষা (Language)", "Language"), fontWeight = FontWeight.SemiBold)
                    Text(t("বর্তমান ভাষা: ", "Current language: ") + (if (profile?.language == "BN") "বাংলা" else "English"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                }
                Button(
                    onClick = { viewModel.toggleLanguage() },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(if (profile?.language == "BN") "Switch to English" else "বাংলা করুন", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Divider(modifier = Modifier.padding(vertical = 6.dp))

            // Replay the app tour
            LocalAppTour.current?.let { tour ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.closeSettingsDialog()
                            tour.start()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Explore, contentDescription = null, tint = BrandInk)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t("অ্যাপ ট্যুর দেখুন", "Take the app tour"), fontWeight = FontWeight.SemiBold)
                        Text(
                            t("ধাপে ধাপে দেখুন অ্যাপের সব কাজ কীভাবে হয়", "See step by step how everything in the app works"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                Divider(modifier = Modifier.padding(vertical = 6.dp))
            }

            // App update (GitHub Releases) — shown only where the platform provides a checker
            LocalAppUpdateChecker.current?.let { checker ->
                CheckUpdateRow(checker)
                Divider(modifier = Modifier.padding(vertical = 6.dp))
            }

            // Privacy and Data Reset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showResetDialog = true }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reset", tint = ExpenseInk)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(t("সকল ডেটা রিসেট ও মুছুন", "Reset & erase all data"), color = ExpenseInk, fontWeight = FontWeight.Bold)
                    Text(t("ডিভাইস থেকে সকল লেনদেন স্থায়ীভাবে মুছে ফেলা হবে", "All transactions will be permanently erased from this device"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(t("সকল ডেটা মুছে ফেলতে চান?", "Erase all data?")) },
            text = { Text(t("আপনার সকল লেনদেন, কাস্টমার বাকি ও পণ্যের স্টক তথ্য মুছে যাবে। এই কাজ পূর্বাবস্থায় ফিরিয়ে আনা যাবে না।", "All your transactions, customer dues and product stock will be erased. This cannot be undone.")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetAllData()
                        showResetDialog = false
                        viewModel.closeSettingsDialog()
                    }
                ) {
                    Text(t("হ্যাঁ, রিসেট করুন", "Yes, reset"), color = ExpenseInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(t("বাতিল", "Cancel"))
                }
            }
        )
    }
}

/** "আপডেট চেক করুন" row with the current version and the result of the last check. */
@Composable
private fun CheckUpdateRow(checker: AppUpdateChecker) {
    val status by checker.status
    val checking = status is UpdateCheckStatus.Checking
    val (statusText, statusColor) = when (val st = status) {
        UpdateCheckStatus.Idle -> t("বর্তমান সংস্করণ ", "Installed version ") + checker.currentVersion to MaterialTheme.colorScheme.outline
        UpdateCheckStatus.Checking -> t("নতুন সংস্করণ খোঁজা হচ্ছে…", "Looking for a new version…") to MaterialTheme.colorScheme.outline
        UpdateCheckStatus.UpToDate -> t("আপনি সর্বশেষ সংস্করণ ব্যবহার করছেন (", "You're on the latest version (") + checker.currentVersion + ")" to IncomeInk
        is UpdateCheckStatus.UpdateFound -> t("নতুন সংস্করণ পাওয়া গেছে: ", "New version available: ") + st.versionName to BrandInk
        is UpdateCheckStatus.Failed -> t("চেক করা যায়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।", "Couldn't check. Check the internet connection and try again.") +
            (st.reason?.let { "\n($it)" } ?: "") to ExpenseInk
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !checking) { checker.checkNow() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = Icons.Default.SystemUpdate, contentDescription = null, tint = BrandInk)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(t("আপডেট চেক করুন", "Check for update"), fontWeight = FontWeight.SemiBold)
            Text(localDigits(statusText), style = MaterialTheme.typography.bodySmall, color = statusColor)
        }
        if (checking) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = BrandInk)
        } else {
            Button(
                onClick = { checker.checkNow() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
            ) {
                Text(t("চেক", "Check"), fontWeight = FontWeight.Bold)
            }
        }
    }
}
