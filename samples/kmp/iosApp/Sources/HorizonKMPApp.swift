import Shared
import SwiftUI

/// Hosts the shared Compose UI (`App()` in :shared's commonMain) full screen; Compose handles the safe areas.
@main
struct HorizonKMPApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView().ignoresSafeArea()
        }
    }
}

private struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
