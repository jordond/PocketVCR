import sitemap from '@astrojs/sitemap'
import { defineConfig, fontProviders } from 'astro/config'
import robotsTxt from 'astro-robots-txt'
import { fileURLToPath } from 'node:url'
import { builtMounts } from './src/lib/devMounts.ts'
import { site } from './src/site.ts'

const display = ['Arial Black', 'Impact', 'sans-serif']

export default defineConfig({
  site: site.url,
  output: 'static',
  // With `file`, each page is served at the URL its canonical tag names, with no
  // trailing-slash redirect.
  trailingSlash: 'never',
  build: { format: 'file' },
  integrations: [
    // The web app at /app/ is copied in after the build (`kit web assemble --site`), so the sitemap
    // cannot see it and names it here.
    sitemap({ filter: (page) => new URL(page).pathname !== '/404', customPages: [`${site.url}/app/`] }),
    robotsTxt(),
  ],
  // `astro dev` serves the assembled web app at /app/ from build/web-app.
  vite: { plugins: [builtMounts(fileURLToPath(new URL('..', import.meta.url)))] },
  fonts: [
    {
      provider: fontProviders.fontsource(),
      name: 'Bungee',
      cssVariable: '--font-display',
      weights: [400],
      styles: ['normal'],
      subsets: ['latin'],
      fallbacks: display,
    },
    {
      provider: fontProviders.fontsource(),
      name: 'Rubik',
      cssVariable: '--font-body',
      weights: [500, 700],
      styles: ['normal'],
      subsets: ['latin'],
      fallbacks: ['system-ui', 'sans-serif'],
    },
    {
      provider: fontProviders.fontsource(),
      name: 'Share Tech Mono',
      cssVariable: '--font-mono',
      weights: [400],
      styles: ['normal'],
      subsets: ['latin'],
      fallbacks: ['ui-monospace', 'Menlo', 'monospace'],
    },
    // Loads the cassette label's handwriting from the app's own font file, cut down to the letters
    // of the two names the page writes ("Lake weekend", "Home video"): 3 KB. A new name needs a new
    // cut: pyftsubset permanent_marker_regular.ttf --text="..." --flavor=woff2
    // --layout-features='*'
    {
      provider: fontProviders.local(),
      name: 'Permanent Marker',
      cssVariable: '--font-hand',
      options: {
        variants: [{ src: ['./src/assets/fonts/permanent-marker-label.woff2'], weight: 400, style: 'normal' }],
      },
      fallbacks: ['cursive'],
    },
  ],
})
