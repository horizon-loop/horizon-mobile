#if os(iOS)
import SwiftUI
import UIKit

extension View {
    /// For screens on a `NavigationStack` that draw their own `HzNavBar`: hides the system bar and keeps the
    /// interactive swipe-back gesture (UIKit disables it once the bar is hidden). Apply it to the root screen too.
    public func hzNavigationChrome() -> some View {
        toolbar(.hidden, for: .navigationBar)
            .background(HzSwipeBackEnabler().frame(width: 0, height: 0))
    }
}

private struct HzSwipeBackEnabler: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> Controller { Controller() }
    func updateUIViewController(_ controller: Controller, context: Context) {}

    final class Controller: UIViewController {
        override func viewDidAppear(_ animated: Bool) {
            super.viewDidAppear(animated)
            let ancestors = sequence(first: self as UIViewController, next: { $0.parent })
            let nav = ancestors.lazy.compactMap { $0 as? UINavigationController }.first
                ?? view.window?.rootViewController.flatMap(Self.firstNavigationController)
            guard let nav, let gesture = nav.interactivePopGestureRecognizer else { return }
            Self.install(on: nav, gesture: gesture)
            // SwiftUI reconfigures the bar (and the gesture) after the push settles; claim it again afterwards.
            DispatchQueue.main.async { Self.install(on: nav, gesture: gesture) }
        }

        private static func install(on nav: UINavigationController, gesture: UIGestureRecognizer) {
            HzSwipeBackDelegate.shared.navigationController = nav
            gesture.delegate = HzSwipeBackDelegate.shared
            gesture.isEnabled = true
        }

        private static func firstNavigationController(in controller: UIViewController) -> UINavigationController? {
            if let nav = controller as? UINavigationController { return nav }
            for child in controller.children {
                if let nav = firstNavigationController(in: child) { return nav }
            }
            return nil
        }
    }
}

/// Lets the edge-swipe pop whenever there is something to pop, bar or no bar.
private final class HzSwipeBackDelegate: NSObject, UIGestureRecognizerDelegate {
    @MainActor static let shared = HzSwipeBackDelegate()
    weak var navigationController: UINavigationController?

    func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        (navigationController?.viewControllers.count ?? 0) > 1
    }
}
#endif
