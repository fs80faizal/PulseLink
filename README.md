# PulseLink

PulseLink is an **offline educational Android app** that simulates a wearable heart-rate sensor. It uses no Bluetooth hardware, backend account, cloud credentials, or network for the default demo. All readings are synthetic and are **not for medical use**.

The project explores Compose, Material 3, Hilt, coroutines and Flow, Room, DataStore, WorkManager, and an optional foreground service. It is a learning project with real limitations, not a production medical application. Read the [architecture and system-design review](docs/phase-10.md) for the full audit.

## Setup and run

1. Open this directory in Android Studio with an AGP 9.4-compatible version and select JDK 17 or newer for Gradle.
2. Install Android SDK Platform 37 and the SDK Build Tools through SDK Manager. Sync Gradle; the first build needs network access to download its tools and libraries.
3. Run the `app` configuration on an API 26+ Android emulator or device. Apple Silicon emulators should use an appropriate arm64 image. The installed app runs offline.
4. On Dashboard, tap **Start monitoring**, or scan and connect a simulated device from Devices. Readings that reach Room appear in History. Use Settings to change theme and simulator options, inject failures, sync to the on-device fake remote, or explicitly start optional foreground monitoring.

```shell
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

A foreground service must be started while the app is visible. The demo's `specialUse` service type is an educational example and is not an assertion of eligibility for Play distribution. A notification is required for the service even when optional alerts are disabled. The fake remote never sends data off-device.

## Project structure

```text
app/                  Hilt composition, navigation, WorkManager, optional service
core/designsystem/    Material 3 theme and reusable Compose components
core/database/        Room entities, DAO, migrations and exported schemas
core/datastore/       Preferences DataStore implementation
core/simulator/       Fake BLE state machine, sensor generator and coroutine lab
domain/               Plain Kotlin models and interfaces
data/                 Repository implementation and Room/domain mapping
feature/dashboard/    Live dashboard UI and ViewModel
feature/devices/      Device scan/connect UI and ViewModel
feature/history/      Date-filtered history UI and ViewModel
feature/settings/     Preferences, debug controls and sync actions
```

See [Phase 10](docs/phase-10.md) for dependency direction, pattern trade-offs, a BluetoothGatt replacement path, interview questions and a production-readiness audit. Earlier [phase notes](docs/phase-01.md) document the incremental implementation; [Phase 9](docs/phase-09.md) contains the test map and debugging guide.

## Verify

```shell
./gradlew :core:simulator:test :data:testDebugUnitTest \
  :feature:dashboard:testDebugUnitTest :feature:devices:testDebugUnitTest \
  :feature:history:testDebugUnitTest :core:database:connectedDebugAndroidTest \
  :core:datastore:connectedDebugAndroidTest :app:connectedDebugAndroidTest \
  :app:lintDebug :app:assembleDebug :app:assembleRelease
```

Connected tests need a running, unlocked emulator or device. Service/UI lifecycle tests start simulated sessions and may add synthetic readings to demo history. A release APK built by this project is not a signed distribution.

## Current limits

- Sensor ingestion is best effort: events dropped before Room or failed inserts are not retried. Only committed readings persist.
- The sync service and idempotency receipts are local simulations, not a real server or an exactly-once delivery guarantee.
- Foreground services and WorkManager do not guarantee uninterrupted or exact execution; notification permission and Android background restrictions apply.
- History loads a whole day, and width-adaptive navigation does not yet account for physical fold hinges. Accessibility, localization, privacy, security, real-device performance and policy reviews remain outstanding.
- There are no real BLE APIs, glucose simulation, production backend, durable ingestion queue, or release signing configuration. Developer controls are available in this learning build and need restriction before release.

## Foldable cover-screen behavior

PulseLink retains navigation state when Android recreates its activity during a display change. Whether the **device itself locks or shows a swipe-to-continue screen when folded** is controlled by Android and the device manufacturer, not by an ordinary app. If available, open Android **Settings → Display → Continue using apps on fold** and select **Always**. On supported Samsung devices, look for **Continue apps on cover screen** instead; wording and availability vary by model. This is a device-wide preference and may keep other apps visible after folding too.

Some emulator system images do not expose or honor this option. In that case, fold the emulator and dismiss its lock screen to return to the app, or use an emulator image that exposes the setting. The app does not bypass the user's lock screen or hold the screen awake solely to change fold policy.
