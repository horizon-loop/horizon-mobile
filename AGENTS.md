# Horizon Mobile: agent instructions

Horizon Mobile is HorizonUI 1.1 rebuilt for phones, in two native libraries that must look the same:
`android/` (Jetpack Compose) and `ios/` (SwiftUI). The approved design is `docs/design/horizon-mobile.bluedoc.json`
(rev 2); its screens are `docs/design/horizon-mobile.design/*.html`, rendered to `docs/design/reference/*.png`
(2x, dark and light). The references are the target.

## Layout

```
tokens/horizon-mobile.tokens.json   single source of colours (OKLCH), depth recipes, type, space, size, radius, motion
tokens/generate.py                  writes HorizonTokens.kt and HorizonTokens.swift; `--check` fails if stale
fonts/geist/                        Geist + Geist Mono static TTFs (OFL), bundled by both libraries
android/                            Gradle: :horizon (library, com.horizonloop.mobile) + :gallery (app)
ios/                                Swift package HorizonMobile (library + tests) + Gallery app (XcodeGen project.yml)
tools/compare.py                    native screenshots vs references: score + sheets
```

Never edit the generated token files; change the JSON and run `python3 tokens/generate.py`.

## Rules (from the design, strict)

- **Targets:** every tappable thing ≥ 44pt; buttons 52 (small 36), rows 56, icon buttons 44, tab bar 64. Switches are
  38x22 and the whole 56pt row is their tap target.
- **Depth budget:** one raised tray per screen: the floating tab bar, or the composer / bottom action bar on pushed
  screens. Inside it at most one raised element (the selected tab) and one sunken (a field). Selection is the raised
  thumb (tab, chip, segment). Never depth inside depth. Cards are flat (ring + lit edge only). Status is a tinted tag.
- **Actions in the thumb zone:** primary actions at the bottom; sheets put actions last, primary first.
- **Padding:** the HorizonUI rules P1–P11 (`../horizon-gpui/skills/horizon-gpui/references/padding.md`)
  apply with the mobile scale: spacing from 0 2 4 8 12 16 20 24 32 40 48; screen margin 16, sheet margin 20; containers
  of controls pad evenly; inner radius = outer radius − padding; text ≥ 16 from card edges; one-line rows centred by height.
- **Type:** Geist / Geist Mono only, from the type tokens; scale with Dynamic Type (iOS) and font scale (Android).
- **Platform behaviour, one look:** iOS swipe-back and sheet detents; Android edge-to-edge, predictive back, no
  ripples (Horizon press feedback instead). Visuals identical.

## Done means

- Token files fresh (`python3 tokens/generate.py --check`).
- Library builds, tests pass, gallery app runs on a simulator/emulator.
- Screenshot tests render every reference screen in dark and light; `python3 tools/compare.py <shots>` reviewed and
  the sheets looked at.
- Padding audits pass for every container component.
