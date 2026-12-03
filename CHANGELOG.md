# Changelog

## Unreleased (0.4.0)

### Changed

- `com.horizonloop:horizon-compose-a2ui` is Kotlin Multiplatform (Android, desktop JVM, iosArm64,
  iosSimulatorArm64; same coordinate, add it in commonMain) and has its own A2UI 1.0 engine in common Kotlin, a port
  of horizon-gpui's (messages, validation, data model, bindings, functions, the A2UI regex subset, checks, actions,
  agent function calls). It no longer builds on `androidx.a2ui` (which spoke v0.9.1). The Basic Catalog and the
  HorizonUI catalog are drawn with Horizon Mobile on Android and iOS; the Basic Catalog with Horizon Desktop on
  desktop (the HorizonUI components on desktop draw "Unsupported component X" for now).
- Conformance: the A2UI project's core suites (rpc_functions.yaml included), the Basic Catalog's 43 examples, the
  specification's contact form and HorizonUI's fixtures run in commonTest (`tools/a2ui-suites.py` converts them).
- `callRendererFunction` checks nested and template calls against their own catalogs, puts agent refusals before
  unknown functions, checks arguments against the function's `args` schema and runs `agentOnly` functions for the
  agent; `MessageProcessor.userActivation` lets user-activation functions run for the agent during a gesture;
  `Functions.registerTemplate` adds template functions; an action stops at an agent call a later step needs.

### Added

- `A2uiSession` (process agent messages, `onSend` for actions, agent calls and errors as 1.0 JSON, `record()` /
  `restore` to keep the user's edits across process death), `A2uiOutbound`, `A2uiRenderers`, `A2uiView`,
  `A2uiChild`, `A2uiComponentScope`, `ProvideA2uiActionInterceptor`, `HorizonA2ui.renderers`,
  `HorizonA2ui.catalogJson`, `HorizonA2ui.Version`, the engine API in `com.horizonloop.a2ui.core`.

### Removed and renamed (horizon-compose-a2ui public API since 0.3.0)

- `A2uiV10` (`toRenderer`, `process`, `toAgent`, `withItemData`, `VERSION`, `RENDERER_VERSION`,
  `UnsupportedMessage`): the engine speaks 1.0, so nothing is translated. Messages in: `A2uiSession.process(text)`;
  out: `A2uiOutbound.text` / `.json`; item data is in `action.metadata.extensions.horizonui` natively;
  `A2uiV10.VERSION` is `HorizonA2ui.Version`. `callRendererFunction`, `agentFunctionResponse` and `@index` now work.
- `HorizonA2ui.messageProcessor(context, interceptors)` → `A2uiSession(catalogs, validation, onSend)`; interceptors
  → `onSend` (every outbound message) or `ProvideA2uiActionInterceptor` (in the UI).
- `HorizonA2ui.catalog(context)`, `basicCatalog(context, catalogId)`, `catalogs(context)` → `catalog()`,
  `basicCatalog()`, `catalogs()` without a Context, returning the engine's `Catalog`. The v0.9 Basic Catalog id is no
  longer registered (A2UI 1.0 only).
- `HorizonA2uiSurface(surface: A2uiSurfaceModel, modifier, onError)` → `HorizonA2uiSurface(session, surfaceId,
  modifier, renderers)`; `onError` is gone (a failing binding resolves to null and is sent to the agent as an
  `error`).
- `HzProps`: `scope` is `com.horizonloop.a2ui.A2uiComponentScope` (was androidx's); its readers are no longer
  `@Composable`; `writer(key)` never returns null (a literal keeps the user's value as view state); `children()`
  returns `List<A2uiChild>`; `action(key)` returns a `JsonObject?` (was a `Map`). New: `json`, `text`, `flag`,
  `binding`, `write`, `hasAction`, `valid`, `notices`, `accessibility`, `resolved`, `raw`, `component`.
- `A2uiComponentScope.HzChild(reference: A2uiComponentReference)` → `HzChild(child: A2uiChild)`; `HzChild(id)` is
  unchanged.
- `A2uiIcons`: unchanged members, plus a `strokeWidth` parameter and `horizonNames`.
- Unchanged: `HorizonA2ui.CatalogId`, `HorizonA2ui.BasicCatalogId`, `HorizonA2ui.substitutes`.
- Dependencies: `androidx.a2ui.compose:compose-ui` and `androidx.a2ui:a2ui-engine` are gone;
  `org.jetbrains.kotlinx:kotlinx-serialization-json` is new (the engine's JSON).

## 0.3.0 — 2026-12-02

### Added

- `com.horizonloop:horizon-compose-a2ui` (Android): HorizonUI as an A2UI 1.0 catalog for the Jetpack Compose A2UI
  renderer, drawn with Horizon Mobile. Published to Maven Central with `horizon-compose`.
- Swift package product `HorizonA2UI` (iOS and macOS): the same catalog for the A2UI SwiftUI renderer.
- Blueprint, Question and ReviewFinding in Compose and SwiftUI.
- Icons Broadcast, Reply and CornerDownRight.
- macOS TokenUsage: the budget line.

### Changed

- DecisionCard is drawn as Question's rows.

### Fixed

- Parity fixes against the web library.
