// @vitest-environment node
import { afterEach, describe, expect, it, vi } from 'vitest';
import { loadTrigger, saveTrigger } from './TriggerSetting';

afterEach(() => vi.unstubAllGlobals());

function stub(answer: unknown) {
  const fetchMock = vi.fn(async (_url: string, _init?: RequestInit) => new Response(JSON.stringify(answer), { status: 200, headers: { 'content-type': 'application/json' } }));
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

describe('SPEC-SWAGPAYAPP-0160/AC-10 trigger setting', () => {
  it('reads the stored choice', async () => {
    const f = stub({ trigger: 'shake' });
    await expect(loadTrigger()).resolves.toBe('shake');
    expect(f.mock.calls[0]![0]).toContain('api/settings/trigger');
  });

  it('writes the choice with the Killcam header', async () => {
    const f = stub({ trigger: 'bubble' });
    await expect(saveTrigger('bubble')).resolves.toBe('bubble');
    const init = f.mock.calls[0]![1]!;
    expect(init.method).toBe('PUT');
    expect(init.body).toBe('{"trigger":"bubble"}');
    expect((init.headers as Record<string, string>)['X-Killcam']).toBe('1');
  });
});
