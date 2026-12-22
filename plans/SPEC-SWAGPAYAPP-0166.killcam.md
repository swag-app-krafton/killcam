---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: dfa70660fff754ec32fb9fd457bac53d7c9b2c91
spec_repo_commit: 1303419fd23549240218e8bb35cc6bb7877d19fe
site: {repo: killcam, path: killcam/}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The Android reader, observed through an instrumented test on a device or emulator, and through the API with the reader wired in.

### T1 — Read the foreground window into neutral nodes
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/internal/AndroidViewTree.kt`
- **Change:** Walk the foreground activity's view hierarchy on the main thread; inside a Compose view, walk its semantics tree through Compose's public `RootForTest` (compileOnly, so an app without Compose gets none; the accessibility node provider cannot be walked, as its child ids sit behind a blocked hidden API); read class, text, test tag, clickable and bounds; report FLAG_SECURE windows as secure; never read a password field's text.
- **Blocked by:** killcam-core/T1
- **Covers:** AC-3, AC-7
- **Verify:** `./gradlew :killcam:compileReleaseKotlin`
- **Status:** done
- **Commit:** 794f2ba

### T2 — Wire the reader into the Android platform
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/internal/AndroidPlatform.kt`
- **Change:** Offer the reader as the platform's view-tree provider.
- **Blocked by:** T1
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam:compileReleaseKotlin`
- **Status:** done
- **Commit:** 794f2ba

### T3 — Instrumented test: a Compose view and a React Native view
- **Files:** `killcam/src/androidTest/kotlin/com/krafton/killcam/ViewTreeReaderTest.kt`
- **Change:** A window with a real Compose view (the Compose compiler plugin is applied to the module for this test only) and a React Native-shaped view returns a node of each runtime with bounds. Test names SPEC-SWAGPAYAPP-0166/AC-7.
- **Blocked by:** T1
- **Covers:** AC-7
- **Verify:** `./gradlew :killcam:connectedAndroidTest --tests '*ViewTreeReaderTest*'`
- **Status:** done
- **Commit:** 794f2ba

### T4 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `killcam/`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**
