import HorizonDesktop
import SwiftUI

/// Every page of the desktop gallery. The raw value is the page id, the web playground's section id where the page
/// mirrors one (`foundations-*`), and the screenshot file stem (`<id>-<theme>.png`).
public enum DesktopGalleryPage: String, CaseIterable, Identifiable, Sendable {
    case colors = "foundations-colors"
    case type = "foundations-type"
    case elevation = "foundations-elevation"
    case depth = "tokens-depth"

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .colors: return "Colours"
        case .type: return "Type"
        case .elevation: return "Elevation"
        case .depth: return "Depth"
        }
    }

    /// The sidebar group.
    public var section: String { "Tokens" }

    /// The page's content at its natural height (no scrolling): the app scrolls it, the screenshot tests render
    /// it whole.
    @MainActor @ViewBuilder public var view: some View {
        switch self {
        case .colors: ColorsPage()
        case .type: TypePage()
        case .elevation: ElevationPage()
        case .depth: DepthPage()
        }
    }

    /// The width pages are rendered at: the web playground's section viewport (1280).
    public static let shotWidth: CGFloat = 1280
}

/// The appearance the gallery shows: the system's, or pinned light or dark.
public enum DesktopGalleryAppearance: String, CaseIterable, Identifiable, Sendable {
    case system, light, dark

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .system: return "System"
        case .light: return "Light"
        case .dark: return "Dark"
        }
    }

    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

/// The gallery window: a sidebar of pages grouped by section, the selected page scrolling in the detail column, and
/// an appearance picker in the toolbar.
public struct DesktopGalleryRoot: View {
    @State private var selection: DesktopGalleryPage? = .colors
    @AppStorage("hz.gallery.appearance") private var appearance: DesktopGalleryAppearance = .system

    public init() {}

    public var body: some View {
        NavigationSplitView {
            List(selection: $selection) {
                let sections = Dictionary(grouping: DesktopGalleryPage.allCases, by: \.section)
                ForEach(sections.keys.sorted(), id: \.self) { section in
                    Section(section) {
                        ForEach(sections[section] ?? []) { page in
                            Text(page.title).tag(page)
                        }
                    }
                }
            }
            .navigationSplitViewColumnWidth(min: 180, ideal: 220)
        } detail: {
            DesktopGalleryDetail(page: selection ?? .colors)
        }
        .toolbar {
            ToolbarItem {
                Picker("Appearance", selection: $appearance) {
                    ForEach(DesktopGalleryAppearance.allCases) { Text($0.title).tag($0) }
                }
                .pickerStyle(.segmented)
            }
        }
        .preferredColorScheme(appearance.colorScheme)
    }
}

private struct DesktopGalleryDetail: View {
    let page: DesktopGalleryPage
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let theme = HzDesktopTheme.of(scheme)
        ScrollView {
            page.view
        }
        .background(theme.colors.canvas)
        .navigationTitle(page.title)
        .hzDesktopTheme(theme)
    }
}
