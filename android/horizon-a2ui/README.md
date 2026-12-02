# horizon-compose-a2ui

HorizonUI as an [A2UI](https://a2ui.org) catalog for the Jetpack Compose A2UI renderer
(`androidx.a2ui.compose:compose-ui` 1.0.0-alpha02), drawn with Horizon Mobile (`com.horizonloop.mobile`). Agents send
a surface as HorizonUI and Basic Catalog components; the app draws it with the phone kit.

## Install

```kotlin
dependencies {
    implementation("com.horizonloop:horizon-compose-a2ui:0.2.2")
}
```

From Maven Central. Android only (minSdk 26, compileSdk 37.2 or newer); it brings `com.horizonloop:horizon-compose`
and the androidx.a2ui renderer.

## Use

```kotlin
val processor = remember { HorizonA2ui.messageProcessor(context) }
LaunchedEffect(processor) { processor.collectMessages() }          // the renderer's processing loop
LaunchedEffect(processor) {
    processor.outboundEvents.collect { message -> agent.send(A2uiV10.toAgent(message)) }   // actions, errors
}
LaunchedEffect(agent) {
    agent.messages.collect { json -> A2uiV10.process(processor, json) }                   // A2UI 1.0 in
}

val surfaces by processor.activeSurfaces.collectAsState()
HzTheme {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        surfaces.forEach { HorizonA2uiSurface(it) }
    }
}
```

- `HorizonA2ui.catalogs(context)`: the HorizonUI catalog (`HorizonA2ui.CatalogId`,
  `https://horizonui.dev/a2ui/v1/catalog.json`) and the Basic Catalog under its 1.0 id (`HorizonA2ui.BasicCatalogId`)
  and its v0.9 id (`A2uiBasicCatalogV1.CatalogId`, for v0.9 agents). `catalog(context)` and
  `basicCatalog(context, catalogId)` build them one at a time; `messageProcessor(context, interceptors)` is the
  renderer's processor for all three.
- `HorizonA2uiSurface(surface, modifier, onError)` draws a surface inside your `HzTheme`; `onError` draws in place of
  a root that fails (the error also goes out through `outboundEvents`).
- `HorizonA2ui.substitutes` names what stands in where Horizon Mobile has no counterpart (a checkbox row for
  `CheckBox`, a Horizon sheet for `Modal`, rows of `HzRow`s for `DataGrid`, ...).
- The HorizonUI catalog's text: `catalog.json` in the jar (`com/horizonloop/a2ui/catalog.json`), with the
  instructions for the agent's system prompt.

## A2UI 1.0 on a v0.9.1 renderer

The androidx.a2ui renderer speaks A2UI v0.9 / v0.9.1. `A2uiV10` (one file, `A2uiV10.kt`) translates, so moving to a
1.0 renderer means deleting it:

- In (`A2uiV10.toRenderer` / `A2uiV10.process`): the version becomes `v0.9.1`; `@path` / `@call` / `@accessibility`
  / `@checks` take their v0.9.1 names (`path`, `call`, `accessibility`, `checks`); `@catalogId` / `@metadata` on
  components and `FunctionCall.catalogId` are dropped; `createSurface` with inline `components` / `dataModel` is
  split into `createSurface`, `updateComponents` and `updateDataModel` (a missing `catalogId` is the HorizonUI
  catalog); `updateDataModel` with `"value": null` deletes. `callRendererFunction` and `agentFunctionResponse` throw
  `A2uiV10.UnsupportedMessage` (no agent-side functions before 1.0); the `@index` system function fails in the
  renderer.
- Out (`A2uiV10.toAgent`): actions and errors as 1.0 (`"version": "1.0"`, ISO timestamps). Item actions (a tree
  node, a table row, a plan item, a diff hunk) carry their item data (`nodeId`, `rowId`, `itemId`, `hunkId`,
  `decision`, `files`, ...) in `metadata.extensions.horizonui`: v0.9.1 actions have no metadata, so the views put it
  in the event context under `@horizonui.<key>` (`A2uiV10.withItemData`) and `toAgent` moves it back.
- The 1.0 Basic Catalog props the v0.9 contract lacks (`TextField.placeholder`, `Slider.steps`,
  `Video.posterUrl`) and the HorizonUI props on the basic components (`Row.gap`, `Button.label`, `Card.title`, ...)
  are added to the catalogs and read by the views.

## Gaps

- No Compose Desktop renderer exists (androidx.a2ui ships Android AARs only), so Horizon Desktop has no A2UI
  renderer on Compose; the SwiftUI package covers macOS.
- `Image` has no image library: a minimal loader (`http(s)`, `data:`, `file:` URLs, a small memory cache) in the
  variant's frame. Apps that load remote images need the `INTERNET` permission.

## Build and test

```
cd android && ./gradlew :horizon-a2ui:check
```

The Robolectric tests render every fixture in `ios/Tests/HorizonA2UITests/Fixtures` (shared with the Swift tests)
dark and light to `android/build/a2ui-shots/<fixture>-<theme>.png`, and check the catalog, the 1.0 translation,
inputs writing the data model and item actions carrying their metadata.
