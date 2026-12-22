---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: dfa70660fff754ec32fb9fd457bac53d7c9b2c91
spec_repo_commit: 1303419fd23549240218e8bb35cc6bb7877d19fe
site: {repo: killcam, path: killcam-no-op/}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The public API parity check.

### T1 — Keep the no-op artifact in step
- **Files:** `killcam-no-op/`
- **Change:** Add anything the real artifact's public API gained; the provider is internal, so this may be nothing.
- **Blocked by:** killcam-core/T1
- **Covers:** AC-5
- **Verify:** `scripts/check-noop-api.sh`
- **Status:** done
- **Commit:** no change needed; scripts/check-noop-api.sh passes

### T2 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `killcam-no-op/`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**
