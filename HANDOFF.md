# Horizon Mobile: handoff for agents building on it

Repo: `horizon-mobile`. Read `AGENTS.md` first (rules and done criteria).

## Stable now (build against these)

| What | Where |
| --- | --- |
| Approved design (rev 3) | `docs/design/horizon-mobile.bluedoc.json`; screens `docs/design/horizon-mobile.design/*.html` + `docs/design/kit.css` |
| Visual target | `docs/design/reference/<screen>-<theme>.png` (2x; agents, session, approve, review, runs, settings, components; dark and light) |
| Tokens (single source) | `tokens/horizon-mobile.tokens.json` → `python3 tokens/generate.py` → `android/horizon/src/main/kotlin/com/horizonloop/mobile/tokens/HorizonTokens.kt`, `ios/Sources/HorizonMobile/Tokens/HorizonTokens.swift` |
| Fonts | `fonts/geist/` (Geist 400–700, Geist Mono 400/500, OFL) |
| Screenshot scoring | `python3 tools/compare.py <dir of <screen>-<theme>.png> --out <dir>/sheets` |

## In progress (do not edit; APIs may still move)

- `android/`: Compose library `:horizon` (`com.horizonloop.mobile`) + `:gallery` app.
- `ios/`: Swift package `HorizonMobile` + `Gallery` app (XcodeGen).

Planned component names, same on both platforms: HzTheme, hzDepth (surface modifier), HzButton (primary, secondary,
ghost, danger, accent, ai; 52 / small 36), HzIconButton, HzSegmented, HzChip, HzTag, HzSwitch, HzField, HzListGroup +
HzRow, HzCard, HzSectionLabel, HzLargeTitle, HzNavBar, HzTabBar, HzSheet, HzToast, HzComposer, HzActionBar,
HzCodeBlock. Code against these names; signatures are final only when the library lands.

## Rules that bite

- One raised tray per screen (floating tab bar, or the composer / bottom action bar on pushed screens); selection is
  the raised thumb; never depth inside depth; cards flat; status = tinted tags.
- Targets ≥ 44pt; buttons 52, rows 56, switches 38x22 inside 56pt rows; primary actions at the bottom.
- Grouped lists: content on the 16 inset; separators start at the text (60), or 16 without a lead tile.
- Geist only, from the type tokens; never hard-code colours or sizes (add a token instead).
