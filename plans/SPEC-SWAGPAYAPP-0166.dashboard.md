---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: dfa70660fff754ec32fb9fd457bac53d7c9b2c91
spec_repo_commit: 1303419fd23549240218e8bb35cc6bb7877d19fe
site: {repo: killcam, path: dashboard/}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The dashboard's tree model, in unit tests.

### T1 — Read a tree and count, filter and find nodes
- **Files:** `dashboard/src/panels/viewTreeModel.ts`, `dashboard/src/panels/viewTreeModel.test.ts`
- **Change:** Pure functions: read the response (null when not a valid tree), count nodes per runtime, filter by runtime, find by text or identifier. Tests name SPEC-SWAGPAYAPP-0166/AC-6.
- **Blocked by:** none
- **Covers:** AC-6
- **Verify:** `npm test` in `dashboard/`
- **Status:** done
- **Commit:** cfdcd14

### T2 — Add the Tree page
- **Files:** `dashboard/src/panels/ViewTreePanel.tsx`, `dashboard/src/panels/ViewTree.module.css`, `dashboard/src/api/types.ts`, `dashboard/src/state/router.ts`, `dashboard/src/shell/routes.ts`, `dashboard/src/shell/AppShell.tsx`, `dashboard/src/kit/skeletons.tsx`
- **Change:** The page: the tree, runtime filter with counts, search, node bounds drawn over the latest frame, and a read-again button. Register it like the Stack page.
- **Blocked by:** T1
- **Covers:** AC-6
- **Verify:** `npx tsc --noEmit` and `npm test` in `dashboard/`
- **Status:** done
- **Commit:** cfdcd14

### T3 — Rebuild the bundled dashboard
- **Files:** `dashboard/`
- **Change:** Build and copy the output where the Stack page's was copied (the core's `killcam-web` resources and the replay page).
- **Blocked by:** T2
- **Covers:** AC-6
- **Verify:** `npm run build` in `dashboard/`
- **Status:** done
- **Commit:** cfdcd14

### T4 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `dashboard/`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**
