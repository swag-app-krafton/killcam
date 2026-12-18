---
spec: SPEC-SWAGPAYAPP-0160
spec_blob: 3d468914a234b7f0eb518a32dc7328376b9ced74
spec_repo_commit: cfdfd01f918f648533314e6138e533ed8b8b75bd
site: {repo: killcam, path: ./}
branch: spec/SPEC-SWAGPAYAPP-0160
status: draft
approved_by:
pipeline_version: core@cfdfd01+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0160](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/specs/SPEC-SWAGPAYAPP-0160.md) · Intent: [INT-SWAGPAYAPP-0154](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/intents/INT-SWAGPAYAPP-0154.md)

**Pinned to the spec's pull request branch**; re-pin once it merges.

**Choices.** Killcam's version goes to `0.2.0` (a new iOS artifact and a changed default). The root holds only build
settings and documents; code lives in the module sites. Killcam stays plug and play: a host app needs its dependency and
one start call (`Killcam.install(app)` on Android, `Killcam.start()` on iOS), and this spec adds no required call to
either.

### T1 — Add the multiplatform plugin, the new libraries and the iOS module to the build
- **Files:** `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`
- **Change:** Declare the Kotlin multiplatform plugin at the root (`apply false`, as the other plugins; a plugin already
  on the classpath refuses a second version). Departure: `settings.gradle.kts` includes `:killcam-ios` in
  killcam-ios/T1, when the module exists. Add the plugin alias, `kotlinx-atomicfu`,
  `kotlinx-datetime` and `kotlinx-io-core` at versions built for Kotlin 2.4.10; set the version to `0.2.0`.
- **Blocked by:** none
- **Covers:** none
- **Verify:** `./gradlew -q help`
- **Status:** done
- **Commit:**

### T2 — Document the API's additions
- **Files:** `docs/API.md`
- **Change:** `platform` in the info and status calls, the not-integrated payload, `/api/settings/trigger`, the framing
  policy, and the iOS in-app window's `window.KillcamNative` (the same methods, the iOS share sheet). Lands with
  killcam-core/T10–T12 and dashboard/T1.
- **Blocked by:** killcam-core/T10, killcam-core/T11, killcam-core/T12
- **Covers:** none
- **Verify:** `grep -q '/api/settings/trigger' docs/API.md && grep -q 'not_integrated' docs/API.md && grep -q 'frame-ancestors' docs/API.md`
- **Status:** done
- **Commit:** see git log

### T3 — Describe adding Killcam to an iOS app
- **Files:** `README.md`
- **Change:** Replace "Android only for now" with an iOS section: the framework, linking it only in debug and QA
  configurations, `install`, the network inspector bridge, opening the dashboard with `iproxy 8090 8090`, and shake as
  the default trigger on both platforms.
- **Blocked by:** killcam-ios/T16
- **Covers:** none
- **Verify:** `! grep -q 'Android only for now' README.md && grep -q 'iproxy 8090 8090' README.md`
- **Status:** done
- **Commit:**

### T4 — Update the tracker, the feature reference and the backlog
- **Files:** `docs/TRACKER.md`, `docs/FEATURES.md`, `docs/BACKLOG.md`, `AGENTS.md`
- **Change:** The iOS agent row and the swagperf lane row move to in progress (then shipped); FEATURES gains the iOS
  behaviour of each panel and the trigger setting; the backlog's "Android only" line goes; AGENTS.md names the
  dashboard build's new output folder and the iOS module's simulator tests.
- **Blocked by:** killcam-ios/T15
- **Covers:** none
- **Verify:** `! grep -q 'Killcam is Android only' docs/BACKLOG.md docs/FEATURES.md`
- **Status:** done
- **Commit:**

### T5 — Check that the branch changed nothing outside its sites
- **Files:** none
- **Change:** As killcam-core/T15, for the root files this plan names.
- **Blocked by:** T1–T4
- **Covers:** none
- **Verify:** the same command as killcam-core/T15
- **Status:** done (branch diff against origin/main lies inside the sites' paths and the files the plans name)
- **Commit:**
