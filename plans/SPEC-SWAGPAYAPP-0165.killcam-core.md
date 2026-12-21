---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 3364abf0cb5eac21e4eeb6a540600abeeb169471
spec_repo_commit: ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa
site: {repo: killcam, path: killcam-core/}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

**Pinned to the spec's pull request branch**, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The store, observed through its timeline. `KillcamStore.navigationStack` takes the stack and records the event.

### T1 — Add the navigation timeline type and the stack entry model
- **Files:** `killcam-core/src/commonMain/kotlin/com/krafton/killcam/core/model/Models.kt`
- **Change:** `TimelineType.Navigation` and `NavStackEntry`.
- **Blocked by:** none
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam-core:jvmTest`
- **Status:** done
- **Commit:** 439630c

### T2 — Record one event per stack change
- **Files:** `killcam-core/src/commonMain/kotlin/com/krafton/killcam/core/store/KillcamStore.kt`, `killcam-core/src/jvmTest/kotlin/com/krafton/killcam/core/NavigationStackTest.kt`
- **Change:** `navigationStack` drops a repeat, labels the change and keeps the whole stack as JSON in the event.
- **Blocked by:** T1
- **Covers:** AC-1, AC-2
- **Verify:** `./gradlew :killcam-core:jvmTest --tests '*NavigationStackTest*'` (tests name SPEC-SWAGPAYAPP-0165/AC-1 and AC-2)
- **Status:** done
- **Commit:** 439630c

