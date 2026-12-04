package com.example.notification

import androidx.compose.runtime.Composable

/**
 * Sends due reminders. Android wraps [DueNotificationSender] (direct SMS, SMS app, WhatsApp, share).
 */
interface DueMessenger {
    /** Direct (background) SMS is possible on this device. */
    fun deviceCanSendSms(): Boolean

    fun hasSmsPermission(): Boolean

    /** Sends directly; [onResult] gets a [com.example.data.model.DueNotificationStatus] value and an optional reason. */
    fun sendSmsDirect(phone: String, message: String, onResult: (status: String, reason: String?) -> Unit)

    /** Each returns null on success, otherwise an error message. */
    fun openSmsApp(phone: String, message: String): String?
    fun openWhatsApp(phone: String, message: String): String?
    fun openShareSheet(message: String): String?
}

@Composable
expect fun rememberDueMessenger(): DueMessenger

/** Runtime SEND_SMS permission request. */
@Composable
expect fun rememberSmsPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit
