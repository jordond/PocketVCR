// `kit creative` writes the App Store's product page header and search results artwork, which App
// Store Connect shows on iOS 27 and later, from the `header` and `search` pages of shots.pages
// (brand/creative/header.html and search.html), rendered at Apple's sizes. fastlane does not upload
// these: they go in by hand, in the version's Header and Search Results tab or the Asset Library.
// It also writes the README's hero, a small copy of the search results artwork.
import { defineCommand } from '@jordond/kit'
import { type Page, renderPages } from './_lib/render-page'
import { requireRoot } from './_lib/root'

const OUT_DIR = 'brand/creative'
const ASSETS = [
  { page: 'header', file: 'header-3840x1646.png', size: '3840x1646' },
  { page: 'search', file: 'search-results-3840x2560.png', size: '3840x2560' },
] as const

// App Store Connect refuses any alpha channel, even a fully opaque one, so each is a 24-bit PNG with
// the channel dropped, at exactly the size it asks for.
const STORE: Page[] = ASSETS.map(({ page, file, size }) => ({
  page,
  rendered: `${page}-${size}.png`,
  out: `${OUT_DIR}/${file}`,
  convert: ['-alpha', 'off', '-colorspace', 'sRGB'],
  format: 'PNG24',
  exact: size,
}))

// The README's hero is the search results artwork at half its size and 256 colours, a sixth of the
// bytes of the one App Store Connect takes.
const HERO: Page = {
  page: 'search',
  rendered: 'search-3840x2560.png',
  out: `${OUT_DIR}/hero-1920x1280.png`,
  convert: ['-resize', '1920x1280', '-colors', '256'],
  format: 'PNG8',
  exact: '1920x1280',
}

const PAGES: Page[] = [...STORE, HERO]

export default defineCommand({
  description: "Write the App Store's header and search results artwork, and the README's hero, from brand/creative",
  group: 'Develop',
  examples: 'kit creative\nkit creative --dry-run   # render them, write nothing',
  async run(ctx) {
    const root = requireRoot(ctx, 'kit creative')
    const files = await renderPages(root, 'creative', PAGES, ctx.flags.dryRun)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ files, written: !ctx.flags.dryRun })}\n`)
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    for (const { file, bytes } of files) ctx.log.success(`${verb} ${file} (${Math.round(bytes / 1024)} KB)`)
  },
})
