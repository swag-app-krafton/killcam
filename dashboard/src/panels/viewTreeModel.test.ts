import { describe, expect, it } from 'vitest';
import { countByRuntime, filterRows, readTree, shortClass } from './viewTreeModel';

const box = { left: 0, top: 0, right: 100, bottom: 50 };
const tree = {
  width: 1080,
  height: 2400,
  secure: false,
  root: {
    runtime: 'native', cls: 'android.widget.FrameLayout', clickable: false, bounds: box,
    children: [
      { runtime: 'react-native', cls: 'com.facebook.react.views.view.ReactViewGroup', id: 'pay-button', clickable: true, bounds: box, children: [] },
      { runtime: 'compose', cls: 'androidx.compose.ui.platform.AndroidComposeView', clickable: false, bounds: box, children: [
        { runtime: 'compose', cls: 'android.widget.Button', text: 'Pay now', clickable: true, bounds: box, children: [] },
      ] },
    ],
  },
};

describe('view tree model', () => {
  // SPEC-SWAGPAYAPP-0166/AC-6
  it('reads a valid tree and counts nodes per runtime', () => {
    const t = readTree(tree);
    expect(t?.root?.children).toHaveLength(2);
    expect(countByRuntime(t!.root)).toEqual({ compose: 2, 'react-native': 1, native: 1 });
  });

  // SPEC-SWAGPAYAPP-0166/AC-6
  it('filters by runtime and finds nodes by text or identifier', () => {
    const root = readTree(tree)!.root;
    expect(filterRows(root, 'compose', '').map((r) => shortClass(r.node.cls))).toEqual(['AndroidComposeView', 'Button']);
    expect(filterRows(root, 'all', 'pay now')).toHaveLength(1);
    expect(filterRows(root, 'all', 'PAY-BUTTON')[0].node.runtime).toBe('react-native');
    expect(filterRows(root, 'native', 'pay')).toHaveLength(0);
  });

  // SPEC-SWAGPAYAPP-0166/AC-6
  it('reads nothing from a response that is not a valid tree', () => {
    expect(readTree(null)).toBeNull();
    expect(readTree('x')).toBeNull();
    expect(readTree({ width: 1, height: 1, root: { runtime: 'native' } })).toBeNull();
    expect(readTree({ width: 1, height: 1, root: { ...tree.root, children: [{ cls: 'x' }] } })).toBeNull();
    expect(readTree({ panel: 'viewtree', todo: 'not integrated' })).toBeNull();
  });

  // SPEC-SWAGPAYAPP-0166/AC-3
  it('reads a secure window as secure with no root', () => {
    expect(readTree({ width: 1080, height: 2400, secure: true })).toEqual({ width: 1080, height: 2400, secure: true, root: null });
  });
});
