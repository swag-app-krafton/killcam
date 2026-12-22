import { describe, expect, it } from 'vitest';
import type { TimelineEvent } from '../api/types';
import { latestFrame, stackOf } from './stackModel';

const nav = (stack: unknown): TimelineEvent =>
  ({ id: 'n', seq: 1, ts: 1000, type: 'navigation', label: 'push /a', screen: null, screenshotId: null, data: { stack: JSON.stringify(stack) } }) as unknown as TimelineEvent;
const shot = (ts: number, screen: string, id: string): TimelineEvent =>
  ({ id, seq: ts, ts, type: 'screenshot', label: screen, screen, screenshotId: id, data: {} }) as unknown as TimelineEvent;

describe('Stack page model', () => {
  it('reads the whole stack, with params as reported (SPEC-SWAGPAYAPP-0165/AC-4)', () => {
    const entries = [
      { id: '0', path: '/home', renderer: 'compose', presentation: 'page', title: null, tab: 'home', params: {} },
      { id: '1', path: '/pay', renderer: 'react-native', presentation: 'sheet', title: null, tab: null, params: { amount: '250', payee: 'ravi@upi' } },
    ];
    const read = stackOf(nav(entries));
    expect(read.map((e) => e.renderer)).toEqual(['compose', 'react-native']);
    expect(read[1].params).toEqual({ amount: '250', payee: 'ravi@upi' }); // nothing masked
    expect(stackOf({ ...nav([]), data: { stack: 'not json' } } as TimelineEvent)).toEqual([]);
  });

  it('peeks at the last frame of the path before the next change (SPEC-SWAGPAYAPP-0165/AC-5)', () => {
    const timeline = [shot(1100, '/a', 'early'), shot(1500, '/b', 'other'), shot(4000, '/a', 'settled'), shot(9000, '/a', 'after-next')];
    expect(latestFrame(timeline, '/a', 5000)?.id).toBe('settled');
    expect(latestFrame(timeline, '/a', Number.POSITIVE_INFINITY)?.id).toBe('after-next');
    expect(latestFrame(timeline, '/missing', 5000)).toBeNull();
  });
});
