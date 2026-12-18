import path from 'node:path';
import { defineConfig } from 'vitest/config';

// The vendored design system keeps its own tests out of this run (it is re-synced, never edited here).
export default defineConfig({
  resolve: { alias: { '@': path.resolve(import.meta.dirname, 'src') } },
  test: { include: ['src/**/*.test.{ts,tsx}'], exclude: ['src/design/**', 'node_modules/**'] },
});
