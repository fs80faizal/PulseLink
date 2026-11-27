# Phase 4: domain, repository, and live UI

## Dependency direction

```text
app ──> feature:dashboard / feature:devices ──> domain
  ├──> data ──> domain
  └──> core:simulator ──> domain
```

`domain` is a plain Kotlin module. It owns the device client contract, immutable models, connection state, and monitoring repository interface; it has no Android imports. `data` implements the repository against the client abstraction. The app is the composition root and binds `MonitoringRepository` to `LiveMonitoringRepository` with `@Binds`, and constructs the fake client and qualified process scope with `@Provides`. ViewModels depend only on `MonitoringRepository`. A dedicated use case is intentionally omitted because these calls currently contain no independent business rule; introduce one when it adds meaningful policy.

## Runtime walkthrough

1. The first Hilt ViewModel request creates the singleton repository and fake client. The repository starts one collector of the shared sensor stream in its injected application scope; `CoroutineStart.UNDISPATCHED` installs the collector before initialization returns.
2. Dashboard Start connects to the default simulated PulseLink One; Devices can scan and connect either fake device. `connect` starts a session and the state flow reports connection progress asynchronously. Stop or Disconnect cancels the session.
3. The client emits readings. The repository holds the latest 30 in memory, newest first. It exposes read-only `StateFlow` references, rather than mutable state or database entities. The dashboard filters that list to the currently connected device, calculates statistics on those retained values, and emits a combined immutable UI state.
4. The Compose route uses `hiltViewModel` and `collectAsStateWithLifecycle`. Collection pauses below the appropriate lifecycle state; ViewModel sharing uses `WhileSubscribed(5_000)` to avoid unnecessary mapping work after subscribers stop. The repository's ingestion collector remains active for the process-scoped session, independent of screen collection.
5. A scan is a cold flow collected once per user request by `DevicesViewModel`. Its job is lifecycle-owned by `viewModelScope`; repeated taps during a scan are ignored. Immutable scan state represents loading, results, and errors.

> Phase 5 replaces the in-memory reading list described below with Room-backed queries. See the Phase 5 notes for current behavior.

## Lifetime, limitations, and trade-offs

This phase uses a process-owned `SupervisorJob` and `Dispatchers.Default` for the fake client and repository. It is appropriate for the demo's single shared session, but it is not an Android background-execution guarantee. Navigation away does not stop a session; the process can be killed, all readings and preferences are lost, and no foreground service is started. The future optional service must define explicit ownership and obey background-start restrictions.

The list is bounded to 30 across devices. Switching devices filters that shared window, so returning to a previous device may show its retained readings until replaced or process death. Fake reading IDs are unique only within the current client instance and are used as Compose keys, not durable database IDs. Phase 5 must assign durable identities and move history/statistics to Room. The best-effort shared flow can drop events on overflow or without subscribers; the current single collector minimizes the latter, but does not establish reliable storage. Settings remain nonfunctional previews until DataStore. Device failures can be driven by injected scenarios in tests; developer controls are not yet wired.

`@ApplicationScope` is a qualifier, not a lifetime by itself. `@Singleton` on the provider/binding associates the object with the Hilt application component. The scope itself has a `SupervisorJob`; cancellation of one child need not cancel other children. Do not inject an Activity or a screen scope into this singleton. Android process death reclaims the process; production designs with a shorter-lived owner should explicitly cancel their scope and close their client.

## Verification

```shell
./gradlew :core:simulator:test :data:test :feature:dashboard:testDebugUnitTest :app:assembleDebug
./gradlew :app:installDebug
```

On an API 26+ emulator, tap Start on Dashboard, wait for the connection and first reading, and observe the trend and values. Stop, open Devices, scan, connect the second device, and return to Dashboard. Scan and connection are synthetic and need no Bluetooth permission or network. History explicitly states that persistence is unavailable. Verify rotation, back navigation, disconnect during connection, and system dark mode. An emulator was not available for automated runtime verification in this phase.

Tests use virtual time and fake dependencies for the simulator, repository and dashboard ViewModel. The ViewModel test installs a test Main dispatcher and cancels the ViewModel scope before resetting it. No claim is made that UI instrumentation, process-death behavior, or service behavior has been tested.

## Exercises

1. Add a use case that computes statistics for a selected device and test empty, single-value, and mixed-device inputs.
2. Test the Devices ViewModel's scan success, failure, cancellation, and repeated-tap behavior with a fake repository.
3. Design a UI-only session owner that stops monitoring when its explicit lifecycle ends; compare it with the future foreground-service owner.

Common mistakes: collecting a cold sensor flow from every screen; retaining an Activity in a process singleton; assuming `collectAsStateWithLifecycle` stops an independently owned producer; assuming a process scope survives process death; swallowing cancellation in a ViewModel; exposing mutable flows; and describing an in-memory buffer as persistent storage.
