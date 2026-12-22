---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: dfa70660fff754ec32fb9fd457bac53d7c9b2c91
spec_repo_commit: 1303419fd23549240218e8bb35cc6bb7877d19fe
site: {repo: killcam, path: killcam-ios/}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The iOS agent's HTTP API on the simulator, and the Swift reader.

### T1 — Offer a view-tree provider on iOS
- **Files:** `killcam-ios/src/iosMain/kotlin/com/krafton/killcam/ios/KillcamIos.kt` (an internal `port` for a test's own port)
- **Change:** Accept a neutral node list from the Swift bridge and serve it as the platform's view-tree provider.
- **Blocked by:** killcam-core/T1
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam-ios:compileKotlinIosSimulatorArm64`
- **Status:** done
- **Commit:** 9958873

### T2 — Read the app window in Kotlin over UIKit
- **Files:** `killcam-ios/src/iosMain/kotlin/com/krafton/killcam/ios/IosViewTree.kt`, `killcam-ios/src/iosMain/kotlin/com/krafton/killcam/ios/IosPlatform.kt`
- **Change:** Walk the app window's views and accessibility elements on the main thread, mark secure text fields and drop their text; with no app UI (a test binary) there is no window and the answer is empty.
- **Blocked by:** T1
- **Covers:** AC-3
- **Verify:** `./gradlew :killcam-ios:compileKotlinIosSimulatorArm64`
- **Status:** done
- **Commit:** 9958873

### T3 — Test through the agent's API
- **Files:** `killcam-ios/src/iosTest/kotlin/com/krafton/killcam/ios/ViewTreeTest.kt`
- **Change:** `GET /api/viewtree` returns the tree a provider reports. Test names SPEC-SWAGPAYAPP-0166/AC-1.
- **Blocked by:** T1
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam-ios:iosSimulatorArm64Test --tests '*ViewTreeTest*'`
- **Status:** done
- **Commit:** 9958873

### T4 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `killcam-ios/`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**
