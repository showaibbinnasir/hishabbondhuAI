package com.example.platform

/*
 * Small platform layer. Everything in commonMain that used to call java.* / android.*
 * goes through these functions instead. The Android implementations call exactly the
 * same Java/Android APIs the app used before, so Android behaviour does not change.
 */

/** Wall-clock time in milliseconds (System.currentTimeMillis on Android). */
expect fun currentTimeMillis(): Long

/** Monotonic clock that keeps counting while the device sleeps (SystemClock.elapsedRealtime on Android). */
expect fun elapsedRealtimeMillis(): Long

/** Random UUID string (UUID.randomUUID().toString() on Android). */
expect fun randomUuid(): String

/** Unicode NFC normalisation (java.text.Normalizer NFC on Android). */
expect fun normalizeNfc(text: String): String

/** First user-perceived character of a non-empty string (BreakIterator on Android). */
expect fun firstGraphemeOf(text: String): String

/** Locales the app formats dates with. */
enum class DateLocale {
    /** Locale.US */
    US,

    /** Locale("bn", "BD") */
    BANGLA,

    /** Locale.ENGLISH */
    ENGLISH,

    /** Locale.getDefault() */
    DEVICE
}

/** Formats [timestamp] with a SimpleDateFormat-style [pattern] in the device time zone. */
expect fun formatDate(timestamp: Long, pattern: String, locale: DateLocale): String

/** Local midnight (device time zone) of the day that is [daysAgo] days before [now]. */
expect fun startOfDay(now: Long, daysAgo: Int = 0): Long

/** Local midnight of the first day of the month containing [now]. */
expect fun startOfMonth(now: Long): Long

/** Calendar fields of [timestamp] in the device time zone. */
data class LocalDateParts(
    val year: Int,
    /** 0 = January … 11 = December (java.util.Calendar convention). */
    val month: Int,
    val day: Int,
    /** 1 = Sunday … 7 = Saturday (java.util.Calendar convention). */
    val dayOfWeek: Int
)

expect fun localDateParts(timestamp: Long): LocalDateParts

/** Cryptographically secure random bytes (SecureRandom on Android). */
expect fun secureRandomBytes(size: Int): ByteArray

/** PBKDF2-HMAC-SHA256 (SecretKeyFactory "PBKDF2WithHmacSHA256" on Android). */
expect fun pbkdf2HmacSha256(password: String, salt: ByteArray, iterations: Int, keyLengthBits: Int): ByteArray

/** Constant-time comparison (same semantics as MessageDigest.isEqual). */
fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
    if (a.size != b.size) return false
    var diff = 0
    for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
    return diff == 0
}

/** "1234567" → "1,234,567" (same output as NumberFormat.getNumberInstance(Locale.US) for a Long). */
fun groupThousands(value: Long): String {
    val negative = value < 0
    val digits = if (value == Long.MIN_VALUE) "9223372036854775808" else kotlin.math.abs(value).toString()
    val sb = StringBuilder()
    digits.forEachIndexed { i, ch ->
        if (i > 0 && (digits.length - i) % 3 == 0) sb.append(',')
        sb.append(ch)
    }
    return if (negative) "-$sb" else sb.toString()
}
