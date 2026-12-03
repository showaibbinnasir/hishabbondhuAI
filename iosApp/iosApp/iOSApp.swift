import SwiftUI
import Shared

@main
struct iOSApp: App {
    init() {
        // Apple Speech (Bangla / English voice entry) is provided from Swift to the shared Kotlin code.
        IosNativeBridges.shared.speech = SpeechBridge()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
