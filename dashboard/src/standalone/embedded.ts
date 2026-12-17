import type { SessionBundle } from '../api/types';

/** The id of the tag the server fills with the session when it writes replay.html into a bug bundle. */
export const SESSION_TAG_ID = 'killcam-session';

/** The session embedded in this page (replay.html in a bug bundle), or null when the page holds none. */
export function embeddedSession(): SessionBundle | null {
  const text = document.getElementById(SESSION_TAG_ID)?.textContent?.trim();
  if (!text) return null;
  try {
    return JSON.parse(text) as SessionBundle;
  } catch {
    return null;
  }
}
