---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 3364abf0cb5eac21e4eeb6a540600abeeb169471
spec_repo_commit: ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa
site: {repo: killcam, path: killcam/}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

**Pinned to the spec's pull request branch**, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Choices.** `KillcamStackEntry` lives in `killcam/src/shared/kotlin`, which `killcam-no-op` compiles too, so the two cannot disagree on it.

### T1 — Add the public call and report it to the store
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/Killcam.kt`, `killcam/src/main/kotlin/com/krafton/killcam/internal/KillcamRuntime.kt`, `killcam/src/shared/kotlin/com/krafton/killcam/KillcamStackEntry.kt`
- **Change:** `Killcam.navigationStack(entries)` maps to the core model, records the event and makes the top entry the current screen.
- **Blocked by:** killcam-core/T2
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam:compileDebugKotlin`
- **Status:** done
- **Commit:** 439630c

