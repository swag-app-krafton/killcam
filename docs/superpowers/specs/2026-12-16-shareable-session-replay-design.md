# Share any stored session, with a replay that opens anywhere

Date: 2026-12-16. Tracker: F-006 (share and export saved sessions, including from the phone). Status: draft, awaiting approval.

## Intent

A tester should be able to share any stored session recording (saved, crash or live), and the person who receives it should be able to **watch it** without the phone, the Killcam server or any install.

Today the bug bundle zip holds `session.json`, `network.har`, `screenshots/*.jpg` and a README. All the recorded data is there, but nothing plays it. The player is the dashboard's Replay page, which needs the phone's server. Killcam has no screen video (no `MediaRecorder`, `MediaProjection` or `MediaCodec` in the repo); a "recording" is the timeline plus screenshot frames.

## Goals

1. Every bug bundle contains `replay.html`: the Replay page, opening by double-click in a browser from the unzipped folder, with the session data embedded and the frames read from `screenshots/` beside it.
2. On the phone, Share bug bundle acts on the session in view (live, saved or crash), not always the live one.
3. In the in-app window, Download on a saved session shares that session. Today it shares the live bundle (the F-006 watch-out: every WebView download goes to `shareBundle()`).
4. The README in the zip says how to open `replay.html` and warns that the bundle holds unredacted payment data.

## Non-goals

- No new capture: no video, no new permission, no extra battery or CPU cost while recording.
- No hosted share links, upload or backend (turned down in FEATURES.md "Product decisions").
- No `.mp4` rendering. It can follow later from the same frames.
- No new frames: the replay is exactly as smooth as the recorded frames (about one per 2.5 s when idle).
- Database write mode, which came up in the same conversation, is a separate item.

## Anti-goals

- Anything that sends data off the phone without the tester choosing a share target.
- A `replay.html` that makes external requests (the dashboard makes none at runtime; fonts are bundled).
- Sharing the wrong session. The live-bundle behaviour for a saved session is the failure to avoid.

## Constraints

- **Wire contract:** if the dashboard needs a new field, `dashboard/src/api/types.ts`, `killcam-core/.../model/Models.kt` and `docs/API.md` change together. The plan aims for no contract change.
- **Public API:** any new public member in `killcam/` is mirrored in `killcam-no-op/`; run `scripts/check-noop-api.sh`.
- **Dashboard build:** run `npm run build` in `dashboard/`; the output in `killcam-core/src/main/resources/killcam-web/` is committed. Never edit `dashboard/src/design/`; wrap it in `dashboard/src/kit/`.
- **Offline:** the current build emits `<script type="module" crossorigin>`, which browsers refuse from `file://`. The standalone page therefore needs a single-file build (JS and CSS inlined, no module loading), separate from the build the phone serves.
- **Security:** bundles hold unredacted bodies and screenshots. The README and the share subject must not hide that.
- **Wording:** British spelling, a unit on every number, no playful copy (AGENTS.md).

## Approaches

For the video itself, three options were weighed:

| | How | Trade-offs |
|---|---|---|
| A. Render an `.mp4` from stored frames | Encode the JPEGs at export | Choppy; no dialogs or sheets; needs a video encoder |
| B. Record the device screen (`MediaProjection`) | Real video | Consent prompt each time, foreground service, `FLAG_SECURE` screens black, no pre-crash buffer, records payment details |
| C. Record the app window continuously (`PixelCopy` into `MediaCodec`) | Smooth video, rolling buffer | New capture cost to measure; same blind spots as screenshots |

**Chosen (user, 2026-12-16): use the recording already stored.** Ship the Replay page inside the zip as a standalone `replay.html`. It plays the existing frames, taps, requests, logs and crash, adds no capture and keeps the "nothing leaves the phone" decision. A video (A or C) stays open for later.

Ways to build the standalone page, my call: **a second Vite build of the same dashboard** with the session read from an embedded `<script>` JSON instead of `/api`. Turned down: a hand-written minimal viewer (duplicates the Replay logic and drifts from it); a zip with a viewer that needs a local web server (defeats double-click).

## Design

- **Standalone build.** A second Vite config produces one HTML file (inlined JS and CSS, no module scripts). It starts in a `standalone` mode: no SSE, no `/api` calls, no PIN screen, no sidebar actions that act on the phone. It shows the Replay page, plus Network, Logs and Crashes in read-only form if they come free with the shared state.
- **Data source.** The standalone mode loads the session from `window.__KILLCAM_SESSION__` (the `SessionBundle` JSON). Screenshots resolve to `screenshots/<id>.jpg` relative to the file.
- **Export.** `SessionStore.export` adds `replay.html` to the zip: the standalone template with the bundle JSON injected (escaping `</script>`). The template ships as a resource in `killcam-core`, next to `killcam-web/`. The README lists `replay.html` and says to unzip first.
- **Phone share.** The bridge's `shareBundle()` takes an optional session id (`shareBundle(sessionId?)`, default the live session). The in-app window passes the session in view. The WebView download listener reads the session id from the download URL (`/api/sessions/{id}/export`) instead of always using live.
- **Dashboard.** The Sessions page and the session picker call the bridge with the chosen id inside the in-app window, and the normal download elsewhere. "Download a bug bundle" gains "and replay".
- **Docs.** FEATURES.md section 15 and F-006 in TRACKER.md updated in the same change; API.md only if the contract moves.

## Left to the builder

- The exact Vite single-file mechanism (a plugin or a small inline step).
- Which read-only pages besides Replay are worth including, judged by bundle size.
- Whether `window.__KILLCAM_SESSION__` should be a `<script type="application/json">` block (safer to escape) or a JS assignment.
- Tests: `ServerTest` for the export holding `replay.html`; a headless Chrome open of an unzipped bundle from `file://` (the check that proves goal 1); `shareBundle(sessionId)` on the vivo, which has never run for any session (T-003).

## Risks

- The built dashboard may not run from `file://` even single-file (storage APIs, service workers, router using `history`). Mitigation: a hash router in standalone mode; check early in a spike before building the rest.
- File size. The bundle JS is about 490 KB; session JSON with 500 network bodies could be several MB. Acceptable for a zip; check on a real crash session.
- The sample in this repo has never run on a device; verification of sharing on the phone is manual until then.

## Decisions honoured

- No backend or hosted dashboard; nothing leaves the phone except through the tester's chosen share target (product decisions 2 and "An on-device server").
- Closed by default: the standalone page is a file the tester chose to share, and makes no requests.
- No-op parity and the committed dashboard build are in Constraints.
