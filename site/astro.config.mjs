import sitemap from '@astrojs/sitemap'
import { defineConfig, fontProviders } from 'astro/config'
import robotsTxt from 'astro-robots-txt'

const display = ['Arial Black', 'Impact', 'sans-serif']

export default defineConfig({
  site: 'https://pocketvcr.com',
  output: 'static',
  // With `file`, the page is served at the URL its canonical tag names: no trailing slash to redirect.
  trailingSlash: 'never',
  build: { format: 'file' },
  integrations: [sitemap({ filter: (page) => new URL(page).pathname !== '/404' }), robotsTxt()],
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
    // The cassette label's handwriting, from the app's own file, cut down to the letters of the two
    // names the page writes ("Lake weekend", "Home video"): 3 KB. A new name needs a new cut:
    // pyftsubset permanent_marker_regular.ttf --text="..." --flavor=woff2 --layout-features='*'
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
