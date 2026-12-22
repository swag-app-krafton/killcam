---
spec: SPEC-SWAGPAYAPP-0165
spec_blob: 0ba3a91d9129c2ecad10f22d94bdbd1d311454dc
spec_repo_commit: f09956825c0eae1dfd835506fdd76929da4dfb80
site: {repo: killcam, path: dashboard/}
branch: experiment/stack-viewer
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/f09956825c0eae1dfd835506fdd76929da4dfb80/swagpayapp/specs/SPEC-SWAGPAYAPP-0165.md) · Intent: [INT-SWAGPAYAPP-0165](https://github.com/swag-app-krafton/kinvrs-canon/blob/f09956825c0eae1dfd835506fdd76929da4dfb80/swagpayapp/intents/INT-SWAGPAYAPP-0165.md)

Pinned to the spec repository's `main`, where the approved spec merged.

**Seam.** `stackModel.ts`, the page's pure functions, so a test needs no browser. The page's look was checked by eye in a browser against a running agent.

### T1 — Read a stack and choose a frame
- **Files:** `dashboard/src/panels/stackModel.ts`, `dashboard/src/panels/stackModel.test.ts`
- **Change:** `stackOf` reads the stack and params from an event; `latestFrame` picks the frame for a peek.
- **Blocked by:** none
- **Covers:** AC-4, AC-5
- **Verify:** `cd dashboard && npm test`
- **Status:** done
- **Commit:** 439630c

### T2 — Draw the Stack page and register it
- **Files:** `dashboard/src/panels/StackPanel.tsx`, `dashboard/src/panels/Stack.module.css`, `dashboard/src/shell/AppShell.tsx`, `dashboard/src/shell/routes.ts`, `dashboard/src/state/router.ts`, `dashboard/src/kit/skeletons.tsx`, `dashboard/src/api/types.ts`, `dashboard/src/panels/ReplayPanel.tsx`
- **Change:** The 3D cards, the three modes, the peek, the history, the Replay entry; the built output under `killcam-core/src/commonMain/resources/` is committed with it.
- **Blocked by:** T1
- **Covers:** none
- **Verify:** `cd dashboard && npx tsc --noEmit && npm run build`
- **Status:** done
- **Commit:** 439630c

