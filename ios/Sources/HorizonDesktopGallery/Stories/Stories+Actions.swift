#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// Buttons, keys, toolbars, split buttons, groups, toggles and the segmented control: the playground's Actions
// sections (`playground/src/sections/actions.tsx`) and the tactile layer of Foundations · Layout.

private let variants = HzButtonVariant.allCases
private func label(_ v: HzButtonVariant) -> String {
    switch v {
    case .primary: return "Run tests"
    case .accent: return "Accept"
    case .secondary: return "Cancel"
    case .soft: return "Skip"
    case .ghost: return "Search"
    case .danger: return "Delete"
    case .ai: return "Ask Apollo"
    }
}

private enum ButtonStateSample: String, CaseIterable {
    case `default`, hover, pressed, focused, disabled, loading

    var state: HzControlState? {
        switch self {
        case .hover: return .hover
        case .pressed: return .pressed
        case .focused: return .focused
        default: return nil
        }
    }
}

extension DesktopStories {
    @MainActor static var actionStories: [DesktopStory] {
        [
            DesktopStory("button-variants", section: "actions-button", width: 1216, height: 100) {
                SpecimenFrame("Variants") { VariantRow() }
            },
            DesktopStory("button-sizes", section: "actions-button", width: 392, height: 660) {
                SpecimenFrame("Sizes (sm, md, lg)") {
                    VStack(alignment: .leading, spacing: T.Space.s12) {
                        ForEach(variants, id: \.self) { v in
                            Inline(T.Space.s12) {
                                ForEach(HzControlSize.allCases, id: \.self) { size in
                                    HzButton(label(v), variant: v, size: size)
                                }
                            }
                        }
                    }
                }
            },
            DesktopStory("button-states", section: "actions-button", width: 392, height: 660) {
                SpecimenFrame("States (default, hover, pressed, focused, disabled, loading)") {
                    VStack(alignment: .leading, spacing: T.Space.s12) {
                        ForEach(variants, id: \.self) { v in
                            Inline(T.Space.s12) {
                                ForEach(ButtonStateSample.allCases, id: \.self) { s in
                                    HzButton(s == .loading ? "Deploying" : s.rawValue, variant: v, state: s.state,
                                             isLoading: s == .loading)
                                        .disabled(s == .disabled)
                                }
                            }
                        }
                    }
                }
            },
            DesktopStory("button-leading-trailing", section: "actions-button", width: 392, height: 660) {
                SpecimenFrame("Leading and trailing") {
                    Inline(T.Space.s12) {
                        HzButton("Run", variant: .primary, leading: .play)
                        HzButton("New file", variant: .secondary, leading: .plus)
                        HzButton("Search", variant: .ghost, action: {}, leading: { EmptyView() },
                                 trailing: { HzKbd(["⌘", "K"]) })
                        HzButton("Continue", variant: .accent, trailing: .arrowRight)
                        HzButton("Full width", variant: .secondary, fullWidth: true)
                            .frame(width: 352)
                    }
                }
            },
            DesktopStory("icon-button", section: "actions-button", width: 392, height: 148) {
                SpecimenFrame("IconButton") {
                    VStack(alignment: .leading, spacing: T.Space.s12) {
                        Inline(T.Space.s12) {
                            HzIconButton(.settings, label: "Settings")
                            HzIconButton(.filter, label: "Filter", isSelected: true)
                            HzIconButton(.play, label: "Run", variant: .secondary)
                            HzIconButton(.filter, label: "Filter", variant: .secondary, isSelected: true)
                            HzIconButton(.sparkles, label: "Ask Apollo", variant: .ai)
                            HzIconButton(.settings, label: "Loading", isLoading: true)
                        }
                        Inline(T.Space.s12) {
                            HzIconButton(.settings, label: "Settings", size: .sm)
                            HzIconButton(.settings, label: "Settings", variant: .secondary, size: .md)
                            HzIconButton(.settings, label: "Settings", variant: .secondary, size: .lg)
                            HzIconButton(.settings, label: "Hover", variant: .secondary, state: .hover)
                            HzIconButton(.settings, label: "Pressed", variant: .secondary, state: .pressed)
                            HzIconButton(.settings, label: "Focused", state: .focused)
                            HzIconButton(.settings, label: "Disabled").disabled(true)
                        }
                    }
                }
            },
            DesktopStory("toolbar", section: "actions-toolbar", width: 1216, height: 256) {
                SpecimenFrame("Tactile toolbar") {
                    VStack(alignment: .leading, spacing: T.Space.s16) {
                        CanvasToolbar()
                        RunControls()
                        CompactToolbar()
                    }
                }
            },
            DesktopStory("key", section: "actions-toolbar", width: 210, height: 72) {
                CropFrame { RunControls() }
            },
            DesktopStory("key-states", section: "actions-toolbar", width: 405, height: 58) {
                CropFrame { CompactToolbar() }
            },
            DesktopStory("well", section: "actions-toolbar", width: 176, height: 46) {
                // The compact toolbar's search well + 8: the toolbar's tray shows around it. The well sits 6 in
                // from the tray and 160 from its end (389 wide).
                CropFrame(pad: 0) { CompactToolbar().offset(x: 8 - (389 - 6 - 160), y: 8 - 6) }
            },
            DesktopStory("tray-groove", section: "foundations-layout", width: 1216, height: 217) {
                SpecimenFrame("Tray, Groove and Kbd (tactile layer)") { TrayGrooveSpecimen() }
            },
            DesktopStory("split-button", section: "actions-split", width: 654, height: 98) {
                CropFrame { SplitButtonRows() }
            },
            DesktopStory("button-group", section: "actions-split", width: 351, height: 46) {
                CropFrame {
                    HStack(spacing: T.Space.s16) {
                        HzButtonGroup(attached: true) {
                            HzButton("Day")
                            HzButton("Week")
                            HzButton("Month")
                        }
                        HzButtonGroup {
                            HzButton("Cancel", variant: .ghost)
                            HzButton("Save", variant: .primary)
                        }
                    }
                }
            },
            DesktopStory("toggle-button", section: "actions-split", width: 194, height: 46) {
                // The web row puts the first toggle at x 402.34 (after the two groups' fractional label widths);
                // the crop starts on the whole pixel 8 before it, so the toggle sits 0.34 right of the pad.
                CropFrame { ToggleRow().offset(x: 0.34) }
            },
            DesktopStory("segmented-control", section: "actions-segmented", width: 1216, height: 190) {
                SpecimenFrame("SegmentedControl (sm, md, lg, icons, disabled)") { SegmentedRow() }
            },
        ]
    }
}

/// The playground's `VariantRow`: every variant at md, the AI one with a sparkles icon.
struct VariantRow: View {
    var body: some View {
        Inline(T.Space.s12) {
            ForEach(variants, id: \.self) { v in
                HzButton(label(v), variant: v, leading: v == .ai ? .sparkles : nil)
            }
        }
    }
}

/// The playground's default `Toolbar` (canvas tools).
struct CanvasToolbar: View {
    @State private var note = true

    var body: some View {
        HzToolbar("Canvas tools") {
            HzKey(.pointer, label: "Select")
            HzKey(.type, label: "Text")
            HzKey(.stickyNote, label: "Note", isOn: $note, live: .live)
            HzKey(.image, label: "Image")
            HzKey(.link, label: "Link")
            HzKey(.penLine, label: "Draw")
            HzToolbarSeparator()
            HzKey(.grid, label: "Grid")
            HzKey(.layout, label: "Layout")
            HzToolbarSeparator()
            HzToolbarSearch(shortcut: ["⌘", "K"])
            HzToolbarSeparator()
            HzKey(.zoomOut, label: "Zoom out")
            HzKey(.scan, label: "Fit")
            HzKey(.zoomIn, label: "Zoom in")
        }
    }
}

/// The playground's `AiTray`: run controls, keys 6 apart, Ask Apollo toggled on with the AI live dot.
struct RunControls: View {
    @State private var ask = true

    var body: some View {
        HzToolbar("Run controls", spacing: T.Space.s6) {
            HzKey(.sparkles, label: "Ask Apollo", isOn: $ask, live: .ai, tone: .ai)
            HzKey(.play, label: "Run")
            HzKey(.debug, label: "Debug")
            HzKey(.stop, label: "Stop", tone: .danger)
        }
    }
}

/// The playground's compact toolbar: every key state.
struct CompactToolbar: View {
    var body: some View {
        HzToolbar("Compact", size: .sm) {
            HzKey(.pointer, label: "Select")
            HzKey(.type, label: "Text", shape: .round)
            HzToolbarSeparator()
            HzKey(.zoomIn, label: "Zoom in", state: .hover)
            HzKey(.zoomOut, label: "Zoom out", state: .pressed)
            HzKey(.scan, label: "Focused", state: .focused)
            HzKey(.grid, label: "Disabled").disabled(true)
            HzToolbarSearch(shortcut: ["⌘", "K"], width: 160)
        }
    }
}

/// Foundations · Layout: a tray of raised square keys with grooves and a keycap shortcut, a pill tray, shortcuts,
/// a horizontal groove (`playground/src/sections/foundations.tsx`).
struct TrayGrooveSpecimen: View {
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s24) {
            HzTray {
                HzKey(.panelLeft, label: "Toggle sidebar")
                HzKey(.search, label: "Search")
                HzGroove()
                HzKey(.play, label: "Run")
                HzKey(.build, label: "Build", isOn: .constant(true))
                HzGroove()
                HzKbd(["⌘", "K"], size: .md)
            }
            Inline(T.Space.s12) {
                HzTray(padding: .sm, radius: .full) {
                    blankKey
                    HzGroove()
                    blankKey
                }
                HzKbd(["⌘", "K"])
                HzKbd(["⇧", "⌘", "P"])
                HzKbd(["Ctrl", "Alt", "L"], size: .md)
            }
            HzGroove(.horizontal)
        }
    }

    /// `hz-key rounded-full size-hz-key-sm`: a bare round keycap.
    private var blankKey: some View {
        Color.clear.frame(width: T.Size.keySm, height: T.Size.keySm).hzKeycap(in: Circle())
    }
}

/// The playground's toggle buttons: off and on.
struct ToggleRow: View {
    @State private var wrap = false
    @State private var matchCase = true

    var body: some View {
        HStack(spacing: T.Space.s16) {
            HzToggleButton("Wrap", isOn: $wrap)
            HzToggleButton("Match case", isOn: $matchCase)
        }
    }
}

private let segmentOptions = [HzSegmentedOption("code", label: "Code"), HzSegmentedOption("split", label: "Split"),
                              HzSegmentedOption("preview", label: "Preview")]
private let segmentIconOptions = [HzSegmentedOption("code", label: "Code", icon: .fileCode),
                                  HzSegmentedOption("split", label: "Split", icon: .panelRight),
                                  HzSegmentedOption("preview", label: "Preview", icon: .image)]

/// The playground's `SegmentedRow`: sizes, icons, disabled, static states.
struct SegmentedRow: View {
    @State private var view = "split"
    @State private var small = "code"
    @State private var large = "preview"
    @State private var icons = "code"
    @State private var disabled = "code"
    @State private var hover = "code"
    @State private var pressed = "code"
    @State private var focused = "code"

    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s12) {
            Inline(T.Space.s16) {
                HzSegmentedControl(segmentOptions, selection: $view, label: "View")
                HzSegmentedControl(segmentOptions, selection: $small, size: .sm, label: "View small")
                HzSegmentedControl(segmentOptions, selection: $large, size: .lg, label: "View large")
            }
            Inline(T.Space.s16) {
                HzSegmentedControl(segmentIconOptions, selection: $icons, label: "With icons")
                HzSegmentedControl(segmentOptions, selection: $disabled, label: "Disabled").disabled(true)
            }
            Inline(T.Space.s16) {
                HzSegmentedControl(segmentOptions, selection: $hover, state: .hover, label: "Hover")
                HzSegmentedControl(segmentOptions, selection: $pressed, state: .pressed, label: "Pressed")
                HzSegmentedControl(segmentOptions, selection: $focused, state: .focused, label: "Focused")
            }
        }
    }
}

/// The web SplitButton's demo menu.
let splitMenu: [HzMenuItem] = [
    .item("run", "Run tests", shortcut: "⌘R"),
    .item("watch", "Run in watch mode"),
    .item("debug", "Debug", shortcut: "⌘⇧D"),
    .item("profile", "Profile build"),
]

/// The playground's first two SplitRow lines: variants, sizes, disabled, static hover and pressed.
struct SplitButtonRows: View {
    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s16) {
            Inline(T.Space.s12) {
                HzSplitButton("Run tests", menu: splitMenu)
                HzSplitButton("Run tests", variant: .secondary, menu: splitMenu)
                HzSplitButton("Run tests", size: .sm, menu: splitMenu)
                HzSplitButton("Run tests", variant: .secondary, size: .lg, menu: splitMenu)
                HzSplitButton("Run tests", menu: splitMenu).disabled(true)
            }
            Inline(T.Space.s12) {
                HzSplitButton("Run tests", state: .hover, menu: splitMenu)
                HzSplitButton("Run tests", variant: .secondary, state: .pressed, menu: splitMenu)
            }
        }
    }
}
#endif
