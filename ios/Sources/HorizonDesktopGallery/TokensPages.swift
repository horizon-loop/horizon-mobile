import HorizonCore
import HorizonDesktop
import SwiftUI

// The token pages mirror the web playground's Foundations sections (`playground/src/sections/foundations.tsx`):
// colours, type and elevation, plus the tactile depth recipes on their sample surfaces.

// MARK: Colours

private let colorGroups: [(String, (String) -> Bool)] = [
    ("Surfaces", { ["canvas", "panel", "surface", "raised", "overlay", "dialog", "inset", "field", "ink", "on-ink",
                    "scrim", "tooltip"].contains($0) }),
    ("Text", { $0.hasPrefix("fg") || $0 == "tooltip-fg" || $0 == "selection-text" }),
    ("Lines and states", { $0.hasPrefix("line") || ["hover", "hover-2", "pressed", "selected", "selected-inactive",
                                                     "focus-ring", "caret-row", "live", "well"].contains($0) }),
    ("Tactile", { $0.hasPrefix("key") || $0.hasPrefix("tray") }),
    ("Accent and status", { name in ["accent", "success", "warning", "danger", "info"].contains { name.hasPrefix($0) } }),
    ("Categorical", { $0.hasPrefix("cat-") }),
    ("Syntax", { $0.hasPrefix("syn-") }),
    ("AI", { $0.hasPrefix("ai-") }),
    ("Version control", { $0.hasPrefix("vcs-") }),
]

struct ColorsPage: View {
    @Environment(\.hzDesktopTheme) private var theme

    private var groups: [(title: String, colors: [(String, Color)])] {
        var used = Set<String>()
        var groups: [(title: String, colors: [(String, Color)])] = colorGroups.map { title, test in
            let colors = theme.colors.all.filter { !used.contains($0.0) && test($0.0) }
            used.formUnion(colors.map(\.0))
            return (title, colors)
        }
        let rest = theme.colors.all.filter { !used.contains($0.0) }
        if !rest.isEmpty { groups.append(("Other", rest)) }
        return groups
    }

    var body: some View {
        GallerySectionPage("Colours") {
            ForEach(groups, id: \.title) { group in
                Specimen("\(group.title) (\(group.colors.count))") {
                    GalleryGrid(minColumn: 104, spacing: T.Space.s12) {
                        ForEach(group.colors, id: \.0) { name, color in
                            Captioned(name) { swatch(.color(color), radius: T.Radius.field) }
                        }
                    }
                }
                .galleryWide()
            }
            Specimen("AI gradient (AI surfaces only)") {
                Captioned("ai-1, ai-2, ai-3") {
                    RoundedRectangle(cornerRadius: T.Radius.card).fill(.clear).frame(height: 48)
                        .hzBoxShadow(theme.shadows.aiGlow, fill: .gradient(theme.aiGradient),
                                     in: RoundedRectangle(cornerRadius: T.Radius.card))
                }
            }
            .galleryWide()
        }
    }

    private func swatch(_ fill: HzFill, radius: CGFloat) -> some View {
        Color.clear.frame(height: 44)
            .hzBoxShadow([HzShadowLayer(x: 0, y: 0, blur: 0, spread: 1, color: theme.colors.line, inset: true)],
                         fill: fill, in: RoundedRectangle(cornerRadius: radius))
    }
}

extension HzDesktopTheme {
    /// The web's `bg-hz-ai`: `linear-gradient(110deg, ai-1, ai-2 55%, ai-3)`.
    var aiGradient: HzGradient {
        HzGradient(angle: 110, stops: [.init(colors.ai1, 0), .init(colors.ai2, 0.55), .init(colors.ai3, 1)])
    }
}

// MARK: Type

private let typeRows: [(step: String, text: HzTextStep, weight: Int)] = [
    ("2xl", T.Typography.xxl, T.Typography.Weight.semibold),
    ("xl", T.Typography.xl, T.Typography.Weight.semibold),
    ("lg", T.Typography.lg, T.Typography.Weight.medium),
    ("md", T.Typography.md, T.Typography.Weight.regular),
    ("base", T.Typography.base, T.Typography.Weight.regular),
    ("sm", T.Typography.sm, T.Typography.Weight.regular),
    ("xs", T.Typography.xs, T.Typography.Weight.regular),
]

struct TypePage: View {
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        GallerySectionPage("Type") {
            Specimen("Sans scale (Inter)") {
                VStack(alignment: .leading, spacing: T.Space.s12) {
                    ForEach(typeRows, id: \.step) { row in
                        HStack(alignment: .firstTextBaseline, spacing: T.Space.s16) {
                            Text("\(row.step) · \(fmt(row.text.size)) / \(fmt(row.text.lineHeight))")
                                .hzFont(HzDesktopTextStyle(T.Typography.xs, family: .mono))
                                .foregroundStyle(theme.colors.fgSubtle)
                                .frame(width: 112, alignment: .leading)
                            Text("Refactor the session service to stream tokens")
                                .hzFont(HzDesktopTextStyle(row.text, weight: row.weight))
                                .foregroundStyle(theme.colors.fg)
                                .lineLimit(1)
                        }
                    }
                }
            }
            .galleryWide()
            Specimen("Mono (JetBrains Mono)") {
                VStack(alignment: .leading, spacing: T.Space.s8) {
                    Text("val plan = apollo.plan(task)").hzFont(HzDesktopTextStyle.base.family(.mono))
                        .foregroundStyle(theme.colors.fg)
                    Text("./build test --only SessionTest").hzFont(HzDesktopTextStyle.sm.family(.mono))
                        .foregroundStyle(theme.colors.fgMuted)
                    Text("0123456789 { } [ ] => != ->").hzFont(HzDesktopTextStyle(T.Typography.xs, family: .mono))
                        .foregroundStyle(theme.colors.fgSubtle)
                }
            }
            Specimen("Weights and tones") {
                VStack(alignment: .leading, spacing: T.Space.s8) {
                    Text("Regular foreground").hzFont(.md).foregroundStyle(theme.colors.fg)
                    Text("Medium foreground").hzFont(.md.weighted(T.Typography.Weight.medium))
                        .foregroundStyle(theme.colors.fg)
                    Text("Semibold foreground").hzFont(.md.weighted(T.Typography.Weight.semibold))
                        .foregroundStyle(theme.colors.fg)
                    Text("Muted foreground").hzFont(.md).foregroundStyle(theme.colors.fgMuted)
                    Text("Subtle foreground").hzFont(.md).foregroundStyle(theme.colors.fgSubtle)
                    Text("Disabled foreground").hzFont(.md).foregroundStyle(theme.colors.fgDisabled)
                }
            }
            Specimen("Caps label and tabular figures") {
                VStack(alignment: .leading, spacing: T.Space.s12) {
                    Text("Working tree · 3 changes").hzFont(.caps()).foregroundStyle(theme.colors.fgSubtle)
                    Text("1,204.50 / 88.10 / 7.00").hzFont(HzDesktopTextStyle.md.family(.mono))
                        .foregroundStyle(theme.colors.fg)
                }
            }
        }
    }

    private func fmt(_ v: CGFloat) -> String { String(Int(v)) }
}

// MARK: Elevation

struct ElevationPage: View {
    @Environment(\.hzDesktopTheme) private var theme

    private var levels: [(String, Color, [HzShadowLayer])] {
        [("0 flat", theme.colors.surface, []),
         ("1 card", theme.colors.surface, theme.shadows.elevation1),
         ("2 raised", theme.colors.raised, theme.shadows.elevation2),
         ("3 popover", theme.colors.overlay, theme.shadows.elevation3),
         ("4 dialog", theme.colors.dialog, theme.shadows.elevation4)]
    }

    var body: some View {
        GallerySectionPage("Elevation") {
            Specimen("Levels 0 to 4 on canvas") {
                GalleryGrid(minColumn: 160, spacing: 56) {
                    ForEach(levels, id: \.0) { label, fill, shadows in
                        Text(label).hzFont(.sm).foregroundStyle(theme.colors.fgMuted)
                            .padding(T.Space.s12)
                            .frame(maxWidth: .infinity, minHeight: 112, alignment: .bottomLeading)
                            .hzBoxShadow(shadows, fill: .color(fill),
                                         in: RoundedRectangle(cornerRadius: T.Radius.card))
                    }
                }
                .padding(T.Space.s48)
                .background(theme.colors.canvas, in: RoundedRectangle(cornerRadius: T.Radius.card))
            }
            .galleryWide()
            Specimen("Inset and hairlines") {
                VStack(alignment: .leading, spacing: T.Space.s16) {
                    Text("Inset field").hzFont(.sm).foregroundStyle(theme.colors.fgMuted)
                        .padding(T.Space.s12)
                        .frame(maxWidth: .infinity, minHeight: 64, alignment: .topLeading)
                        .hzBoxShadow(theme.shadows.inset, fill: .color(theme.colors.inset),
                                     in: RoundedRectangle(cornerRadius: T.Radius.field))
                    hairline("Bottom hairline", x: 0, y: -1)
                    hairline("Right hairline", x: -1, y: 0)
                }
            }
        }
    }

    private func hairline(_ label: String, x: CGFloat, y: CGFloat) -> some View {
        Text(label).hzFont(.sm).foregroundStyle(theme.colors.fgMuted)
            .padding(.horizontal, T.Space.s12)
            .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
            .hzBoxShadow([HzShadowLayer(x: x, y: y, blur: 0, color: theme.colors.line, inset: true)],
                         fill: .color(theme.colors.panel), in: Rectangle())
    }
}

// MARK: Depth

/// The tactile recipes (web `tactile.css`): each shadow token on the surface it is made for.
struct DepthPage: View {
    @Environment(\.hzDesktopTheme) private var theme

    private var key: RoundedRectangle { RoundedRectangle(cornerRadius: T.Radius.key) }
    private var field: RoundedRectangle { RoundedRectangle(cornerRadius: T.Radius.field) }

    var body: some View {
        GallerySectionPage("Depth") {
            Specimen("Keycap: rest, hover, pressed") {
                HStack(alignment: .top, spacing: T.Space.s24) {
                    Captioned("key") { keycap(fill: .gradient(theme.gradients.key), shadows: theme.shadows.key) }
                    Captioned("key + hover") {
                        keycap(fill: .layers([.color(theme.colors.hover), .gradient(theme.gradients.key)]),
                               shadows: theme.shadows.key)
                    }
                    Captioned("key-down") {
                        keycap(fill: .color(theme.colors.keyDown), shadows: theme.shadows.keyDown).offset(y: 1)
                    }
                }
            }
            Specimen("Tray and groove") {
                Captioned("tray · groove") {
                    HStack(spacing: T.Space.s8) {
                        keycap(fill: .none, shadows: [])
                        keycap(fill: .gradient(theme.gradients.key), shadows: theme.shadows.key)
                        Color.clear.frame(width: 1, height: 18)
                            .hzBoxShadow([], fill: .gradient(theme.gradients.groove), in: Capsule())
                        keycap(fill: .color(theme.colors.hover), shadows: [])
                    }
                    .padding(T.Space.s8)
                    .hzBoxShadow(theme.shadows.tray, fill: .gradient(theme.gradients.tray),
                                 in: RoundedRectangle(cornerRadius: T.Radius.tray))
                }
            }
            Specimen("Well and focused field") {
                VStack(alignment: .leading, spacing: T.Space.s12) {
                    Captioned("well") { fieldSample("Search files", fill: theme.colors.well, theme.shadows.well) }
                    Captioned("focus") { fieldSample("feature/streaming", fill: theme.colors.surface, theme.shadows.focus) }
                }
            }
            Specimen("Fills and buttons") {
                HStack(alignment: .top, spacing: T.Space.s16) {
                    Captioned("ink · fill") {
                        button("Run", fg: theme.colors.onInk,
                               fill: .layers([.gradient(theme.gradients.ink), .color(theme.colors.ink)]),
                               shadows: theme.shadows.fill)
                    }
                    Captioned("accent · fill") {
                        button("Merge", fg: theme.colors.fgOnAccent,
                               fill: .layers([.gradient(theme.gradients.accent), .color(theme.colors.accentSolid)]),
                               shadows: theme.shadows.fill)
                    }
                    Captioned("btn") {
                        button("Cancel", fg: theme.colors.fg, fill: .color(theme.colors.surface),
                               shadows: theme.shadows.btn)
                    }
                }
            }
            Specimen("Thumb, highlight and AI") {
                HStack(alignment: .top, spacing: T.Space.s20) {
                    Captioned("thumb") {
                        Circle().fill(.clear).frame(width: 18, height: 18)
                            .hzBoxShadow(theme.shadows.thumb, fill: .gradient(theme.gradients.thumb), in: Circle())
                            .padding(3)
                            .frame(width: 40, alignment: .trailing)
                            .hzBoxShadow(theme.shadows.well, fill: .color(theme.colors.accentSolid), in: Capsule())
                    }
                    Captioned("hi") {
                        Color.clear.frame(width: 56, height: 32)
                            .hzBoxShadow(theme.shadows.hi, fill: .color(theme.colors.accentSolid), in: key)
                    }
                    Captioned("ai-fill") {
                        button("Ask", fg: theme.colors.fgOnAccent, fill: .gradient(theme.aiGradient),
                               shadows: theme.shadows.aiFill)
                    }
                    Captioned("ai-glow") {
                        Color.clear.frame(width: 56, height: 32)
                            .hzBoxShadow(theme.shadows.aiGlow, fill: .color(theme.colors.surface), in: key)
                    }
                }
            }
            Specimen("Gradients") {
                GalleryGrid(minColumn: 88, spacing: T.Space.s12) {
                    ForEach(theme.gradients.all, id: \.0) { name, gradient in
                        Captioned(name) {
                            Color.clear.frame(height: 44)
                                .hzBoxShadow([HzShadowLayer(x: 0, y: 0, blur: 0, spread: 1, color: theme.colors.line,
                                                            inset: true)],
                                             fill: .gradient(gradient), in: field)
                        }
                    }
                }
            }
            .galleryWide()
        }
    }

    private func keycap(fill: HzFill, shadows: [HzShadowLayer]) -> some View {
        Text("K").hzFont(HzDesktopTextStyle.sm.weighted(T.Typography.Weight.medium))
            .foregroundStyle(theme.colors.fgMuted)
            .frame(width: T.Size.key, height: T.Size.key)
            .hzBoxShadow(shadows, fill: fill, in: key)
    }

    private func fieldSample(_ text: String, fill: Color, _ shadows: [HzShadowLayer]) -> some View {
        Text(text).hzFont(.base).foregroundStyle(theme.colors.fgMuted)
            .padding(.horizontal, T.Space.s10)
            .frame(width: 240, height: T.Size.field, alignment: .leading)
            .hzBoxShadow(shadows, fill: .color(fill), in: field)
    }

    private func button(_ title: String, fg: Color, fill: HzFill, shadows: [HzShadowLayer]) -> some View {
        Text(title).hzFont(HzDesktopTextStyle.base.weighted(T.Typography.Weight.medium))
            .foregroundStyle(fg)
            .padding(.horizontal, T.Space.s12)
            .frame(height: T.Size.controlMd)
            .hzBoxShadow(shadows, fill: fill, in: RoundedRectangle(cornerRadius: T.Radius.control))
    }
}
