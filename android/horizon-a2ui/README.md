# horizon-compose-a2ui

An [A2UI](https://a2ui.org) 1.0 renderer for Compose with HorizonUI: agents send a surface as HorizonUI and Basic
Catalog components, and the app draws it with Horizon Mobile (Android, iOS) or Horizon Desktop (macOS, Windows,
Linux). Kotlin Multiplatform; the protocol engine is common Kotlin (a port of horizon-gpui's `horizon-a2ui` crate),
with no renderer library underneath. API and the contract for component views: [API.md](API.md).

## Install

```kotlin
dependencies {
    implementation("com.horizonloop:horizon-compose-a2ui:<version>")   // from 0.4.0
}
```

From Maven Central: the root coordinate resolves to the Android AAR (minSdk 26, compileSdk 37.2 or newer), the
desktop jar (JDK 17+) and the iosArm64 / iosSimulatorArm64 klibs. It brings `com.horizonloop:horizon-compose` and
`kotlinx-serialization-json`.

## Use

```kotlin
val session = remember { A2uiSession(onSend = { agent.send(it.text) }) }   // actions, agent calls, errors (1.0 JSON)
LaunchedEffect(agent) { agent.messages.collect { session.process(it) } }   // A2UI 1.0 messages in (JSON, JSONL)

HzTheme {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        session.surfaceIds.forEach { HorizonA2uiSurface(session, it) }
    }
}
```

- `A2uiSession(catalogs, validation, onSend)`: the HorizonUI catalog (`HorizonA2ui.CatalogId`) and the Basic Catalog
  (`HorizonA2ui.BasicCatalogId`) by default; relaxed validation (progressive rendering) by default.
- `HorizonA2uiSurface(session, surfaceId)` draws a surface inside your `HzTheme` (`com.horizonloop.mobile.HzTheme` on
  the phone, `com.horizonloop.desktop.HzTheme` on desktop).
- `HorizonA2ui.substitutes` names what stands in where the kit has no counterpart (a checkbox row for `CheckBox`, a
  Horizon sheet for `Modal`, rows of `HzRow`s for `DataGrid`, ...).
- `HorizonA2ui.catalogJson`: the HorizonUI catalog's text, with the instructions for the agent's system prompt.

## What is drawn

| | Basic Catalog (18) | HorizonUI catalog (49) |
|---|---|---|
| Android, iOS (Horizon Mobile) | yes | yes |
| Desktop (Horizon Desktop) | yes | not yet: "Unsupported component X" |

- `Image` loads `http(s)`, `data:` and `file:` URLs with a small memory cache (no image library). Android apps that
  load remote images need the `INTERNET` permission.
- `DateTimeInput` shows the locale's short form (the system locale) and writes ISO 8601.

## Build and test

```
cd android && ./gradlew :horizon-a2ui:check
```

- `commonTest` (run on desktop JVM and Android, compiled for iOS): the engine's unit tests and the conformance run:
  the A2UI project's core suites, the Basic Catalog's examples, the specification's contact form, HorizonUI's
  fixtures (`tools/a2ui-suites.py` converts them; `--check` fails when stale).
- `androidHostTest` (Robolectric): every fixture in `ios/Tests/HorizonA2UITests/Fixtures` (shared with the Swift
  tests) drawn dark and light to `android/build/a2ui-shots/<fixture>-<theme>.png`, inputs writing the data model,
  item actions carrying their metadata.
- `desktopTest`: basic-catalog-all and the contact form drawn offscreen at 2x to
  `android/build/a2ui-shots-desktop/<name>-<theme>.png`.
