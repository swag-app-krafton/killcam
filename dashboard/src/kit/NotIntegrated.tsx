import { Banner } from '@/design';
import { isNotIntegrated } from '../api/client';

const LABEL: Record<string, string> = {
  prefs: 'Preferences',
  db: 'Databases',
  files: 'Files',
  mmkv: 'MMKV',
  'remote-config': 'Remote Config',
};

export function panelLabel(panel: string): string {
  return LABEL[panel] ?? panel;
}

/**
 * The warning a panel shows in place of its content when the platform has no source for it. The words carry the
 * status (the banner's icon and title), not only its colour. The tab stays; the TODO says what is missing.
 */
export function NotIntegratedNotice({ error }: { error: unknown }) {
  if (!isNotIntegrated(error)) return null;
  return (
    <Banner tone="warn" title={`${panelLabel(error.panel)} is not integrated`}>
      {error.todo}
    </Banner>
  );
}
