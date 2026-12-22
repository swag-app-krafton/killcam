---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: dfa70660fff754ec32fb9fd457bac53d7c9b2c91
spec_repo_commit: 1303419fd23549240218e8bb35cc6bb7877d19fe
site: {repo: killcam, path: ./}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** Documents, the version, and the parity script.

### T1 — Document the API and the feature
- **Files:** `docs/API.md`, `docs/FEATURES.md`, `docs/TRACKER.md`
- **Change:** The view-tree call in the API, a new section in FEATURES, the tracker row.
- **Blocked by:** killcam-core/T3
- **Covers:** AC-1
- **Verify:** `git diff --stat` shows only those files
- **Status:** done
- **Commit:** 9ed6570

### T2 — Bump the version
- **Files:** `gradle.properties`
- **Change:** `KILLCAM_VERSION` to the next minor.
- **Blocked by:** none
- **Covers:** AC-8
- **Verify:** `grep KILLCAM_VERSION gradle.properties`
- **Status:** done
- **Commit:** 9ed6570

### T3 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `./`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**
