package com.example.ai

import androidx.compose.runtime.Composable

/**
 * Which language the user is speaking.
 *
 * - [BANGLA]  – Bangla only (bn-BD).
 * - [ENGLISH] – English only. Bangla shop terms still come through ("bkash", "taka", "bhai"),
 *               and [BanglaVoiceParser] understands them.
 * - [AUTO]    – Bangla first, English also allowed. On Android 14+ the recogniser can detect
 *               and switch language by itself; on older phones it mostly behaves like Bangla,
 *               so offer a বাংলা / English toggle in the UI as the reliable choice.
 */
enum class VoiceLanguage(val label: String) {
    BANGLA("বাংলা"),
    ENGLISH("English"),
    AUTO("অটো / Auto");

    /** Next mode for a single toggle button: বাংলা → English → Auto → বাংলা. */
    fun next(): VoiceLanguage = values()[(ordinal + 1) % values().size]
}

/** Speech-to-text used by the voice entry dialog. Android: SpeechManager. iOS: Apple Speech. */
interface VoiceRecognizer {
    val isListening: Boolean
    val currentLanguage: VoiceLanguage

    fun isRecognitionAvailable(): Boolean

    fun startListening(
        mode: VoiceLanguage = VoiceLanguage.AUTO,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningStateChange: (Boolean) -> Unit
    )

    /** Locale-tag variant: "en-US"/"en-IN"/"en" → English, anything else → Bangla. */
    fun startListening(
        language: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningStateChange: (Boolean) -> Unit
    )

    fun stopListening()
}

@Composable
expect fun rememberVoiceRecognizer(): VoiceRecognizer

/** Microphone (and on iOS speech-recognition) permission. */
interface MicPermission {
    fun isGranted(): Boolean

    /** Asks the user; the result arrives in the callback given to [rememberMicPermission]. */
    fun request()
}

@Composable
expect fun rememberMicPermission(onResult: (Boolean) -> Unit): MicPermission
