package com.example.ai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Apple Speech is driven from Swift (iosApp/iosApp/SpeechBridge.swift), which implements this
 * protocol and registers itself in [IosNativeBridges] at app start. Kotlin keeps the same
 * behaviour and messages as the Android SpeechManager.
 */
interface NativeSpeechRecognizer {
    /** Best supported locale for the language ("bn" or "en"), or null when the iPhone can't recognise it. */
    fun supportedLocale(languageCode: String): String?

    fun hasPermission(): Boolean

    fun requestPermission(callback: (Boolean) -> Unit)

    /**
     * Starts listening. Exactly one of [onResult] / [onError] is called (on the main thread).
     * Error codes: "no_match", "unavailable", "permission", "audio", "failed".
     * Returns false if listening could not start (then [onError] has already been called).
     */
    fun start(
        localeId: String,
        onStarted: () -> Unit,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ): Boolean

    fun stop()
}

/** Filled in by the Swift app before the UI is shown. */
object IosNativeBridges {
    var speech: NativeSpeechRecognizer? = null
}

private class IosSpeechManager : VoiceRecognizer {

    override var isListening: Boolean = false
        private set

    override var currentLanguage: VoiceLanguage = VoiceLanguage.AUTO
        private set

    private val native: NativeSpeechRecognizer? get() = IosNativeBridges.speech

    override fun isRecognitionAvailable(): Boolean = native?.supportedLocale("bn") != null

    override fun startListening(
        mode: VoiceLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningStateChange: (Boolean) -> Unit
    ) {
        currentLanguage = mode
        val english = mode == VoiceLanguage.ENGLISH
        val bridge = native
        val locale = bridge?.supportedLocale(if (english) "en" else "bn")
        if (bridge == null || locale == null) {
            // User's choice for iPhone: no Bangla speech engine → type instead.
            onError(
                if (english) "Voice recognition is not supported on this device. Please type instead."
                else "এই iPhone-এ বাংলা ভয়েস রিকগনিশন পাওয়া যাচ্ছে না। অনুগ্রহ করে টাইপ করে লিখুন।"
            )
            return
        }
        stopListening()
        bridge.start(
            localeId = locale,
            onStarted = {
                isListening = true
                onListeningStateChange(true)
            },
            onResult = { text ->
                isListening = false
                onListeningStateChange(false)
                onResult(text)
            },
            onError = { code ->
                isListening = false
                onListeningStateChange(false)
                onError(errorMessage(code, english))
            }
        )
    }

    override fun startListening(
        language: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningStateChange: (Boolean) -> Unit
    ) {
        val mode = if (language.startsWith("en", ignoreCase = true)) VoiceLanguage.ENGLISH else VoiceLanguage.BANGLA
        startListening(mode, onResult, onError, onListeningStateChange)
    }

    override fun stopListening() {
        native?.stop()
        isListening = false
    }

    private fun errorMessage(code: String, english: Boolean): String = if (english) {
        when (code) {
            "no_match" -> "Couldn't hear that clearly, please say it again."
            "unavailable" -> "Voice input is not available right now. Check the internet connection."
            "permission" -> "Microphone permission is needed."
            else -> "Voice input failed, please try again."
        }
    } else {
        when (code) {
            "no_match" -> "কথা স্পষ্ট শোনা যায়নি, আবার বলুন।"
            "unavailable" -> "এই মুহূর্তে ভয়েস ইনপুট পাওয়া যাচ্ছে না। ইন্টারনেট সংযোগ দেখুন।"
            "permission" -> "মাইক্রোফোনের অনুমতি দরকার।"
            else -> "ভয়েস ইনপুটে সমস্যা হয়েছে, আবার চেষ্টা করুন।"
        }
    }
}

@Composable
actual fun rememberVoiceRecognizer(): VoiceRecognizer = remember { IosSpeechManager() }

@Composable
actual fun rememberMicPermission(onResult: (Boolean) -> Unit): MicPermission = remember(onResult) {
    object : MicPermission {
        override fun isGranted(): Boolean = IosNativeBridges.speech?.hasPermission() ?: false

        override fun request() {
            val bridge = IosNativeBridges.speech
            if (bridge == null) onResult(false) else bridge.requestPermission { granted -> onResult(granted) }
        }
    }
}
