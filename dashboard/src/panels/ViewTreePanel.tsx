import { useCallback, useEffect, useMemo, useState } from 'react';
import { Button, EmptyState } from '@/design';
import { NotIntegratedFailure, api, errorMessage } from '../api/client';
import { screenshotUrl, useSessionView } from '../state/session';
import { countByRuntime, filterRows, readTree, shortClass, type Runtime, type ViewTree } from './viewTreeModel';
import s from './ViewTree.module.css';

type Filter = Runtime | 'all';

const FILTERS: { id: Filter; label: string }[] = [
  { id: 'all', label: 'All' },
  { id: 'compose', label: 'Compose' },
  { id: 'react-native', label: 'React Native' },
  { id: 'native', label: 'Native' },
];

const RUNTIME_LABEL: Record<Runtime, string> = { compose: 'Compose', 'react-native': 'RN', native: 'Native' };

/** The Tree panel: what the foreground window has drawn, as a tree of Compose, React Native and native nodes. It reads
 *  the live app when asked and only reads: nothing here acts on a node. */
export function ViewTreePanel() {
  const view = useSessionView();
  const [tree, setTree] = useState<ViewTree | null>(null);
  const [problem, setProblem] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState<Filter>('all');
  const [query, setQuery] = useState('');
  const [picked, setPicked] = useState<string | null>(null);

  const read = useCallback(async () => {
    setLoading(true);
    setProblem(null);
    try {
      const body = await api.get<unknown>('viewtree');
      const t = readTree(body);
      if (!t) throw new Error('The app answered with something that is not a view tree.');
      setTree(t);
    } catch (e) {
      setTree(null);
      setProblem(e instanceof NotIntegratedFailure ? 'This build does not give Killcam a view tree.' : errorMessage(e));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void read();
  }, [read]);

  const counts = useMemo(() => countByRuntime(tree?.root ?? null), [tree]);
  const rows = useMemo(() => filterRows(tree?.root ?? null, filter, query), [tree, filter, query]);
  const selected = rows.find((r) => r.path === picked) ?? null;
  // The newest frame on the timeline, for the selected node's bounds to sit on.
  const frame = useMemo(() => [...view.timeline].reverse().find((e) => e.type === 'screenshot' && e.screenshotId) ?? null, [view.timeline]);

  if (problem) {
    return (
      <EmptyState title="No view tree" actions={<Button onClick={() => void read()}>Read again</Button>}>
        {problem}
      </EmptyState>
    );
  }
  if (!tree) return <EmptyState title="Reading the window">Asking the app for what is on screen.</EmptyState>;
  if (tree.secure) {
    return (
      <EmptyState title="A secure window" actions={<Button onClick={() => void read()}>Read again</Button>}>
        The app hides this window from capture, so Killcam reads nothing from it.
      </EmptyState>
    );
  }

  return (
    <div className={s.wrap}>
      <div className={s.bar}>
        <div className={s.modes} role="radiogroup" aria-label="Which runtime">
          {FILTERS.map((f) => (
            <button key={f.id} type="button" role="radio" aria-checked={filter === f.id} className={s.mode} data-on={filter === f.id} onClick={() => setFilter(f.id)}>
              {f.label}
              <span className={s.count}>{f.id === 'all' ? counts.compose + counts['react-native'] + counts.native : counts[f.id]}</span>
            </button>
          ))}
        </div>
        <input className={s.search} type="search" placeholder="Find by text, id or class" value={query} onChange={(e) => setQuery(e.target.value)} aria-label="Find a node" />
        <Button onClick={() => void read()} disabled={loading}>
          {loading ? 'Reading…' : 'Read again'}
        </Button>
      </div>

      <div className={s.body}>
        <ul className={s.list} aria-label="Nodes">
          {rows.length === 0 && <li className={s.none}>No node matches.</li>}
          {rows.map(({ node, depth, path }) => (
            <li key={path}>
              <button type="button" className={s.row} data-on={picked === path} data-runtime={node.runtime} style={{ paddingLeft: 10 + Math.min(depth, 14) * 12 }} onClick={() => setPicked(path)}>
                <span className={s.chip}>{RUNTIME_LABEL[node.runtime]}</span>
                <span className={s.cls}>{shortClass(node.cls)}</span>
                {node.text && <span className={s.text}>{node.text}</span>}
                {node.id && <span className={s.nid}>#{node.id}</span>}
                {node.clickable && <span className={s.tap}>tap</span>}
              </button>
            </li>
          ))}
        </ul>

        <aside className={s.side}>
          <h3 className={s.h}>Node</h3>
          {selected ? (
            <>
              <dl className={s.facts}>
                <div><dt>Runtime</dt><dd>{RUNTIME_LABEL[selected.node.runtime]}</dd></div>
                <div><dt>Class</dt><dd>{selected.node.cls}</dd></div>
                <div><dt>Text</dt><dd>{selected.node.text ?? '–'}</dd></div>
                <div><dt>Id</dt><dd>{selected.node.id ?? '–'}</dd></div>
                <div><dt>Bounds</dt><dd>{selected.node.bounds.left}, {selected.node.bounds.top} – {selected.node.bounds.right}, {selected.node.bounds.bottom}</dd></div>
              </dl>
              {frame && tree.width > 0 && tree.height > 0 ? (
                <div className={s.shotBox} style={{ aspectRatio: `${tree.width} / ${tree.height}` }}>
                  <img className={s.shot} src={screenshotUrl(view.key, frame.screenshotId!)} alt="The latest captured frame" />
                  <span
                    className={s.box}
                    style={{
                      left: `${(selected.node.bounds.left / tree.width) * 100}%`,
                      top: `${(selected.node.bounds.top / tree.height) * 100}%`,
                      width: `${((selected.node.bounds.right - selected.node.bounds.left) / tree.width) * 100}%`,
                      height: `${((selected.node.bounds.bottom - selected.node.bounds.top) / tree.height) * 100}%`,
                    }}
                  />
                </div>
              ) : (
                <p className={s.none}>No captured frame to draw the bounds on.</p>
              )}
            </>
          ) : (
            <p className={s.none}>Select a node to see its details and where it sits on screen.</p>
          )}
        </aside>
      </div>
    </div>
  );
}
