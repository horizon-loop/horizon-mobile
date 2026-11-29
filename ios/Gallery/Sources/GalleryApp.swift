import HorizonMobile
import HorizonMobileGallery
import SwiftUI

@main
struct GalleryApp: App {
    init() { HzFonts.register() }

    var body: some Scene {
        WindowGroup {
            HorizonGalleryRoot()
        }
    }
}
