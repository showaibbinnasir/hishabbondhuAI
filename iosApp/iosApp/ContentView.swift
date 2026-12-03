import SwiftUI
import UIKit
import Shared

/// Hosts the shared Compose UI (the same screens as the Android app).
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        // Compose draws edge to edge and applies the safe-area insets itself
        // (statusBarsPadding / navigationBarsPadding in the shared UI).
        ComposeView()
            .ignoresSafeArea(.all)
    }
}
