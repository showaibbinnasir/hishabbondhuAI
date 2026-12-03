import Foundation
import Speech
import AVFoundation
import Shared

/// Apple Speech recogniser exposed to the shared Kotlin code (see NativeSpeechRecognizer in iosMain).
///
/// Behaves like Android's recogniser: listens until the speaker pauses, then returns one final text.
/// If the iPhone has no Bangla speech model, `supportedLocale(languageCode: "bn")` returns nil and
/// the app asks the user to type instead.
final class SpeechBridge: NSObject, NativeSpeechRecognizer {

    private let audioEngine = AVAudioEngine()
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?
    private var recognizer: SFSpeechRecognizer?

    private var silenceTimer: Timer?
    private var maxTimer: Timer?
    private var latestText = ""
    private var active = false
    private var resultHandler: ((String) -> Void)?
    private var errorHandler: ((String) -> Void)?

    /// Silence after speech that ends the utterance (Android's recogniser behaves similarly).
    private let silenceSeconds: TimeInterval = 1.6
    /// Hard limit for one utterance.
    private let maxSeconds: TimeInterval = 20

    // MARK: - NativeSpeechRecognizer

    func supportedLocale(languageCode: String) -> String? {
        let ids = SFSpeechRecognizer.supportedLocales().map {
            $0.identifier.replacingOccurrences(of: "_", with: "-")
        }
        let preferred = languageCode == "bn"
            ? ["bn-BD", "bn-IN", "bn"]
            : ["en-US", "en-IN", "en-GB", "en"]
        for candidate in preferred where ids.contains(candidate) {
            return candidate
        }
        return ids.first { $0 == languageCode || $0.hasPrefix(languageCode + "-") }
    }

    func hasPermission() -> Bool {
        SFSpeechRecognizer.authorizationStatus() == .authorized &&
            AVAudioSession.sharedInstance().recordPermission == .granted
    }

    func requestPermission(callback: @escaping (KotlinBoolean) -> Void) {
        SFSpeechRecognizer.requestAuthorization { status in
            AVAudioSession.sharedInstance().requestRecordPermission { micGranted in
                DispatchQueue.main.async {
                    callback(KotlinBoolean(bool: status == .authorized && micGranted))
                }
            }
        }
    }

    func start(
        localeId: String,
        onStarted: @escaping () -> Void,
        onResult: @escaping (String) -> Void,
        onError: @escaping (String) -> Void
    ) -> Bool {
        stop()

        guard hasPermission() else {
            onError("permission")
            return false
        }
        guard let recognizer = SFSpeechRecognizer(locale: Locale(identifier: localeId)), recognizer.isAvailable else {
            onError("unavailable")
            return false
        }

        let session = AVAudioSession.sharedInstance()
        do {
            try session.setCategory(.record, mode: .measurement, options: .duckOthers)
            try session.setActive(true, options: .notifyOthersOnDeactivation)
        } catch {
            onError("audio")
            return false
        }

        let request = SFSpeechAudioBufferRecognitionRequest()
        request.shouldReportPartialResults = true

        let input = audioEngine.inputNode
        let format = input.outputFormat(forBus: 0)
        input.removeTap(onBus: 0)
        input.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in
            request.append(buffer)
        }
        audioEngine.prepare()
        do {
            try audioEngine.start()
        } catch {
            input.removeTap(onBus: 0)
            onError("audio")
            return false
        }

        self.recognizer = recognizer
        self.request = request
        self.latestText = ""
        self.resultHandler = onResult
        self.errorHandler = onError
        self.active = true

        task = recognizer.recognitionTask(with: request) { [weak self] result, error in
            DispatchQueue.main.async {
                guard let self = self, self.active else { return }
                if let result = result {
                    self.latestText = result.bestTranscription.formattedString
                    if result.isFinal {
                        self.finish()
                        return
                    }
                    self.restartSilenceTimer()
                } else if error != nil {
                    self.finish()
                }
            }
        }

        maxTimer = Timer.scheduledTimer(withTimeInterval: maxSeconds, repeats: false) { [weak self] _ in
            self?.finish()
        }
        onStarted()
        return true
    }

    func stop() {
        active = false
        resultHandler = nil
        errorHandler = nil
        tearDown()
    }

    // MARK: - Internals

    private func restartSilenceTimer() {
        silenceTimer?.invalidate()
        silenceTimer = Timer.scheduledTimer(withTimeInterval: silenceSeconds, repeats: false) { [weak self] _ in
            self?.finish()
        }
    }

    /// Delivers exactly one callback, then releases the microphone.
    private func finish() {
        guard active else { return }
        active = false
        let text = latestText.trimmingCharacters(in: .whitespacesAndNewlines)
        let onResult = resultHandler
        let onError = errorHandler
        resultHandler = nil
        errorHandler = nil
        tearDown()
        if text.isEmpty {
            onError?("no_match")
        } else {
            onResult?(text)
        }
    }

    private func tearDown() {
        silenceTimer?.invalidate()
        silenceTimer = nil
        maxTimer?.invalidate()
        maxTimer = nil
        if audioEngine.isRunning {
            audioEngine.stop()
        }
        audioEngine.inputNode.removeTap(onBus: 0)
        request?.endAudio()
        task?.cancel()
        task = nil
        request = nil
        recognizer = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}
