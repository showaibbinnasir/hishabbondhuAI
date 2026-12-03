package com.example.security

import com.example.platform.KeyValueStore
import com.example.platform.constantTimeEquals
import com.example.platform.currentTimeMillis
import com.example.platform.elapsedRealtimeMillis
import com.example.platform.keyValueStore
import com.example.platform.pbkdf2HmacSha256
import com.example.platform.secureRandomBytes
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * PIN lock. Storage: "secure_app_lock_prefs" (SharedPreferences on Android — same file as before,
 * so existing PINs keep working; NSUserDefaults on iOS). Base64 here is the standard alphabet
 * without line breaks, identical to Android's Base64.NO_WRAP.
 */
@OptIn(ExperimentalEncodingApi::class)
class PinSecurityManager(private val prefs: KeyValueStore = keyValueStore("secure_app_lock_prefs")) {

    companion object {
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 6
        const val MAX_FREE_ATTEMPTS = 5

        /** Iterations used by PINs created before v1.0.2. Kept only to verify (and then upgrade) old PINs. */
        private const val LEGACY_ITERATIONS = 10_000
        private const val CURRENT_ITERATIONS = 120_000
        private const val BASE_LOCKOUT_MS = 30_000L
        private const val MAX_LOCKOUT_MS = 60 * 60 * 1000L

        fun isValidPin(pin: String): Boolean =
            pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

        fun timeoutToMillis(timeout: String): Long = when (timeout) {
            "30_SEC" -> 30_000L
            "1_MIN" -> 60_000L
            "5_MIN" -> 5 * 60_000L
            else -> 0L // IMMEDIATE
        }
    }

    var isAppLockEnabled: Boolean
        get() = prefs.getBoolean("app_lock_enabled", false)
        set(value) = prefs.edit { putBoolean("app_lock_enabled", value) }

    // Timeout: "IMMEDIATE", "30_SEC", "1_MIN", "5_MIN"
    var autoLockTimeout: String
        get() = prefs.getString("auto_lock_timeout", "IMMEDIATE") ?: "IMMEDIATE"
        set(value) = prefs.edit { putString("auto_lock_timeout", value) }

    /** Elapsed-realtime (monotonic) moment the app went to background; 0 = in foreground. */
    var backgroundTimestamp: Long
        get() = prefs.getLong("background_timestamp", 0L)
        set(value) = prefs.edit { putLong("background_timestamp", value) }

    var failedAttempts: Int
        get() = prefs.getInt("failed_attempts", 0)
        private set(value) = prefs.edit { putInt("failed_attempts", value) }

    private var lockoutUntil: Long
        get() = prefs.getLong("lockout_until", 0L)
        set(value) = prefs.edit { putLong("lockout_until", value) }

    /** Wall-clock time of the last failed attempt; used to detect the clock being turned back. */
    private var lastFailureAt: Long
        get() = prefs.getLong("last_failure_at", 0L)
        set(value) = prefs.edit { putLong("last_failure_at", value) }

    /** Length of the saved PIN (0 if unknown, e.g. PIN created by an older version). */
    val pinLength: Int
        get() = prefs.getInt("pin_length", 0)

    fun hasPin(): Boolean {
        return prefs.contains("hashed_pin") && prefs.contains("salt")
    }

    fun setPin(pin: String): Boolean {
        if (!isValidPin(pin)) return false
        val salt = generateSalt()
        val hashed = hashPin(pin, salt, CURRENT_ITERATIONS)
        prefs.edit {
            putString("hashed_pin", Base64.encode(hashed))
            putString("salt", Base64.encode(salt))
            putInt("pin_iterations", CURRENT_ITERATIONS)
            putInt("pin_length", pin.length)
            putInt("failed_attempts", 0)
            putLong("lockout_until", 0L)
        }
        return true
    }

    fun verifyPin(pin: String): Boolean {
        if (isLockedOut()) return false
        val storedHashStr = prefs.getString("hashed_pin", null) ?: return false
        val storedSaltStr = prefs.getString("salt", null) ?: return false
        val iterations = prefs.getInt("pin_iterations", LEGACY_ITERATIONS)

        val storedHash = Base64.decode(storedHashStr)
        val salt = Base64.decode(storedSaltStr)

        val computedHash = hashPin(pin, salt, iterations)
        // Constant-time comparison
        val matches = constantTimeEquals(storedHash, computedHash)

        if (matches) {
            failedAttempts = 0
            lockoutUntil = 0L
            // Upgrade legacy hashes and record the PIN length transparently.
            if (iterations != CURRENT_ITERATIONS || pinLength != pin.length) {
                setPin(pin)
            }
        } else {
            val attempts = failedAttempts + 1
            failedAttempts = attempts
            lastFailureAt = currentTimeMillis()
            if (attempts >= MAX_FREE_ATTEMPTS) {
                // Escalating lockout: 30s, 60s, 2m, 4m ... capped at 1 hour.
                // Attempts are NOT reset when a lockout expires, so brute force stays slow.
                val steps = (attempts - MAX_FREE_ATTEMPTS).coerceAtMost(10)
                val duration = (BASE_LOCKOUT_MS shl steps).coerceAtMost(MAX_LOCKOUT_MS)
                lockoutUntil = currentTimeMillis() + duration
            }
        }
        return matches
    }

    fun isLockedOut(): Boolean {
        val now = currentTimeMillis()
        // Clock turned back to skip a lockout → restart the lockout from now.
        if (failedAttempts >= MAX_FREE_ATTEMPTS && now < lastFailureAt) {
            lockoutUntil = now + BASE_LOCKOUT_MS
            lastFailureAt = now
        }
        return lockoutUntil > now
    }

    fun getRemainingLockoutSeconds(): Int {
        if (!isLockedOut()) return 0
        val diff = lockoutUntil - currentTimeMillis()
        return if (diff > 0) ((diff + 999) / 1000).toInt() else 0
    }

    /** Should the app lock now, given how long it was in the background? */
    fun shouldLockAfterBackground(): Boolean {
        val wentBackgroundAt = backgroundTimestamp
        if (wentBackgroundAt == 0L) return false
        val elapsed = elapsedRealtimeMillis() - wentBackgroundAt
        // elapsed < 0 means the device rebooted (elapsedRealtime restarted) → lock.
        return elapsed < 0 || elapsed >= timeoutToMillis(autoLockTimeout)
    }

    fun markBackgrounded() {
        backgroundTimestamp = elapsedRealtimeMillis()
    }

    fun markForegrounded() {
        backgroundTimestamp = 0L
    }

    fun resetSecurity() {
        prefs.clear()
    }

    private fun generateSalt(): ByteArray = secureRandomBytes(16)

    private fun hashPin(pin: String, salt: ByteArray, iterations: Int): ByteArray =
        pbkdf2HmacSha256(pin, salt, iterations, 256)
}
