import { useMemo, useState } from 'react';
import { EmptyState } from '@/design';
import type { TimelineEvent } from '../api/types';
import { fmtClock } from '../lib/format';
import { screenshotUrl, useSessionView } from '../state/session';
import s from './Stack.module.css';

/** One screen on the app's navigation stack, as the app reported it (data.stack of a navigation event). */
interface StackEntry {
  id: string;
  path: string;
  renderer: string;
  presentation: string;
  title: string | null;
  tab: string | null;
  params: Record<string, string>;
}

type Mode = 'combined' | 'compose' | 'react-native';

const MODES: { id: Mode; label: string }[] = [
  { id: 'combined', label: 'Combined' },
  { id: 'compose', label: 'Compose' },
  { id: 'react-native', label: 'React Native' },
];

const RUNTIME_LABEL: Record<string, string> = { compose: 'Compose', 'react-native': 'RN' };

const stackOf = (e: TimelineEvent): StackEntry[] => {
  try {
    const v: unknown = JSON.parse(String(e.data.stack ?? '[]'));
    return Array.isArray(v) ? (v as StackEntry[]) : [];
  } catch {
    return [];
  }
};

/** The Stack panel: the app's navigation stack as 3D cards (Compose and React Native together, or one runtime), a peek
 *  at any card, and the history of pushes, pops and replaces to step back through. Read-only. */
export function StackPanel() {
  const view = useSessionView();
  const history = useMemo(() => view.timeline.filter((e) => e.type === 'navigation'), [view.timeline]);
  const [pinnedAt, setPinnedAt] = useState<string | null>(null); // a history event id, or null = follow the latest
  const [mode, setMode] = useState<Mode>('combined');
  const [flat, setFlat] = useState(false);
  const [peekId, setPeekId] = useState<string | null>(null);

  if (!history.length) {
    return (
      <EmptyState title="No navigation reported yet">
        The app has not reported its navigation stack. Open a screen, or check that the app calls Killcam.navigationStack.
      </EmptyState>
    );
  }

  const event = history.find((e) => e.id === pinnedAt) ?? history[history.length - 1];
  const following = event.id === history[history.length - 1].id;
  const all = stackOf(event);
  const shown = mode === 'combined' ? all : all.filter((x) => x.renderer === mode);
  const counts = { compose: all.filter((x) => x.renderer === 'compose').length, rn: all.filter((x) => x.renderer === 'react-native').length };
  const peek = shown.find((x) => x.id === peekId) ?? shown[shown.length - 1] ?? null;
  // A frame belongs to this stack until the next navigation change (the last one is open-ended).
  const until = history[history.indexOf(event) + 1]?.ts ?? Number.POSITIVE_INFINITY;
  const frame = peek ? latestFrame(view.timeline, peek.path, until) : null;
  const gap = Math.max(32, Math.min(72, Math.floor(480 / Math.max(shown.length, 1))));

  return (
    <div className={s.wrap}>
      <div className={s.bar}>
        <div className={s.modes} role="radiogroup" aria-label="Which screens">
          {MODES.map((m) => (
            <button key={m.id} type="button" role="radio" aria-checked={mode === m.id} className={s.mode} data-on={mode === m.id} onClick={() => setMode(m.id)}>
              {m.label}
              <span className={s.count}>{m.id === 'combined' ? all.length : m.id === 'compose' ? counts.compose : counts.rn}</span>
            </button>
          ))}
        </div>
        <label className={s.flat}>
          <input type="checkbox" checked={flat} onChange={(e) => setFlat(e.target.checked)} /> Flat
        </label>
        <span className={s.when} data-live={following}>
          {following ? 'Live: following the latest change' : `At ${fmtClock(event.ts)}: ${event.label}`}
        </span>
        {!following && (
          <button type="button" className={s.back} onClick={() => setPinnedAt(null)}>
            Back to latest
          </button>
        )}
      </div>

      <div className={s.body}>
        <div className={s.scene} data-flat={flat} style={flat ? undefined : { minHeight: 480 + shown.length * 30 }}>
          {shown.length === 0 ? (
            <p className={s.none}>No {mode === 'compose' ? 'Compose' : 'React Native'} screens on the stack.</p>
          ) : (
            <div className={s.stage} style={{ height: flat ? undefined : shown.length * gap + 150 }}>
              {shown.map((entry, i) => {
                const top = i === shown.length - 1;
                return (
                  <button
                    key={entry.id}
                    type="button"
                    className={s.card}
                    data-runtime={entry.renderer}
                    data-top={top}
                    data-sheet={entry.presentation === 'sheet'}
                    data-peek={peek?.id === entry.id}
                    style={{ ['--z' as string]: `${i * gap}px`, ['--i' as string]: i }}
                    onMouseEnter={() => setPeekId(entry.id)}
                    onFocus={() => setPeekId(entry.id)}
                    onClick={() => setPeekId(entry.id)}
                  >
                    <span className={s.chip}>{RUNTIME_LABEL[entry.renderer] ?? entry.renderer}</span>
                    <span className={s.path}>{entry.title ?? entry.path}</span>
                    <span className={s.meta}>
                      {top ? 'top' : `#${i + 1}`}
                      {entry.presentation === 'sheet' ? ' · sheet' : ''}
                      {entry.tab ? ` · tab ${entry.tab}` : ''}
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        <aside className={s.side}>
          <section className={s.peek} aria-label="Peek">
            <h3 className={s.h}>Peek</h3>
            {peek ? (
              <>
                <p className={s.peekPath}>{peek.path}</p>
                <p className={s.peekMeta}>
                  {RUNTIME_LABEL[peek.renderer] ?? peek.renderer} · {peek.presentation}
                  {peek.tab ? ` · tab ${peek.tab}` : ''} · id {peek.id}
                </p>
                {frame && <img className={s.shot} src={screenshotUrl(view.key, frame.screenshotId!)} alt={`${peek.path} as last captured`} />}
                {Object.keys(peek.params).length ? (
                  <dl className={s.params}>
                    {Object.entries(peek.params).map(([k, v]) => (
                      <div key={k}>
                        <dt>{k}</dt>
                        <dd>{v}</dd>
                      </div>
                    ))}
                  </dl>
                ) : (
                  <p className={s.peekMeta}>No parameters.</p>
                )}
              </>
            ) : (
              <p className={s.peekMeta}>Nothing to peek at.</p>
            )}
          </section>

          <section className={s.history} aria-label="History">
            <h3 className={s.h}>History</h3>
            <ol className={s.list}>
              {[...history].reverse().map((e) => (
                <li key={e.id}>
                  <button type="button" className={s.item} data-on={e.id === event.id} onClick={() => setPinnedAt(e.id === history[history.length - 1].id ? null : e.id)}>
                    <span className={s.time}>{fmtClock(e.ts)}</span>
                    <span>{e.label}</span>
                    <span className={s.depth}>{String(e.data.depth ?? '')}</span>
                  </button>
                </li>
              ))}
            </ol>
          </section>
        </aside>
      </div>
    </div>
  );
}

/** The last frame captured on [path] before [until], so a peek shows the screen as it settled. */
function latestFrame(timeline: TimelineEvent[], path: string, until: number): TimelineEvent | null {
  let found: TimelineEvent | null = null;
  for (const e of timeline) {
    if (e.type === 'screenshot' && e.screenshotId && e.screen === path && e.ts < until) found = e;
  }
  return found;
}
