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
| Fonts | `ios/Sources/HorizonMobile/Fonts/` (phone: Geist, Geist Mono) and `ios/Sources/HorizonDesktop/Fonts/` (desktop: Inter, JetBrains Mono), OFL; the one copy, the Gradle build reads them from there (Geist ships as `mobileMain` Compose resources: AAR assets on Android, klib resources on iOS) |
| Screenshot scoring | phone: `python3 tools/compare.py <shots>` (Android `android/build/hz-shots`, Compose on iOS `android/build/hz-shots-ios`); desktop: `python3 tools/compare.py --desktop <shots>` |
| Publishing | `com.horizonloop:horizon-compose` (version `VERSION_NAME` in `android/gradle.properties`; `cd android && ./gradlew :horizon:publishToMavenLocal`, on macOS for the iOS klibs), the Swift package by URL at tag `vX.Y.Z`; samples in `samples/` (android-only, kmp, desktop-jvm, macos); CI `.github/workflows/ci.yml`, release `.github/workflows/release.yml`; owner steps `docs/RELEASING.md` |
| Linux | `linux/run.sh` runs the Compose Desktop tests in Docker (`--compare` scores them); shots in `android/gallery-desktop/build/linux/hz-shots` |

## Libraries (landed; use them, don't fork them)

| Platform | Library | Gallery | Check |
| --- | --- | --- | --- |
| Android | `android/horizon` (Compose Multiplatform module; `mobileMain` + `androidMain`, package `com.horizonloop.mobile`, minSdk 26) | `android/gallery` (screens in `android/gallery-mobile`) | `cd android && ./gradlew :horizon:check :gallery:assembleDebug :gallery:testDebugUnitTest` |
| iOS (Compose) | `android/horizon` (`mobileMain` + `iosMain`, package `com.horizonloop.mobile`; `iosArm64`, `iosSimulatorArm64`) | `android/gallery-mobile` (rendered by its iOS tests); app `samples/kmp/iosApp` (`xcodegen`) | `cd android && ./gradlew :horizon:iosSimulatorArm64Test :gallery-mobile:iosSimulatorArm64Test -Phz.iosSimulator=<udid>` (shots in `android/build/hz-shots-ios`) |
| Desktop (JVM) | `android/horizon` (`desktopMain`, package `com.horizonloop.desktop`) | `android/gallery-desktop` (`./gradlew :gallery-desktop:run`) | `cd android && ./gradlew :gallery-desktop:test` (shots in `gallery-desktop/build/hz-shots`) |
| iOS (SwiftUI) | Swift package (root `Package.swift`, sources in `ios/`) → product `HorizonMobile` (iOS 17+) | `ios/Sources/HorizonMobileGallery` + app `ios/Gallery` (`xcodegen`) | `xcodebuild test -scheme HorizonMobile -destination 'platform=iOS Simulator,id=<udid>'` (repo root) |
| macOS | Swift package (root `Package.swift`) → product `HorizonDesktop` (macOS 14+), shared `HorizonCore` | `ios/Sources/HorizonDesktopGallery` + app `ios/GalleryMac` (`xcodegen`) | `xcodebuild test -scheme HorizonDesktop -destination 'platform=macOS'` (repo root; shots in `ios/build/hz-desktop-shots`) |

Phone components, same names on both platforms: HzTheme, hzDepth (surface modifier), HzButton (primary, secondary,
ghost, danger, accent, ai; 52 / small 36), HzIconButton, HzSegmented, HzChip, HzTag, HzSwitch, HzField, HzListGroup +
HzRow, HzCard, HzSectionLabel, HzLargeTitle, HzNavBar, HzTabBar, HzSheet, HzToast, HzComposer, HzActionBar,
HzCodeBlock, and the agent components HzBlueprint, HzQuestion, HzReviewFinding and HzDecisionCard (web narrow layout;
data types and the shared Blueprint layout in `com.horizonloop.core`, contract `../horizon-ui/a2ui/components/agent-components.md`).
Read the gallery screens for usage. Swift type styles are `HzTokens.Typography` (Kotlin: `HzTokens.Type`).

Desktop, same names on Compose Desktop (`com.horizonloop.desktop`) and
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
HzAgentStatus, HzSheet, HzDiffReview, HzProblemsList, and the agent components HzBlueprint, HzQuestion, HzReviewFinding,
HzDecisionCard (references: the web repo's own shots, manifest wave "agent"). Both galleries have a Screens group (IDE, agent dashboard,
settings) built only from the library. Each desktop gallery page renders the web stories; scores live in
`tools/compare.py --desktop` (stories ≤ 3%, screens ≤ 5%; toggle-button 3.3–3.9%, and on SwiftUI code-block-diff dark
3.3%: text rasterisation, accepted).
Simulator names can be ambiguous across runtimes: pass `-destination 'platform=iOS Simulator,id=<udid>'` (Gradle:
`-Phz.iosSimulator=<udid>`).

Agent components (web `a2ui/components/agent-components.md` is the contract): HzBlueprint, HzQuestion,
HzReviewFinding and HzDecisionCard (Question's single-answer rows) in both kits, desktop at web density with the narrow
layout under 512 / 560 wide, phone in the web's narrow layout on the phone palette. In Swift their data and rules
(`HzBlueprintLayout`, the web's layout ported line for line; `HzQuestionLogic`, `HzReviewFindingLogic`, `HzAgentDemo`)
live in HorizonCore and both kits re-export them under the same names. Targets: the web's 1x shots, desktop stories
`blueprint`, `blueprint-opened`, `question`, `review-finding`, `decision-card(-other)`, phone `*-phone-*` references.

Compose on iOS shares every phone component with Android (`mobileMain`); `androidMain` / `iosMain` hold only the
platform pieces (`HzPlatform.*.kt`: Geist loading, text line boxes, sheet back-gesture feedback, haptics). Where the
platforms differ, iOS follows the SwiftUI package: selection haptics on tabs, segments and switches; the edge swipe
(Compose's iOS back gesture) dismisses `HzSheet`, sliding it down. The shared tests live in `mobileTest` and run on
both (Robolectric subclasses in `androidHostTest`, plain subclasses in `iosTest`).

Window chrome: SwiftUI windows call `hzWindowChrome()` (full-size content, native lights moved onto the web's dot
positions). Compose Desktop opens `HzWindow`: on JetBrains Runtime a 44pt custom title bar with the lights centred and
JBR hit-testing (`org.jetbrains.runtime:jbr-api`); on stock JDKs full-window content with the lights in AppKit's band;
on Windows/Linux (or `-Phz.chrome=drawn`) an undecorated window with drawn buttons and resize edges. The gallery runs and
packages on JBR; `./gradlew :gallery-desktop:jbrTest` (macOS with a display) checks the JBR title bar.

Missing a component or token? Add it to the library (and the token source), not to your app. `swift build` and
`swift test` work from the repository root (fonts are real files in the targets).

## Rules that bite

- One raised tray per screen (phone: floating tab bar, or the composer / bottom action bar on pushed screens);
  selection is the raised thumb; never depth inside depth; cards flat; status = tinted tags.
- Phone: targets ≥ 44pt; buttons 52, rows 56, switches 38x22 inside 56pt rows; primary actions at the bottom.
  Desktop: the web's density (controls 26/30/36, compact 24/26/32), pointer hover and keyboard focus on everything.
- Grouped lists: content on the 16 inset; separators start at the text (60), or 16 without a lead tile.
- Type only from the type tokens (Geist on phones, Inter + JetBrains Mono on desktop); never hard-code colours or sizes.
