#if os(iOS)
import HorizonMobile
import SwiftUI

/// The four-tab shell: the current tab's screen under the floating tab bar.
struct GalleryTabs: View {
    @Binding var tab: Int
    @Binding var appearance: Int
    var inboxBadge: String?
    var runsSwiped = false
    var runsToast = false

    var body: some View {
        ZStack {
            switch GalleryTab(rawValue: tab) ?? .agents {
            case .agents: AgentsScreen()
            case .runs: RunsScreen(swiped: runsSwiped, toast: runsToast)
            case .inbox: InboxScreen()
            case .settings: SettingsScreen(appearance: $appearance)
            }
        }
        .overlay(alignment: .bottom) {
            HzTabBar(GalleryTab.items(inboxBadge: inboxBadge), selection: $tab)
                .padding(.horizontal, HzTokens.Size.tabBarInset)
                .padding(.bottom, 4)
        }
    }
}

/// The Gallery app's root: a navigation stack over the tabs (Session, Review and Components push; Approve is a
/// sheet over Session), following the Settings appearance choice.
public struct HorizonGalleryRoot: View {
    @State private var path: [GalleryRoute] = []
    @State private var tab = 0
    @State private var appearance = 2  // Light, Dark, System

    public init() {}

    public var body: some View {
        NavigationStack(path: $path) {
            GalleryTabs(tab: $tab, appearance: $appearance, inboxBadge: "2")
                .hzNavigationChrome()
                .navigationDestination(for: GalleryRoute.self) { route in
                    Group {
                        switch route {
                        case .session(let approve): SessionScreen(approve: approve)
                        case .review: ReviewScreen()
                        case .components: ComponentsScreen()
                        case .agentComponents: AgentComponentsScreen()
                        }
                    }
                    .hzNavigationChrome()
                }
        }
        .environment(\.galleryActions, GalleryActions(push: { path.append($0) }))
        .hzAutomaticTheme()
        .preferredColorScheme(appearance == 0 ? .light : appearance == 1 ? .dark : nil)
    }
}

/// The reference screens in their reference state, for screenshot tests.
public enum GalleryShot: String, CaseIterable, Sendable {
    case agents, runs, settings, session, review, approve, components

    /// Points: phone screens are 390×844 (safe areas 47 top, 34 bottom); the components page is 390×1760.
    public var size: CGSize { self == .components ? CGSize(width: 390, height: 1760) : CGSize(width: 390, height: 844) }

    public var safeArea: EdgeInsets {
        self == .components ? EdgeInsets() : EdgeInsets(top: 47, leading: 0, bottom: 34, trailing: 0)
    }

    @MainActor @ViewBuilder public var view: some View {
        switch self {
        case .agents: GalleryTabs(tab: .constant(0), appearance: .constant(2), inboxBadge: "2")
        case .runs: GalleryTabs(tab: .constant(1), appearance: .constant(2), inboxBadge: "3", runsSwiped: true,
                                runsToast: true)
        case .settings: GalleryTabs(tab: .constant(3), appearance: .constant(2), inboxBadge: "3")
        case .session: SessionScreen()
        case .review: ReviewScreen()
        case .approve: ApproveComposition()
        case .components: ComponentsPage()
        }
    }
}
#endif
