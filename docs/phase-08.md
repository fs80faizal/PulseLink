# Phase 8: optional foreground monitoring

## Modes and ownership

```text
Visible UI → dashboard/device command → shared simulator session
      │
      ├─ UI-only: process lifecycle ON_STOP → disconnect
      └─ user starts background monitoring → foreground service owns session
                                                ↓
                               mandatory notification → Stop action → disconnect
```

`MonitoringSessionController` observes `ProcessLifecycleOwner`. If the app goes to the background without an active or starting foreground session, it disconnects UI-only monitoring. Process lifecycle has a deliberate delay around configuration changes, so rotation does not normally terminate the session; it is not a per-Activity callback. Returning to the app does not automatically restart UI-only monitoring.

The Settings button starts `MonitoringService` only in response to a user action while the app is visible. The service promotes itself immediately, then starts the default simulated device if there is no session. If a session is already connecting or connected, it reuses it. The client remains a singleton with one producer. Repeated start requests do not create separate sessions. Stop in the service notification or Settings disconnects and stops the service; disconnecting from Dashboard or Devices also causes the service to stop. If a service is unexpectedly destroyed while the UI is visible, the session can remain as UI-only; when backgrounded, the controller requests disconnect. Stop/cancellation is cooperative and process death can interrupt all in-memory work.

`MonitoringService` is a started service, returns `START_NOT_STICKY`, and cleans up its `SupervisorJob`-backed scope in `onDestroy`. Its connection observer ends the service when the session is manually disconnected. The ongoing notification is posted promptly on a low-importance channel and has an immutable PendingIntent for opening the app and another for stopping monitoring. The notification does not establish medical validity; this is synthetic data.

## Type, permissions and restrictions

The demo uses `specialUse` and declares `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, and `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`. This is an educational placeholder for a user-initiated simulated workload: it does not claim to satisfy the hardware or sensor prerequisites of `connectedDevice` or `health`. Android requires an appropriate foreground service type for recent targets; Google Play reviews the declared special-use case, so this choice is **not** a guarantee that a production or Play-distributed app would qualify. Reassess whether a foreground service is justified, and choose the real type and permissions for the real workload.

Apps targeting Android 12+ are generally restricted from starting foreground services in the background. The controller checks process visibility and catches rejected starts, but visibility can change between check and system call, so the OS remains authoritative. Android 14+ enforces the declared type and permission. The service reports a promotion failure in Settings. The `specialUse` type does not make a service immune to OS limits or user action. Android 15's documented six-hour background time budget applies to `dataSync` and `mediaProcessing`; it should not be generalized to every type.

On Android 13+, enabling optional alerts requests `POST_NOTIFICATIONS`. The service can start even if permission is denied, but it must still supply a foreground notification. When permission is denied, Android can surface the service in its foreground-service Task Manager even if the notification is absent from the drawer. The user's app notification preference controls optional connection-failure alerts, not the mandatory service notification. A disabled notification channel or OS permission can suppress optional alerts. The app does not override user channel choices.

## Service concepts

A **started service** receives `onStartCommand` and continues until stopped or killed; this implementation is started only and returns null from `onBind`. A **bound service** exposes an interface through `onBind` and normally lasts while clients remain bound; a service can be both started and bound. A **foreground service** is a started service promoted with a user-visible notification for qualifying ongoing work. Services run on the process main thread by default; coroutines move suspendable work out of lifecycle callbacks without creating a new process.

`START_NOT_STICKY` asks the system not to recreate the service solely for an old start after it is killed. `START_STICKY` may recreate it with a null intent; it does not restore app state or guarantee continuity. `START_REDELIVER_INTENT` asks Android to redeliver the last intent until the corresponding start is stopped. None survives every form of process death or user force-stop. This demo intentionally does not restart monitoring after process death. WorkManager persists deferrable sync requests separately.

Doze and App Standby constrain background work and network access. A foreground service can change process importance and some scheduling behavior, but it does not guarantee uninterrupted CPU, network, or sensor execution. Do not use a foreground service merely to evade background limits.

## Verify

```shell
./gradlew :app:connectedDebugAndroidTest :core:database:connectedDebugAndroidTest \\
  :core:datastore:connectedDebugAndroidTest :core:simulator:test \\
  :data:testDebugUnitTest :feature:dashboard:testDebugUnitTest :app:assembleDebug
```

For UI-only mode, start monitoring from Dashboard, send the app to the background, return after the process lifecycle stop delay, and confirm the device is disconnected. For foreground mode, open Settings, start background monitoring while the app is visible, background the app, and verify the session continues and a persistent notification is supplied. Stop it from the notification and verify the connection stops. Enable optional alerts and grant or deny Android 13+ notification permission, then simulate a connection failure with auto-reconnect disabled. With permission denied the foreground service may appear in Task Manager rather than the notification drawer. Test rotation, rapid start/stop, and process/user termination as well.

The emulator instrumentation tests start the service twice, background the Activity, verify the service remains running, request stop, and separately check UI-only disconnection on backgrounding. It starts a real simulated session and can add synthetic readings to demo history. It does not verify notification drawer visibility, permission-denial UI, OS process killing, all Android versions, or Play policy eligibility. Existing worker and database tests also run on the emulator.

## Exercises

1. Add a test that rotation does not disconnect a UI-only session.
2. Update the ongoing notification to display connection status with `onlyAlertOnce`; test its Stop PendingIntent and avoid emitting a notification for every reading.
3. Design a real BLE service ownership model with explicit start failure, connection handoff, process death, permission changes, and stale GATT callback handling.

Common mistakes: launching an FGS from the background without an exemption, waiting too long to call `startForeground`, treating notification permission as an FGS prerequisite, dropping the mandatory notification when a preference is disabled, using an Activity context in a singleton, equating a service with a thread, and assuming `START_STICKY` guarantees survival.
