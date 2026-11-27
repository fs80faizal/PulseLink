# Phase 10: architecture review and system design

## What is running

PulseLink is an offline educational simulation, not a medical product. A fake wearable produces bounded synthetic heart-rate, battery, RSSI and time values. A single process-owned repository collects the simulated live stream, inserts received readings in Room, and exposes Room query flows. Compose screens collect ViewModel state with lifecycle awareness. Settings are stored in Preferences DataStore. A manually requested or opt-in periodic Worker sends unsynced rows to an on-device fake remote. An optional user-started foreground service can own a simulated session; ordinary UI-only sessions disconnect when the app backgrounds.

```text
             ┌──────────── app: composition root / Hilt / navigation ─────────────┐
             │                    │                     │                       │
      feature screens        foreground service      WorkManager                 │
             │                    │                     │                       │
          ViewModels ─────────────┴──> domain     SyncCoordinator → fake remote  │
                                        ↑                    │                  │
                                   data repository ──────────┼→ Room            │
                                        │                    └→ fake receipts   │
                               BleDeviceClient                                  │
                                        ↑                                       │
                            core:simulator (fake)                                │
             └──────────────────────────────────────────────────────────────────┘

Settings UI → SettingsRepository → core:datastore
```

The app is the composition root and depends on feature modules, domain, data and implementation modules. Feature screens and ViewModels depend on domain abstractions and the design system, not DAOs. The JVM-only domain depends on Kotlin/coroutines, not Android. Data depends on domain and database. The fake simulator depends on domain. The sync coordinator and fake remote currently live in `app` and use the DAO directly; this is workable for a teaching demo but moving sync contracts and implementation behind a data-layer boundary would improve separation. A dependency arrow expresses who knows whose API, not the direction in which data flows at runtime.

```text
Fake sensor → BleDeviceClient → LiveMonitoringRepository → Room
    → DAO Flow → domain mapping → ViewModel StateFlow → Compose
```

The repository begins its one live collector eagerly under an application-owned scope. Dashboard and History independently collect Room-backed data; extra UI subscribers do not start extra sensor loops. This is offline-first for **committed readings**. It is not a lossless stream: SharedFlow can drop before insertion, failed inserts are not retried, and process death can interrupt in-flight work.

## Module inventory

| Module | Responsibility |
| --- | --- |
| `app` | Application, navigation, Hilt graph, service, worker and fake sync scheduler |
| `domain` | Plain Kotlin models and repository, settings, device and sync contracts |
| `data` | Room-backed monitoring repository and mappers |
| `core:database` | Room entity, DAO, schemas and migrations |
| `core:datastore` | Preferences DataStore implementation |
| `core:simulator` | Fake BLE session, callback adapter and coroutine lab |
| `core:designsystem` | Material 3 theme, common cards and trend component |
| `feature:*` | Dashboard, device manager, history and settings UI/ViewModels |

`core:common`, `core:testing`, separate domain submodules, and build logic are not currently present. They were not added without a concrete boundary; tests currently use module-local fakes. There are no standalone use-case classes yet: ViewModels call repository abstractions because current orchestration is small. Extract a use case when it owns reusable business policy, such as device-specific statistics or validated session selection, rather than a pass-through wrapper.

## Runtime ownership, DI, and failure boundaries

Hilt generates the graph at compile time. `@HiltAndroidApp` establishes the application graph; `@AndroidEntryPoint` enables Activity/Service injection. Constructor-injected classes declare their dependencies. `@Binds` maps interfaces to implementations, while `@Provides` builds objects requiring a builder or external arguments, including Room, DataStore, the fake client and application scope. `@ApplicationScope` distinguishes the injected process scope; the qualifier alone does not create or own the scope. The scope has a `SupervisorJob`, and its owner controls cancellation. No Activity is retained by a singleton.

- `SingletonComponent` lives with the application component **in one process**, not the whole JVM, across reinstalls, or across multiple processes.
- `ActivityRetainedComponent` spans Activity recreation for an Activity's retained lifetime.
- `ViewModelComponent` is a child of ActivityRetained and lasts for one ViewModel; `@ViewModelScoped` instances are shared within that ViewModel's graph, not between ViewModels.
- `ActivityComponent` tracks one Activity instance and is recreated on rotation; `ServiceComponent` tracks one service instance.
- Parent bindings can be used by child components; a singleton cannot depend on an Activity-scoped binding from a child. Hilt detects missing, duplicate, incompatible scope, and many dependency-cycle errors at build time. Field injection is necessary at Android-created entry points; constructor injection makes ordinary classes explicit and testable.

This project demonstrates `@ApplicationScope`, `@Singleton`, `@Binds`, `@Provides`, application context and Hilt ViewModels. It does **not** yet demonstrate two separately qualified implementations of the same interface or `@ViewModelScoped`; those remain useful exercises rather than claimed deliverables. The `specialUse` service type is an educational placeholder and Play policy eligibility is not established.

## Design patterns in this project

| Pattern | Problem and current location | Alternative and consequence of omitting it |
| --- | --- | --- |
| MVVM | ViewModels combine data and expose UI state; Compose renders it. | A presenter or unidirectional reducer also works; putting IO and state transitions in composables complicates lifecycle and tests. |
| Repository | `MonitoringRepository` hides Room and the device client from features. | Direct source calls can work for a small app but couple UI to storage and hardware details. |
| Singleton | Hilt scopes one repository/client/database per app component. | Explicit owner objects work; uncontrolled multiple clients can duplicate sessions. Singleton scope is not global process management. |
| Factory | `HiltWorkerFactory` constructs workers needing dependencies. | A custom `WorkerFactory` is valid; default reflection cannot supply the worker's injected coordinator. |
| Builder | Room and WorkManager builders assemble validated configurations. | Constructors/config objects work; many optional positional arguments are harder to read and evolve. |
| Observer | Room Flow, StateFlow and lifecycle-aware collection propagate changes. | Explicit callbacks work; manual registration/cleanup is easier to leak or desynchronize. |
| Strategy | `ExponentialBackoff` and injectable `ConnectionScenario` vary retry timing and outcomes. | A simple branch is fine for one behavior; hard-coded policies are harder to test or replace. |
| State | Sealed `ConnectionState` models connection phases. | Enum plus data is possible; scattered booleans allow contradictory combinations. |
| Facade | `MonitoringRepository` offers a narrow entry point over device and storage operations. | UI can depend on both sources, but then coordinates their lifetimes and exposes infrastructure concerns. |
| Adapter | `readingFlow()` converts callbacks into Flow. | Manual callback consumers are possible; each must implement cancellation and listener removal correctly. |
| Dependency injection | Hilt assembles production objects and tests substitute fakes. | Manual constructor wiring is a good alternative in smaller apps; hidden global lookups make ownership and tests harder. |

## Coroutines and Flow study map

The production client owns a child `SupervisorJob`, starts one session with `launch`, serializes commands with a mutex, and cancels and joins old work. Parent cancellation propagates into the session. A short `NonCancellable` cleanup completes state transition after cancellation has begun; never use it for unbounded work. `StateFlow` holds the latest connection state and conflates rapid changes. The bounded `SharedFlow` broadcasts live events and can drop readings. `combine`, `map`, `catch` and `stateIn` are used in repositories and ViewModels. Lifecycle-aware UI collection stops observation when the screen is inactive; it does not stop a process-owned producer.

`core/simulator/src/main/kotlin/com/pulselink/learning/CoroutineLab.kt` contains separately testable examples, intentionally not inserted into the app's runtime pipeline:

- `loadTogether`: `coroutineScope` plus `async/await`; independent calls run concurrently and one failure cancels siblings.
- `loadIndependently`: `supervisorScope` lets independent results succeed or fail separately, while rethrowing `CancellationException`.
- `decodeOffCaller`: `withContext` accepts an injected dispatcher for genuinely blocking work.
- `filteredSearchTerms`: `map`, `debounce`, `filter` and `distinctUntilChanged`; debounce is for a changing query, not mandatory for sensor events.
- `retryTransient`: `retryWhen` retries bounded `IOException`s and propagates other failures.
- `shareLive`: bounded upstream buffer plus `shareIn`, sharing a producer while subscribers exist. It is best-effort, not durable.
- `SupervisedLearningScope`: an explicitly owned `SupervisorJob` and `CoroutineExceptionHandler`; close the owner. A handler observes uncaught `launch` failures and is not a substitute for catching an `async` failure at `await`.

`CallbackReadingAdapter` shows `callbackFlow`, `trySend`, and `awaitClose`. Each collection registers separately unless shared; cleanup happens on completion/cancellation. The buffer can drop data, so an actual BLE adapter must define an ingestion/backpressure strategy rather than silently assuming losslessness. The tests use Turbine, `runTest`, a common scheduler, and injected clocks/randomness. Avoid GlobalScope, raw threads, blocking Main, collecting indefinitely from an unmanaged scope, and catching cancellation as a normal error.

## Replacing the fake with BluetoothGatt

No Bluetooth permissions or hardware are needed today. For a real implementation:

1. Rename simulator-specific domain types such as `SimulatedDevice`; distinguish a transient source-event identity from a durable Room row ID. Define connection, scan and reading errors and ordering semantics independent of Android.
2. Add an Android BLE data-source module implementing the contract. Model adapter disabled, unavailable hardware, permission denial, scan throttling and cancellation. Request the permissions appropriate to the device API and actual use: Android 12+ uses runtime Nearby Devices permissions such as `BLUETOOTH_SCAN` and `BLUETOOTH_CONNECT`; older scanning requirements differ. Use `neverForLocation` only if its assertion is true and account for its filtering consequences. Do not add unused permissions to the simulator.
3. Bridge scan callbacks with `callbackFlow` and stop scanning in `awaitClose`. Define timeout, concurrency, deduplication and what a scan collector cancellation means.
4. Connect via `connectGatt`; manage `BluetoothGattCallback` state, discover services after connection, select the correct service/characteristic UUIDs, enable local notifications and write the client configuration descriptor. Decode notifications and device timestamps with a documented byte order and validation. Check every operation's initiation and callback status.
5. Serialize GATT operations; correlate callbacks with the active connection generation and ignore stale callbacks. Close each GATT instance on every terminal path. Define retries with capped jitter and a user-visible reason, and distinguish manual disconnect from transient link loss.
6. Decide explicit backpressure, stable source-event identifiers, durable ingestion, idempotent writes and duplicate handling. Test callback order, duplicate callbacks, disconnect during setup, permission revocation, adapter-off and process death with fakes and actual devices.
7. Reevaluate background ownership and the correct foreground-service type or companion-device APIs under current platform and Play policies. Follow current Android docs rather than assuming this demo's `specialUse` applies to real hardware.

Official references: [Bluetooth permissions](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions), [GATT service discovery and transfer](https://developer.android.com/develop/connectivity/bluetooth/ble/transfer-ble-data), and [background BLE guidance](https://developer.android.com/develop/connectivity/bluetooth/ble/background).

## Production-readiness audit and priorities

1. **Delivery and identity:** the SharedFlow and insert path can lose readings; no durable queue or retry exists. A local fake receipt table and per-database row IDs do not establish real backend idempotency. Implement a transactional outbox, stable source and upload IDs, and remote acknowledgement protocol before making durability claims.
2. **Privacy and safety:** values are synthetic; the app is not a medical product. Real health data would require a separate privacy, retention, backup, encryption, access-control and regulatory review. Do not treat demo labels or local storage as a compliance solution.
3. **Background operation:** process-scoped coroutines and an FGS are not execution guarantees. Test permission denial, Android task-manager stop, process death, notification actions and background-start restrictions across devices. Verify any Play FGS declaration.
4. **History and UI:** full-day lists can grow large, separate history/statistics queries can momentarily differ, and chart sampling can omit spikes. Add paging/aggregation, a consistent snapshot if needed, accessibility labels, localization, proper icons and fold/hinge-aware layout. Width switching alone is not full foldable support.
5. **Testing:** tests cover meaningful behavior but not every edge. Missing areas include scheduler/constraint integration, notification denial/action, every supported migration and Android API, device rotation, release shrinking, app process death and real BLE. There are fakes and Turbine, but no MockK examples or broad UI coverage yet.
6. **Graph and domain:** move sync implementation out of `app`, separate simulator control from production contracts/build variants, demonstrate two qualified implementations and ViewModel scope if educational value warrants it, and add real use cases only where policy justifies them.
7. **Observability and release:** injected failures are surfaced in simple UI messages, but structured logging, analytics policy, CI, dependency upgrades, signing and performance baselines need deliberate work. Lint currently reports dependency-update and unused-resource warnings; do not equate a successful debug build with production readiness.

## Practice system-design interview

Ask the interviewer for device counts, measurement rate, background and retention expectations, acceptable loss/latency, and offline duration. Draw the app/OS/device/backend boundaries and identify the source of truth. State consistency and delivery guarantees separately. Then discuss connection state, lifetimes, reconnection, GATT sequencing, storage schema/indexes, backpressure, sync idempotency, observability, privacy, testing and failure recovery. Estimate: at one reading every two seconds, one device generates 43,200 readings/day before metadata and database/index overhead; measure storage and workload rather than relying on that raw count alone. For a real device, clarify whether it buffers measurements while the app is absent and how the app detects gaps.

## Interview questions and concise answers

1. **What is the source of truth?** Room for committed readings; the current SharedFlow before Room is best-effort and can lose events.
2. **What does structured concurrency buy?** Ownership, cancellation propagation and predictable completion of child work. A manually created scope still needs a named owner and cancellation.
3. **StateFlow versus SharedFlow?** StateFlow retains one current value with equality-based conflation; SharedFlow supports configurable replay/buffering for broadcasts and has no inherent persistence.
4. **Why not collect a cold hardware flow in every screen?** Each collector may register callbacks or start operations independently. Share under an explicit owner, while documenting replay and backpressure.
5. **What is the difference between `coroutineScope` and `supervisorScope`?** Ordinary child failure cancels siblings; a supervisor isolates child failure, but uncaught `launch` errors still require handling and cancellation still propagates from the parent.
6. **Why can catching `Exception` be wrong?** `CancellationException` is an exception; rethrow it so lifecycle cancellation is not converted into success or retry.
7. **Why keep entities out of UI?** Schema and infrastructure changes should not force presentation/domain changes; mappers provide the boundary.
8. **How does Room update Compose?** An invalidated table causes a query Flow to re-run; mapping and ViewModel state emit updated values observed by Compose.
9. **How do you avoid duplicate uploads?** Stable idempotency keys and durable server-side deduplication; mark local rows only after acknowledgement. Unique work alone does not deliver exactly once.
10. **What happens on process death?** In-memory sessions and pending uncommitted events disappear; committed Room and DataStore data remain, and WorkManager can reschedule persisted work subject to OS rules.
11. **How do you model GATT operations?** Serialize operations, wait for the matching callback/status, bound timeouts, and reject stale generation callbacks.
12. **Why does a foreground service need a notification?** It makes ongoing user-visible work apparent; it does not eliminate OS restrictions or guarantee continuity.
13. **Why is the current daily filter DST-safe?** It computes each boundary from the local calendar date and the next date in the device time zone, rather than adding 24 hours.
14. **How does Hilt detect a scope mismatch?** Generated graph validation rejects a dependency that cannot be provided in the requesting component's lifetime.
15. **How would you test a permission race?** Change or revoke permission between the pre-check and operation, assert the exception becomes a visible, recoverable state, and run on relevant platform versions.
16. **Why cap retry delay and add jitter?** A cap limits waits; jitter reduces synchronized retry bursts from many clients.
17. **Why are separate statistics and history Flows potentially inconsistent?** They can emit at different times after invalidation. Derive one from a snapshot or query both transactionally when atomic display matters.
18. **What would you profile first?** Measure actual startup, scrolling, allocation and query costs on representative physical devices before changing architecture or adding memoization.

## Independent exercises

1. Add a domain use case for a selected device's daily statistics, including tests for no data and multiple devices; decide whether the query needs a transactionally consistent snapshot.
2. Add a real debug-only pair of qualified clock implementations, plus a ViewModel-scoped collaborator; write tests demonstrating lifetimes and avoid introducing them into runtime without a real need.
3. Design and implement a bounded durable ingestion queue and server idempotency contract. Test crash before local commit, after fake acknowledgement, and before local sync marking.

## Verification

Run the full command in `docs/phase-09.md`, then study the automated test reports and the remaining gaps. `:core:simulator:test` includes the coroutine lab; it uses virtual time rather than real delays. `:app:lintDebug` reports warnings for available dependency upgrades and an unused resource. Emulator tests and a release build do not replace real-device, process-death, performance, security or policy validation.
