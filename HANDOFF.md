# Horizon Mobile: handoff for agents building on it

Repo: `horizon-mobile` (this repository; siblings `../horizon-gpui`, `../horizon-ui`). Read `AGENTS.md` first (rules and done criteria).

## Stable now (build against these)

| What | Where |
| --- | --- |
| Approved design (rev 3) | `docs/design/horizon-mobile.bluedoc.json`; screens `docs/design/horizon-mobile.design/*.html` + `docs/design/kit.css` |
| Visual target | `docs/design/reference/<screen>-<theme>.png` (2x; agents, session, approve, review, runs, settings, components; dark and light) |
| Tokens (single source) | `tokens/horizon-mobile.tokens.json` → `python3 tokens/generate.py` → `android/horizon/src/main/kotlin/com/horizonloop/mobile/tokens/HorizonTokens.kt`, `ios/Sources/HorizonMobile/Tokens/HorizonTokens.swift` |
| Fonts | `fonts/geist/` (Geist 400–700, Geist Mono 400/500, OFL) |
| Screenshot scoring | `python3 tools/compare.py <dir of <screen>-<theme>.png> --out <dir>/sheets` |

## Libraries (landed; use them, don't fork them)

| Platform | Library | Gallery (working examples of every screen) | Check |
| --- | --- | --- | --- |
| Android | `android/horizon` (`com.horizonloop.mobile`, Compose 1.13, minSdk 26) | `android/gallery` | `cd android && ./gradlew :horizon:check :gallery:assembleDebug :gallery:testDebugUnitTest` |
| iOS | Swift package `ios/` → product `HorizonMobile` (iOS 17+) | `ios/Sources/HorizonMobileGallery` + app `ios/Gallery` (`xcodegen` in `ios/Gallery`) | `cd ios && xcodebuild test -scheme HorizonMobile -destination 'platform=iOS Simulator,name=iPhone 16'` |

Components, same names on both platforms: HzTheme, hzDepth (surface modifier), HzButton (primary, secondary, ghost,
danger, accent, ai; 52 / small 36), HzIconButton, HzSegmented, HzChip, HzTag, HzSwitch, HzField, HzListGroup + HzRow,
HzCard, HzSectionLabel, HzLargeTitle, HzNavBar, HzTabBar, HzSheet, HzToast, HzComposer, HzActionBar, HzCodeBlock.
Read the gallery screens for usage. Swift type styles are `HzTokens.Typography` (Kotlin: `HzTokens.Type`).
Missing a component or token? Add it to the library (and the token JSON), not to your app.

## Rules that bite

- One raised tray per screen (floating tab bar, or the composer / bottom action bar on pushed screens); selection is
  the raised thumb; never depth inside depth; cards flat; status = tinted tags.
- Targets ≥ 44pt; buttons 52, rows 56, switches 38x22 inside 56pt rows; primary actions at the bottom.
- Grouped lists: content on the 16 inset; separators start at the text (60), or 16 without a lead tile.
- Geist only, from the type tokens; never hard-code colours or sizes (add a token instead).
