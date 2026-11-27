# Phase 9: tests, debugging, and performance

## Test map

- `core:simulator`: virtual-time state transitions, scan cancellation, session replacement, timeouts, backoff, pause/resume, battery, multiple subscribers and callback adapter cleanup/error propagation.
- `data`: repository mapping, a simulated failed insert, and recovery on a later reading using fakes.
- `feature:dashboard`, `feature:devices`, `feature:history`: ViewModel state and commands with a test Main dispatcher, fake repositories and virtual time. History includes a 23-hour daylight-saving day.
- `core:database` and `core:datastore`: emulator tests for DAO operations, Room invalidation, migrations and settings persistence after store recreation.
- `app`: Compose screen and navigation tests, UI-only lifecycle behavior, foreground-service lifecycle, Hilt worker construction, worker success/retry/cancellation and idempotent fake upload, including overlapping workers.

```shell
./gradlew :core:simulator:test :data:testDebugUnitTest \
  :feature:dashboard:testDebugUnitTest :feature:devices:testDebugUnitTest \
  :feature:history:testDebugUnitTest :core:database:connectedDebugAndroidTest \
  :core:datastore:connectedDebugAndroidTest :app:connectedDebugAndroidTest \
  :app:lintDebug :app:assembleDebug :app:assembleRelease
```

Connected tests need an unlocked emulator or device. The service and UI-only lifecycle tests start a simulated session and can add synthetic readings to the app's history. JUnit reports are under each module's `build/reports/tests`; connected reports are under `build/reports/androidTests/connected`. Lint's app report is `app/build/reports/lint-results-debug.html`. Test results from an emulator do not establish behavior on all devices or Android versions.

The Compose test setup uses the existing Compose BOM and test APIs. The newer v2 test APIs are not available on this configuration's compile classpath; consider them when upgrading the Compose dependency set together. The debug app explicitly aligns AndroidX concurrent futures with work-testing, and androidTest pins stable Espresso 3.7.0: an older transitive Espresso referenced an input API removed in Android 17. These dependencies are for debug/instrumentation rather than the release app.

## Callback adapter and coroutine safety

`CallbackReadingAdapter.kt` demonstrates `callbackFlow`: registering is tied to each collection, callbacks call `trySend`, and `awaitClose` unregisters on cancellation or error. A bounded drop-oldest buffer prevents an unbounded backlog but can lose events; callers needing one shared registration must share the flow in a scope with a deliberate lifetime. The adapter is a focused example, not a real GATT implementation.

The fake client serializes session commands with a mutex. Once it begins cancelling an old job, it finishes that short cleanup and publishes a disconnected state in `NonCancellable`, even if the command's caller is cancelled. This avoids a cancelled child leaving the last state as Connected. `NonCancellable` is not appropriate around arbitrary work or long-running IO: it would delay shutdown and hide ownership problems. Cancellation before acquiring the mutex or during settings loading still propagates normally.

Worker tests confirm that a transient upload error returns retry, cancellation propagates, and repeated or concurrent delivery is deduplicated by the fake's local receipt table. This does not establish exactly-once delivery to a real service. The real service would need a server-owned idempotency design.

## Performance and limitations

History draws at most 120 evenly sampled points and remembers the resulting list across recompositions with unchanged inputs. Sampling retains endpoints but can omit short spikes; it is for an illustrative chart, not clinical analysis. Room still loads a whole selected day's rows and statistics and history are separate observable queries, so large histories need paging, aggregation or downsampling in the data layer and possibly a consistent transactional snapshot. Dashboard calculations use only its latest 30 saved rows.

No benchmark numbers or performance gains are claimed. For production measurements use a profileable release build, Macrobenchmark cold/warm startup and scroll tests on representative physical devices, and Android Studio profiling/tracing. Inspect recompositions and allocations before adding `derivedStateOf` or memoization; `remember` does not make IO safe during composition. Emulator timings are not representative of hardware.

Current gaps include automated notification-permission denial and notification-action tests, process death/user force-stop behavior, fold/hinge-aware placement, exhaustive migration paths on every supported platform, WorkManager scheduler/constraint integration tests, release shrinking, accessibility and localization review, and a durable ingestion retry queue. The simulator and fake remote are not medical or production BLE systems. The foreground service's special-use eligibility is subject to policy review.

## Exercises

1. Add a test for cancellation between a fake remote acknowledgement and local `markSynced`; ensure a retry preserves one receipt per ID.
2. Add an Android test that denies notification permission and verifies foreground service behavior without asserting that a notification is visible in the drawer.
3. Replace full-day history loading with a paged or aggregated query; use a real-device benchmark to compare startup, scrolling and memory before and after.

Common mistakes: using real delays in coroutine unit tests, mixing test schedulers, resetting Main while ViewModel jobs remain active, asserting exception object identity when coroutine stack-trace recovery may copy it, leaving hot-flow collectors running, treating a small buffer as durable storage, and claiming performance improvements without measurements.
