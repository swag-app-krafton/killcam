---
spec: SPEC-SWAGPAYAPP-0160
spec_blob: 3d468914a234b7f0eb518a32dc7328376b9ced74
spec_repo_commit: cfdfd01f918f648533314e6138e533ed8b8b75bd
site: {repo: killcam, path: killcam-core/}
branch: spec/SPEC-SWAGPAYAPP-0160
status: draft
approved_by:
pipeline_version: core@cfdfd01+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0160](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/specs/SPEC-SWAGPAYAPP-0160.md) · Intent: [INT-SWAGPAYAPP-0154](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/intents/INT-SWAGPAYAPP-0154.md)

**Pinned to the spec's pull request branch**, not to the spec repository's `main`: the spec is under review. Re-pin
`spec_blob` and `spec_repo_commit` once it merges.

**Choices.** Kotlin 2.4.10, Ktor 3.5.2 (unchanged). The module becomes Kotlin Multiplatform with `jvm()`, `iosArm64()`
and `iosSimulatorArm64()`; the JVM artifact keeps the coordinates `com.krafton.killcam:killcam-core` through Gradle
module metadata. Platform seams, each an `expect` in `commonMain`: file access (on `kotlinx-io` paths), inflate and
gunzip (JVM `java.util.zip`, iOS `platform.zlib`), secure random bytes (JVM `SecureRandom`, iOS `SecRandomCopyBytes`)
and the dashboard's assets (JVM classpath, iOS a directory the iOS agent names). Locks and shared collections use
`kotlinx-atomicfu`; dates use `kotlinx-datetime`; the bug bundle's zip is written by a common, store-only zip writer.


**Departure (recorded when T2–T8 landed).** `commonMain` cannot see `jvmMain`, so the layers could not move one at a
time: the files depend on each other (the store on `JsonFile`, the server on the store). T2–T8 landed as one commit
with every test green. What differs from the task text:
- File access is `kotlinx-io` `Path` and `SystemFileSystem` (`util/Files.kt`), with one `expect` for the modified time
  (`lastModifiedMs`); `CoreConfig.dataDir`, `SessionStore`, `JsonFile` and `FilesProvider.resolve` take `Path`. The JVM
  module offers `File.asKillcamPath()`.
- `BreakpointManager.awaitResume` is a suspend function in common code; the blocking `pause` the OkHttp interceptor
  calls is a JVM extension (`BreakpointManagerBlocking.kt`).
- `KillcamCore.onFatalCrash` and `KillcamStore.crash` take a thread name, not a `Thread`.
- The dashboard's assets come through `DashboardAssets` (an `AssetSource`: classpath on the JVM, a directory the iOS
  agent names); the web assets stay in `jvmMain/resources` until T14 moves them.
- The bug bundle's zip is `StoreZipWriter` (stored entries, common CRC-32), written to a `kotlinx-io` `Sink`; the
  server builds it in memory and answers with the bytes. Inflate and charset decoding are `expect`/`actual`
  (`java.util.zip` on the JVM, `platform.zlib` on iOS); iOS decodes UTF-8 and Latin-1 and treats other charsets as UTF-8.
- The one place the module's tests changed: type adaptations only (`File` to `Path`, `Thread` to its name, the blocking
  `pause` import, a `Sink` for the replay page), no assertion touched. New: `StoreZipWriterTest` and
  `BodiesInflateTest` (common, so they also run on the simulator) and `StoreZipWriterJvmTest`.
- iOS tests run with `-Pkillcam.iosSimulatorDevice=<UDID>` (the machine's choice, not committed).

**Seam.** `ApiContractSuite` in `commonTest` covers every route in `docs/API.md`; `jvmTest` runs it against the JVM
server here, and `killcam-ios`'s simulator tests run it against the iOS agent.

**Paths.** `CORE/` is `killcam-core/src/`. Every Verify runs from the repository root.

### T1 — Make the module multiplatform with the JVM target only
- **Files:** `killcam-core/build.gradle.kts`, `CORE/main/**` → `CORE/jvmMain/**`, `CORE/test/**` → `CORE/jvmTest/**`,
  `dashboard/vite.config.ts` (the build's output folder follows the move; T14 moves the assets on to `commonMain`)
- **Change:** Swap the JVM plugin for the multiplatform plugin with one `jvm()` target; move the sources unchanged; keep
  the version generator, the `demo` task and the publication.
- **Blocked by:** root/T1
- **Covers:** none
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam:testDebugUnitTest`
- **Status:** done
- **Commit:** see git log (T1)

### T2 — Add the iOS targets and move what already compiles to common code
- **Files:** `killcam-core/build.gradle.kts`, `CORE/commonMain/kotlin/com/krafton/killcam/core/model/Models.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/mock/NetworkConditionsEngine.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/net/SdkCalls.kt`
- **Change:** Add `iosArm64()` and `iosSimulatorArm64()`; move the files that need no platform type.
- **Blocked by:** T1
- **Covers:** none
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam-core:compileKotlinIosSimulatorArm64`
- **Status:** done
- **Commit:**

### T3 — Replace JVM locks and concurrent collections, and move the registries
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/flags/FlagRegistry.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/endpoints/EndpointRegistry.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/mock/MockEngine.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/mock/BreakpointManager.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/platform/ActionRegistry.kt`, `killcam-core/build.gradle.kts`
- **Change:** `synchronized`, `@Volatile`, `ConcurrentHashMap`, `CopyOnWriteArrayList` and the atomics become atomicfu
  locks and atomics; the breakpoint wait becomes a coroutine wait; the named-group regex becomes a common regex.
- **Blocked by:** T2
- **Covers:** none
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam-core:compileKotlinIosSimulatorArm64`
- **Status:** done
- **Commit:**

### T4 — Move time, formatting and the utilities to common code
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/Util.kt`, `killcam-core/build.gradle.kts`
- **Change:** `SimpleDateFormat`, `Date`, `TimeZone` and `Locale` become `kotlinx-datetime`; `System` time becomes a
  clock; character and stack trace helpers use the standard library.
- **Blocked by:** T2
- **Covers:** none
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam-core:compileKotlinIosSimulatorArm64`
- **Status:** done
- **Commit:**

### T5 — Put file access behind a common file seam
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/platform/Platform.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/store/JsonFile.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/store/KillcamStore.kt`, `killcam-core/build.gradle.kts`
- **Change:** `java.io.File` becomes `kotlinx-io` paths in the store and in the platform interface (files, databases,
  state directory).
- **Blocked by:** T3, T4
- **Covers:** none
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam-core:compileKotlinIosSimulatorArm64`
- **Status:** done
- **Commit:**

### T6 — Add the compression seam and a common zip writer
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/net/Bodies.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/net/Exports.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/util/StoreZipWriter.kt`,
  `CORE/jvmMain/kotlin/com/krafton/killcam/core/util/Compression.jvm.kt`,
  `CORE/iosMain/kotlin/com/krafton/killcam/core/util/Compression.ios.kt`,
  `CORE/commonTest/kotlin/com/krafton/killcam/core/StoreZipWriterTest.kt`
- **Change:** Body decoding calls `expect` inflate and gunzip; the bundle and HAR exports write a store-only zip with a
  common CRC-32.
- **Blocked by:** T5
- **Covers:** none
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam-core:compileKotlinIosSimulatorArm64` (the zip test unzips
  the writer's output with `java.util.zip` on the JVM)
- **Status:** done
- **Commit:**

### T7 — Move sessions and the replay page to common code
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/session/SessionStore.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/session/ReplayPage.kt`
- **Change:** Sessions and the shareable replay page use the file seam, the zip writer and common time.
- **Blocked by:** T6
- **Covers:** none
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam-core:compileKotlinIosSimulatorArm64`
- **Status:** done
- **Commit:**

### T8 — Move the server, access control and the core object to common code
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/server/KillcamServer.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/server/AccessControl.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/KillcamCore.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/platform/DashboardAssets.kt`,
  `CORE/jvmMain/kotlin/com/krafton/killcam/core/platform/DashboardAssets.jvm.kt`,
  `CORE/iosMain/kotlin/com/krafton/killcam/core/platform/DashboardAssets.ios.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/util/SecureRandom.kt`,
  `CORE/jvmMain/kotlin/com/krafton/killcam/core/util/SecureRandom.jvm.kt`,
  `CORE/iosMain/kotlin/com/krafton/killcam/core/util/SecureRandom.ios.kt`
- **Change:** `respondFile` and `respondOutputStream` become `respondBytes` and `respondBytesWriter`; the engine is
  started through the common `embeddedServer(CIO, port, host)`; URLs parse with Ktor's `Url`; the PIN uses the secure
  random seam; static files come from the assets seam.
- **Blocked by:** T7
- **Covers:** AC-1
- **Verify:** `./gradlew -q :killcam-core:jvmTest :killcam-core:compileKotlinIosArm64 :killcam-core:compileKotlinIosSimulatorArm64 :killcam:testDebugUnitTest`
  (zero iOS compile errors; the Android tests pass unchanged)
- **Status:** done
- **Commit:**

### T9 — Write the API contract suite and run it on the JVM and iOS
- **Files:** `CORE/commonTest/kotlin/com/krafton/killcam/core/contract/ApiContractSuite.kt`,
  `CORE/commonTest/kotlin/com/krafton/killcam/core/contract/ContractTarget.kt`
- **Change:** One suite, in `commonTest`, starts the real server on a loopback port with a fake platform and drives it
  with a Ktor client, so the same class runs on the JVM and on the iOS simulator. It checks status, headers and JSON
  shape for the route families (session, streams, timeline, sessions and export, HAR, flags, panels, trigger setting)
  and the loopback access rules (write needs `X-Killcam`, host must be a loopback or IP literal).
- **Blocked by:** T8
- **Covers:** AC-3 (the routes it lists; each later task adds its own), AC-11 (the loopback rules only)
- **Verify:** `./gradlew -q :killcam-core:jvmTest --tests '*ApiContractSuite*'` and
  `./gradlew -q -Pkillcam.iosSimulatorDevice=<UDID> :killcam-core:iosSimulatorArm64Test`
- **Status:** done
- **Commit:** see T13 (T9–T13 landed as one commit)

**Departure (T9).** The suite is one concrete class in `commonTest`, not a JVM-only `JvmApiContractTest`: the CIO Ktor
client and server both run on iOS, so the iOS simulator runs it unchanged, which also proves the server binds and
answers there. It does not yet cover every route in `docs/API.md` (mocks, breakpoints, conditions, storage with a
provider, live stream), nor the PIN rules over Wi-Fi: a non-loopback connection cannot be made from a loopback test.
The PIN and sharing-off rules are proved from another device in killcam-ios/T12. `KillcamPlatform.platform` was added
in T9 because the fake platform needs it to compile; T10 uses it.

### T10 — Report the platform in the info call
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/model/Models.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/platform/Platform.kt`,
  `CORE/commonTest/kotlin/com/krafton/killcam/core/contract/ApiContractSuite.kt`
- **Change:** `/api/info` and `/api/status` carry `platform` (`android` or `ios`) from the platform interface; the app
  version and the link keys stay as they are. Lands with root/T2 and dashboard/T1 (one wire contract).
- **Blocked by:** T9
- **Covers:** AC-2, AC-15
- **Verify:** `./gradlew -q :killcam-core:jvmTest --tests '*ApiContractSuite*'`
- **Status:** done
- **Commit:** see T13

### T11 — Answer a panel the platform cannot serve with a not-integrated payload
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/model/Models.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/server/KillcamServer.kt`,
  `CORE/commonTest/kotlin/com/krafton/killcam/core/contract/ApiContractSuite.kt`
- **Change:** When a provider is null (prefs, databases, files, MMKV, Remote Config), its routes answer 200 with
  `{ "status": "not_integrated", "panel", "todo" }`, never a server error. Lands with root/T2 and dashboard/T1.
- **Blocked by:** T9
- **Covers:** AC-6
- **Verify:** `./gradlew -q :killcam-core:jvmTest --tests '*ApiContractSuite*'`
- **Status:** done
- **Commit:** see T13

### T12 — Persist the tester's trigger choice
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/model/Models.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/store/KillcamStore.kt`,
  `CORE/commonMain/kotlin/com/krafton/killcam/core/server/KillcamServer.kt`,
  `CORE/commonTest/kotlin/com/krafton/killcam/core/contract/ApiContractSuite.kt`
- **Change:** `GET` and `PUT /api/settings/trigger` read and store `shake` or `bubble`; the stored choice outlives a
  restart and overrides the app's default; listeners hear a change. Lands with root/T2 and dashboard/T1.
- **Blocked by:** T9
- **Covers:** AC-10
- **Verify:** `./gradlew -q :killcam-core:jvmTest --tests '*ApiContractSuite*'`
- **Status:** done
- **Commit:** see T13

### T13 — Allow framing by loopback origins only
- **Files:** `CORE/commonMain/kotlin/com/krafton/killcam/core/server/KillcamServer.kt`,
  `CORE/commonTest/kotlin/com/krafton/killcam/core/contract/ApiContractSuite.kt`
- **Change:** Every response carries `Content-Security-Policy: frame-ancestors 'self' http://127.0.0.1:* http://localhost:*`.
- **Blocked by:** T9
- **Covers:** AC-14
- **Verify:** `./gradlew -q :killcam-core:jvmTest --tests '*ApiContractSuite*'`
- **Status:** done
- **Commit:** see T13

### T14 — Commit the rebuilt dashboard assets
- **Files:** `CORE/commonMain/resources/killcam-web/**` (moved from `CORE/main/resources/killcam-web/`)
- **Change:** The assets move with the module; `npm run build` in `dashboard/` writes there.
- **Blocked by:** dashboard/T2, dashboard/T3, dashboard/T4, dashboard/T5
- **Covers:** none
- **Verify:** `(cd dashboard && npm run build) && git diff --exit-code -- killcam-core/src/commonMain/resources/killcam-web`
- **Status:** done
- **Commit:** see git log

### T15 — Check that the branch changed nothing outside its sites
- **Files:** none
- **Change:** List the branch's changed files against `main`; each lies under `killcam-core/`, `killcam-ios/`,
  `killcam/`, `dashboard/`, `plans/` or a root file this spec's root plan names.
- **Blocked by:** T1–T14
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD | grep -vE '^(killcam-core|killcam-ios|killcam|dashboard|plans|docs)/|^(settings.gradle.kts|build.gradle.kts|gradle/libs.versions.toml|gradle.properties|README.md|AGENTS.md)$|^\.agents/skills/product-manager/SKILL.md$' ; test $? -eq 1`
- **Status:** done (branch diff against origin/main lies inside the sites' paths and the files the plans name)
- **Commit:**
