# Phase 2: Compose UI foundation

## Scope and data flow

The four feature modules render immutable sample values owned by each screen. Every screen identifies them as preview data. The monitor, scan and connect buttons are disabled because no simulator exists yet; settings show planned values but do not claim to save changes. The history sort control is local UI state. Later phases replace these samples with ViewModel state and event callbacks:

```text
Simulator → repository → Room → use case → ViewModel StateFlow → Compose screen
```

## Walkthrough

`PulseLinkTheme` selects Material 3 light and dark color schemes. `Components.kt` contains a heading, preview notice, card, metric and decorative trend line. The trend line maps values to canvas coordinates, handles equal values without dividing by zero, and supplies a semantics description. It is illustrative and is not a medical waveform.

`PulseLinkApp` uses available window width to select a bottom bar below 600 dp or navigation rail at wider widths. The screen content scrolls using `LazyColumn`; lists use stable IDs so Compose can associate remembered item state with an item as its position changes. This is width-adaptive, but it does not yet consume fold/hinge posture or prevent content crossing a physical hinge. Add WindowManager layout information in a later adaptive-layout iteration and test on actual foldable configurations.

`HistoryScreen` stores sort direction with `rememberSaveable`. Recomposition reads the current direction and builds the displayed order; system recreation can restore that Boolean through saved instance state. It is transient UI state, not a replacement for durable DataStore preferences. Avoid storing large lists or objects in saved instance state. A future ViewModel should own domain-driven sorting and filtering.

A composable should receive state and callbacks from its caller when the caller or another component needs to own that state. Use `remember` for small values tied to the composition, `rememberSaveable` for saveable transient UI state that should survive recreation, and `derivedStateOf` only when a frequently changing input would otherwise trigger more updates than the derived result needs. It offers no benefit for this tiny list. `LaunchedEffect` runs composition-scoped suspend work keyed by its inputs; `DisposableEffect` cleans up registrations; `rememberUpdatedState` lets a long-lived effect read a current callback without restarting. None is needed for these static screens. Later StateFlows should be collected with `collectAsStateWithLifecycle` in the Android UI.

## Verification

Run `./gradlew :app:assembleDebug` and `./gradlew :app:installDebug`. On a compact emulator, expect bottom navigation; resize to at least 600 dp and expect a rail. Visit each screen, toggle history ordering, rotate, and switch system light/dark mode. Verify preview notices and disabled controls. Check large font and screen reader behavior, and test a foldable emulator; hinge-aware placement remains outstanding. No persistence, scanning or live monitoring is expected in this phase.

## Exercises

1. Extract a stateful history route and a stateless content composable accepting the sort order and a callback. Explain the benefit of state hoisting.
2. Replace the decorative trend with a graph that exposes a text summary of minimum and maximum to accessibility services.
3. Add a width-aware two-column dashboard, then test at large font scales and on a foldable emulator. Consider separating the panes at a hinge.

## Common mistakes

Don't treat display samples as actual measurements, mutate public screen state, use list positions as IDs for changing lists, perform IO during composition, or use an effect merely to calculate a value. Avoid fixed assumptions about available width, font scale, and fold posture. Canvas graphics need meaningful accessibility descriptions. Hardcoded display strings are a Phase 2 learning compromise and need resource localization before release.
