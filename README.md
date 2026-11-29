# horizon-native

HorizonUI 1.1 ("soft depth") as native libraries: **Jetpack Compose** for Android, **Compose Desktop** for macOS,
Windows and Linux (one Compose Multiplatform module), and **SwiftUI** for iOS and macOS (one Swift package). Tokens
are generated from one generator. The siblings are [HorizonUI](https://github.com/horizon-loop/horizon-ui) (React,
the source of truth) and [horizon-gpui](https://github.com/horizon-loop/horizon-gpui) (Rust, GPUI).

- **Phone (Horizon Mobile):** 44pt touch targets, one raised tray per screen, Geist, native behaviour per platform.
- **Desktop (in progress):** the web's density and look (controls 26/30/36), Inter and JetBrains Mono, pointer hover
  and keyboard focus; the web playground is the visual target.

## Layout

```
tokens/generate.py                  writes the phone and desktop token files (Kotlin + Swift); --check fails if stale
tokens/horizon-mobile.tokens.json   phone tokens: colours (OKLCH), depth recipes, type, space, size, radius, motion
fonts/geist/, fonts/desktop/        Geist + Geist Mono (phone), Inter + JetBrains Mono (desktop); SIL OFL 1.1
android/                            Gradle: :horizon (Compose Multiplatform: androidMain + desktopMain), :gallery (Android
                                    app), :gallery-desktop (Compose Desktop app)
ios/                                Swift package: HorizonCore, HorizonMobile (iOS), HorizonDesktop (macOS) + Gallery
                                    apps (XcodeGen: ios/Gallery, ios/GalleryMac)
docs/design/                        the phone design (bluedoc), its screens and reference PNGs
docs/desktop/                       web reference renders for desktop and the script that makes them
tools/compare.py                    native screenshots vs the references (phone, or --desktop)
```

## Build and test

| Platform | Requires | Command |
|---|---|---|
| Android | Android SDK (compileSdk 37.2, minSdk 26) | `cd android && ./gradlew :horizon:check :gallery:assembleDebug :gallery:testDebugUnitTest` |
| Desktop (JVM) | JDK 21 | `cd android && ./gradlew :gallery-desktop:test` (run the gallery: `:gallery-desktop:run`) |
| iOS | Xcode with an iOS 17+ simulator; XcodeGen for the Gallery app | `cd ios && xcodebuild test -scheme HorizonMobile -destination 'platform=iOS Simulator,name=<installed iPhone>'` |
| macOS | Xcode, macOS 14+; XcodeGen for the Gallery app | `cd ios && xcodebuild test -scheme HorizonDesktop -destination 'platform=macOS'` |

Tokens: edit the token source, then run `python3 tokens/generate.py` (`tokens/README.md`). Never edit the generated
`HorizonTokens.*` / `HzDesktopTokens.*` files.

## Licence

Apache License 2.0, copyright 2026 HorizonLoop SRL. See `LICENSE` and `NOTICE`. The fonts in `fonts/geist/` (Geist)
and `fonts/desktop/` (Inter, JetBrains Mono) are under the SIL Open Font License 1.1 (OFL texts beside them).
