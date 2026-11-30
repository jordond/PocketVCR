// `kit creative` writes the App Store's product page header and search results artwork, which App
// Store Connect shows on iOS 27 and later, from the `header` and `search` pages of shots.pages
// (brand/creative/header.html and search.html), rendered at Apple's sizes. fastlane does not upload
// these: they go in by hand, in the version's Header and Search Results tab or the Asset Library.
// It also writes the README's hero, a small copy of the search results artwork, and the repo's GitHub
// social preview from the `social` page (brand/creative/social.html).
import { defineCommand, requireProject } from '@jordond/kit'
import { type Page, renderPages } from './_lib/render-page'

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

// GitHub shows the social preview at 1280 by 640 and takes a file under 1 MB. It goes in by hand, in
// the repo's Settings under Social preview.
const SOCIAL: Page = {
  page: 'social',
  rendered: 'social-2560x1280.png',
  out: `${OUT_DIR}/social-1280x640.png`,
  convert: ['-filter', 'Lanczos', '-resize', '1280x640!', '-alpha', 'off', '-colorspace', 'sRGB'],
  format: 'PNG24',
  exact: '1280x640',
}

const PAGES: Page[] = [...STORE, HERO, SOCIAL]

export default defineCommand({
  description:
    "Write the App Store's header and search results artwork, the README's hero and the GitHub social preview, from brand/creative",
  group: 'Develop',
  examples: 'kit creative\nkit creative --dry-run   # render them, write nothing',
  async run(ctx) {
    const root = requireProject(ctx).root
    const files = await renderPages(root, 'creative', PAGES, ctx.flags.dryRun)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ files, written: !ctx.flags.dryRun })}\n`)
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    for (const { file, bytes } of files) ctx.log.success(`${verb} ${file} (${Math.round(bytes / 1024)} KB)`)
  },
})
