# horizon-native: handoff for agents building on it

Repo: `horizon-native` (this repository, formerly `horizon-mobile`; siblings `../horizon-gpui`, `../horizon-ui`). Read
`AGENTS.md` first (rules and done criteria).

## Stable now (build against these)

| What | Where |
| --- | --- |
| Phone design (rev 3) | `docs/design/horizon-mobile.bluedoc.json`; screens `docs/design/horizon-mobile.design/*.html` + `docs/design/kit.css` |
| Phone visual target | `docs/design/reference/<screen>-<theme>.png` (2x; agents, session, approve, review, runs, settings, components; dark and light) |
| Desktop visual target | `docs/desktop/reference/<story-id>-<theme>.png` + `manifest.json`: the web playground at 2x (`docs/desktop/README.md`) |
| Tokens | `python3 tokens/generate.py` writes both scales (`tokens/README.md`): phone from `tokens/horizon-mobile.tokens.json`, desktop from `../horizon-ui/src/tokens/` |
| Fonts | `fonts/geist/` (phone: Geist, Geist Mono) and `fonts/desktop/` (desktop: Inter, JetBrains Mono), OFL |
| Screenshot scoring | phone: `python3 tools/compare.py <shots>`; desktop: `python3 tools/compare.py --desktop <shots>` |

## Libraries (landed; use them, don't fork them)

| Platform | Library | Gallery | Check |
| --- | --- | --- | --- |
| Android | `android/horizon` (Compose Multiplatform module; `androidMain`, package `com.horizonloop.mobile`, minSdk 26) | `android/gallery` | `cd android && ./gradlew :horizon:check :gallery:assembleDebug :gallery:testDebugUnitTest` |
| Desktop (JVM) | `android/horizon` (`desktopMain`, package `com.horizonloop.desktop`) | `android/gallery-desktop` (`./gradlew :gallery-desktop:run`) | `cd android && ./gradlew :gallery-desktop:test` (shots in `gallery-desktop/build/hz-shots`) |
| iOS | Swift package `ios/` → product `HorizonMobile` (iOS 17+) | `ios/Sources/HorizonMobileGallery` + app `ios/Gallery` (`xcodegen`) | `cd ios && xcodebuild test -scheme HorizonMobile -destination 'platform=iOS Simulator,name=<an installed iPhone>'` |
| macOS | Swift package `ios/` → product `HorizonDesktop` (macOS 14+), shared `HorizonCore` | `ios/Sources/HorizonDesktopGallery` + app `ios/GalleryMac` (`xcodegen`) | `cd ios && xcodebuild test -scheme HorizonDesktop -destination 'platform=macOS'` (shots in `ios/build/hz-desktop-shots`) |

Phone components, same names on both platforms: HzTheme, hzDepth (surface modifier), HzButton (primary, secondary,
ghost, danger, accent, ai; 52 / small 36), HzIconButton, HzSegmented, HzChip, HzTag, HzSwitch, HzField, HzListGroup +
HzRow, HzCard, HzSectionLabel, HzLargeTitle, HzNavBar, HzTabBar, HzSheet, HzToast, HzComposer, HzActionBar,
HzCodeBlock. Read the gallery screens for usage. Swift type styles are `HzTokens.Typography` (Kotlin: `HzTokens.Type`).

Desktop (plan `../plans/horizon-desktop.bluedoc.json`), same names on Compose Desktop (`com.horizonloop.desktop`) and
SwiftUI macOS (`HorizonDesktop`): tokens `HzDesktopTokens`, HzTheme (density, reduced motion), HzText, 170 icons, and
wave 1: HzSurface/HzCard, HzTray, HzGroove, well, HzKbd, HzSpinner, HzButton, HzIconButton, HzKey, HzToolbar (+
separator, search), HzButtonGroup, HzSplitButton, HzToggleButton, HzSegmentedControl, HzTextField/HzFormField,
HzSelect, HzCheckbox, HzSwitch, HzSlider, HzMenu/HzDropdownMenu/HzContextMenu, HzPopover, HzTooltip, HzDialog, HzTabs,
HzSidebar, HzTree; the shell: HzAppFrame, HzTitleBar (+ HzRunControl), HzDockBar/HzDockPanel, HzEditorTabs, HzStatusBar
(+ items), HzSplitPane, with HzCodeEditor, HzTerminal, HzPathBar, HzBreadcrumbs, HzProgressBar, HzStatusDot; wave 2:
HzDataGrid, HzTrackList, HzChatThread/HzChatMessage (thought trace, tool runs, code block, markdown, streamed answer),
HzPromptComposer (slash and @ menus, attachments, HzModelPicker, HzContextMeter), HzToolRun/HzToolRunGroup,
HzPermissionPrompt, and for the screens HzBadge, HzStat, HzSparkline, HzDeltaPill, HzInsightCarousel, HzSessionList,
HzTokenUsage, HzWorkflowGraph, HzToast/HzToaster, HzSearchField, HzCommandPalette, HzSettingsLayout, HzParameterPanel,
HzAgentStatus, HzSheet, HzDiffReview, HzProblemsList. Both galleries have a Screens group (IDE, agent dashboard,
settings) built only from the library. Each desktop gallery page renders the web stories; scores live in
`tools/compare.py --desktop` (stories ≤ 3%, screens ≤ 5%; toggle-button 3.3–3.9%: text rasterisation, accepted).
Simulator names can be ambiguous across runtimes: pass `-destination 'platform=iOS Simulator,id=<udid>'`.

Window chrome: SwiftUI windows call `hzWindowChrome()` (full-size content, native lights moved onto the web's dot
positions). Compose Desktop opens `HzWindow`: on JetBrains Runtime a 44pt custom title bar with the lights centred and
JBR hit-testing (`org.jetbrains.runtime:jbr-api`); on stock JDKs full-window content with the lights in AppKit's band;
on Windows/Linux (or `-Phz.chrome=drawn`) an undecorated window with drawn buttons and resize edges. The gallery runs and
packages on JBR; `./gradlew :gallery-desktop:jbrTest` (macOS with a display) checks the JBR title bar.

Missing a component or token? Add it to the library (and the token source), not to your app. `swift test` can't run
the desktop tests (it copies the `Fonts` symlink instead of following it): use `xcodebuild`.

## Rules that bite

- One raised tray per screen (phone: floating tab bar, or the composer / bottom action bar on pushed screens);
  selection is the raised thumb; never depth inside depth; cards flat; status = tinted tags.
- Phone: targets ≥ 44pt; buttons 52, rows 56, switches 38x22 inside 56pt rows; primary actions at the bottom.
  Desktop: the web's density (controls 26/30/36, compact 24/26/32), pointer hover and keyboard focus on everything.
- Grouped lists: content on the 16 inset; separators start at the text (60), or 16 without a lead tile.
- Type only from the type tokens (Geist on phones, Inter + JetBrains Mono on desktop); never hard-code colours or sizes.
