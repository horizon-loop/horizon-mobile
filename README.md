# horizon-native

HorizonUI 1.1 ("soft depth") as native libraries: **Jetpack Compose** for Android, **Compose Desktop** for macOS,
Windows and Linux (one Compose Multiplatform module), and **SwiftUI** for iOS and macOS (one Swift package). Tokens
are generated from one generator. The siblings are [HorizonUI](https://horizonui.dev/) (React, the source of truth;
[repo](https://github.com/horizon-loop/horizon-ui)) and [horizon-gpui](https://github.com/horizon-loop/horizon-gpui)
(Rust, GPUI).

- **Phone (Horizon Mobile):** 44pt touch targets, one raised tray per screen, Geist, native behaviour per platform.
- **Desktop (Horizon Desktop):** the web's density and look (controls 26/30/36), Inter and JetBrains Mono, pointer
  hover and keyboard focus; the web playground is the visual target.

## Install

One dependency per app, for its platform; an app gets only that platform's library.

| App | Add | You get |
|---|---|---|
| Android (plain Android, no Kotlin Multiplatform needed) | `implementation("com.horizonloop:horizon-compose:0.2.0")` | Horizon Mobile, `com.horizonloop.mobile` (the AAR) |
| Desktop JVM (Compose Desktop: macOS, Windows, Linux) | `implementation("com.horizonloop:horizon-compose:0.2.0")` | Horizon Desktop, `com.horizonloop.desktop` (the JVM jar) |
| iOS (SwiftUI) | package `https://github.com/horizon-loop/horizon-native`, from `0.2.0`, product `HorizonMobile` | Horizon Mobile |
| macOS (SwiftUI) | package `https://github.com/horizon-loop/horizon-native`, from `0.2.0`, product `HorizonDesktop` | Horizon Desktop |

**Gradle.** The artifact is on Maven Central (`mavenCentral()`). Its Gradle module metadata picks the Android AAR for
Android apps and the JVM jar for desktop apps, so both use the same line (a Kotlin Multiplatform app with Android and
JVM targets adds it once in `commonMain`). Android: minSdk 26, compileSdk 37.2 or newer; it brings androidx.compose
1.13 (Compose BOM 2026.11.01), or your newer one. Desktop: JDK 17 or newer, the Compose Multiplatform Gradle plugin
and `implementation(compose.desktop.currentOs)`; open windows with `HzWindow` and wrap content in `HzTheme`.

**Swift Package Manager.** In Xcode: File › Add Package Dependencies…, the URL above, then the product. In a
`Package.swift`:

```swift
dependencies: [
    .package(url: "https://github.com/horizon-loop/horizon-native", from: "0.2.0"),
],
targets: [
    .target(name: "MyMacApp", dependencies: [.product(name: "HorizonDesktop", package: "horizon-native")]),
]
```

`HorizonMobile` needs iOS 17, `HorizonDesktop` macOS 14. Each compiles empty on the other platform, so a
multiplatform SwiftUI target can add both products as they are (guard its own code with `#if os(iOS)` /
`#if os(macOS)`). The fonts ship inside the package and register on first use.

Working examples, built by CI against the current commit: `samples/android-only`, `samples/desktop-jvm` and
`samples/macos`. Releases: `docs/RELEASING.md`.

## Layout

```
tokens/generate.py                  writes the phone and desktop token files (Kotlin + Swift); --check fails if stale
tokens/horizon-mobile.tokens.json   phone tokens: colours (OKLCH), depth recipes, type, space, size, radius, motion
android/                            Gradle: :horizon (Compose Multiplatform: androidMain + desktopMain; published as
                                    com.horizonloop:horizon-compose), :gallery (Android app), :gallery-desktop
                                    (Compose Desktop app)
Package.swift                       the Swift package (sources in ios/): HorizonMobile (iOS), HorizonDesktop (macOS),
                                    shared HorizonCore
ios/                                the package's sources and tests + Gallery apps (XcodeGen: ios/Gallery,
                                    ios/GalleryMac)
ios/Sources/HorizonMobile/Fonts/    Geist + Geist Mono (phone); ios/Sources/HorizonDesktop/Fonts/: Inter + JetBrains
                                    Mono (desktop); SIL OFL 1.1. The one copy: the Gradle build reads them from here
samples/                            apps on the published libraries: android-only, desktop-jvm, macos
docs/design/                        the phone design (bluedoc), its screens and reference PNGs
docs/desktop/                       web reference renders for desktop and the script that makes them
tools/compare.py                    native screenshots vs the references (phone, or --desktop)
```

## Build and test

| Platform | Requires | Command |
|---|---|---|
| Android | Android SDK (compileSdk 37.2, minSdk 26) | `cd android && ./gradlew :horizon:check :gallery:assembleDebug :gallery:testDebugUnitTest` |
| Desktop (JVM) | JDK 21 | `cd android && ./gradlew :gallery-desktop:test` (run the gallery: `:gallery-desktop:run`) |
| iOS | Xcode with an iOS 17+ simulator; XcodeGen for the Gallery app | `xcodebuild test -scheme HorizonMobile -destination 'platform=iOS Simulator,name=<installed iPhone>'` (repository root) |
| macOS | Xcode, macOS 14+; XcodeGen for the Gallery app | `xcodebuild test -scheme HorizonDesktop -destination 'platform=macOS'` (repository root; `swift build` and `swift test` work too) |
| Publishing | JDK 21, Android SDK | `cd android && ./gradlew :horizon:publishToMavenLocal` (`com.horizonloop:horizon-compose` in `~/.m2`) |

Tokens: edit the token source, then run `python3 tokens/generate.py` (`tokens/README.md`). Never edit the generated
`HorizonTokens.*` / `HzDesktopTokens.*` files.

## Licence

Apache License 2.0, copyright 2026 HorizonLoop SRL. See `LICENSE` and `NOTICE`. The fonts in
`ios/Sources/HorizonMobile/Fonts/` (Geist) and `ios/Sources/HorizonDesktop/Fonts/` (Inter, JetBrains Mono) are under
the SIL Open Font License 1.1 (OFL texts beside them).
