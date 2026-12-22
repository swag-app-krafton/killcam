/** The view tree the API serves (GET /api/viewtree): the foreground window's nodes, read-only. */
export type Runtime = 'compose' | 'react-native' | 'native';

export interface Bounds {
  left: number;
  top: number;
  right: number;
  bottom: number;
}

export interface ViewNode {
  runtime: Runtime;
  cls: string;
  text: string | null;
  id: string | null;
  clickable: boolean;
  bounds: Bounds;
  children: ViewNode[];
}

export interface ViewTree {
  width: number;
  height: number;
  secure: boolean;
  root: ViewNode | null;
}

/** A node with its depth and the number of its ancestors' siblings left to draw, for an outline. */
export interface Row {
  node: ViewNode;
  depth: number;
  path: string;
}

const RUNTIMES: Runtime[] = ['compose', 'react-native', 'native'];

const num = (v: unknown): number | null => (typeof v === 'number' && Number.isFinite(v) ? v : null);

function readNode(v: unknown): ViewNode | null {
  if (typeof v !== 'object' || v === null) return null;
  const o = v as Record<string, unknown>;
  const b = (o.bounds ?? null) as Record<string, unknown> | null;
  const left = num(b?.left), top = num(b?.top), right = num(b?.right), bottom = num(b?.bottom);
  if (typeof o.cls !== 'string' || !RUNTIMES.includes(o.runtime as Runtime) || left === null || top === null || right === null || bottom === null) return null;
  const kids = Array.isArray(o.children) ? o.children : [];
  const children: ViewNode[] = [];
  for (const k of kids) {
    const child = readNode(k);
    if (!child) return null;
    children.push(child);
  }
  return {
    runtime: o.runtime as Runtime,
    cls: o.cls,
    text: typeof o.text === 'string' ? o.text : null,
    id: typeof o.id === 'string' ? o.id : null,
    clickable: o.clickable === true,
    bounds: { left, top, right, bottom },
    children,
  };
}

/** Reads the response; null when it is not a valid tree, so the page shows nothing it cannot trust. */
export function readTree(v: unknown): ViewTree | null {
  if (typeof v !== 'object' || v === null) return null;
  const o = v as Record<string, unknown>;
  const width = num(o.width), height = num(o.height);
  if (width === null || height === null) return null;
  const root = o.root === undefined || o.root === null ? null : readNode(o.root);
  if (o.root !== undefined && o.root !== null && !root) return null;
  return { width, height, secure: o.secure === true, root };
}

/** Every node, depth first, with its depth. */
export function flatten(root: ViewNode | null): Row[] {
  const out: Row[] = [];
  const walk = (node: ViewNode, depth: number, path: string) => {
    out.push({ node, depth, path });
    node.children.forEach((c, i) => walk(c, depth + 1, `${path}.${i}`));
  };
  if (root) walk(root, 0, '0');
  return out;
}

export function countByRuntime(root: ViewNode | null): Record<Runtime, number> {
  const counts: Record<Runtime, number> = { compose: 0, 'react-native': 0, native: 0 };
  for (const r of flatten(root)) counts[r.node.runtime] += 1;
  return counts;
}

/** The rows of one runtime (or all), narrowed to those whose text, identifier or class holds [query]. */
export function filterRows(root: ViewNode | null, runtime: Runtime | 'all', query: string): Row[] {
  const q = query.trim().toLowerCase();
  return flatten(root).filter(({ node }) => {
    if (runtime !== 'all' && node.runtime !== runtime) return false;
    if (!q) return true;
    return [node.text, node.id, node.cls].some((s) => s?.toLowerCase().includes(q));
  });
}

/** The node's class without its package, for a row. */
export const shortClass = (cls: string): string => cls.slice(cls.lastIndexOf('.') + 1);
