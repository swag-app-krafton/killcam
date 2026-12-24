# Killcam

**X-ray vision into a running debug build.** Killcam runs inside your Android or iOS app's
debug build and shows what the app is doing, live, in a browser dashboard and in an
in-app window: network traffic, logs, crashes, feature flags, storage, and a replay of
the moments before something broke.

In games, the killcam replays the seconds before you died. This one does the same
for the app: when it crashes, or a tester marks a bug, you get the screens, taps,
requests and logs that led up to it, packaged as one shareable bundle.

Inspired by PhonePe's [Lens](https://tech.phonepe.com/lens-give-your-entire-team-x-ray-vision-into-your-android-app/).
Built first for **Swag Pay**.

| Panel | What you get |
|---|---|
| **Network** | Every OkHttp/Ktor call: headers, bodies (JSON tree, images), timing, cURL, HAR export, "Mock this" |
| **Mocks** | Network throttling (2G, 3G, flaky Wi-Fi, offline, custom). Rules that return canned responses or API errors, add delay, fail calls the way real networks do (DNS failure, a network switch mid-download, connection refused, TLS), or pause them at a breakpoint to edit. Rules can fire once or only on a share of calls. Everything persists across restarts |
| **Endpoints** | The app's APIs by name (`/page/fetch`, `/data/sync`), from a catalogue file in the app repo, code and testers; target them with rules, discover new ones in traffic, export them back to the repo |
| **Logs** | `Killcam.log`, analytics events and the app's own logcat (including React Native `console.log`) |
| **Crashes** | Fatal and non-fatal, with app frames highlighted and a "Watch killcam" link into the replay |
| **Replay** | Screenshots, taps, screen changes, network and logs on one timeline, plus a player |
| **Flags** | Declared flags with default / remote / override values; flip them live |
| **Remote Config** | Firebase Remote Config values, sources and fetch status; every key is overridable through Flags |
| **Storage** | SharedPreferences, SQLite (browse and query), MMKV and the app's files |
| **Device** | App, device, runtime and app-provided info |
| **Actions** | App-defined buttons ("Reset onboarding") plus a deep-link launcher |

Killcam runs on Android and on iOS. The dashboard and its [HTTP API](docs/API.md) don't depend on the platform; the
panels an iOS app has no counterpart for show a "not integrated" notice instead of an empty list (see
[Add it to an iOS app](#add-it-to-an-ios-app)).

---

## Add it to an app

**1. Depend on it: the real thing in debug, an empty shell in release.**

```kotlin
// settings.gradle.kts: until Killcam is published, include a checkout
includeBuild("../killcam")

// app/build.gradle.kts
dependencies {
    debugImplementation("com.krafton.killcam:killcam:0.1.0")
    releaseImplementation("com.krafton.killcam:killcam-no-op:0.1.0")
}
```

`killcam-no-op` has the identical public API with no behaviour, no server and no Ktor,
so release builds compile unchanged and R8 strips the calls
(`scripts/check-noop-api.sh` keeps the two in sync).

**2. Install it first thing in `Application.onCreate`.**

```kotlin
Killcam.install(this)   // returns false and does nothing in non-debuggable builds
```

**3. Add the interceptor to your HTTP client.**

```kotlin
OkHttpClient.Builder().addInterceptor(KillcamInterceptor())            // OkHttp
HttpClient(OkHttp) { engine { addInterceptor(KillcamInterceptor()) } } // Ktor, engine named
```

A Ktor client built with `HttpClient()` and no engine named needs no line: the artifact registers its own OkHttp engine
with the interceptor already added. Ktor takes the first engine on the classpath, so if another one is listed first Killcam
says so on the timeline (FEATURES, section 5).

Add it as an application interceptor (`addInterceptor`), so mocks short-circuit before
any I/O and bodies arrive decompressed.

A call that goes through neither client, such as a vendor SDK on Volley, can be listed under Network by hand once it
has finished (0.1.5):

```kotlin
Killcam.recordCall("upi-sdk", "doRegistration", params, rawAnswer, "Responded(status=S)", durationMs, failed = false)
```

It shows as method `SDK`, URL `sdk://upi-sdk/doRegistration`, the params as a JSON request body and the answer as the
response body. Mocks, network conditions and repeat do not apply to it (FEATURES, section 5).

**4. (Debug) allow the in-app window to reach the local server.** If your debug network
security config blocks cleartext, permit `127.0.0.1` (the sample app has a debug-only
config under `sample/src/debug/res/xml`).

That's enough for network, logs, crashes, replay, prefs, databases, files and device info.
Screens, flags, MMKV instances, Remote Config and actions are opt-in, as described next.

## Add it to an iOS app

`killcam-core` is Kotlin Multiplatform, so the iOS agent is the same server, store and dashboard as Android's. It ships
as a separate framework, `KillcamKit.xcframework`, which only the configurations that should carry Killcam link.

**1. Build the framework.** `killcam-ios/scripts/package-xcframework.sh` writes
`killcam-ios/build/dist/KillcamKit-<version>.xcframework.zip`: the framework, and `Killcam.swift`, the one file the app
compiles.

**2. Link it only in the debug and QA configurations.** Release and production configurations must not link it, so they
stay free of Killcam. Swag Pay does this in `Killcam.xcconfig` (framework search path, `-framework KillcamKit`,
`SWAG_KILLCAM=YES`, a `KILLCAM_<Configuration>` compilation condition and `NSLocalNetworkUsageDescription`), and
`tools/check-killcam-free.sh` scans a built `.app` to prove the other configurations carry none of it.

**3. Start it with one call.**

```swift
#if SWAG_KILLCAM
Killcam.start()
#endif
```

`Killcam.start()` serves the dashboard on `127.0.0.1:8090`, installs the shake or bubble trigger and records fatal
crashes. Nothing else in the app changes.

**4. Show the app's network calls.** `Killcam.swift` implements the app's network inspector hook (Swag Pay's
`NetworkInspector`) and forwards each call to Killcam, which is how mocks, simulated network conditions, delays and
breakpoints reach the app. A call that goes through neither the hook nor the app's client, such as a vendor SDK, can be
listed by hand once it has finished:

```swift
KillcamIos.shared.recordCall(source: "upi-sdk", name: "doRegistration", request: params, response: rawAnswer,
                             outcome: "Responded(status=S)", durationMs: 120, failed: false)
```

**5. Open the dashboard.**

| From | How |
|---|---|
| **Laptop over USB** | `iproxy 8090 8090` (from `libimobiledevice`), then open <http://localhost:8090> |
| **The phone itself** | Shake the phone, or tap the red bubble if you chose it from the Killcam menu |
| **Laptop over Wi-Fi** | In the in-app window, turn on *Share over Wi-Fi*; open the URL shown and enter the 6-digit PIN |

Shake is the default trigger on both platforms and there is no floating bubble until you pick it. The simulator has no
accelerometer, so shake works on a device only; choose the bubble there.

What iOS has and Android has not yet, or the reverse:
- The Databases, MMKV and Remote Config panels show "not integrated": iOS has no SQLite binding in Killcam yet, and the
  app has no MMKV or Remote Config source there.
- Storage shows `UserDefaults` as one file under Prefs, and the app's sandbox folders under Files.
- Logs show the app's `NSLog` lines and its own `os_log` subsystem; Killcam reads them with `OSLogStore`.
- Request and response bodies decode as UTF-8 or Latin-1 only. Breakpoints and throttling apply to the request stage;
  the response stage and Repeat are not on iOS yet.
- Screenshots and taps use the app's window. Taps carry a position, never a target name; on a window the app hides from capture, neither.

## Open the dashboard

| From | How |
|---|---|
| **Laptop over USB** | `kc open`, or by hand: `adb forward tcp:8090 tcp:8090`, then open <http://localhost:8090> |
| **The phone itself** | Tap the floating red bubble, shake the device, or tap the notification |
| **Laptop over Wi-Fi** | In the in-app window, turn on *Share over Wi-Fi*; open the URL shown and enter the 6-digit PIN |
| **React Native DevTools** | Add the [Rozenite plugin](rozenite-plugin/README.md); Killcam appears as a panel next to Rozenite's own |

Long-press the bubble to **mark the moment** a bug happened. It's bookmarked on the
timeline with a screenshot. **Share bug bundle** zips the session in view (`session.json`,
`network.har`, screenshots, a `README.txt` and `replay.html`, which plays the session offline when opened in a
browser from the unzipped folder) and opens the Android share sheet, ready for Slack or JIRA. The bundle holds
bodies and screenshots as captured, so share it only with people who should see them.

## Day to day: `kc`

`bin/kc` wraps the long commands for working on Killcam and Swag Pay together. Install it
once (any directory on your `PATH` works):

```bash
ln -s ~/Documents/killcam/bin/kc ~/.local/bin/kc
```

| Command | Does |
|---|---|
| `kc up` | Everything for a session:<br>• starts the dummy backend and Metro<br>• maps the ports (phone `3000`/`8081` → Mac, Mac `8090` → phone)<br>• installs Swag Pay if the phone's copy has no Killcam, then launches it<br>• opens the dashboard |
| `kc up --no-metro` | The same, without Metro |
| `kc open` | Opens the phone's dashboard. It forwards the port and launches Swag Pay if needed. |
| `kc install` | Builds and installs Swag Pay's debug build (with Killcam), then launches it |
| `kc status` | What's connected, running and mapped: phone, app, Killcam, backend, Metro, ports |
| `kc logs` | Follows Killcam and `[SwagApi]` lines from the app |
| `kc logs backend` | Follows the dummy backend (also `metro` and `demo`) |
| `kc backend` / `kc backend stop` | Starts or stops Swag Pay's dummy backend on `:3000` |
| `kc metro` / `kc metro stop` | Starts or stops Metro with Rozenite on `:8081` |
| `kc demo` | Killcam on the laptop with fake data, no phone needed, on `:8095` |
| `kc test` | Every test in both repos: server, no-op API parity, dashboard types, dummy backend, Swag Pay unit tests |
| `kc stop` | Stops what `kc` started and removes the port mappings |

- **Locations:** `kc` expects the repos in `~/Documents/killcam` and
  `~/Documents/swag-pay-killcam` (falling back to `~/Documents/swag-pay`). Point it elsewhere
  with `KILLCAM_DIR` and `SWAGPAY_DIR`.
- **Files:** processes that `kc` starts run in the background, with logs and pids in
  `~/.local/state/kc/`.
- **Demo port:** the demo uses port 8095 so it never hides the phone's dashboard on 8090.
  `kc up` and `kc open` refuse to map 8090 while something else holds it, and name what
  is holding it.

## Instrumenting the app

```kotlin
// Screens: essential for Compose/React Native apps, where activity names say little.
Killcam.screen("PayFlow.EnterAmount", mapOf("payee" to "merchant"))

// Logs, analytics events, caught exceptions
Killcam.i("PayFlow", "PSP selected: yesbank")
Killcam.event("payment_initiated", mapOf("amount_paise" to 24_900))
Killcam.recordException(e, "UPI intent failed")

// Custom replay markers
Killcam.timeline("Biometric prompt shown")

// Feature flags: effective value = Killcam override ?: remote ?: default
val newPinPad = Killcam.booleanFlag("pay.new_pin_pad", default = false, description = "Redesigned PIN pad", group = "Payments")
Killcam.setRemoteFlag("pay.new_pin_pad", valueFromYourBackend)

// Buttons in the Actions panel (run on the main thread)
Killcam.registerAction("Expire session", group = "Session") { sessionStore.expire(); "Session expired" }

// Extra rows in the Device panel
Killcam.setInfo("Environment", BuildConfig.ENV)
```

**Firebase Remote Config** needs no code. If the app has firebase-config and a default
FirebaseApp, the Remote Config panel shows every key with its source (remote, default,
static) and can fetch and activate. Every key is also mirrored into Flags, where testers can
override it. An override only reaches code that reads the key through Killcam, so route
reads like this:

```kotlin
val limit = Killcam.intFlag("upi_lite_limit_paise", default = remoteConfig.getLong("upi_lite_limit_paise").toInt())
```

**MMKV** (Tencent `com.tencent:mmkv`). The default instance appears automatically once
`MMKV.initialize()` has run. Register any other instance, including encrypted ones:

```kotlin
Killcam.registerMmkv("secure", cryptKey = key)
```

Killcam never opens an instance it wasn't told about. Opening an encrypted MMKV store
without its key fails the CRC check, and MMKV's default recovery is to **discard the file**.
Use Rozenite's `@rozenite/storage-plugin` for **react-native-mmkv** stores, which live in
the JS runtime.

**React Native.** `console.log` already arrives through logcat. To capture RN `fetch`
traffic, add the interceptor to RN's client factory:
`OkHttpClientProvider.setOkHttpClientFactory { OkHttpClientProvider.createClientBuilder(ctx).addInterceptor(KillcamInterceptor("react-native")).build() }`.

## Simulating bad networks

Use **Mocks → Network conditions** to slow down or break every call that goes through
`KillcamInterceptor`. Pick a profile (GPRS, 2G, Slow/Fast 3G, 4G, Flaky Wi-Fi, Offline) or
set latency, jitter, bandwidth and loss yourself. Mock rules reproduce one endpoint going wrong:

| Scenario | Rule |
|---|---|
| DNS can't resolve | Fail → *DNS can't resolve* |
| Wi-Fi ↔ mobile data switch mid-download | Fail → *Network switch*, drop after N bytes |
| Backend down | Fail → *Connection refused* |
| Pinning / TLS failure | Fail → *TLS handshake failed* |
| Fails once, the retry succeeds | any rule with *Only the first N calls* = 1 |
| Flaky backend | any rule with *Share of calls* = 30% |
| 500 / 503 + Retry-After / 429 / 401 / HTML error page / malformed JSON | Respond → *API error templates* |
| A different field value, a missing auth header | Breakpoint → edit the response or request, then continue |
| Double-submit | Network → a call → *Repeat* ×2, all at once |

The same things can be done from code in a debug build, e.g. for a debug menu or an
instrumented test. `killcam-no-op` has the same functions and they do nothing:

```kotlin
Killcam.setNetworkProfile(KillcamNetworkProfile.Slow3g)
Killcam.setNetworkConditions(latencyMs = 800, downloadKbps = 64, lossPercent = 10)
Killcam.clearNetworkConditions()

val id = Killcam.failRequests("/v1/upi/pay", KillcamFailure.DnsFailure, times = 1)
Killcam.failRequests("/v1/transactions", KillcamFailure.NetworkSwitch, dropAfterBytes = 2048)
Killcam.mockResponse("/v1/home", status = 503, body = """{"error":"maintenance"}""", probability = 30)
Killcam.removeMock(id!!)
```

Test scripts can also do this over HTTP; see [docs/API.md](docs/API.md#from-test-automation).
Conditions and rules survive restarts. While conditions are on, a banner in Network says so,
and every change is marked on the replay timeline. Only OkHttp traffic through the
interceptor is affected; WebViews and other HTTP stacks see the real network.

### The endpoint catalogue

Testers pick "which API" from a list instead of typing URL patterns. The list lives in the
app repo, so every build and every tester shares it:

```jsonc
// app/src/debug/assets/killcam-endpoints.json: loaded automatically at install
{
  "version": 1,
  "endpoints": [
    { "key": "/page/fetch", "method": "POST", "name": "Fetch page" },
    { "key": "/action/view" },
    { "key": "/data/sync", "urlPattern": "/v2/data/sync", "description": "Background sync" }
  ]
}
```

```kotlin
Killcam.registerEndpoint("/user/profile", method = "GET")   // or register one in code
Killcam.failRequests("/data/sync", KillcamFailure.NetworkSwitch)  // a registered key targets that endpoint
```

The **Endpoints** screen groups endpoints by their first path segment (`page`, `action`,
`data`) and shows each one's calls and errors. It also lists paths seen in traffic that no
endpoint covers yet, with ids collapsed (`/v1/transactions/*`). From there, testers can add
endpoints, and **Export for repo** marks which ones are new. To put them in GitHub, run
`scripts/pull-endpoints.sh app/src/debug/assets/killcam-endpoints.json` with the phone on
USB, then commit the file and open a PR. The next debug build ships them to everyone. The
device never holds GitHub credentials.

## What it captures, and what it doesn't

- **Screenshots** use PixelCopy of the activity window, downscaled to 540 px JPEG. They are
  taken on screen changes, around taps and when the screen settles, and duplicate frames
  are dropped. The bubble is its own window, so it never appears in frames.
- **A window your app hides from screenshots is hidden from Killcam** (PIN entry): `FLAG_SECURE`
  on Android, the secure text field around the window on iOS. Killcam takes no frame and no view
  tree of it, and records a touch without where it was or what it hit.
- **Taps** are recorded for every UI toolkit. The tapped element is named for View-based UIs;
  Compose and React Native draw inside one host view, so only the position is recorded.
- **Bodies** are captured as the app reads them, up to 128 KB each (`maxBodyBytes`), with a
  24 MB total budget. A body the app never reads is not captured, and streaming responses
  behave exactly as without Killcam.
- **Crashes** save the whole session to disk as the process dies. On the next launch it's
  under the session picker as a crash session, ready to replay.
- **Logcat** is read by polling this process's own log every second (five in the background).
  Android 16 lets an app dump its own log but not tail it. Framework and OEM chatter is
  dropped by tag (`KillcamConfig.ignoredLogTags`; a vivo compositor alone logs every frame),
  and any tag over 40 lines per 5 s is rate-limited with a "suppressed" summary line.
  Errors are never rate-limited.
- Header values can be masked at capture time: `KillcamConfig(redactHeaders = setOf("Authorization"))`.
- A secret your app stores in MMKV or preferences is hidden by its key: `KillcamConfig(redactKeys = setOf("user_pin"))`,
  or `KillcamIos.shared.redactKeys(names:)`. The panels, logs, bodies and bundles show `██ redacted`, and a file that
  holds the key is not served. A value in a SQLite cell is not looked at.

## Security model

Killcam holds payment traffic, so it defaults to closed:

- It refuses to start in non-debuggable builds (and release builds ship the no-op anyway).
- The server binds to **loopback only**. Nothing on the network can connect until a
  tester turns on Wi-Fi sharing, which rebinds to the LAN on the same port and requires a
  fresh 6-digit PIN. Five wrong PINs lock the server for a minute. Turning sharing off
  closes the LAN socket.
- `Host` must be localhost or an IP (blocks DNS rebinding). Writes require an
  `X-Killcam: 1` header (blocks cross-site requests from other tabs).
- Files, prefs and database names from the dashboard are sandboxed to the app's own
  directories; SQL identifiers are validated against the schema.

## Repository

```
bin/kc            Short commands for day-to-day work (see "Day to day: kc")
killcam-core/     Pure JVM: store, mocks, flags, sessions, HTTP server (Ktor CIO), API
killcam/          Android library: collectors, interceptor, bubble, in-app window
killcam-no-op/    Release stand-in with the same public API
dashboard/        React + Vite web dashboard, built into killcam-core's resources
rozenite-plugin/  React Native DevTools panel that embeds the dashboard
sample/           Demo app exercising every panel
docs/API.md       HTTP API; dashboard/src/api/types.ts is the wire contract
```

```bash
kc help                               # the short commands above; kc test runs everything below
./gradlew :killcam-core:test          # server, security, sessions, mocks, flags
./gradlew :killcam-core:demo          # real server + simulated Swag Pay session on :8090
./scripts/check-noop-api.sh           # killcam and killcam-no-op expose the same API
./scripts/pull-endpoints.sh <file>    # writes the device's endpoint catalogue into the app repo
./gradlew :sample:installDebug        # demo app on a device

cd dashboard && npm run mock          # dashboard against a Node mock of the API
cd dashboard && npm run build         # rebuilds killcam-core/src/commonMain/resources/killcam-web
cd rozenite-plugin && npm run build   # Rozenite panel (needed before an app can load it)
```

The built dashboard is committed into `killcam-core`'s resources so Android builds need
no Node toolchain. Rebuild it after changing `dashboard/`.

## Known gaps (v1)

- iOS has no Databases panel, MMKV or Remote Config yet, and shake works on a device only (the simulator has no
  accelerometer). Jetpack DataStore files show up in Files but have no dedicated editor yet.
- Compose tap targets are positions, not element names.
- The in-app window is the dashboard in a WebView (with a small native bridge, see
  docs/API.md), so the phone and the laptop always show the same thing. It needs cleartext
  to `127.0.0.1` in the debug network config.
- The Rozenite panel embeds the dashboard in an iframe through `adb forward`. It is
  verified against Metro's plugin route, but not yet inside a live React Native
  DevTools session.
