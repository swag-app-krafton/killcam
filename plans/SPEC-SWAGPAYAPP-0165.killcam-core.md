---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 0ba3a91d9129c2ecad10f22d94bdbd1d311454dc
spec_repo_commit: fdb87eb3019449c33af5ecc8804dea9a9c55c2a0
site: {repo: killcam, path: killcam-core/}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/fdb87eb3019449c33af5ecc8804dea9a9c55c2a0/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/fdb87eb3019449c33af5ecc8804dea9a9c55c2a0/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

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

