---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 0ba3a91d9129c2ecad10f22d94bdbd1d311454dc
spec_repo_commit: f09956825c0eae1dfd835506fdd76929da4dfb80
site: {repo: killcam, path: killcam-no-op/}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/f09956825c0eae1dfd835506fdd76929da4dfb80/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/f09956825c0eae1dfd835506fdd76929da4dfb80/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

Pinned to the spec repository's `main`, where the approved spec merged.

### T1 — Add the no-op twin of the call
- **Files:** `killcam-no-op/src/main/kotlin/com/krafton/killcam/Killcam.kt`
- **Change:** `navigationStack(entries)` does nothing.
- **Blocked by:** killcam/T1
- **Covers:** AC-3
- **Verify:** `scripts/check-noop-api.sh` exits 0
- **Status:** done
- **Commit:** 439630c

