# Phase 3: simulated BLE session

## Scope and ownership

`core:simulator` is a plain Kotlin/JVM module with no Android or Bluetooth APIs. In Phase 4 its contract and models moved to the domain module, and the app connects the implementation through Hilt; see the Phase 4 notes for current behavior.

A caller provides a parent `CoroutineScope`. The client creates a child `SupervisorJob`; cancellation of the parent cancels the session, while `close()` explicitly releases the client and is terminal. A future repository/session owner must call `close()` during its own teardown. A process-scoped owner may live until process death; a UI-only session needs a shorter-lived owner. Never pass an Activity into this object.

## State machine and code walkthrough

```text
scan (cold Flow; independent of connection)
Disconnected → Connecting → DiscoveringServices → Connected → readings
                     │                              │
                     └─ failure/timeout             └─ link loss
                               ↓
                      Reconnecting → Connecting
                               ↓ retries exhausted
                            Failed
Any active session → manual disconnect → Disconnected
```

`BleDeviceClient.kt` defines immutable device and reading models, observable connection state, and a hot reading stream. `connect` schedules a session and returns; observe `connectionState` for its result. Scanning is a cold flow: each collection simulates a new scan, and cancellation interrupts its delays. Scanning does not change connection state and can be collected independently.

`FakeBleDeviceClient` serializes connect, disconnect, simulated link loss and close using a mutex. It cancels and joins the old session before starting a new one, so a cancelled job cannot subsequently overwrite a newer session's state. `runSession` owns state transitions and uses cancellable delays and a timeout. Cancellation is rethrown; an unexpected exception is reported as `INTERNAL_ERROR`. A manually disconnected session is cancelled instead of retried. Link loss and transient connection failures may retry, bounded by `maxReconnectAttempts`. A successful connection resets the retry budget; a later link loss starts a fresh budget. The attempt number continues increasing for the lifetime of a session.

`SensorGenerator` makes bounded random walks around a plausible resting heart rate and fluctuating RSSI. These values are synthetic; they are not medical measurements. Battery declines at a configurable reading count and remains in memory across reconnections to the same fake device. Time comes from an injected `Clock`; deterministic tests inject a seeded random source and virtual-time scope.

`MutableSharedFlow` has no replay and a bounded buffer with `DROP_OLDEST`: multiple subscribers receive events from one session rather than starting independent producers. With no subscriber, live readings are discarded. A slow subscriber may miss data. This is an explicit best-effort demonstration, **not** a durable measurement pipeline; Phase 4/5 must establish an owned ingestion path and decide how to handle backpressure and process death before claiming complete history. `StateFlow` instead retains the latest connection state and can conflate rapid intermediate transitions for slow observers.

`ExponentialBackoff` doubles a one-based retry delay with saturation at a cap and guards against overflow. This deterministic example has no jitter; add bounded jitter in real deployments to avoid synchronized retry storms. The scripted `ConnectionScenario` produces success, failure, or timeout on each attempt. It is an injection seam for tests, not a UI developer-mode implementation.

## Mapping to actual BLE

A real adapter would wrap `BluetoothLeScanner` callbacks for discovery, call `BluetoothDevice.connectGatt`, interpret `BluetoothGattCallback` connection changes, call `discoverServices`, find a service and characteristic, enable notifications locally and write the CCC descriptor, and decode characteristic notifications into domain readings. `callbackFlow` can bridge callbacks, with `awaitClose` unregistering callbacks and closing GATT; the adapter must check callback results, serialize GATT operations, manage permissions and Android version differences, and handle stale callbacks and races. The fake's timed states are a teaching model, not a complete GATT protocol emulator. A separately testable callback adapter and real-device permission handling will be added when those concerns have a consumer.

## Verification and exercises

```shell
./gradlew :core:simulator:test :app:assembleDebug
```

Tests use `runTest`, one scheduler and virtual delays. They cover scan timing/cancellation, shared subscribers, battery drain, timeout/retry, reconnect, manual disconnect, unknown devices, unexpected errors, generator bounds, and capped backoff. No emulator is required. Phase 4 connects the module to the dashboard and device screens; see the Phase 4 verification steps.

1. Add a seeded bounded jitter strategy and test its range and cap without real delays.
2. Add a test that replaces a connecting session with another device, then advance time to prove the old job cannot overwrite the new state.
3. Design a lossless ingestion path to Room: consider backpressure, bounded capacity, process death, and how to signal overload instead of silently dropping events.

Common mistakes: starting one sensor loop per collector; catching cancellation as an ordinary error; using `GlobalScope`; allowing an old callback to update a new session; holding a mutex while waiting on work that itself needs that mutex; assuming SharedFlow replay or durability; and forgetting to cancel GATT callbacks or session ownership. `cancelAndJoin` is safe here because the session job does not acquire the command mutex.
