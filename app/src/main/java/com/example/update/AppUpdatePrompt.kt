package com.example.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.ui.components.localDigits
import com.example.ui.components.t
import com.example.ui.theme.Khata
import kotlinx.coroutines.launch
import java.io.File

private sealed interface UpdateUi {
    data class Available(val update: AppUpdate) : UpdateUi
    data class Downloading(val update: AppUpdate, val progress: Float) : UpdateUi
    data class NeedsPermission(val update: AppUpdate, val apk: File) : UpdateUi
    data class Failed(val update: AppUpdate, val message: String) : UpdateUi
}

/**
 * Update dialog. [controller] finds releases (automatically at app start and from
 * Settings → "Check for update"); this dialog downloads and installs the one it offers.
 */
@Composable
fun AppUpdatePrompt(controller: UpdateController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = Khata.colors
    var ui by remember { mutableStateOf<UpdateUi?>(null) }

    LaunchedEffect(Unit) { controller.checkOnLaunch() }

    // A newly found release opens the dialog.
    val pending = controller.pendingUpdate
    LaunchedEffect(pending) {
        if (pending != null && (ui == null || ui !is UpdateUi.Downloading)) ui = UpdateUi.Available(pending)
    }

    fun startDownload(update: AppUpdate) {
        ui = UpdateUi.Downloading(update, 0f)
        scope.launch {
            runCatching {
                AppUpdater.download(context, update) { p -> ui = UpdateUi.Downloading(update, p) }
            }.onSuccess { apk ->
                if (AppUpdater.canInstallPackages(context) && AppUpdater.install(context, apk)) {
                    controller.dismiss()
                    ui = null
                } else {
                    ui = UpdateUi.NeedsPermission(update, apk)
                }
            }.onFailure {
                ui = UpdateUi.Failed(update, t("ডাউনলোড হয়নি। ইন্টারনেট দেখে আবার চেষ্টা করুন।", "Download failed. Check the internet and try again."))
            }
        }
    }

    val state = ui ?: return
    val update = when (state) {
        is UpdateUi.Available -> state.update
        is UpdateUi.Downloading -> state.update
        is UpdateUi.NeedsPermission -> state.update
        is UpdateUi.Failed -> state.update
    }
    val busy = state is UpdateUi.Downloading
    fun later() {
        controller.postpone(update)
        ui = null
    }

    AlertDialog(
        onDismissRequest = { if (!busy) later() },
        properties = DialogProperties(dismissOnClickOutside = !busy, dismissOnBackPress = !busy),
        containerColor = c.sheet,
        title = {
            Column {
                Text(t("নতুন আপডেট এসেছে", "Update available"), style = MaterialTheme.typography.headlineSmall, color = c.ink)
                Text(
                    localDigits(
                        t(
                            "সংস্করণ ${update.versionName} (বর্তমান ${BuildConfig.VERSION_NAME})",
                            "Version ${update.versionName} (installed ${BuildConfig.VERSION_NAME})"
                        )
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.inkSoft
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (update.notes.isNotBlank()) {
                    Text(
                        update.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.ink,
                        modifier = Modifier
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
                if (update.sizeBytes > 0) {
                    Text(
                        localDigits(t("আকার: ", "Size: ") + "%.1f MB".format(update.sizeBytes / 1_048_576.0)),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkFaint
                    )
                }
                when (state) {
                    is UpdateUi.Downloading -> {
                        if (state.progress >= 0f) {
                            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth(), color = c.brand)
                            Text(localDigits("${(state.progress * 100).toInt()}%"), style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = c.brand)
                        }
                    }
                    is UpdateUi.NeedsPermission -> Text(
                        t(
                            "ইনস্টল করতে একবার অনুমতি দিন: “এই উৎস থেকে অনুমতি দিন” চালু করে ফিরে এসে আবার “ইনস্টল” চাপুন।",
                            "Allow installs once: turn on “Allow from this source”, come back and tap “Install” again."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.due
                    )
                    is UpdateUi.Failed -> Text(state.message, style = MaterialTheme.typography.bodySmall, color = c.expense)
                    else -> Unit
                }
                Text(
                    t("আপনার খাতার সব হিসাব ঠিক থাকবে।", "All your ledger data stays as it is."),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkFaint
                )
            }
        },
        confirmButton = {
            when (state) {
                is UpdateUi.Available, is UpdateUi.Failed -> Button(
                    onClick = { startDownload(update) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.brand)
                ) { Text(t("আপডেট করুন", "Update now"), fontWeight = FontWeight.Bold) }

                is UpdateUi.Downloading -> Button(onClick = {}, enabled = false) {
                    Text(t("ডাউনলোড হচ্ছে…", "Downloading…"))
                }

                is UpdateUi.NeedsPermission -> Button(
                    onClick = {
                        if (AppUpdater.canInstallPackages(context)) {
                            if (AppUpdater.install(context, state.apk)) {
                                controller.dismiss()
                                ui = null
                            }
                        } else {
                            AppUpdater.openInstallPermissionSettings(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.brand)
                ) { Text(t("ইনস্টল", "Install"), fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            if (!busy) TextButton(onClick = { later() }) { Text(t("পরে", "Later")) }
        }
    )
}
