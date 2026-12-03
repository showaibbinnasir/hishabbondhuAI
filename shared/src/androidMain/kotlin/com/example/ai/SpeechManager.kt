package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * @param banglaLocale  BCP-47 tag used for Bangla.
 * @param englishLocale BCP-47 tag used for English. "en-IN" often recognises a South-Asian
 *                      accent better than "en-US" — worth trying on your users' phones.
 */
class SpeechManager(
    private val context: Context,
    private val banglaLocale: String = "bn-BD",
    private val englishLocale: String = "en-US"
) : VoiceRecognizer {

    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override var isListening: Boolean = false
        private set

    /** The mode of the current / last session, e.g. to show "English" on the mic button. */
    override var currentLanguage: VoiceLanguage = VoiceLanguage.AUTO
        private set

    override fun isRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    /**
     * Starts listening in the given language mode.
     * The recognised text goes to [BanglaVoiceParser.parseSpokenText], which handles Bangla, English and mixed sentences.
     */
    override fun startListening(
        mode: VoiceLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningStateChange: (Boolean) -> Unit
    ) {
        startInternal(mode, allowFallback = true, onResult, onError, onListeningStateChange)
    }

    /**
     * Kept for existing callers that pass a locale tag: "en-US"/"en-IN"/"en" → English, anything else → Bangla.
     */
    override fun startListening(
        language: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningStateChange: (Boolean) -> Unit
    ) {
        val mode = if (language.startsWith("en", ignoreCase = true)) VoiceLanguage.ENGLISH else VoiceLanguage.BANGLA
        startListening(mode, onResult, onError, onListeningStateChange)
    }

    private fun startInternal(
        mode: VoiceLanguage,
        allowFallback: Boolean,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningStateChange: (Boolean) -> Unit
    ) {
        currentLanguage = mode
        val english = mode == VoiceLanguage.ENGLISH

        if (!isRecognitionAvailable()) {
            onError(
                if (english) "Voice recognition is not supported on this device. Please type instead."
                else "ভয়েস রিকগনিশন এই ডিভাইসে সাপোর্ট করছে না। অনুগ্রহ করে টাইপ করে লিখুন।"
            )
            return
        }

        stopListening()

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        onListeningStateChange(true)
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        isListening = false
                        onListeningStateChange(false)
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        onListeningStateChange(false)

                        // Recogniser can't do the extra language (common for bn + en on older phones):
                        // in AUTO mode quietly retry with Bangla only.
                        if (allowFallback && mode == VoiceLanguage.AUTO &&
                            (error == ERROR_LANGUAGE_NOT_SUPPORTED || error == ERROR_LANGUAGE_UNAVAILABLE)
                        ) {
                            mainHandler.post {
                                startInternal(VoiceLanguage.BANGLA, allowFallback = false, onResult, onError, onListeningStateChange)
                            }
                            return
                        }
                        onError(errorMessage(error, english))
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        onListeningStateChange(false)
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val best = matches?.firstOrNull { it.isNotBlank() }
                        if (best != null) onResult(best)
                        else onError(errorMessage(SpeechRecognizer.ERROR_NO_MATCH, english))
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            speechRecognizer?.startListening(buildIntent(mode))
        } catch (e: Exception) {
            isListening = false
            onListeningStateChange(false)
            onError(
                if (english) "Couldn't start voice input: ${e.localizedMessage}"
                else "ভয়েস শুরু করা যায়নি: ${e.localizedMessage}"
            )
        }
    }

    private fun buildIntent(mode: VoiceLanguage): Intent {
        val primary = if (mode == VoiceLanguage.ENGLISH) englishLocale else banglaLocale
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, primary)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, primary)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)

            if (mode == VoiceLanguage.AUTO) {
                val both = arrayListOf(banglaLocale, englishLocale)
                // Unofficial extra honoured by some versions of Google's recogniser; ignored elsewhere.
                putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", arrayOf(englishLocale))
                // Android 14+: official language detection and mid-sentence switching.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                    putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES, both)
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
                    putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES, both)
                }
            }
        }
    }

    private fun errorMessage(error: Int, english: Boolean): String = if (english) {
        when (error) {
            SpeechRecognizer.ERROR_NO_MATCH -> "Couldn't hear that clearly, please say it again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Time's up, please say it again."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "No network connection."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice input is busy, please try again."
            ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE ->
                "English voice input isn't available on this phone. Try Bangla or type instead."
            else -> "Voice input failed, please try again."
        }
    } else {
        when (error) {
            SpeechRecognizer.ERROR_NO_MATCH -> "কথা স্পষ্ট শোনা যায়নি, আবার বলুন।"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "সময় শেষ হয়ে গেছে, আবার বলুন।"
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "নেটওয়ার্ক সংযোগ নেই।"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোনের অনুমতি দরকার।"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ভয়েস ইনপুট ব্যস্ত, আবার চেষ্টা করুন।"
            ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE ->
                "এই ফোনে বাংলা ভয়েস ইনপুট পাওয়া যাচ্ছে না। English চেষ্টা করুন বা টাইপ করে লিখুন।"
            else -> "ভয়েস ইনপুটে সমস্যা হয়েছে, আবার চেষ্টা করুন।"
        }
    }

    override fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        speechRecognizer = null
        isListening = false
    }

    private companion object {
        // SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE (API 31);
        // literal values so this compiles and runs on any minSdk.
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13
    }
}
