import HorizonDesktop
import HorizonDesktopGallery
import SwiftUI

@main
struct GalleryMacApp: App {
    init() {
        HzDesktopFonts.register()
        HzDesktopFonts.useWebFontSmoothing()
    }

    var body: some Scene {
        WindowGroup("Horizon Desktop Gallery") {
            // Full-size content under a hidden title bar: the gallery draws its own HzTitleBar and
            // `hzWindowChrome()` (in DesktopGalleryRoot) moves the native traffic lights into it.
            DesktopGalleryRoot()
                .frame(minWidth: 960, minHeight: 600)
        }
        .windowStyle(.hiddenTitleBar)
        .defaultSize(width: 1500, height: 940)
    }
}
