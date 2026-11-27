// `kit icons` writes every app icon file, and the site's icons, from the masters and the recipes in
// brand/app-icons.
// See brand/README.md.
import { defineCommand, ExitCode, KitError } from '@jordond/kit'
import { copyFile, mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

type Band = [colour: string, start: number, end: number]
type Ground = string | Band[]

interface Variant {
  ground: Ground
  colours: Record<string, string>
}

interface Recipe {
  id: string
  name: string
  alias: string
  ios: string | null
  light: Variant
  dark: Variant
}

interface Recipes {
  defaults: Record<string, string>
  icons: Recipe[]
}

const MASTERS = 'brand/app-icons'
const XCASSETS = 'mobile/ios/src/Assets.xcassets'
const RES = 'mobile/android/res'
const SITE = 'site/public'

const CANVAS = 1024
/** The cassette is 710 px wide on the iOS canvas, set left of centre by half its shadow. */
const ART = 'translate(143 303) scale(1.9)'
const MONO = 'translate(157 316) scale(1.9)'
/** 0.9 of the 72 dp a launcher mask shows, on the 108 dp canvas, which keeps the art in the safe zone. */
const ANDROID = 'translate(512 512) scale(0.6) translate(-512 -512)'
const FULL = 'translate(0 0)'
const ANDROID_VIEWPORT = 108
const DENSITIES = { mdpi: 108, hdpi: 162, xhdpi: 216, xxhdpi: 324, xxxhdpi: 432 } as const
const DEFAULT_ID = 'rental'
/** The mark is the default icon's cassette alone, in a square that holds its shadow. */
const MARK_VIEWBOX = '-7.75 -91.75 400 400'
/** The small cut has no shadow, so its square is the cassette's width plus the outline. */
const SMALL_VIEWBOX = '-11 -95 396 396'
const ICO_SIZES = [16, 32, 48] as const

const TOOLS = ['rsvg-convert', 'magick', 'cwebp'] as const
// Without these every run stamps a new date into the PNG, and a run that changes nothing dirties git.
const PNG_STABLE = ['-strip', '-define', 'png:exclude-chunks=date,time'] as const

function requireTools(): void {
  const missing = TOOLS.filter((tool) => Bun.which(tool) === null)
  if (missing.length > 0) {
    throw new KitError(
      `kit icons needs ${missing.join(', ')} on PATH`,
      'brew install librsvg imagemagick webp',
      ExitCode.precondition,
    )
  }
}

async function run(cmd: readonly string[]): Promise<void> {
  const proc = Bun.spawn([...cmd], { stdin: 'ignore', stdout: 'ignore', stderr: 'pipe' })
  const stderr = await new Response(proc.stderr).text()
  const code = await proc.exited
  if (code !== 0) throw new Error(`${cmd[0]} exited with ${code}: ${stderr.trim()}`)
}

/** The `<defs>` and the `<g id="cassette">` of a master, which are all an icon takes from it. */
function parts(master: string): { defs: string; art: string } {
  const defs = /<defs>[\s\S]*<\/defs>/.exec(master)?.[0]
  const art = /<g id="cassette">[\s\S]*<\/g>(?=\s*<\/svg>)/.exec(master)?.[0]
  if (defs === undefined || art === undefined) throw new Error('a master needs <defs> and <g id="cassette">')
  return { defs, art }
}

/** A recipe colour `shell` fills `class="shell"` and strokes `class="shell-line"`. */
function style(colours: Record<string, string>): string {
  const rules = Object.entries(colours).map(([key, colour]) => `.${key}{fill:${colour}}.${key}-line{stroke:${colour}}`)
  return `<style>${rules.join('')}</style>`
}

function groundSvg(ground: Ground): string {
  if (typeof ground === 'string') return `<rect width="${CANVAS}" height="${CANVAS}" fill="${ground}"/>`
  const stops = ground
    .map(([colour, start, end]) => `<stop offset="${start}" stop-color="${colour}"/><stop offset="${end}" stop-color="${colour}"/>`)
    .join('')
  return (
    `<defs><linearGradient id="bands" x1="0" y1="0" x2="1" y2="1">${stops}</linearGradient></defs>` +
    `<rect width="${CANVAS}" height="${CANVAS}" fill="url(#bands)"/>`
  )
}

const svg = (body: string, viewBox = `0 0 ${CANVAS} ${CANVAS}`): string =>
  `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${viewBox}">${body}</svg>\n`

interface Masters {
  colour: { defs: string; art: string }
  mono: { defs: string; art: string }
  small: { defs: string; art: string }
}

function colourSvg(masters: Masters, colours: Record<string, string>, place: string, ground?: Ground): string {
  const { defs, art } = masters.colour
  const placed = `<g transform="${place}"><g transform="${ART}">${art}</g></g>`
  return svg(style(colours) + defs + (ground === undefined ? '' : groundSvg(ground)) + placed)
}

function monoSvg(masters: Masters, place: string): string {
  const { defs, art } = masters.mono
  return svg(`${defs}<g transform="${place}" color="#ffffff"><g transform="${MONO}">${art}</g></g>`)
}

function contentsJson(appIcon: string): string {
  const image = (suffix: string, luminosity?: 'dark' | 'tinted'): Record<string, unknown> => ({
    ...(luminosity === undefined ? {} : { appearances: [{ appearance: 'luminosity', value: luminosity }] }),
    filename: `${appIcon}-${suffix}.png`,
    idiom: 'universal',
    platform: 'ios',
    size: '1024x1024',
  })
  const doc = {
    images: [image('any'), image('dark', 'dark'), image('tinted', 'tinted')],
    info: { author: 'xcode', version: 1 },
  }
  // Xcode's own spelling (`"key" : value`), so a save from Xcode leaves no diff.
  return `${JSON.stringify(doc, null, 2).replaceAll('": ', '" : ')}\n`
}

const launcher = (recipe: Recipe): string => (recipe.id === DEFAULT_ID ? 'ic_launcher' : `ic_launcher_${recipe.id}`)

function adaptiveIconXml(recipe: Recipe): string {
  const name = launcher(recipe)
  const kind = typeof recipe.light.ground === 'string' ? 'color' : 'drawable'
  return `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@${kind}/${name}_background"/>
    <foreground android:drawable="@mipmap/${name}_foreground"/>
    <monochrome android:drawable="@mipmap/ic_launcher_monochrome"/>
</adaptive-icon>
`
}

function backgroundColorXml(recipe: Recipe, colour: string): string {
  return `<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="${launcher(recipe)}_background">${colour}</color>
</resources>
`
}

/** Each band is a strip across the diagonal. The parts outside the viewport are clipped away. */
function backgroundBandsXml(bands: Band[]): string {
  const across = 2 * ANDROID_VIEWPORT
  const paths = bands
    .map(([colour, start, end]) => {
      const a = Number((across * start).toFixed(2))
      const b = Number((across * end).toFixed(2))
      return `    <path android:fillColor="${colour}" android:pathData="M${a},0 L${b},0 L0,${b} L0,${a} Z"/>`
    })
    .join('\n')
  return `<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${ANDROID_VIEWPORT}dp"
    android:height="${ANDROID_VIEWPORT}dp"
    android:viewportWidth="${ANDROID_VIEWPORT}"
    android:viewportHeight="${ANDROID_VIEWPORT}">
${paths}
</vector>
`
}

/** Renders every file and copies it into `root`; with `dryRun` it renders and copies nothing. */
async function generate(root: string, dryRun: boolean): Promise<{ files: string[]; icons: number }> {
  requireTools()
  const master = (name: string): Promise<string> => readFile(path.join(root, MASTERS, name), 'utf8')
  const recipes = JSON.parse(await master('recipes.json')) as Recipes
  const masters: Masters = {
    colour: parts(await master('cassette.svg')),
    mono: parts(await master('cassette-mono.svg')),
    small: parts(await master('cassette-small.svg')),
  }
  const colours = (variant: Variant): Record<string, string> => ({ ...recipes.defaults, ...variant.colours })

  // Everything is rendered into a staging directory first, so a tool that fails leaves the repo as it was.
  const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-icons-'))
  const stage = path.join(tmp, 'stage')
  const staged: string[] = []
  const at = async (rel: string): Promise<string> => {
    staged.push(rel)
    const dst = path.join(stage, rel)
    await mkdir(path.dirname(dst), { recursive: true })
    return dst
  }
  const put = async (rel: string, text: string): Promise<void> => writeFile(await at(rel), text)
  let renders = 0
  const raster = async (source: string, px: number): Promise<string> => {
    const base = path.join(tmp, String(renders++))
    await writeFile(`${base}.svg`, source)
    await run(['rsvg-convert', '-w', String(px), '-h', String(px), `${base}.svg`, '-o', `${base}.png`])
    return `${base}.png`
  }
  const opaquePng = async (source: string, rel: string, px: number = CANVAS): Promise<void> =>
    run(['magick', await raster(source, px), '-alpha', 'off', ...PNG_STABLE, `PNG24:${await at(rel)}`])
  const alphaPng = async (source: string, rel: string, px: number = CANVAS): Promise<void> =>
    run(['magick', await raster(source, px), ...PNG_STABLE, `PNG32:${await at(rel)}`])
  const ico = async (source: string, rel: string): Promise<void> => {
    const sizes: string[] = []
    for (const px of ICO_SIZES) sizes.push(await raster(source, px))
    await run(['magick', ...sizes, '-strip', await at(rel)])
  }
  const webp = async (source: string, px: number, rel: string): Promise<void> =>
    run(['cwebp', '-quiet', '-lossless', '-z', '9', await raster(source, px), '-o', await at(rel)])

  try {
    for (const recipe of recipes.icons) {
      const appIcon = recipe.ios ?? 'AppIcon'
      const set = `${XCASSETS}/${appIcon}.appiconset`
      await opaquePng(colourSvg(masters, colours(recipe.light), FULL, recipe.light.ground), `${set}/${appIcon}-any.png`)
      await opaquePng(colourSvg(masters, colours(recipe.dark), FULL, recipe.dark.ground), `${set}/${appIcon}-dark.png`)
      await alphaPng(monoSvg(masters, FULL), `${set}/${appIcon}-tinted.png`)
      await put(`${set}/Contents.json`, contentsJson(appIcon))

      const name = launcher(recipe)
      const foreground = colourSvg(masters, colours(recipe.light), ANDROID)
      for (const [density, px] of Object.entries(DENSITIES)) {
        await webp(foreground, px, `${RES}/mipmap-${density}/${name}_foreground.webp`)
      }
      await put(`${RES}/mipmap-anydpi-v26/${name}.xml`, adaptiveIconXml(recipe))
      const ground = recipe.light.ground
      if (typeof ground === 'string') {
        await put(`${RES}/values/${name}_background.xml`, backgroundColorXml(recipe, ground))
      } else {
        await put(`${RES}/drawable/${name}_background.xml`, backgroundBandsXml(ground))
      }
    }
    for (const [density, px] of Object.entries(DENSITIES)) {
      await webp(monoSvg(masters, ANDROID), px, `${RES}/mipmap-${density}/ic_launcher_monochrome.webp`)
    }

    const standard = recipes.icons.find((recipe) => recipe.id === DEFAULT_ID)
    if (standard === undefined) throw new Error(`no ${DEFAULT_ID} recipe`)
    const mark = svg(style(colours(standard.light)) + masters.colour.defs + masters.colour.art, MARK_VIEWBOX)
    await put('brand/mark.svg', mark)
    // IntelliJ shows .idea/icon.svg as the project's icon in its title bar and project list.
    await put('.idea/icon.svg', mark)
    // The default app icon as one opaque 1024 px PNG, for the places that ask for an app's icon:
    // the store consoles, RevenueCat, the Access application.
    await opaquePng(colourSvg(masters, colours(standard.light), FULL, standard.light.ground), 'brand/icon.png')

    // The site's icons. A browser tab gets the small cut, which still reads at 16 px. A home screen
    // gets the app's own icon, because iOS fills a transparent touch icon with black and a maskable
    // icon must be full bleed.
    const small = svg(style(colours(standard.light)) + masters.small.defs + masters.small.art, SMALL_VIEWBOX)
    const appIcon = colourSvg(masters, colours(standard.light), FULL, standard.light.ground)
    await put(`${SITE}/favicon.svg`, small)
    await ico(small, `${SITE}/favicon.ico`)
    await alphaPng(mark, `${SITE}/icon-192.png`, 192)
    await alphaPng(mark, `${SITE}/icon-512.png`, 512)
    await opaquePng(appIcon, `${SITE}/apple-touch-icon.png`, 180)
    await opaquePng(appIcon, `${SITE}/icon-192-maskable.png`, 192)
    await opaquePng(appIcon, `${SITE}/icon-512-maskable.png`, 512)
    // The Play listing's 512 px icon, opaque and full bleed: Play rounds the corners itself.
    await opaquePng(appIcon, 'mobile/fastlane/metadata/android/en-US/images/icon.png', 512)

    const files = [...new Set(staged)].sort()
    if (!dryRun) {
      for (const rel of files) {
        const dst = path.join(root, rel)
        await mkdir(path.dirname(dst), { recursive: true })
        await copyFile(path.join(stage, rel), dst)
      }
    }
    return { files, icons: recipes.icons.length }
  } finally {
    await rm(tmp, { recursive: true, force: true })
  }
}

export default defineCommand({
  description: "Write every app icon file and the site's icons from the masters and recipes in brand/app-icons",
  group: 'Develop',
  examples: 'kit icons\nkit icons --dry-run   # render everything, write nothing',
  async run(ctx) {
    if (ctx.root === undefined) throw new KitError('No kit.config.ts found', 'Run `kit icons` inside the repo', ExitCode.config)
    const { files, icons } = await generate(ctx.root, ctx.flags.dryRun)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ icons, files, written: !ctx.flags.dryRun })}\n`)
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    ctx.log.success(`${verb} ${files.length} files for ${icons} icons`)
  },
})
