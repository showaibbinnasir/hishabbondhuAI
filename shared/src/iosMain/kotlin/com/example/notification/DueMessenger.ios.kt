package com.example.notification

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.data.model.DueNotificationStatus
import com.example.platform.encodeUrlComponent
import com.example.platform.presentShareSheet
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * iPhone version of the reminder channels.
 *  - SMS: Apple does not allow apps to send SMS in the background, so the Messages app opens
 *    with the text filled in (same as the Android "SMS app" fallback) and the user taps Send.
 *  - WhatsApp / Share: same behaviour as Android.
 */
private class IosDueMessenger : DueMessenger {

    override fun deviceCanSendSms(): Boolean = false

    override fun hasSmsPermission(): Boolean = false

    override fun sendSmsDirect(phone: String, message: String, onResult: (status: String, reason: String?) -> Unit) {
        onResult(DueNotificationStatus.FAILED, "iPhone থেকে সরাসরি SMS পাঠানো যায় না")
    }

    override fun openSmsApp(phone: String, message: String): String? {
        val number = normalizeDigits(phone).filter { it.isDigit() || it == '+' }
        val url = NSURL.URLWithString("sms:$number&body=${encodeUrlComponent(message)}")
            ?: return "মোবাইল নম্বর সঠিক নয়"
        if (!UIApplication.sharedApplication.canOpenURL(url)) return "এই ডিভাইসে কোনো SMS অ্যাপ নেই"
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
        return null
    }

    override fun openWhatsApp(phone: String, message: String): String? {
        val number = toWhatsAppNumber(phone) ?: return "WhatsApp-এর জন্য মোবাইল নম্বর সঠিক নয়"
        val url = NSURL.URLWithString("whatsapp://send?phone=$number&text=${encodeUrlComponent(message)}")
            ?: return "WhatsApp-এর জন্য মোবাইল নম্বর সঠিক নয়"
        if (!UIApplication.sharedApplication.canOpenURL(url)) return "এই ফোনে WhatsApp ইনস্টল করা নেই"
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
        return null
    }

    override fun openShareSheet(message: String): String? =
        if (presentShareSheet(message)) null else "শেয়ার করার মতো কোনো অ্যাপ পাওয়া যায়নি"

    /** বাংলাদেশি নম্বর আন্তর্জাতিক ফরম্যাটে: 017XXXXXXXX → 88017XXXXXXXX (same rules as Android) */
    private fun toWhatsAppNumber(phone: String): String? {
        val digits = normalizeDigits(phone).filter { it.isDigit() }
        return when {
            digits.startsWith("880") && digits.length == 13 -> digits
            digits.startsWith("01") && digits.length == 11 -> "88$digits"
            digits.startsWith("1") && digits.length == 10 -> "880$digits"
            digits.length >= 10 -> digits
            else -> null
        }
    }

    private fun normalizeDigits(raw: String): String {
        val bn = "০১২৩৪৫৬৭৮৯"
        return raw.map { ch -> val i = bn.indexOf(ch); if (i >= 0) '0' + i else ch }.joinToString("")
    }
}

@Composable
actual fun rememberDueMessenger(): DueMessenger = remember { IosDueMessenger() }

@Composable
actual fun rememberSmsPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit =
    remember(onResult) { { onResult(false) } }
