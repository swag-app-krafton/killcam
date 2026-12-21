---
spec: SPEC-SWAGPAYAPP-0160
spec_blob: 3d468914a234b7f0eb518a32dc7328376b9ced74
spec_repo_commit: cfdfd01f918f648533314e6138e533ed8b8b75bd
site: {repo: killcam, path: dashboard/}
branch: spec/SPEC-SWAGPAYAPP-0160
status: draft
approved_by:
pipeline_version: core@cfdfd01+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0160](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/specs/SPEC-SWAGPAYAPP-0160.md) · Intent: [INT-SWAGPAYAPP-0154](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/intents/INT-SWAGPAYAPP-0154.md)

**Pinned to the spec's pull request branch**; re-pin once it merges.

**Choices.** `dashboard/src/design/` is never edited; new pieces go in `dashboard/src/kit/`. Copy follows the repo's
wording rules (British spelling, status never by colour alone). `TEST` is `(cd dashboard && npm test)`.

**Departure (T1).** The dashboard had no test runner, so T1 adds `vitest` (`npm test`, `vitest.config.ts`); the vendored
design system's own tests stay out of the run. Components are tested by rendering to markup, which needs no DOM library.
A not-integrated answer is turned into a typed failure in `api/client.ts`, so the panels change in one line each.

### T1 — Add the new wire types
- **Files:** `dashboard/src/api/types.ts`
- **Change:** `platform` on info and status, the not-integrated payload, the trigger setting. Lands with
  killcam-core/T10–T12 and root/T2.
- **Blocked by:** killcam-core/T10, killcam-core/T11, killcam-core/T12
- **Covers:** none
- **Verify:** `(cd dashboard && npx tsc --noEmit)`
- **Status:** done
- **Commit:** see git log

### T2 — Show a not-integrated panel as a warning with a TODO line
- **Files:** `dashboard/src/kit/NotIntegrated.tsx`, `dashboard/src/kit/NotIntegrated.test.tsx`,
  `dashboard/src/panels/StoragePanel.tsx`, `dashboard/src/panels/RemoteConfigPanel.tsx`
- **Change:** A panel whose route answers not integrated shows a warning (icon and text, not colour alone) naming the
  panel and its TODO, in place of its content; the tab stays.
- **Blocked by:** T1
- **Covers:** AC-6
- **Verify:** `TEST -- NotIntegrated`
- **Status:** done
- **Commit:** see git log

### T3 — Show the platform and the iOS connection steps
- **Files:** `dashboard/src/shell/TopBar.tsx`, `dashboard/src/shell/Embed.tsx`, `dashboard/src/shell/SessionDetails.tsx`
- **Change:** The top bar names the platform; the USB step reads `adb forward tcp:8090 tcp:8090` on Android and
  `iproxy 8090 8090` on iOS.
- **Blocked by:** T1
- **Covers:** none
- **Verify:** `TEST`
- **Status:** done
- **Commit:** see git log

### T4 — Let the tester choose shake or the bubble in the in-app menu
- **Files:** `dashboard/src/kit/TriggerSetting.tsx`, `dashboard/src/kit/TriggerSetting.test.tsx`,
  `dashboard/src/shell/AppShell.tsx`
- **Change:** A two-way choice, shake or bubble, read and written through `/api/settings/trigger`, shown in the in-app
  window's menu and the settings view.
- **Blocked by:** T1
- **Covers:** AC-10
- **Verify:** `TEST -- TriggerSetting`
- **Status:** done
- **Commit:** see git log

### T5 — Add the swagperf embed layout and point the build at the moved assets
- **Files:** `dashboard/src/state/app.ts`, `dashboard/src/shell/AppShell.tsx`, `dashboard/src/state/app.test.ts`,
  `dashboard/vite.config.ts`
- **Change:** `?embed=swagperf` drops the sidebar and brand for swagperf's frame, as `?embed=devtools` does; the build
  writes to `killcam-core/src/commonMain/resources/killcam-web/`.
- **Blocked by:** T1, killcam-core/T1
- **Covers:** AC-14
- **Verify:** `TEST -- app && (cd dashboard && npm run build) && test -f ../killcam-core/src/commonMain/resources/killcam-web/index.html`
- **Status:** done
- **Commit:** see git log

### T6 — Check that the branch changed nothing outside its sites
- **Files:** none
- **Change:** As killcam-core/T15.
- **Blocked by:** T1–T5
- **Covers:** none
- **Verify:** the same command as killcam-core/T15
- **Status:** done (branch diff against origin/main lies inside the sites' paths and the files the plans name)
- **Commit:**
