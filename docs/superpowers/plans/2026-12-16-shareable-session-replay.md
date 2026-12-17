# Shareable session replay Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every Killcam bug bundle contains a `replay.html` that plays the recorded session offline, and the phone's Share acts on the session in view instead of always the live one.

**Architecture:** A second Vite build of the existing dashboard produces one self-contained HTML template (JS, CSS and fonts inlined, no module scripts). The server fills the template with the session's `SessionBundle` JSON at export and writes it into the zip next to `screenshots/`. In standalone mode the dashboard skips the live connection, preloads `bundleStore` with the embedded bundle and reads frames from `screenshots/<id>.jpg`. On the phone a new `KillcamNative.shareSession(id)` bridge method and an export-URL-aware download listener share the chosen session.

**Tech Stack:** Kotlin (killcam-core, killcam), React 19 + Vite + TypeScript (dashboard), headless Chrome for the `file://` check.

**Spec:** `docs/superpowers/specs/2026-12-16-shareable-session-replay-design.md`

## Global Constraints

- Before the first edit, show a **Decision sweep** block (workspace rule, `decision-sweep` skill); at the end, **Decisions honoured**. The spec's "Decisions honoured" is the starting list.
- No new capture, no video, no hosted links, no network requests from `replay.html` (spec Non-goals and Anti-goals).
- Never edit `dashboard/src/design/`; wrap in `dashboard/src/kit/` (AGENTS.md).
- No change to the wire contract (`types.ts`, `Models.kt`, `docs/API.md`). If a task finds it needs one, stop and say so.
- No new public API in `killcam/`; `scripts/check-noop-api.sh` must stay green.
- After any `dashboard/` change run `npm run build` in `dashboard/` and keep the regenerated `killcam-core/src/main/resources/killcam-web/` and `killcam-replay/` output (committed).
- Dashboard copy: British spelling, a unit on every number, no playful copy, status never by colour alone.
- Git: nothing is pushed; commit only when the user asks, by path with `git commit -- <paths>`, with no Claude attribution lines.
- Chrome for checks: `/Applications/Google Chrome.app/Contents/MacOS/Google Chrome`.

## Review Focus

Inputs the spec implies but its goals don't test, most likely first:

1. A body, log or label containing `</script>`, `<!--` or U+2028 (an HTML error page captured as a response). `replay.html` must still open and show it as text. Pinned in Task 3.
2. `replay.html` opened without its `screenshots/` folder (opened from inside the zip preview). It must say the frames are missing and how to fix it, not show broken-image icons. Pinned in Task 2.
3. A crash session with no screenshots. Replay shows "No screenshots in this session" and still lists calls and logs. Pinned in Task 2.
4. `shareSession` for an id that was pruned or deleted. A toast says the session was not found; no empty zip is shared. Pinned in Task 4.
5. A large session (hundreds of network calls with big bodies). Record the `replay.html` size and the time to first paint; flag it if over 25 MB. Pinned in Task 5.

---

### Task 1: Standalone single-file build that opens from `file://` (the gate)

If this task cannot make the page run from a double-click, stop and tell the user before Task 2.

**Files:**
- Create: `dashboard/replay.html` (Vite entry, with an empty `<script id="killcam-session" type="application/json"></script>`)
- Create: `dashboard/src/standalone/main.tsx` (entry)
- Create: `dashboard/vite.standalone.config.ts`
- Create: `dashboard/dev/check-standalone.mjs` (the check used by Tasks 1, 2 and 5)
- Modify: `dashboard/package.json` (`build:standalone`; `build` runs both builds)
- Output (committed): `killcam-core/src/main/resources/killcam-replay/replay.html`

**Interfaces:**
- Produces: the template file above, containing the exact tag `<script id="killcam-session" type="application/json"></script>` once. Task 3 replaces that tag.
- Produces: `node dashboard/dev/check-standalone.mjs <bundle.json> [--no-frames]` exits non-zero with a message when the checks fail. It writes the bundle into the template, with two generated JPEGs under `screenshots/` (none with `--no-frames`), into a temp folder, opens it in headless Chrome from `file://` and checks the DOM.

- [ ] **Step 1: Write `check-standalone.mjs` first, with a fixture.** Take a saved-session `SessionBundle` from the mock server (`npm run mock`, `GET /api/sessions/{id}`) into `dashboard/dev/fixtures/session-bundle.json`. The script's first assertions: the page's DOM contains the session's app name and a timeline screen name, and contains neither "Device unreachable" nor "Reconnecting".
- [ ] **Step 2: Run it against the current build to see it fail.** Run: `node dashboard/dev/check-standalone.mjs dashboard/dev/fixtures/session-bundle.json`. Expected: FAIL, template not found.
- [ ] **Step 3: Implement `vite.standalone.config.ts`.** `base: './'`, input `replay.html`, `outDir` `../killcam-core/src/main/resources/killcam-replay`, `build.rollupOptions.output` as `format: 'iife'` with `inlineDynamicImports: true`, `cssCodeSplit: false`, `assetsInlineLimit: 100_000_000` so fonts become data URIs, same `@` alias as `vite.config.ts`. A small plugin in the same file inlines the emitted JS and CSS into the HTML (the script goes at the end of `<body>`; escape `</script` as `<\/script` inside the code) and drops the emitted asset files. The output must contain no `type="module"`, no `crossorigin` and no `src=`/`href=` to a file.
- [ ] **Step 4: Implement `src/standalone/main.tsx`.** Read `JSON.parse(document.getElementById('killcam-session').textContent)` as `SessionBundle`; put it into `bundleStore` as `{status:'ready', bundle, error:null}` under its `session.id`; set `appStore.selected` to that id; call `applyTheme`; render `AppShell`. Do not call `connectLive`. Route stays the existing hash router.
- [ ] **Step 5: Build and run the check.** Run: `cd dashboard && npm run build:standalone && node dev/check-standalone.mjs dev/fixtures/session-bundle.json`. Expected: PASS. Also confirm `grep -c 'type="module"' ../killcam-core/src/main/resources/killcam-replay/replay.html` prints `0`.
- [ ] **Step 6: Update `package.json`.** `"build": "tsc --noEmit && vite build && vite build -c vite.standalone.config.ts"`. Run `npm run build`; expected: both outputs written, no type errors.
- [ ] **Step 7: Commit** `dashboard/` and the two resource folders (only if the user has asked).

### Task 2: Standalone mode behaves as a viewer

**Files:**
- Modify: `dashboard/src/state/app.ts` (add `standalone: boolean`, true when the embedded session tag has text), `dashboard/src/state/session.ts` (`screenshotUrl`), `dashboard/src/shell/AppShell.tsx`, `dashboard/src/shell/Sidebar.tsx`, `dashboard/src/shell/TopBar.tsx`, `dashboard/src/shell/PageHeader.tsx`, `dashboard/src/panels/ReplayPanel.tsx`, and the Network, Logs and Crashes panels where they call `api.`
- Test: `dashboard/dev/check-standalone.mjs` (extend)

**Interfaces:**
- Consumes: `appStore`, `bundleStore`, `useSessionView`, `screenshotUrl(key, id)` (all existing).
- Produces: `AppState.standalone: boolean`. `screenshotUrl` returns `screenshots/${enc(id)}.jpg` when `standalone`, else the current `api/sessions/...` URL.

- [ ] **Step 1: Extend the check.** Add assertions to `check-standalone.mjs`: the DOM has no sidebar link to Mocks, Endpoints, Flags, Remote Config, Actions, Sessions or Storage; has links to Replay, Network, Logs and Crashes; has no "Pause capture", "Mark moment", "Save session" or "Export .zip"; the first `<img>` `src` starts with `screenshots/`. Add a `--no-frames` case asserting the text "Frame not found. Unzip the whole bundle, then open replay.html from the folder." appears after load, and a case with a bundle whose `timeline` has no screenshot events asserting "No screenshots in this session".
- [ ] **Step 2: Run to see it fail.** Run: `node dashboard/dev/check-standalone.mjs dashboard/dev/fixtures/session-bundle.json`. Expected: FAIL on the sidebar assertions.
- [ ] **Step 3: Add `standalone` to `appStore`** and make `screenshotUrl` relative as above.
- [ ] **Step 4: Trim the shell when `standalone`.** The sidebar lists only `SCREENS` with `session: true`; the top bar shows the session box and the theme toggle only; `ConnectionBanner`, `BreakpointTray`, `ConditionsBanner` and `PinScreen` are not rendered; the page header shows the session in view without the picker's "Follow live".
- [ ] **Step 5: Make every call from the four session panels safe.** `grep -n "api\." dashboard/src/panels/{ReplayPanel,NetworkPanel,NetworkDetail,LogsPanel,CrashesPanel,crashDetail}.tsx`. Each hit either works from the embedded bundle (cURL is built in the browser by `lib/curl.ts`) or its button is hidden when `standalone` ("Mock this", "Repeat", "Capture a screenshot now"). No request to `api/` may remain reachable.
- [ ] **Step 6: Frame fallback in Replay.** When a frame's image fails to load and `standalone`, show the text "Frame not found. Unzip the whole bundle, then open replay.html from the folder." where the image would be.
- [ ] **Step 7: Build and run the check.** Run: `cd dashboard && npm run build && node dev/check-standalone.mjs dev/fixtures/session-bundle.json && node dev/check-standalone.mjs dev/fixtures/session-bundle.json --no-frames`. Expected: PASS. Take a headless screenshot of the Replay page and read it as an image to confirm it looks right in dark and light.
- [ ] **Step 8: Check the normal dashboard is unchanged.** Run `npm run mock`, open `http://localhost:8090/` and `?embed=1`, confirm the sidebar, top bar and Replay behave as before.
- [ ] **Step 9: Commit** (only if asked).

### Task 3: Export writes `replay.html`

**Files:**
- Create: `killcam-core/src/main/kotlin/com/krafton/killcam/core/session/ReplayPage.kt`
- Modify: `killcam-core/src/main/kotlin/com/krafton/killcam/core/session/SessionStore.kt` (`export`, `readme`)
- Test: `killcam-core/src/test/kotlin/com/krafton/killcam/core/ReplayPageTest.kt`, `killcam-core/src/test/kotlin/com/krafton/killcam/core/ServerTest.kt` (`saveExportAndCrashRecovery`)

**Interfaces:**
- Consumes: the template from Task 1, resource path `/killcam-replay/replay.html`.
- Produces: `public object ReplayPage { public fun render(template: String, bundleJson: String): String?; public fun template(): String? }`. `render` replaces the single `<script id="killcam-session" type="application/json"></script>` tag with the same tag holding `bundleJson` escaped (`<` as `<`, U+2028 and U+2029 as ` `/` `), and returns null when the tag is not found exactly once. `template()` reads the resource, null if absent.

- [ ] **Step 1: Write failing tests in `ReplayPageTest`.** `renderEscapesScriptEndAndComments`: bundle JSON containing `"</script><!-- "` gives output where the only `</script>` after the data tag is the tag's own, and `JSON.parse`-equivalent decoding of the tag text (use `KillcamJson.decodeFromString`) equals the input. `renderReturnsNullWithoutExactlyOneTag`: zero tags and two tags both give null.
- [ ] **Step 2: Run to see them fail.** Run: `./gradlew :killcam-core:test --tests '*ReplayPageTest*'`. Expected: FAIL, `ReplayPage` unresolved.
- [ ] **Step 3: Implement `ReplayPage`** to the signatures above.
- [ ] **Step 4: Extend `ServerTest.saveExportAndCrashRecovery`.** After the live export, assert `names` contains `replay.html` and that the entry's text contains the bundle's session id; also fetch `/api/sessions/${saved.id}/export` for the saved session and assert the same.
- [ ] **Step 5: Run to see it fail.** Run: `./gradlew :killcam-core:test --tests '*ServerTest.saveExportAndCrashRecovery'`. Expected: FAIL, no `replay.html`.
- [ ] **Step 6: Implement in `SessionStore.export`.** After `session.json`, if `ReplayPage.template()` and `render(...)` are non-null, write `replay.html`; when either is null skip it and do not fail. Add to `readme`: a line listing `replay.html` ("unzip the whole bundle, then open replay.html in a browser; it plays the session offline"), and a final line "This bundle holds request and response bodies and screenshots exactly as captured, including personal and payment data. Share it only with people who should see them."
- [ ] **Step 7: Run all core tests.** Run: `./gradlew :killcam-core:test`. Expected: PASS.
- [ ] **Step 8: Check the real artefact once.** Start the demo server (`killcam-core/src/test/.../demo/DemoServer.kt`), download `/api/sessions/live/export`, unzip, and run `node dashboard/dev/check-standalone.mjs` against the unzipped folder's `replay.html` (extend the script to accept an existing `replay.html` path).
- [ ] **Step 9: Commit** (only if asked).

### Task 4: Phone Share acts on the session in view

**Files:**
- Create: `killcam/src/main/kotlin/com/krafton/killcam/internal/ui/ExportUrl.kt`
- Test: `killcam/src/test/kotlin/com/krafton/killcam/internal/ExportUrlTest.kt`
- Modify: `killcam/src/main/kotlin/com/krafton/killcam/internal/ui/KillcamActivity.kt` (`shareBundle`, `NativeBridge`, the download listener)
- Modify: `dashboard/src/lib/native.ts`, `dashboard/src/shell/actions.ts`, `dashboard/src/shell/Embed.tsx`, `dashboard/src/shell/TopBar.tsx`, `dashboard/src/panels/SessionsPanel.tsx`, `dashboard/dev/fake-native.js`

**Interfaces:**
- Produces: `internal fun sessionIdFromExportUrl(url: String): String?`. Returns the id for `…/api/sessions/{id}/export` (query allowed), `null` for `live`, any other path or an id that fails `Ids.isSafe`.
- Produces: `KillcamNativeBridge.shareSession?(sessionId: string): void`, where `'live'` means the live session. Existing `shareBundle()` keeps sharing the live session.
- Produces: `shareSession(key: string): void` in `actions.ts`: calls `shareSession(key)` when the bridge has it; otherwise downloads `exportHref(key)` in a browser, and in the phone window with an older bridge calls `shareBundle()` only when `key === 'live'`, else toasts "Update Killcam to share a saved session."

- [ ] **Step 1: Write failing tests in `ExportUrlTest`.** `/api/sessions/20261216-101500-ab12-s1/export` gives that id; `http://127.0.0.1:8090/api/sessions/live/export?x=1` gives null; `/api/sessions/../export` gives null; `/api/network.har` gives null.
- [ ] **Step 2: Run to see it fail.** Run: `./gradlew :killcam:testDebugUnitTest --tests '*ExportUrlTest*'`. Expected: FAIL, unresolved reference.
- [ ] **Step 3: Implement `sessionIdFromExportUrl`.**
- [ ] **Step 4: `KillcamActivity`.** Change `private fun shareBundle(sessionId: String? = null)`: the bundle is `rt.core.liveBundle()` when `sessionId` is null or equals the live id, else `rt.core.bundle(sessionId)`; when that is null, toast "Session not found. It may have been deleted." and stop. Add `@JavascriptInterface fun shareSession(sessionId: String)` to `NativeBridge` (do not overload `shareBundle`). The download listener passes `sessionIdFromExportUrl(url)` to `shareBundle`.
- [ ] **Step 5: Dashboard.** Add the bridge member and `shareSession` helper. Use the helper in: `TopBar` ("Export .zip", passing `selected`), `SessionsPanel` (desktop "Download" button; and a new "Share" button on each phone card, passing the card's key), and `Embed.tsx` ("Share bug bundle", passing `appStore.get().selected`). Drop the duplicated local `download` functions in favour of one exported from `actions.ts`. Update `fake-native.js` to record `shareSession` calls in `window.__killcamNativeCalls`.
- [ ] **Step 6: Verify in the browser.** `npm run mock`, open `http://localhost:8090/?embed=1&fakeNative=1`, open Sessions, press Share on a saved session, and read `window.__killcamNativeCalls`: expected an entry `shareSession` with that session's id. Pressing "Share bug bundle" in the ⋯ sheet with a saved session selected records the same id, and with Live selected records `live`.
- [ ] **Step 7: Run checks.** Run: `cd dashboard && npm run build` then `scripts/check-noop-api.sh` then `./gradlew :killcam:testDebugUnitTest`. Expected: all pass.
- [ ] **Step 8: On the vivo V2514 (manual; sharing has never been tried on a device, T-003).** Save a session, open the in-app window, share the saved one to Gmail or Drive, unzip on the laptop, open `replay.html`. Then delete that session and press Share on a stale entry; expect the toast. Record the result, whichever it is.
- [ ] **Step 9: Commit** (only if asked).

### Task 5: Docs, tracker and the large-session check

**Files:**
- Modify: `docs/FEATURES.md` (section 15 and the in-app window section 22), `docs/TRACKER.md` (F-006 row), `README.md` (the zip's contents), `dashboard/README.md` (the commands table)

- [ ] **Step 1: Large-session check.** Using the demo server, seed a session with 500 calls with 200 KB bodies (extend the demo seed or post to the mock), export, and record the `replay.html` size and the time headless Chrome takes to show Replay. If over 25 MB or over 5 s, say so in the TRACKER row as a follow-up and do not fix it here.
- [ ] **Step 2: Update `docs/FEATURES.md`.** Section 15: the zip holds `replay.html`; Share on the phone acts on the session in view; the download listener resolves the session from the URL; add `ReplayPage.kt`, `ExportUrl.kt`, `vite.standalone.config.ts` to Code; the test list; the checked-on line with what Task 4 step 8 found. Keep the "Checked on" honest: unchecked on a device if step 8 was not done.
- [ ] **Step 3: Update `docs/TRACKER.md`.** F-006: what shipped, what is still open (a real `.mp4`, HAR for saved sessions from the phone if not covered), with the date and the commit only if one exists. Follow `.agents/skills/product-manager/SKILL.md`.
- [ ] **Step 4: Update `README.md` and `dashboard/README.md`.** The zip's contents line (it now lists `README.txt` and `replay.html`) and the `npm run build` row.
- [ ] **Step 5: Full verification.** Run: `cd dashboard && npm run build`, `./gradlew :killcam-core:test :killcam:testDebugUnitTest`, `scripts/check-noop-api.sh`, and the three `check-standalone.mjs` runs from Tasks 1 and 2. Expected: all pass. `git status` shows only the files named in this plan plus regenerated resources.
- [ ] **Step 6: Daily tracker.** Update the `Daily Tasks` sheet with `scripts/daily-tracker add|status|open` from the SwagPay workspace root (repos touched: killcam). Run it from a scratch venv with `openpyxl`, since `python3` on PATH is perfetto's venv.
- [ ] **Step 7: End the work with "Decisions honoured"** as the workspace rule asks.
