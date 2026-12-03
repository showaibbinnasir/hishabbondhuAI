package com.example.notification

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.data.model.DueNotificationStatus

/**
 * প্রতিটি মাধ্যম যা সত্যিই করতে পারে, শুধু তাই করে:
 *  - SMS (সরাসরি): SmsManager — সিস্টেম থেকে আসল Sent / Failed ফলাফল পাওয়া যায়।
 *  - SMS অ্যাপ / WhatsApp / Share: অন্য অ্যাপে মেসেজ তুলে দেয়; অ্যাপ সফলভাবে খুললে হিস্টরিতে সরাসরি Sent।
 */
object DueNotificationSender {

    private const val ACTION_SMS_SENT_PREFIX = "com.example.hisab.DUE_SMS_SENT"

    fun hasSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    /** ট্যাবলেট বা সিম-ছাড়া ডিভাইসে সরাসরি SMS সম্ভব নয় */
    fun deviceCanSendSms(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    /**
     * সরাসরি SMS পাঠায় (SEND_SMS পারমিশন লাগবে)। বাংলা মেসেজ লম্বা হলে একাধিক অংশে যায়;
     * সব অংশ সফল হলে SENT, কোনো একটি ব্যর্থ হলে FAILED। onResult মেইন থ্রেডে কল হয়।
     */
    fun sendSmsDirect(
        context: Context,
        phone: String,
        message: String,
        onResult: (status: String, reason: String?) -> Unit
    ) {
        val app = context.applicationContext
        val smsManager: SmsManager? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        if (smsManager == null) {
            onResult(DueNotificationStatus.FAILED, "এই ডিভাইসে SMS সার্ভিস পাওয়া যায়নি")
            return
        }

        val number = normalizeDigits(phone).filter { it.isDigit() || it == '+' }
        if (number.length < 10) {
            onResult(DueNotificationStatus.FAILED, "মোবাইল নম্বর সঠিক নয়")
            return
        }

        val parts = smsManager.divideMessage(message)
        val action = "$ACTION_SMS_SENT_PREFIX.${System.nanoTime()}"
        var remaining = parts.size
        var failureReason: String? = null

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (resultCode != Activity.RESULT_OK && failureReason == null) {
                    failureReason = smsErrorText(resultCode)
                }
                remaining--
                if (remaining <= 0) {
                    runCatching { app.unregisterReceiver(this) }
                    onResult(
                        if (failureReason == null) DueNotificationStatus.SENT else DueNotificationStatus.FAILED,
                        failureReason
                    )
                }
            }
        }
        ContextCompat.registerReceiver(app, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)

        val sentIntents = ArrayList<PendingIntent>(parts.size)
        parts.indices.forEach { index ->
            sentIntents += PendingIntent.getBroadcast(
                app,
                index,
                Intent(action).setPackage(app.packageName),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
            )
        }

        try {
            smsManager.sendMultipartTextMessage(number, null, parts, sentIntents, null)
        } catch (e: Exception) {
            runCatching { app.unregisterReceiver(receiver) }
            onResult(DueNotificationStatus.FAILED, e.localizedMessage ?: "SMS পাঠানো যায়নি")
        }
    }

    /** ফোনের SMS অ্যাপে মেসেজ লিখে খোলে। সফল হলে null, না হলে ত্রুটির বার্তা। */
    fun openSmsApp(context: Context, phone: String, message: String): String? {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone.trim())}"))
            .putExtra("sms_body", message)
        return try {
            context.startActivity(intent)
            null
        } catch (e: ActivityNotFoundException) {
            "এই ডিভাইসে কোনো SMS অ্যাপ নেই"
        }
    }

    /** কাস্টমারের নম্বরে WhatsApp চ্যাট খোলে (WhatsApp বা WhatsApp Business)। */
    fun openWhatsApp(context: Context, phone: String, message: String): String? {
        val number = toWhatsAppNumber(phone) ?: return "WhatsApp-এর জন্য মোবাইল নম্বর সঠিক নয়"
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$number&text=${Uri.encode(message)}")
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg))
                return null
            } catch (_: ActivityNotFoundException) {
                // পরেরটা চেষ্টা
            }
        }
        return "এই ফোনে WhatsApp ইনস্টল করা নেই"
    }

    /** আগের "তাগাদা পাঠান" এর মতো সাধারণ Share অপশন। */
    fun openShareSheet(context: Context, message: String): String? {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, message)
            type = "text/plain"
        }
        return try {
            context.startActivity(Intent.createChooser(sendIntent, "তাগাদা মেসেজ পাঠান"))
            null
        } catch (e: ActivityNotFoundException) {
            "শেয়ার করার মতো কোনো অ্যাপ পাওয়া যায়নি"
        }
    }

    /** বাংলাদেশি নম্বর আন্তর্জাতিক ফরম্যাটে: 017XXXXXXXX → 88017XXXXXXXX */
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

    private fun smsErrorText(code: Int): String = when (code) {
        SmsManager.RESULT_ERROR_NO_SERVICE -> "নেটওয়ার্ক সার্ভিস নেই"
        SmsManager.RESULT_ERROR_RADIO_OFF -> "ফোনের নেটওয়ার্ক বন্ধ (Airplane mode?)"
        SmsManager.RESULT_ERROR_NULL_PDU -> "মেসেজ তৈরি করা যায়নি"
        SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "SMS পাঠানো ব্যর্থ (ব্যালেন্স/সিম চেক করুন)"
        else -> "SMS পাঠানো ব্যর্থ (কোড $code)"
    }
}
