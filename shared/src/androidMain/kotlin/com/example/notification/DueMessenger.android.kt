package com.example.notification

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Delegates to the unchanged [DueNotificationSender]. */
private class AndroidDueMessenger(private val context: Context) : DueMessenger {
    override fun deviceCanSendSms() = DueNotificationSender.deviceCanSendSms(context)
    override fun hasSmsPermission() = DueNotificationSender.hasSmsPermission(context)
    override fun sendSmsDirect(phone: String, message: String, onResult: (status: String, reason: String?) -> Unit) =
        DueNotificationSender.sendSmsDirect(context, phone, message, onResult)
    override fun openSmsApp(phone: String, message: String) = DueNotificationSender.openSmsApp(context, phone, message)
    override fun openWhatsApp(phone: String, message: String) = DueNotificationSender.openWhatsApp(context, phone, message)
    override fun openShareSheet(message: String) = DueNotificationSender.openShareSheet(context, message)
}

@Composable
actual fun rememberDueMessenger(): DueMessenger {
    val context = LocalContext.current
    return remember(context) { AndroidDueMessenger(context) }
}

@Composable
actual fun rememberSmsPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted)
    }
    return remember(launcher) { { launcher.launch(Manifest.permission.SEND_SMS) } }
}
