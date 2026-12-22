---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 0ba3a91d9129c2ecad10f22d94bdbd1d311454dc
spec_repo_commit: f09956825c0eae1dfd835506fdd76929da4dfb80
site: {repo: killcam, path: killcam/}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/f09956825c0eae1dfd835506fdd76929da4dfb80/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/f09956825c0eae1dfd835506fdd76929da4dfb80/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

Pinned to the spec repository's `main`, where the approved spec merged.

**Choices.** `KillcamStackEntry` lives in `killcam/src/shared/kotlin`, which `killcam-no-op` compiles too, so the two cannot disagree on it.

### T1 — Add the public call and report it to the store
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/Killcam.kt`, `killcam/src/main/kotlin/com/krafton/killcam/internal/KillcamRuntime.kt`, `killcam/src/shared/kotlin/com/krafton/killcam/KillcamStackEntry.kt`
- **Change:** `Killcam.navigationStack(entries)` maps to the core model, records the event and makes the top entry the current screen.
- **Blocked by:** killcam-core/T2
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam:compileDebugKotlin`
- **Status:** done
- **Commit:** 439630c

