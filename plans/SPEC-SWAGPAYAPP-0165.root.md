---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 0ba3a91d9129c2ecad10f22d94bdbd1d311454dc
spec_repo_commit: fdb87eb3019449c33af5ecc8804dea9a9c55c2a0
site: {repo: killcam, path: ./}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/fdb87eb3019449c33af5ecc8804dea9a9c55c2a0/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/fdb87eb3019449c33af5ecc8804dea9a9c55c2a0/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

**Pinned to the spec's pull request branch**, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Choices.** The version moves to 0.3.1: 0.3.0 was part-published to the package registry and cannot be replaced. This plan landed with the code, not before it; the branch was built and tried first.

### T1 — Add the no-op twin to the parity check
- **Files:** `scripts/check-noop-api.sh`
- **Change:** The class list includes `KillcamStackEntry`, so the two artifacts are compared on it.
- **Blocked by:** none
- **Covers:** AC-3
- **Verify:** `scripts/check-noop-api.sh` exits 0
- **Status:** done
- **Commit:** 439630c

### T2 — Document and version the stack viewer
- **Files:** `docs/API.md`, `docs/FEATURES.md`, `docs/TRACKER.md`, `gradle.properties`
- **Change:** The navigation event in the API doc, a feature section, a tracker row and the version bump.
- **Blocked by:** none
- **Covers:** none
- **Verify:** `git diff origin/main --stat -- docs gradle.properties` lists the four files
- **Status:** done
- **Commit:** 439630c

