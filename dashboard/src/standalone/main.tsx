import { createRoot } from 'react-dom/client';
import '@/design/foundations/global.css';
import '../fonts/fonts.css';
import '../app.css';
import { AppShell } from '../shell/AppShell';
import { appStore, applyTheme } from '../state/app';
import { bundleStore } from '../state/session';
import { embeddedSession } from './embedded';

/** replay.html: the same dashboard, reading one session that is embedded in the page instead of a phone. */
const bundle = embeddedSession();
applyTheme(appStore.get().theme);

const root = createRoot(document.getElementById('root')!);
if (bundle) {
  bundleStore.set({ entries: { [bundle.session.id]: { status: 'ready', bundle, error: null } } });
  appStore.set({ selected: bundle.session.id });
  root.render(<AppShell />);
} else {
  root.render(<p style={{ padding: 24 }}>This file holds no session. Open replay.html from a Killcam bug bundle.</p>);
}
