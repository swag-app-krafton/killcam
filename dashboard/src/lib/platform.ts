import type { Platform } from '../api/types';

export function platformName(platform: Platform | undefined): string | null {
  return platform === 'ios' ? 'iOS' : platform === 'android' ? 'Android' : null;
}

/** The laptop-side command that forwards the phone's port over USB. */
export function usbCommand(platform: Platform | undefined, port: number): string {
  return platform === 'ios' ? `iproxy ${port} ${port}` : `adb forward tcp:${port} tcp:${port}`;
}
