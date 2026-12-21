---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 3364abf0cb5eac21e4eeb6a540600abeeb169471
spec_repo_commit: ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa
site: {repo: killcam, path: killcam-ios/}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

**Pinned to the spec's pull request branch**, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The iOS agent's HTTP API, run on the iPhone 17e simulator with `-Pkillcam.iosSimulatorDevice=<UDID>`.

### T1 — Add the iOS call and the bridge wiring
- **Files:** `killcam-ios/src/iosMain/kotlin/com/krafton/killcam/ios/KillcamIos.kt`, `killcam-ios/swift/Killcam.swift`
- **Change:** `KillcamIos.navigationStack` reports to the store; the Swift bridge observes the app core's neutral observer and calls it.
- **Blocked by:** killcam-core/T2
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam-ios:iosSimulatorArm64Test -Pkillcam.iosSimulatorDevice=<UDID>`
- **Status:** done
- **Commit:** 439630c

### T2 — Test the iOS event
- **Files:** `killcam-ios/src/iosTest/kotlin/com/krafton/killcam/ios/AppApiTest.kt`
- **Change:** A test reports stacks and reads the events through `/api/timeline`.
- **Blocked by:** T1
- **Covers:** AC-1, AC-2
- **Verify:** the simulator test above, with `AppApiTest` green (tests name SPEC-SWAGPAYAPP-0165/AC-1 and AC-2)
- **Status:** done
- **Commit:** 439630c

