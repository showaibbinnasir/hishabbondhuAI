package com.example.platform

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import java.security.SecureRandom
import java.text.BreakIterator
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@SuppressLint("StaticFieldLeak") // application context only
private var appContextRef: Context? = null

/** Call once before using the shared code (MainActivity does this). */
fun initAndroidPlatform(context: Context) {
    if (appContextRef == null) appContextRef = context.applicationContext
}

internal val appContext: Context
    get() = checkNotNull(appContextRef) { "initAndroidPlatform(context) was not called" }

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

actual fun randomUuid(): String = UUID.randomUUID().toString()

actual fun normalizeNfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

actual fun firstGraphemeOf(text: String): String {
    val bi = BreakIterator.getCharacterInstance()
    bi.setText(text)
    val end = bi.next()
    return if (end == BreakIterator.DONE) text.take(1) else text.substring(0, end)
}

private fun javaLocale(locale: DateLocale): Locale = when (locale) {
    DateLocale.US -> Locale.US
    DateLocale.BANGLA -> Locale("bn", "BD")
    DateLocale.ENGLISH -> Locale.ENGLISH
    DateLocale.DEVICE -> Locale.getDefault()
}

actual fun formatDate(timestamp: Long, pattern: String, locale: DateLocale): String =
    SimpleDateFormat(pattern, javaLocale(locale)).format(Date(timestamp))

private fun Calendar.toMidnight(): Calendar = apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

actual fun startOfDay(now: Long, daysAgo: Int): Long =
    Calendar.getInstance().apply {
        timeInMillis = now
        if (daysAgo != 0) add(Calendar.DAY_OF_YEAR, -daysAgo)
    }.toMidnight().timeInMillis

actual fun startOfMonth(now: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.DAY_OF_MONTH, 1)
    }.toMidnight().timeInMillis

actual fun localDateParts(timestamp: Long): LocalDateParts {
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    return LocalDateParts(
        year = cal.get(Calendar.YEAR),
        month = cal.get(Calendar.MONTH),
        day = cal.get(Calendar.DAY_OF_MONTH),
        dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    )
}

actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { SecureRandom().nextBytes(it) }

actual fun pbkdf2HmacSha256(password: String, salt: ByteArray, iterations: Int, keyLengthBits: Int): ByteArray {
    val spec = PBEKeySpec(password.toCharArray(), salt, iterations, keyLengthBits)
    try {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
}
