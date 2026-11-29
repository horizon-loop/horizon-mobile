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
            DesktopGalleryRoot()
                .frame(minWidth: 960, minHeight: 600)
        }
        .defaultSize(width: 1500, height: 940)
    }
}
