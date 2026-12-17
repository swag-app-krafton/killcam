#!/usr/bin/env node
/**
 * Opens the standalone replay page from file:// in headless Chrome and checks what it shows.
 *
 *   node dev/check-standalone.mjs <bundle.json> [--no-frames] [--no-shots] [--shot out.png] [--route network]
 *   node dev/check-standalone.mjs --html <unzipped-bundle>/replay.html [--shot out.png]
 *
 * With a bundle it fills the built template (killcam-core/src/main/resources/killcam-replay/replay.html)
 * the way the server does, writes it to a temp folder and, unless --no-frames, writes a tiny JPEG for
 * every screenshot the timeline names. --no-frames leaves `screenshots/` out (the zip was not unzipped);
 * --no-shots drops every screenshot from the timeline (a crash before the first frame).
 * With --html it opens an existing replay.html as it is.
 * Exits 1 and prints every failed check.
 */
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const TEMPLATE = path.resolve(HERE, '../../killcam-core/src/main/resources/killcam-replay/replay.html');
const CHROME = process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const TAG = '<script id="killcam-session" type="application/json"></script>';
// A valid 1x1 JPEG.
const JPEG = Buffer.from(
  '/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAMCAgICAgMCAgIDAwMDBAYEBAQEBAgGBgUGCQgKCgkICQkKDA8MCgsOCwkJDRENDg8QEBEQCgwSExIQEw8QEBD/yQALCAABAAEBAREA/8wABgAQEAX/2gAIAQEAAD8A0s8g/9k=',
  'base64',
);

const args = process.argv.slice(2);
const flag = (name) => args.includes(name);
const value = (name) => (args.includes(name) ? args[args.indexOf(name) + 1] : null);
const positional = args.filter((a, i) => !a.startsWith('--') && !['--shot', '--html', '--route'].includes(args[i - 1]));

const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'killcam-standalone-'));
let page = value('--html');
let bundle = null;

if (!page) {
  if (!positional[0]) fail('usage: check-standalone.mjs <bundle.json> | --html <replay.html>');
  if (!fs.existsSync(TEMPLATE)) fail(`template not found: ${TEMPLATE} (run npm run build:standalone)`);
  bundle = JSON.parse(fs.readFileSync(positional[0], 'utf8'));
  if (flag('--no-shots')) for (const e of bundle.timeline) delete e.screenshotId;
  else startAtFirstFrame(bundle);
  const template = fs.readFileSync(TEMPLATE, 'utf8');
  if (template.split(TAG).length !== 2) fail(`the template must hold ${TAG} exactly once`);
  const json = JSON.stringify(bundle).replace(/</g, '\\u003c').replace(/\u2028/g, '\\u2028').replace(/\u2029/g, '\\u2029');
  page = path.join(dir, 'replay.html');
  fs.writeFileSync(page, template.replace(TAG, () => `<script id="killcam-session" type="application/json">${json}</script>`));
  if (!flag('--no-frames')) {
    fs.mkdirSync(path.join(dir, 'screenshots'));
    for (const id of new Set(bundle.timeline.map((e) => e.screenshotId).filter(Boolean))) {
      fs.writeFileSync(path.join(dir, 'screenshots', `${id}.jpg`), JPEG);
    }
  }
}

const route = value('--route') ?? 'replay';
const url = `file://${path.resolve(page)}#/${route}`;
const chrome = (extra) =>
  spawnSync(
    CHROME,
    ['--headless=new', '--disable-gpu', `--user-data-dir=${path.join(dir, 'profile')}`, '--virtual-time-budget=8000', '--window-size=1280,900', ...extra, url],
    { encoding: 'utf8', maxBuffer: 256 * 1024 * 1024 },
  );

const out = chrome(['--dump-dom']);
if (out.status !== 0) fail(`Chrome failed (${out.status}): ${out.stderr.slice(0, 400)}`);
const dom = out.stdout;
if (value('--shot')) {
  const shot = chrome([`--screenshot=${path.resolve(value('--shot'))}`]);
  if (shot.status !== 0) fail(`screenshot failed: ${shot.stderr.slice(0, 400)}`);
}

const failures = [];
const NO_FRAME = 'Frame not found. Unzip the whole bundle, then open replay.html from the folder.';
const check = (ok, message) => {
  if (!ok) failures.push(message);
};
const text = dom.replace(/<(script|style)\b[\s\S]*?<\/\1>/gi, ' ').replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ');

check(dom.includes('id="root"') && text.length > 200, 'the page rendered nothing');
{
  check(!text.includes('Device unreachable'), 'it says "Device unreachable": it is still talking to a phone');
  check(!text.includes('Reconnecting'), 'it says "Reconnecting": it is still talking to a phone');
}
if (bundle) {
  check(text.includes(bundle.app.appName), `the app name "${bundle.app.appName}" is not on the page`);
  const screen = bundle.timeline.find((e) => e.screen)?.screen;
  if (screen) check(text.includes(screen), `the screen name "${screen}" is not on the page`);
}

{
  const hrefs = [...dom.matchAll(/href="#\/([a-z-]+)/g)].map((m) => m[1]);
  for (const id of ['replay', 'network', 'logs', 'crashes']) check(hrefs.includes(id), `no sidebar link to ${id}`);
  for (const id of ['mocks', 'endpoints', 'flags', 'remote-config', 'actions', 'sessions', 'storage']) {
    check(!hrefs.includes(id), `the sidebar links to ${id}, which acts on a phone`);
  }
  for (const word of ['Pause capture', 'Resume capture', 'Mark moment', 'Save session', 'Export .zip']) {
    check(!text.includes(word), `"${word}" is on the page, and there is no phone to act on`);
  }
  if (route !== 'replay' || !bundle) {
    // Frames belong to Replay, and an existing replay.html (--html) opens wherever its playhead starts; the other
    // screens are only checked for the shell above.
  } else if (flag('--no-shots')) {
    check(text.includes('No screenshots in this session'), 'a session without frames does not say "No screenshots in this session"');
  } else if (flag('--no-frames')) {
    check(text.includes(NO_FRAME), `missing frames do not say: ${NO_FRAME}`);
  } else {
    check(/<img[^>]+src="screenshots\//.test(dom), 'no frame is read from screenshots/');
    check(!text.includes(NO_FRAME), 'a frame was reported missing although screenshots/ is there');
  }
}

if (failures.length) {
  console.error(`FAIL (${page})\n- ${failures.join('\n- ')}`);
  process.exit(1);
}
console.log(`PASS (${page})`);

/** Moves the first frame to the start of the session so Replay opens on a frame, not on "Before the first screenshot". */
function startAtFirstFrame(b) {
  const first = b.timeline.filter((e) => e.screenshotId).sort((x, y) => x.ts - y.ts)[0];
  if (!first) return;
  first.ts = Math.min(...b.timeline.map((e) => e.ts)) - 1;
}

function fail(message) {
  console.error(message);
  process.exit(1);
}
