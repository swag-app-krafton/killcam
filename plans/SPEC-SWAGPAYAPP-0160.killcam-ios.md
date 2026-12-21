---
spec: SPEC-SWAGPAYAPP-0160
spec_blob: 3d468914a234b7f0eb518a32dc7328376b9ced74
spec_repo_commit: cfdfd01f918f648533314e6138e533ed8b8b75bd
site: {repo: killcam, path: killcam-ios/}
branch: spec/SPEC-SWAGPAYAPP-0160
status: draft
approved_by:
pipeline_version: core@cfdfd01+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0160](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/specs/SPEC-SWAGPAYAPP-0160.md) · Intent: [INT-SWAGPAYAPP-0154](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/intents/INT-SWAGPAYAPP-0154.md)

**Pinned to the spec's pull request branch**; re-pin once it merges.

**Choices.** A new Kotlin Multiplatform module, iOS targets only (`iosArm64`, `iosSimulatorArm64`), built as the
XCFramework `KillcamKit`; it depends on `killcam-core` and on nothing of the app. Its Swift-facing object, `KillcamIos`,
mirrors the platform-neutral part of Android's `Killcam` (install, log, event, recordException, screen, mark, setInfo,
flags, registerAction, registerEndpoint, recordCall) and adds the network inspector bridge. The in-app window is a
`WKWebView` on the loopback dashboard; shake uses CoreMotion; the bubble is an overlay window. The dashboard's assets are
copied into each framework slice as `killcam-web/`. Simulator tests run on the shared machine's iPhone 17e,
UDID `088B1AC6-1227-4408-8E18-664FB196135C`, set as the test run's device.

**Plug and play.** The host app writes one line, `Killcam.start()`, under its Killcam switch. Everything else ships with
Killcam: `Killcam.swift` is distributed beside the framework and compiled into the app only in the Killcam builds, and it
carries the window-scene lookup and the adapter for the app's neutral network inspector hook. `start()` registers
defaults from the platform itself (bundle and device info, `UserDefaults`, the sandbox's SQLite files and folders, the
system log, the crash handler, screenshots, deep links, the signpost marker, shake) and leaves a panel with no source as
not integrated. A host that wants more adds one `Killcam.register…` call per extra, and Android keeps its single
`Killcam.install(app)`; neither platform gains a required call.

**Seam.** `iosSimulatorArm64Test` starts the iOS agent in the simulator and runs killcam-core's `ApiContractSuite`
against it over HTTP; the agent's own tests use the same base URL.

**Paths.** `IOS/` is `killcam-ios/src/iosMain/kotlin/com/krafton/killcam/ios/`; `IOST/` is
`killcam-ios/src/iosTest/kotlin/com/krafton/killcam/ios/`. Every Verify runs from the repository root;
`TEST` is `./gradlew -q :killcam-ios:iosSimulatorArm64Test`.

### T1 — Start the agent on the simulator and answer status and info as iOS
- **Files:** `killcam-ios/build.gradle.kts`, `IOS/KillcamIos.kt`, `IOS/IosPlatform.kt`, `IOST/AgentStartTest.kt`
- **Change:** `KillcamIos.start()` (named for the one-call start; see Choices) builds the core with an iOS platform (name, bundle id, version and build from the
  main bundle, device name, `platform = ios`) and starts the server on 127.0.0.1:8090; the module builds `KillcamKit`.
- **Blocked by:** root/T1, killcam-core/T8, killcam-core/T10
- **Covers:** AC-2
- **Verify:** `TEST --tests '*AgentStartTest*'`
- **Status:** done
- **Commit:** see git log

### T2 — Serve the dashboard from the framework
- **Files:** `killcam-ios/build.gradle.kts`, `IOS/IosDashboardAssets.kt`, `IOST/AgentStartTest.kt`
- **Change:** A Gradle task copies `killcam-web/` into each framework slice and the test bundle; the iOS assets seam
  reads it from the framework's bundle; `GET /` answers the index page.
- **Blocked by:** T1
- **Covers:** AC-2
- **Verify:** `TEST --tests '*AgentStartTest*'`
- **Status:** in-progress (the agent reads the framework bundle; the copy into each slice is T16)
- **Commit:** see git log

**Departures (T1, T2).** `install()` is `start()`. A simulator test process receives no environment, and a test binary has
no framework bundle, so the tests read the dashboard's files from the source tree through a generated constant
(`TEST_ASSETS_DIR`) and call the internal `startWith(assets)`; the framework-bundle lookup (`locateAssets`) is exercised
by the packaged framework (T16) and on the device (app ios/T7). The build type comes from an optional Info.plist key
`KillcamBuildType` that the app's Killcam configurations set from `$(CONFIGURATION)`.

### T3 — Run the API contract suite against the iOS agent
- **Files:** `IOST/IosApiContractTest.kt`
- **Change:** The shared suite runs against the agent on the simulator, with sharing on and off.
- **Blocked by:** T2, killcam-core/T9
- **Covers:** AC-3, AC-11
- **Verify:** `TEST --tests '*IosApiContractTest*'`
- **Status:** done
- **Commit:** see git log

**Departure (T3).** The suite is an abstract class in `killcam-core/src/contractSuite/`, compiled into both
`killcam-core`'s common tests (`CoreApiContractTest`, on the JVM and on iOS) and `killcam-ios`'s iOS tests
(`IosApiContractTest`); each supplies how to start its agent. The iOS agent has no storage sources yet, so the suite
expects the five panels to answer not integrated; T6 changes that list as sources land.

### T4 — Bridge the app's network inspector to the mock engine and the network log
- **Files:** `IOS/KillcamInspector.kt`, `IOST/InspectorTest.kt`
- **Change:** `KillcamIos.inspector` answers, with plain values, what to do before a call (proceed, respond, fail with a
  fault kind, delay, or wait at a breakpoint) from the mock rules, network conditions and breakpoints, and records the
  finished exchange with timing, redacting the headers Android's interceptor redacts.
- **Blocked by:** T1
- **Covers:** AC-4, AC-7
- **Verify:** `TEST --tests '*InspectorTest*'`
- **Status:** done
- **Commit:** see git log

### T5 — List calls made outside the network client
- **Files:** `IOS/KillcamIos.kt`, `IOST/InspectorTest.kt`
- **Change:** `recordCall` lists a call as method `SDK`, URL `sdk://<source>/<method>`, as Android does.
- **Blocked by:** T4
- **Covers:** AC-5
- **Verify:** `TEST --tests '*InspectorTest*'`
- **Status:** done
- **Commit:** see git log

**Departures (T4, T5).** The inspector decides at the request stage only: response-stage breakpoints, mid-body drops
(`network_switch` fails the call whole), bandwidth throttling and repeat-from-the-dashboard are not on iOS yet and are
listed in `KillcamInspector`'s documentation. Credentials are masked by default (`Authorization`, `Proxy-Authorization`,
`Cookie`, `Set-Cookie`); the app's own header names (`at`, `rt`) reach Killcam through the neutral hook's
`credentialHeaders` (app network/T1), so the app writes no Killcam call for them. The registries (flags, actions,
endpoints) belong to `KillcamIos`, so they work before `start()`; `stop()` clears them for tests. Actions run on the
main thread; a test passes a background dispatcher because it has no main loop.

### T6 — Give the storage and device panels their iOS sources
- **Files:** `IOS/IosPlatform.kt`, `IOS/IosStorage.kt`, `IOST/PanelsTest.kt`
- **Change:** Device info from the device and process; files from the app's sandbox; databases from SQLite files the
  app registers; `UserDefaults` as the prefs panel; MMKV and Remote Config are null, so they answer not integrated.
- **Blocked by:** T1, killcam-core/T11
- **Covers:** AC-6
- **Verify:** `TEST --tests '*PanelsTest*'`
- **Status:** in-progress (Prefs from `UserDefaults` and Files from the sandbox's Documents, Library, Caches and tmp are in; Databases stay not integrated, because reading SQLite needs a sqlite binding this module does not have yet; the device panel already reads the device and process)
- **Commit:**

### T7 — Record crashes with a link into the replay
- **Files:** `IOS/IosCrashHandler.kt`, `IOST/CrashTest.kt`
- **Change:** Uncaught Objective-C and Kotlin exceptions are written as a crash session before the process ends and are
  listed after the next start, each linked to its session's replay; signal crashes are a recorded gap.
- **Blocked by:** T1
- **Covers:** AC-8
- **Verify:** `TEST --tests '*CrashTest*'`
- **Status:** done (the shared core gained `onFatalError` for a crash with no Kotlin throwable; the handler is installed by `start()` only, so tests do not hook the test process)
- **Commit:** see git log

### T8 — Capture screenshots and taps for the replay
- **Files:** `IOS/IosScreenCapture.kt`, `IOS/IosTouchTracker.kt`, `IOST/ReplayTest.kt`
- **Change:** Frames from the key window; taps, long presses and swipes from three stock recognisers on the app's window that never cancel or delay touches (Kotlin/Native does not expose the recogniser subclass hooks); both on the
  session timeline.
- **Blocked by:** T1
- **Covers:** AC-9
- **Verify:** `TEST --tests '*ReplayTest*'`
- **Status:** in-progress (frames checked on the simulator; taps checked on the iPhone 13 only)
- **Commit:**

### T9 — Mark the moment and share the bug bundle
- **Files:** `IOS/KillcamIos.kt`, `IOS/IosInspectorWindow.kt` (share sheet), `IOST/ReplayTest.kt`
- **Change:** `mark` bookmarks with a frame; the bundle (session JSON, network export, screenshots) is zipped and handed
  to the iOS share sheet.
- **Blocked by:** T8, killcam-core/T7
- **Covers:** AC-9
- **Verify:** `TEST --tests '*ReplayTest*'`
- **Status:** in-progress (mark, frame on mark and the zip export pass in tests; the share sheet is checked on the iPhone 13)
- **Commit:**

### T10 — Open the in-app window with the native bridge
- **Files:** `IOS/IosInspectorWindow.kt`, `IOS/IosNativeBridge.kt`, `IOST/WindowTest.kt`
- **Change:** A full-screen web view on `http://127.0.0.1:8090/?embed=1` with `window.KillcamNative` (close,
  shareBundle, shareSession, getConnection, setWifiSharing, setChrome); it loads only the loopback dashboard.
- **Blocked by:** T2, T9
- **Covers:** AC-10, AC-11
- **Verify:** `TEST --tests '*WindowTest*'`
- **Status:** in-progress (window, bridge script, loopback-only navigation and share sheet are in and unit-tested for the pure parts; opening it on a screen is checked on the device)
- **Commit:**

### T11 — Open it by shake by default, or by the bubble when chosen
- **Files:** `IOS/IosShakeDetector.kt`, `IOS/IosBubble.kt`, `IOS/KillcamIos.kt`, `IOST/TriggerTest.kt`
- **Change:** Shake opens the window; no bubble by default; the stored trigger choice is read at start and applied live
  on change; the bubble's long press marks the moment.
- **Blocked by:** T10, killcam-core/T12
- **Covers:** AC-10
- **Verify:** `TEST --tests '*TriggerTest*'`
- **Status:** in-progress (shake from the accelerometer, so on a device only: the simulator has none; the bubble and the stored choice applied live are in; both checked on the device)
- **Commit:**

### T12 — Share over Wi-Fi with the PIN
- **Files:** `IOS/IosNetworkAddress.kt`, `IOS/KillcamIos.kt`, `IOST/IosApiContractTest.kt`
- **Change:** Turning sharing on rebinds to all interfaces and reports the Wi-Fi address and PIN; off, loopback only.
- **Blocked by:** T3
- **Covers:** AC-11
- **Verify:** `TEST --tests '*IosApiContractTest*'`
- **Status:** in-progress (the Wi-Fi address, `en0` else another `en*`, is in; the PIN and bind-all rules are the core's and pass its contract suite; proving them from a second device waits for the device check)
- **Commit:** see git log

### T13 — Fill the logs panel
- **Files:** `killcam-ios/swift/Killcam.swift`
- **Change:** `log` and `event` entries, and the app's own unified-log lines (its subsystem and `NSLog`) read by the Swift bridge from the current process's log store, since Kotlin/Native has no OSLog binding.
- **Blocked by:** T1
- **Covers:** none
- **Verify:** run Debug-Dev on the simulator; `/api/logs` lists the app's `NSLog` lines
- **Status:** done
- **Commit:**

### T14 — Mark traces with Android's marker
- **Files:** `IOS/KillcamIos.kt`, `IOST/AgentStartTest.kt`
- **Change:** At install, a signpost named `meta:killcam`, the constant Android uses.
- **Blocked by:** T1
- **Covers:** AC-16
- **Verify:** `TEST --tests '*AgentStartTest*'`
- **Status:** not applicable (AC-16 binds only an iOS agent that marks a trace; this one marks none, as signposts cannot be emitted from Kotlin/Native, so the gap is recorded in docs/FEATURES.md)
- **Commit:** 

### T15 — Carry the link keys
- **Files:** `IOST/CrashTest.kt`
- **Change:** The shared core already carries the keys (crash screen and exception, session and info app version); a test proves them on the iOS agent.
- **Blocked by:** T3, T7
- **Covers:** AC-15
- **Verify:** `TEST --tests '*CrashTest*'`
- **Status:** done
- **Commit:**

### T16 — Package the framework for the app
- **Files:** `killcam-ios/build.gradle.kts`, `killcam-ios/scripts/package-xcframework.sh`, `killcam-ios/swift/Killcam.swift`
- **Change:** One command builds the release `KillcamKit.xcframework`, zips it with `killcam-ios/swift/Killcam.swift` as `KillcamKit-<version>.xcframework.zip`
  and prints its SHA-256, for a release asset the app pins.
- **Blocked by:** T2
- **Covers:** none
- **Verify:** `killcam-ios/scripts/package-xcframework.sh && test -f killcam-ios/build/dist/KillcamKit-0.2.0.xcframework.zip`
- **Status:** done
- **Commit:** see git log

### T17 — Start everything with one call, and ship the Swift bridge
- **Files:** `IOS/KillcamIos.kt`, `IOS/Defaults.kt`, `killcam-ios/swift/Killcam.swift`, `IOST/StartTest.kt`
- **Change:** `KillcamIos.start()` takes no arguments: it reads the app's name, version and build from the bundle,
  registers the platform defaults listed in Choices, applies the stored trigger (shake unless the tester chose the
  bubble), and attaches to the app's network inspector hook when one is present. `Killcam.swift` is the Swift face of it:
  `Killcam.start()`, the key window scene, and the inspector adapter, written so it compiles only where `SwagCore` is
  importable. A second `start()` does nothing.
- **Blocked by:** T1, T4, T11
- **Covers:** none
- **Verify:** `TEST --tests '*StartTest*'` and `swiftc -typecheck killcam-ios/swift/Killcam.swift` (with the module map of
  the built framework)
- **Status:** in-progress (done: `Killcam.start()`, `start(buildType:)` named from the app's Xcode configuration, the inspector adapter that implements the app's `NetworkInspector` and installs through `IosNetworkInspection`, typechecked against the built `SwagCore` and `KillcamKit`; waits: the key window scene and the shake/bubble for T10/T11)
- **Commit:** see git log

### T18 — Check that the branch changed nothing outside its sites
- **Files:** none
- **Change:** As killcam-core/T15.
- **Blocked by:** T1–T17
- **Covers:** none
- **Verify:** the same command as killcam-core/T15
- **Status:** done (branch diff against origin/main lies inside the sites' paths and the files the plans name)
- **Commit:**
