---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 3364abf0cb5eac21e4eeb6a540600abeeb169471
spec_repo_commit: ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa
site: {repo: killcam, path: ./}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/ec7279b9ce8f0ba83b1c61f7bdfab9864463b2aa/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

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

