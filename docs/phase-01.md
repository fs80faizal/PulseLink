# Phase 1: foundation

## Dependency direction

```text
app (composition root, navigation, Hilt)
 ├── feature:dashboard ──┐
 ├── feature:devices ────┤
 ├── feature:history ────┼──> core:designsystem
 └── feature:settings ───┘
```

A Gradle arrow means a compile-time dependency. Future feature modules will depend on domain abstractions; data implementations will depend on the same domain abstractions, while app assembles the graph. Domain will be a plain Kotlin module and will not import Android. Room and simulator will remain implementation details. This limits coupling and makes domain logic independently testable.

## Roadmap and intended structure

```text
app/                       application, navigation, eventual worker/service composition
core/designsystem/         shared Compose theme and components
core/common/               shared Kotlin utilities when needed
core/database/             Room database and migrations (phase 5)
core/simulator/            simulated BLE client (phase 3)
core/datastore/            preferences (phase 6)
core/testing/              reusable test support (phase 9)
domain/                    models, repository contracts, use cases (phase 4)
data/                      repository implementations and mappers (phases 4–5)
feature/dashboard/         dashboard UI
feature/devices/           device manager UI
feature/history/           history UI
feature/settings/          settings and developer controls
```

Only modules needed now exist. Domain model, repository and usecase are packages inside one domain module; data repository and mapper are packages inside one data module. This avoids splitting tiny modules without useful dependency boundaries. The exact files in future modules will follow their actual implementation rather than promising speculative names.

1. Project setup, Hilt, theme and navigation (this phase).
2. Material 3 design system and screen layouts, including adaptive layouts.
3. Fake BLE state machine, shared sensor stream and reconnection.
4. Domain contracts, repositories, use cases and lifecycle-aware ViewModels.
5. Room storage, migrations and history.
6. DataStore settings and simulator controls.
7. WorkManager offline fake synchronization.
8. Optional foreground monitoring service and notifications.
9. Deterministic tests, failure scenarios and performance review.
10. System design, replacement with real BLE and interview review.

## Walkthrough

`PulseLinkApplication` establishes Hilt's application component; the manifest must name it. `MainActivity` is a Hilt entry point and owns the Compose root. Hilt generates the component at compile time via KSP. There are no injectable application objects yet; bindings are introduced when they have real consumers.

`PulseLinkApp` owns the NavController. `NavHost` maps destination routes to feature composables. `currentBackStackEntryAsState` updates selected navigation state when the back stack changes. Top-level tab navigation saves and restores state, uses `launchSingleTop` to avoid repeated copies, and pops to the start destination. System Back follows the Navigation component's stack. The placeholder feature screens have no fake business behavior.

`PulseLinkTheme` selects a Material 3 color scheme from system theme; user override belongs in the DataStore phase. `PhaseScreen` is a temporary shared presentation component. `Scaffold` content padding keeps the screens clear of navigation and system insets. The current navigation bar is a foundation, not the finished adaptive/foldable design.

Runtime: Android creates Application -> Hilt initializes its generated graph -> Android creates MainActivity -> Compose renders theme and navigation -> NavHost displays the selected feature screen.

## Checks and exercises

Build with `./gradlew :app:assembleDebug`; install with `./gradlew :app:installDebug`. Switch among all four tabs, press Back, rotate, and switch the system theme. Expect four placeholder screens and a matching selected tab. Automated tests and actual feature states arrive in later phases.

Try adding a fifth temporary destination, then remove it; inspect how route, navigation item, and NavHost mapping correspond. Try changing the system theme while the app is visible. Trace what happens if you remove the Application manifest entry (restore it afterward).

Common mistakes: pointing the manifest at the wrong Application prevents Hilt initialization; missing the KSP compiler prevents generated code; creating a new NavController during recomposition loses navigation state; passing an Activity into a singleton can leak it; assuming modules enforce clean architecture without reviewing their dependencies is unsafe.
