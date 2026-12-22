---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: 9c29e54086cf39e93f8b2dc794e22944098dcd95
spec_repo_commit: 6122e51925ae09c49d34802fc099dac28f49f006
site: {repo: killcam, path: killcam/}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/6122e51925ae09c49d34802fc099dac28f49f006/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/6122e51925ae09c49d34802fc099dac28f49f006/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The Android reader, observed through an instrumented test on a device or emulator, and through the API with the reader wired in.

### T1 — Read the foreground window into neutral nodes
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/internal/AndroidViewTree.kt`
- **Change:** Walk the foreground activity's view hierarchy on the main thread; inside a Compose view, walk its accessibility node provider's semantics nodes; read class, text, test tag, clickable and bounds; report FLAG_SECURE windows as secure; never read a password field's text.
- **Blocked by:** killcam-core/T1
- **Covers:** AC-3, AC-7
- **Verify:** `./gradlew :killcam:compileReleaseKotlin`
- **Status:** todo
- **Commit:**

### T2 — Wire the reader into the Android platform
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/internal/AndroidPlatform.kt`
- **Change:** Offer the reader as the platform's view-tree provider.
- **Blocked by:** T1
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam:compileReleaseKotlin`
- **Status:** todo
- **Commit:**

### T3 — Instrumented test: a Compose view and a React Native view
- **Files:** `killcam/src/androidTest/kotlin/com/krafton/killcam/ViewTreeReaderTest.kt`
- **Change:** A window with a Compose view and a React Native-style view returns a node of each runtime with bounds. Test names SPEC-SWAGPAYAPP-0166/AC-7.
- **Blocked by:** T1
- **Covers:** AC-7
- **Verify:** `./gradlew :killcam:connectedAndroidTest --tests '*ViewTreeReaderTest*'`
- **Status:** todo
- **Commit:**

### T4 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `killcam/`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**
