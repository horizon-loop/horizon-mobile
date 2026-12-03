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

### Desktop gaps

Props Horizon Desktop has no equivalent for, and what is drawn instead:

| Component | Prop | Desktop |
|---|---|---|
| Sparkline | `animate` | ignored: nothing animates on mount |
| DataGrid | `stickyHeader` | ignored: the HzDataGrid header always stays above the scrolling rows |
| Tree | `onActivate` | fires on double click or Enter (HzTree's activation); a single click selects |
| Stat | `icon` | drawn only when HzIcons has the name (HzStat takes an `HzIcon`) |
| Accordion, ErrorCard, Timeline, PropertyGrid, ProgressSteps, Stepper, Banner, EmptyState | (layout) | no Horizon Desktop component: composed from desktop tokens (see `HorizonA2ui.substitutes`) |
| CodeBlock | `showLineNumbers`, `wrap` | ignored: HzCodeBlock has no gutter and scrolls long lines sideways |
| CodeBlock | `onApply`, `onInsert`, `applied` | small Insert / Apply (Applied) buttons under the block (HzCodeBlock's header holds only Copy) |
| DiffReview | `view: "split"` | unified view only; hunk decisions composed around HzDiffReview's file-card look (HzDiffReview has no decisions) |
| PlanChecklist | (layout) | no Horizon Desktop component: header, xs HzProgressBar and status-mark rows / capsules from desktop tokens |
| Link, TextArea, NumberField, RadioGroup, TagInput, FileDrop, Tag, ResourceChip, AvatarStack, StatusPill | (layout) | no Horizon Desktop component: composed from desktop tokens and kit pieces (see `HorizonA2ui.substitutes`) |
| ButtonGroup | `children` | HzButtonGroup takes labelled buttons only: a group with any other child (an IconButton, a Row) draws the children in a row (attached: overlapping by 1px) |
| TagInput | `suggestions` | small soft buttons under the well while the field is focused; no ArrowUp / ArrowDown navigation of the web's tray |
| FileDrop | `accept` | the FileDialog filters by extension and probed MIME type; macOS's native dialog ignores AWT filters, so there any file can be picked (drops are not filtered, as on the web) |
| Select | `required` | no marker (HzSelect has none; the web sets only `aria-required`) |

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
