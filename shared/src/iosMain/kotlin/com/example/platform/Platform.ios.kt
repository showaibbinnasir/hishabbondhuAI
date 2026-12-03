@file:OptIn(ExperimentalForeignApi::class)

package com.example.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.useContents
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitWeekday
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSString
import platform.Foundation.NSUUID
import platform.Foundation.currentLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.precomposedStringWithCanonicalMapping
import platform.Foundation.rangeOfComposedCharacterSequenceAtIndex
import platform.Foundation.timeIntervalSince1970
import platform.posix.arc4random_buf

private fun nsDate(millis: Long): NSDate = NSDate.dateWithTimeIntervalSince1970(millis / 1000.0)

private fun NSDate.millis(): Long = (timeIntervalSince1970 * 1000.0).toLong()

actual fun currentTimeMillis(): Long = NSDate().millis()

/**
 * iOS has no public "elapsed since boot including sleep" clock in Foundation, so the wall clock is used.
 * For the auto-lock timer this is safe: moving the clock forward only locks sooner, and moving it
 * back makes the elapsed time negative, which PinSecurityManager also treats as "lock now".
 */
actual fun elapsedRealtimeMillis(): Long = currentTimeMillis()

actual fun randomUuid(): String = NSUUID().UUIDString.lowercase()

@Suppress("CAST_NEVER_SUCCEEDS")
actual fun normalizeNfc(text: String): String = (text as NSString).precomposedStringWithCanonicalMapping

@Suppress("CAST_NEVER_SUCCEEDS")
actual fun firstGraphemeOf(text: String): String {
    if (text.isEmpty()) return text
    val length = (text as NSString).rangeOfComposedCharacterSequenceAtIndex(0uL).useContents { length.toInt() }
    return text.substring(0, length.coerceIn(1, text.length))
}

private fun nsLocale(locale: DateLocale): NSLocale = when (locale) {
    DateLocale.US -> NSLocale(localeIdentifier = "en_US")
    DateLocale.BANGLA -> NSLocale(localeIdentifier = "bn_BD")
    DateLocale.ENGLISH -> NSLocale(localeIdentifier = "en")
    DateLocale.DEVICE -> NSLocale.currentLocale
}

actual fun formatDate(timestamp: Long, pattern: String, locale: DateLocale): String {
    val formatter = NSDateFormatter()
    formatter.locale = nsLocale(locale)
    formatter.dateFormat = pattern
    return formatter.stringFromDate(nsDate(timestamp))
}

actual fun startOfDay(now: Long, daysAgo: Int): Long {
    val calendar = NSCalendar.currentCalendar
    var date = nsDate(now)
    if (daysAgo != 0) {
        date = calendar.dateByAddingUnit(NSCalendarUnitDay, value = (-daysAgo).toLong(), toDate = date, options = 0uL) ?: date
    }
    return calendar.startOfDayForDate(date).millis()
}

actual fun startOfMonth(now: Long): Long {
    val calendar = NSCalendar.currentCalendar
    val parts = calendar.components(NSCalendarUnitYear or NSCalendarUnitMonth, fromDate = nsDate(now))
    return (calendar.dateFromComponents(parts) ?: nsDate(startOfDay(now))).millis()
}

actual fun localDateParts(timestamp: Long): LocalDateParts {
    val parts = NSCalendar.currentCalendar.components(
        NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitWeekday,
        fromDate = nsDate(timestamp)
    )
    return LocalDateParts(
        year = parts.year.toInt(),
        month = parts.month.toInt() - 1,
        day = parts.day.toInt(),
        dayOfWeek = parts.weekday.toInt()
    )
}

actual fun secureRandomBytes(size: Int): ByteArray {
    val bytes = ByteArray(size)
    if (size > 0) bytes.usePinned { arc4random_buf(it.addressOf(0), size.convert()) }
    return bytes
}

actual fun pbkdf2HmacSha256(password: String, salt: ByteArray, iterations: Int, keyLengthBits: Int): ByteArray =
    Pbkdf2.deriveSha256(password.encodeToByteArray(), salt, iterations, keyLengthBits / 8)
