import type { TimelineEvent } from '../api/types';

/** One screen on the app's navigation stack, as the app reported it (data.stack of a navigation event). */
export interface StackEntry {
  id: string;
  path: string;
  renderer: string;
  presentation: string;
  title: string | null;
  tab: string | null;
  params: Record<string, string>;
}


export const stackOf = (e: TimelineEvent): StackEntry[] => {
  try {
    const v: unknown = JSON.parse(String(e.data.stack ?? '[]'));
    return Array.isArray(v) ? (v as StackEntry[]) : [];
  } catch {
    return [];
  }
};

/** The last frame captured on [path] before [until], so a peek shows the screen as it settled. */
export function latestFrame(timeline: TimelineEvent[], path: string, until: number): TimelineEvent | null {
  let found: TimelineEvent | null = null;
  for (const e of timeline) {
    if (e.type === 'screenshot' && e.screenshotId && e.screen === path && e.ts < until) found = e;
  }
  return found;
}
