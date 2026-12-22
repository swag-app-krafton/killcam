---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: 9c29e54086cf39e93f8b2dc794e22944098dcd95
spec_repo_commit: 6122e51925ae09c49d34802fc099dac28f49f006
site: {repo: killcam, path: killcam-ios/}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/6122e51925ae09c49d34802fc099dac28f49f006/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/6122e51925ae09c49d34802fc099dac28f49f006/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The iOS agent's HTTP API on the simulator, and the Swift reader.

### T1 — Offer a view-tree provider on iOS
- **Files:** `killcam-ios/src/iosMain/kotlin/com/krafton/killcam/ios/KillcamIos.kt`
- **Change:** Accept a neutral node list from the Swift bridge and serve it as the platform's view-tree provider.
- **Blocked by:** killcam-core/T1
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam-ios:compileKotlinIosSimulatorArm64`
- **Status:** todo
- **Commit:**

### T2 — Read the key window in Swift
- **Files:** `killcam-ios/swift/Killcam.swift`
- **Change:** Walk the key window's views and accessibility elements on the main thread, classify Compose-iOS and React Native views by class, mark secure text fields and drop their text.
- **Blocked by:** T1
- **Covers:** AC-3
- **Verify:** `xcodebuild build` of the sample for iPhone 17e (UDID 088B1AC6)
- **Status:** todo
- **Commit:**

### T3 — Test through the agent's API
- **Files:** `killcam-ios/src/iosTest/kotlin/com/krafton/killcam/ios/ViewTreeTest.kt`
- **Change:** `GET /api/viewtree` returns the tree a provider reports. Test names SPEC-SWAGPAYAPP-0166/AC-1.
- **Blocked by:** T1
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam-ios:iosSimulatorArm64Test --tests '*ViewTreeTest*'`
- **Status:** todo
- **Commit:**

### T4 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `killcam-ios/`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**
