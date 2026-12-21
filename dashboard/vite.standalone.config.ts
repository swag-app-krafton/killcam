import { fileURLToPath } from 'node:url';
import react from '@vitejs/plugin-react';
import { defineConfig, type Plugin } from 'vite';

/** The template the server fills with a session and writes into every bug bundle as replay.html. */
const outDir = fileURLToPath(new URL('../killcam-core/src/commonMain/resources/killcam-replay', import.meta.url));

/**
 * Browsers refuse `<script type="module" src>` and `crossorigin` from file://, so the build is one HTML file:
 * the bundle's JS and CSS are written into it, and the emitted files are dropped. Fonts are already data URIs
 * (assetsInlineLimit), and the page makes no request of its own.
 */
function inlineIntoHtml(): Plugin {
  return {
    name: 'killcam-inline-into-html',
    enforce: 'post',
    generateBundle(_options, bundle) {
      const html = Object.values(bundle).find((f) => f.type === 'asset' && f.fileName.endsWith('.html'));
      if (!html || html.type !== 'asset') throw new Error('no HTML in the bundle');
      let page = String(html.source);
      const js: string[] = [];
      for (const [name, file] of Object.entries(bundle)) {
        if (file.type === 'chunk') {
          js.push(file.code);
          delete bundle[name];
        } else if (file.fileName.endsWith('.css')) {
          const css = String(file.source).replace(/<\/style/gi, '<\\/style');
          page = page.replace(/<link rel="stylesheet"[^>]*>/, () => `<style>${css}</style>`);
          delete bundle[name];
        }
      }
      // `</script` and `<!--` would end or confuse the inline script; `<\/script` and `<\!--` mean the same inside JS.
      const code = js.join('\n').replace(/<\/script/gi, '<\\/script').replace(/<!--/g, '<\\!--');
      page = page.replace(/<script type="module"[^>]*><\/script>/, '').replace('</body>', () => `<script>${code}</script>\n</body>`);
      html.source = page;
    },
  };
}

export default defineConfig({
  base: './',
  plugins: [react(), inlineIntoHtml()],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  build: {
    outDir,
    emptyOutDir: true,
    sourcemap: false,
    cssCodeSplit: false,
    assetsInlineLimit: 100_000_000,
    reportCompressedSize: true,
    rollupOptions: {
      input: fileURLToPath(new URL('./replay.html', import.meta.url)),
      output: { format: 'iife' },
    },
  },
});
