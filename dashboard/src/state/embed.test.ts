import { describe, expect, it } from 'vitest';
import { platformName, usbCommand } from '../lib/platform';
import { parseEmbed } from './embed';

describe('SPEC-SWAGPAYAPP-0160/AC-14 swagperf embed layout', () => {
  it('treats swagperf like devtools: no sidebar, no brand', () => {
    expect(parseEmbed('?embed=swagperf')).toEqual({ embed: false, devtools: true });
    expect(parseEmbed('?embed=devtools')).toEqual({ embed: false, devtools: true });
  });
  it('keeps the phone window and the plain page as they were', () => {
    expect(parseEmbed('?embed=1')).toEqual({ embed: true, devtools: false });
    expect(parseEmbed('')).toEqual({ embed: false, devtools: false });
    expect(parseEmbed('?embed=other')).toEqual({ embed: false, devtools: false });
  });
});

describe('platform wording', () => {
  it('words the USB step for each platform', () => {
    expect(usbCommand('android', 8090)).toBe('adb forward tcp:8090 tcp:8090');
    expect(usbCommand('ios', 8090)).toBe('iproxy 8090 8090');
    expect(usbCommand(undefined, 8091)).toBe('adb forward tcp:8091 tcp:8091');
  });
  it('names the platform', () => {
    expect(platformName('ios')).toBe('iOS');
    expect(platformName('android')).toBe('Android');
    expect(platformName(undefined)).toBeNull();
  });
});
