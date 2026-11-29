# Horizon Mobile

HorizonUI 1.1 ("soft depth") rebuilt for phones, as two native libraries that look the same: **Jetpack Compose** for
Android and **SwiftUI** for iOS. Both are generated from one token file. This is the mobile sibling of
[HorizonUI](https://github.com/horizon-loop/horizon-ui) (React) and
[horizon-gpui](https://github.com/horizon-loop/horizon-gpui) (Rust, GPUI).

- 44pt minimum touch targets; buttons 52, rows 56, tab bar 64.
- One raised tray per screen (the floating tab bar, or the composer on pushed screens). Selection is a raised thumb.
- Geist and Geist Mono, scaled with Dynamic Type and Android font scale.
- Native behaviour per platform (iOS swipe-back and sheet detents, Android edge-to-edge and predictive back), one look.

## Layout

```
tokens/horizon-mobile.tokens.json   colours (OKLCH), depth recipes, type, space, size, radius, motion
tokens/generate.py                  writes HorizonTokens.kt and HorizonTokens.swift; --check fails if stale
fonts/geist/                        Geist + Geist Mono (SIL OFL 1.1), bundled by both libraries
android/                            Gradle: :horizon (library, com.horizonloop.mobile) + :gallery (app)
ios/                                Swift package HorizonMobile (library + tests) + Gallery app (XcodeGen)
docs/design/                        the design (bluedoc), its screens and the reference PNGs the libraries match
tools/compare.py                    native screenshots vs the references
```

## Build and test

| Platform | Requires | Command |
|---|---|---|
| Android | Android SDK (compileSdk 37.2, minSdk 26) | `cd android && ./gradlew :horizon:check :gallery:assembleDebug :gallery:testDebugUnitTest` |
| iOS | Xcode with an iOS 17+ simulator; XcodeGen for the Gallery app | `cd ios && xcodebuild test -scheme HorizonMobile -destination 'platform=iOS Simulator,name=iPhone 16'` |

Tokens: edit `tokens/horizon-mobile.tokens.json`, then run `python3 tokens/generate.py`. Never edit the generated
`HorizonTokens.kt` / `HorizonTokens.swift`.

## Licence

Apache License 2.0, copyright 2026 HorizonLoop SRL. See `LICENSE` and `NOTICE`. The Geist fonts in `fonts/geist/` are
under the SIL Open Font License 1.1 (`fonts/geist/OFL.txt`).
