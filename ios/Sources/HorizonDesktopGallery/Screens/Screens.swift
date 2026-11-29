#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// The three reference screens (playground screens-ade, screens-agent-dashboard, screens-settings) at 1440 x 900,
// built from the library components only. Each screen lives in its own file.

extension DesktopStories {
    @MainActor static var screenStories: [DesktopStory] {
        ideScreenStories + dashboardScreenStories + settingsScreenStories
    }
}
#endif
