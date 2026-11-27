# Phase 5: Room persistence and history

## Architecture and runtime flow

```text
Fake BLE SharedFlow → LiveMonitoringRepository → SensorReadingDao.insert
                                                       ↓
                                       SQLite / Room invalidation
                                                       ↓
                    DAO query Flow → repository mapping → ViewModel → Compose
```

`core:database` owns the entity, DAO, SQL, database, and migration. `data` maps between the Room entity and the domain `SensorReading`; feature code never imports a DAO or entity. Hilt creates a single database with application context and provides its DAO. The domain remains a plain Kotlin module. The repository collects readings once in its process scope, inserts each into Room, and reads back through Room flows. Room is the source of truth for displayed readings; the latest 30 database rows feed the dashboard. Its statistics filter that shared window to the connected device, not all historical rows for that device.

## Database and Room concepts

`SensorReadingEntity` stores the timestamp as epoch milliseconds, device ID, heart rate, battery, RSSI and a `synced` flag. Room assigns the row ID, so the simulator's process-local ID is not reused as a durable primary key. Time and device/time indexes support ordered time-range and device/time queries. More indexes speed some reads but cost storage and write work; measure actual query plans before adding more.

The DAO supports single and batch insert, latest, all/recent/range Flow queries, aggregate statistics, deletion before a cutoff, and clear. The date interval is inclusive at the start and exclusive at the end. Room executes suspend DAO work asynchronously; do not use `allowMainThreadQueries` to make synchronous disk IO appear convenient. `@Insert` on a list is a transactional batch; for multi-step updates that must be atomic, use a Room transaction. Room's invalidation tracker re-runs affected observable queries after writes. A query may re-run even when the selected result has not changed; add `distinctUntilChanged` if measurement shows redundant UI work.

History selects a calendar date. Its ViewModel calculates start of that day and start of the next day in the device time zone, so daylight-saving days need not be 24 hours. `flatMapLatest` cancels the old date query when the date changes. SQL computes daily count, average, minimum, and maximum. The trend and stable-key list display rows for that date. A picker selects dates; sorting reverses the already returned day. This loads the whole day and is suitable for the current low-frequency simulator; a high-volume production history should use paging or bounded downsampling. The history and statistics are separate observable queries and may briefly reflect different invalidation emissions; use one transactional snapshot or derive one from the other if a strictly consistent combined display is required.

## Migration and schemas

The current schema is version 2, exported in `core/database/schemas`. The manually defined 1→2 migration adds `synced INTEGER NOT NULL DEFAULT 0`, preserving old rows. Version 1 is a **hypothetical teaching schema** with the same fields and indexes except `synced`: phases 1–4 did not ship a Room database. The instrumentation test creates that v1 schema manually, inserts a row, opens it via Room with the migration, and checks the row and default. Room validates the resulting v2 schema on open. There is no fabricated exported v1 schema; future real schema versions should retain their generated JSON files in source control and use migration tests for each supported upgrade path. Do not use destructive fallback when data preservation is expected.

The sync flag only prepares the schema; it does not perform upload or provide deduplication. A later worker needs a stable upload ID and explicit idempotency strategy.

## Failure and durability limits

A failed insert sets a visible storage error; that specific event is lost, and the next event is attempted. This is not a retry queue. The client's bounded best-effort SharedFlow may also drop events if its buffer overflows. Room persists successful inserts across process death, but it cannot recover data that was never received or committed. A production telemetry ingestion pipeline must explicitly handle overload, retry, idempotency, and process death. If an observable Room query fails, the history screen exposes a retry action. No actual database fault injection screen exists yet.

## Verify

```shell
./gradlew :core:simulator:test :data:testDebugUnitTest :feature:dashboard:testDebugUnitTest
./gradlew :core:database:connectedDebugAndroidTest :app:assembleDebug
./gradlew :app:installDebug
```

Start monitoring, wait for several readings, stop monitoring, and open History. Select today and check count and values; change sort order and pick a date with no readings. Force-stop and relaunch; saved history should remain. Device time zone determines the day boundary. Clearing history and settings controls arrive in Phase 6. The DAO and migration instrumentation tests run on a connected emulator; repository tests use a fake DAO and coroutine test scheduler.

## Exercises

1. Add tests covering dates across a daylight-saving transition and readings exactly at both range boundaries.
2. Add a repository command to clear history and wire it to Settings with a confirmation UI in Phase 6.
3. Design an ingestion queue with bounded backpressure, persistent retry and an idempotency key. Explain what happens if the process dies before and after the Room transaction commits.

Common mistakes include exposing entities to UI, using local wall-clock timestamps without zone information, ordering only by a non-unique timestamp, claiming a SharedFlow buffer is durable, changing a schema without a migration, treating a sync flag as exactly-once delivery, and creating an Activity-scoped database.
