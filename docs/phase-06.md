# Phase 6: DataStore and developer controls

## Responsibilities and data flow

```text
Settings UI → SettingsViewModel → SettingsRepository → Preferences DataStore
                                                  ↓
                        AppViewModel → Material theme
                        Fake BLE client → next-session options
```

`domain/AppSettings.kt` defines typed defaults, the settings interface, and simulator/debug controls without Android dependencies. `core:datastore` translates Preferences keys into that model. The app creates one Preferences DataStore using a top-level delegate and binds its implementation with Hilt. Only one DataStore instance may operate on a particular file in one process. Each `edit` is an atomic serialized update; consumers observe committed snapshots through `Flow`.

The root `AppViewModel` observes the theme and selects system, light, or dark. `SettingsViewModel` observes stored preferences with lifecycle-aware Compose collection and reports read/write failures rather than silently claiming an update succeeded. The theme falls back to system if reading settings fails; the settings screen offers retry. DataStore validates write ranges, and reading unknown enum names or out-of-range stored numeric values falls back safely. Preferences DataStore is suitable for a small set of independent keys; Room remains appropriate for queryable records.

## Behavior and ownership

- Theme changes apply while the app is open and persist across restarts.
- Reading interval and auto reconnect are read at the beginning of a manually started connection. Reconnect attempts in the same session retain that snapshot. Change either setting, then disconnect and reconnect to apply it.
- Battery changes are persisted as the starting battery for a new session and are sent to an active simulated session. Simulated drain changes the active device battery; it does not rewrite the saved starting value.
- Phase 8 uses this preference for optional connection-failure alerts and adds the notification permission request and optional foreground service; see the Phase 8 notes.
- Clear history asks for confirmation and calls the repository, which clears Room. If monitoring is active, subsequent readings can immediately repopulate history.
- Reset simulation disconnects the active session, clears pending simulator/debug faults, restores the selected starting battery to 84%, and resets fake device state. It does not delete history or reset unrelated user preferences. Reset updates the simulator and DataStore separately, so a storage error can leave them temporarily out of sync and is reported.
- Developer mode is persisted. Its controls include single reading, pause/resume, link loss, next-attempt timeout, low battery, sensor error, next database insert failure, and reset. Link loss and sensor error follow the configured retry policy. A forced timeout affects only the next connection attempt; auto reconnect may then succeed. Phase 7 adds sync-failure injection; see the Phase 7 notes.

The fake serializes user commands with its command mutex and delivers connected-session events through a bounded channel. The stream job remains the sole producer. Manual readings work while paused. Developer actions are simulations, not actual Bluetooth or database faults. A simulated failed insert is lost; subsequent inserts continue. Debug controls are educational and available in this build when developer mode is enabled; a production release should restrict them appropriately.

## Verify

```shell
./gradlew :core:simulator:test :data:testDebugUnitTest :feature:dashboard:testDebugUnitTest
./gradlew :core:datastore:connectedDebugAndroidTest :core:database:connectedDebugAndroidTest :app:assembleDebug
./gradlew :app:installDebug
```

Select Dark and change an interval, force-stop, relaunch, and verify both persisted. Disconnect and reconnect to apply the interval. Turn on Developer mode, connect a device, pause, generate one reading, and resume. Set low battery and inspect the dashboard. Trigger next-insert failure and verify a storage error appears; the failed reading is not retried. Test clear-history confirmation and empty state. Toggle auto reconnect off, reconnect, and simulate link loss; the session should end in failure rather than retry.

The DataStore instrumentation test recreates the store against the same temporary file and verifies settings survive. Simulator unit tests use virtual time and cover pause, manual readings, live battery, and timeout. Database instrumentation tests remain in place. The app was installed and started on an emulator; the interactive settings scenarios above remain manual verification steps.

## Exercises

1. Change simulator configuration to apply interval changes during an active session. Define whether changing the interval restarts the current timer, then test it with virtual time.
2. Add a retry action for a settings write failure and test the UI state without swallowing `CancellationException`.
3. Restrict developer controls to a debug-only build variant, and decide how to reset or migrate previously persisted developer-mode preference in release builds.

Common mistakes: creating multiple DataStore instances for one file, persisting every sensor reading in DataStore, using a raw preference enum without fallback, blocking the main thread, assuming a saved notification preference grants Android notification permission, assuming a setting applies to an already-running coroutine, and turning debug simulations into production behavior.
