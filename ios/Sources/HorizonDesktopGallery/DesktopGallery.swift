import HorizonDesktop
import SwiftUI

/// Every page of the desktop gallery. The raw value is the page id; for token pages, the web playground's section id
/// where the page mirrors one (`foundations-*`) and the screenshot file stem (`<id>-<theme>.png`). Component pages
/// (`components-*`) show the reference stories of their playground sections at the crop size, live and interactive.
public enum DesktopGalleryPage: String, CaseIterable, Identifiable, Sendable {
    case colors = "foundations-colors"
    case type = "foundations-type"
    case elevation = "foundations-elevation"
    case depth = "tokens-depth"
    case surfaces = "components-surfaces"
    case tactile = "components-tactile"
    case buttons = "components-buttons"
    case split = "components-split"
    case segmented = "components-segmented"
    case toolbar = "components-toolbar"
    case textField = "components-text-field"
    case select = "components-select"
    case choice = "components-choice"
    case slider = "components-slider"
    case menus = "components-menus"
    case popover = "components-popover"
    case tooltip = "components-tooltip"
    case dialog = "components-dialog"
    case tabs = "components-tabs"
    case sidebar = "components-sidebar"
    case tree = "components-tree"

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .colors: return "Colours"
        case .type: return "Type"
        case .elevation: return "Elevation"
        case .depth: return "Depth"
        case .surfaces: return "Surface and Card"
        case .tactile: return "Tray, Groove, Well"
        case .buttons: return "Button, IconButton"
        case .split: return "SplitButton, ButtonGroup, ToggleButton"
        case .segmented: return "SegmentedControl"
        case .toolbar: return "Toolbar and Key"
        case .textField: return "TextField"
        case .select: return "Select"
        case .choice: return "Checkbox, Switch"
        case .slider: return "Slider"
        case .menus: return "DropdownMenu, ContextMenu"
        case .popover: return "Popover"
        case .tooltip: return "Tooltip"
        case .dialog: return "Dialog"
        case .tabs: return "Tabs"
        case .sidebar: return "Sidebar"
        case .tree: return "Tree"
        }
    }

    /// The playground sections whose stories a component page shows (empty for token pages).
    public var storySections: [String] {
        switch self {
        case .colors, .type, .elevation, .depth: return []
        case .surfaces: return ["foundations-elevation", "data-cards"]
        case .tactile: return ["foundations-layout"]
        case .buttons: return ["actions-button"]
        case .split: return ["actions-split"]
        case .segmented: return ["actions-segmented"]
        case .toolbar: return ["actions-toolbar"]
        case .textField: return ["inputs-text"]
        case .select: return ["inputs-select"]
        case .choice: return ["inputs-choice"]
        case .slider: return ["inputs-advanced"]
        case .menus: return ["overlays-menus"]
        case .popover: return ["overlays-popover"]
        case .tooltip: return ["data-tooltip"]
        case .dialog: return ["overlays-dialog"]
        case .tabs: return ["nav-tabs"]
        case .sidebar: return ["nav-sidebar"]
        case .tree: return ["data-tree"]
        }
    }

    /// The sidebar group.
    public var section: String { storySections.isEmpty ? "Tokens" : "Components" }

    /// The page's content at its natural height (no scrolling): the app scrolls it, the screenshot tests render
    /// it whole.
    @MainActor @ViewBuilder public var view: some View {
        switch self {
        case .colors: ColorsPage()
        case .type: TypePage()
        case .elevation: ElevationPage()
        case .depth: DepthPage()
        default: StoryPage(title: title, sections: storySections)
        }
    }

    /// The width pages are rendered at: the web playground's section viewport (1280).
    public static let shotWidth: CGFloat = 1280
}

/// A component page: each story of its sections under its id, at the reference crop size, in the page's theme.
struct StoryPage: View {
    let title: String
    let sections: [String]
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s24) {
            Text(title)
                .hzFont(HzDesktopTextStyle(T.Typography.xl, weight: T.Typography.Weight.semibold))
                .foregroundStyle(theme.colors.fg)
            ForEach(sections.flatMap { DesktopStories.section($0) }) { story in
                VStack(alignment: .leading, spacing: T.Space.s8) {
                    Text(story.id).hzFont(HzDesktopTextStyle(T.Typography.xs, family: .mono))
                        .foregroundStyle(theme.colors.fgSubtle)
                    story.view(theme, clipped: false)
                }
            }
        }
        .padding(T.Space.s32)
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .background(theme.colors.canvas)
    }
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
        .hzOverlayHost()
        .background(theme.colors.canvas)
        .navigationTitle(page.title)
        .hzDesktopTheme(theme)
    }
}
