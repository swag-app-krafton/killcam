// @vitest-environment node
import { renderToStaticMarkup } from 'react-dom/server';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiFailure, NotIntegratedFailure, api, isNotIntegrated, isUnavailable } from '../api/client';
import { NotIntegratedNotice } from './NotIntegrated';

const body = { status: 'not_integrated' as const, panel: 'prefs', todo: 'TODO: Preferences is not integrated on iOS yet.' };

afterEach(() => vi.unstubAllGlobals());

function answer(json: unknown) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => new Response(JSON.stringify(json), { status: 200, headers: { 'content-type': 'application/json' } })),
  );
}

describe('SPEC-SWAGPAYAPP-0160/AC-6 not-integrated panel', () => {
  it('turns a not-integrated answer into a typed failure', async () => {
    answer(body);
    await expect(api.get('prefs')).rejects.toBeInstanceOf(NotIntegratedFailure);
  });

  it('leaves an ordinary JSON answer alone', async () => {
    answer([{ name: 'a' }]);
    await expect(api.get('prefs')).resolves.toEqual([{ name: 'a' }]);
  });

  it('counts as unavailable, like the older 501', () => {
    const failure = new NotIntegratedFailure(body);
    expect(isNotIntegrated(failure)).toBe(true);
    expect(isUnavailable(failure)).toBe(true);
    expect(isNotIntegrated(new ApiFailure(501, 'prefs_unavailable'))).toBe(false);
    expect(isUnavailable(new ApiFailure(501, 'prefs_unavailable'))).toBe(true);
  });

  it('shows the panel name and its TODO in words, not only colour', () => {
    const html = renderToStaticMarkup(<NotIntegratedNotice error={new NotIntegratedFailure(body)} />);
    expect(html).toContain('Preferences is not integrated');
    expect(html).toContain('TODO: Preferences is not integrated on iOS yet.');
  });

  it('shows nothing for another failure', () => {
    expect(renderToStaticMarkup(<NotIntegratedNotice error={new ApiFailure(500, 'x')} />)).toBe('');
  });
});
