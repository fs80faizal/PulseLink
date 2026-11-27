# Phase 7: WorkManager and offline fake sync

## Runtime flow

```text
Room unsynced rows → SyncWorker → SyncCoordinator → FakeRemoteSyncService
       ↑                                                     ↓
       └──────────── mark acknowledged rows synced ← fake receipt table
```

Settings offers **Sync now** and optional periodic work. Both default to `NetworkType.NOT_REQUIRED`: the fake service stores acknowledgement receipts in the local database, sleeps for simulated latency, and sometimes throws an `IOException`. It does not contact a real network, transfer data to another process, or act as a backend. Every seventh upload attempt and the next developer-injected upload fail transiently; this counter and debug flag are process-local. The debug action only affects the next nonempty upload.

`SyncCoordinator` takes at most 50 unsynced rows per batch and handles at most ten batches per execution. It writes receipts first, then marks the corresponding source rows synced. If interrupted between those operations, the next attempt sends the same IDs again. The fake remote inserts receipts with `IGNORE` on its primary key, making repeated delivery idempotent in this demo. If it reaches the batch limit, the worker retries to continue draining; exactly 500 rows can cause one harmless extra run. Worker cancellation is propagated, simulated transient `IOException` returns `Result.retry()`, and unexpected exceptions return failure. A real service needs authenticated transport, a server-side idempotency key scoped to an installation/account, and server-side durable deduplication: the local row ID and receipt table alone are not globally valid.

Room migration 2→3 adds the fake receipt table and leaves reading rows intact. Generated version 3 schema is exported. Receipts remain when history is cleared to avoid re-accepting old IDs, so this educational fake has unbounded receipt growth; a real retention strategy must match the server's idempotency window. SQLite-generated reading IDs are only unique inside this database. WorkManager scheduling is independent of the best-effort sensor stream: records lost before Room insertion cannot be synchronized.

## WorkManager and lifecycle

`SyncWorker` is a `CoroutineWorker` annotated `@HiltWorker`; its Android context and worker parameters are assisted, and Hilt supplies the coordinator. `PulseLinkApplication` supplies `HiltWorkerFactory` through `Configuration.Provider`; the manifest removes only WorkManager's default App Startup initializer. This lets WorkManager construct the Hilt worker after process recreation. Its work database persists schedule information, but the OS controls execution and work can be stopped and retried; neither exact timing nor uninterrupted execution is guaranteed.

One-time work uses unique name `pulselink-sync-now` and `KEEP`, so repeated taps do not enqueue another unfinished one-time chain. Periodic work uses a separate unique name and `KEEP`, with the 15-minute minimum interval. One-time and periodic executions can overlap; idempotent fake receipts handle repeat delivery. New readings appearing after an execution finishes await the next requested or periodic run. Periodic work is opt-in and persists when the app process dies; turn it off in Settings to cancel it. Backoff is exponential with an initial 30-second delay. WorkManager and system policy can delay execution beyond the requested time.

`WorkSyncScheduler` accepts `requireNetwork = true` and uses `NetworkType.CONNECTED` for a hypothetical network-backed configuration. The UI uses the fully offline default, and there is no real network-backed implementation yet. A network constraint only checks network availability; it does not guarantee server reachability. Re-enabling existing unique periodic work with `KEEP` does not update existing constraints; cancel and recreate it or use an appropriate update policy when adding a real mode.

WorkManager is for deferrable, persistent tasks, not the continuous sensor loop. AlarmManager is appropriate for time-based alarms when platform policy allows; an exact alarm has special restrictions and is not a substitute for retryable background work. A foreground service is for user-noticeable ongoing work with a notification and current platform restrictions; it is not a guarantee of uninterrupted execution. One-time requests run once when eligible; periodic requests recur no more frequently than WorkManager's minimum and are inexact. Neither automatically provides server-side exactly-once semantics.

## Verify

```shell
./gradlew :core:simulator:test :data:testDebugUnitTest :feature:dashboard:testDebugUnitTest
./gradlew :core:datastore:connectedDebugAndroidTest :core:database:connectedDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest :app:assembleDebug
```

Generate several readings, open Settings, and check the pending count. Tap Sync now while the emulator is offline: after the worker runs, pending should fall to zero. Generate more readings, enable Developer mode, choose **Fail next sync upload**, then request sync; the worker should retry according to WorkManager backoff and eventually synchronize. Enable periodic sync to schedule recurring work, and turn it off when finished. Actual scheduling times depend on the system. The tests construct the worker with a test factory, exercise success and retry, simulate a crash between fake acknowledgement and local marking, verify duplicate receipt prevention, validate migration from version 2, and verify Hilt's worker factory can create the worker. The app was installed and started on an emulator; the Settings interaction is a manual check.

## Exercises

1. Test overlapping one-time and periodic workers on the same batch and verify the fake remote stores one receipt per reading.
2. Add an explicit maximum retry policy and a permanent failure state for errors that cannot be fixed by waiting.
3. Replace local receipts with a fake service interface that returns per-record acknowledgements; test partial success and idempotency across process restart.

Common mistakes: using WorkManager for high-frequency streaming, assuming network availability means a server is reachable, marking rows synced before acknowledgement, retrying cancellation, using an in-memory deduplication set, assuming unique names prevent all overlap, and treating periodic work as an exact timer.
