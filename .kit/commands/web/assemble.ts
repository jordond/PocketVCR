// `kit web assemble`: the web app as the site serves it at pocketvcr.com/app.
//
// It links the release Wasm build of mobile/web (minutes, and `--skip-build` reuses the last one) and
// writes build/web-app/, which `kit dev site` serves at /app/ (site/src/lib/devMounts.ts):
// - web.wasm without its `name` section (12 MB of debug names), which keeps it under the 25 MiB a
//   Workers Static Assets file may be, and every .wasm and .mjs of the app renamed by content hash,
//   with the references between them rewritten. The toolchain does not hash them.
// - site/app/index.html with one static import map written in, in place of the toolchain's
//   import-map-loader.js, so no browser has to take two import maps, and node:fs/promises maps to
//   empty.mjs. Its CSP hash goes into the headers block.
// - sizes.json: the entry's name and each .wasm's size, for the loading screen's count.
// - _headers.app: the /app/* block for site/dist/_headers.
//
// With `--site` it also copies the app into site/dist/app and appends the block to site/dist/_headers,
// after `astro build` (the site's `deploy` script does both). Every file is checked against the cap.
import { defineCommand, ExitCode, KitError, runLines } from '@jordond/kit'
import { createHash } from 'node:crypto'
import { cp, mkdir, readdir, readFile, rm, stat, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { requireRoot } from '../_lib/root'
import { kitCommand } from '../_lib/run'

const BUILT = 'build/tasks/_web_buildWasmJsAppWasmJsRelease'
const OUT = 'build/web-app'
const PAGE = 'site/app'
const FONTS = 'mobile/core/composeResources/font'
const SITE_DIST = 'site/dist'
const BASE = '/app/'
/**
 * Workers Static Assets serves no file larger than this.
 */
const MAX_FILE = 25 * 1024 * 1024
const IMPORT_MAP_MARK = '<!-- IMPORT_MAP -->'

/**
 * The app's own files, and the names the others use for them. Hashed leaves first, so each file's references are known before it is hashed.
 */
const LEAVES = ['web.wasm', 'skiko.wasm', 'web.js-builtins.mjs']
const LINKED = ['skiko.mjs', 'web.import-object.mjs', 'web.mjs']

/**
 * Removes the custom section named `name` from a Wasm module: function names for stack traces, which nothing else reads.
 */
export function stripNameSection(wasm: Uint8Array): Uint8Array {
  const leb = (at: number): [number, number] => {
    let value = 0
    let shift = 0
    let i = at
    for (;;) {
      const byte = wasm[i++]!
      value += (byte & 0x7f) * 2 ** shift
      shift += 7
      if (byte < 0x80) return [value, i]
    }
  }
  const kept: Uint8Array[] = [wasm.subarray(0, 8)]
  let at = 8
  while (at < wasm.length) {
    const start = at
    const id = wasm[at]!
    const [size, body] = leb(at + 1)
    const end = body + size
    let drop = false
    if (id === 0) {
      const [nameLength, nameAt] = leb(body)
      drop = new TextDecoder().decode(wasm.subarray(nameAt, nameAt + nameLength)) === 'name'
    }
    if (!drop) kept.push(wasm.subarray(start, end))
    at = end
  }
  const out = new Uint8Array(kept.reduce((sum, part) => sum + part.length, 0))
  let offset = 0
  for (const part of kept) {
    out.set(part, offset)
    offset += part.length
  }
  return out
}

const hashOf = (bytes: Uint8Array | string) => createHash('sha256').update(bytes).digest('hex').slice(0, 12)
const hashedName = (name: string, bytes: Uint8Array | string) => {
  const dot = name.indexOf('.')
  return `${name.slice(0, dot)}.${hashOf(bytes)}${name.slice(dot)}`
}

async function filesUnder(dir: string): Promise<string[]> {
  const entries = await readdir(dir, { withFileTypes: true, recursive: true })
  return entries.filter((entry) => entry.isFile()).map((entry) => path.join(entry.parentPath, entry.name))
}

/**
 * Reads the import map the toolchain's loader would inject: `JSON.stringify({...})`.
 */
function toolchainImports(loader: string): Record<string, string> {
  const json = loader.match(/JSON\.stringify\((\{[\s\S]*?\})\);/)?.[1]
  if (!json)
    throw new KitError(
      'import-map-loader.js has no import map in it',
      'The toolchain changed its output',
      ExitCode.failed,
    )
  return (JSON.parse(json) as { imports: Record<string, string> }).imports
}

/**
 * Copies each vendor module the map names, with the folder of modules it imports, leaving out types, maps and sources.
 */
async function copyVendors(from: string, to: string, imports: Record<string, string>): Promise<Record<string, string>> {
  const mapped: Record<string, string> = {}
  for (const [name, target] of Object.entries(imports)) {
    const relative = target.replace(/^\.\//, '')
    // The whole package's modules, since its entry imports across its folders (mediabunny's src/ imports shared/).
    const folder = path.join(from, 'vendors', name)
    for (const source of await filesUnder(folder)) {
      if (!/\.m?js$/.test(source) || source.endsWith('.min.js')) continue
      const dest = path.join(to, path.relative(from, source))
      await mkdir(path.dirname(dest), { recursive: true })
      await cp(source, dest)
    }
    await stat(path.join(to, relative))
    mapped[name] = BASE + relative
  }
  return mapped
}

function headersBlock(scriptHashes: string[], immutable: string[]): string {
  const csp = [
    "default-src 'self'",
    `script-src 'self' 'wasm-unsafe-eval' ${scriptHashes.map((hash) => `'sha256-${hash}'`).join(' ')}`,
    "style-src 'self' 'unsafe-inline'",
    "font-src 'self'",
    "img-src 'self' data: blob:",
    "media-src 'self' blob:",
    "worker-src 'self' blob:",
    "connect-src 'self' blob:",
    "base-uri 'self'",
    "form-action 'none'",
    "frame-ancestors 'none'",
  ].join('; ')
  const lines = [
    '',
    '# The web app, written by `kit web assemble`. Cloudflare applies every rule that matches, so',
    "# the site's strict policy is detached first: two policies would both be enforced, and the site's",
    '# blocks the Wasm. X-Frame-Options and the rest of /* still apply.',
    '/app/*',
    '  ! Content-Security-Policy',
    `  Content-Security-Policy: ${csp}`,
    '  Cache-Control: no-cache',
    '',
    '/app',
    '  ! Content-Security-Policy',
    `  Content-Security-Policy: ${csp}`,
    '  Cache-Control: no-cache',
  ]
  for (const file of immutable) {
    lines.push('', `/app/${file}`, '  ! Cache-Control', '  Cache-Control: public, max-age=31536000, immutable')
  }
  return `${lines.join('\n')}\n`
}

export default defineCommand({
  description: 'Assemble the web app for the site at /app',
  group: 'Develop',
  args: {
    'skip-build': { type: 'boolean', description: 'Reuse the last release build instead of linking it again' },
    site: { type: 'boolean', description: 'Also copy it into site/dist/app and its headers into site/dist/_headers' },
  },
  examples: 'kit web assemble\nkit web assemble --skip-build\nkit web assemble --site   # after astro build',
  async run(ctx) {
    const root = requireRoot(ctx, 'kit web assemble')
    const at = (relative: string) => path.join(root, relative)

    if (!ctx.args['skip-build']) {
      ctx.log.step('Linking the release Wasm build (this takes a few minutes)')
      const { code, output } = await runLines(
        kitCommand('kotlin', 'build', '-m', 'web', '-p', 'wasmJs', '-v', 'release'),
        { cwd: root },
      )
      if (code !== 0)
        throw new KitError(`The release build failed:\n${output.slice(-4000)}`, undefined, ExitCode.failed)
    }

    const built = at(BUILT)
    try {
      await stat(path.join(built, 'web.mjs'))
    } catch {
      throw new KitError(`Nothing built at ${BUILT}`, 'Run without --skip-build', ExitCode.precondition)
    }

    const out = at(OUT)
    await rm(out, { recursive: true, force: true })
    await mkdir(out, { recursive: true })

    // The app's files, hashed, with the references between them rewritten.
    const names: Record<string, string> = {}
    const write = async (name: string, bytes: Uint8Array | string) => {
      const hashed = hashedName(name, bytes)
      names[name] = hashed
      await writeFile(path.join(out, hashed), bytes)
    }
    for (const name of LEAVES) {
      const bytes = new Uint8Array(await readFile(path.join(built, name)))
      await write(name, name === 'web.wasm' ? stripNameSection(bytes) : bytes)
    }
    // A reference is an import (`from './x'`) or a call (`import('./x')`, `new URL('./x', …)`,
    // `import.meta.resolve('./x')`, skiko's `locateFile("x")`). The import object's keys name the
    // modules the Wasm imports from, which are not files, and stay as they are.
    const reference = (name: string) =>
      new RegExp(`(from\\s*|\\(\\s*)(['"])(\\./)?${name.replaceAll('.', '\\.')}\\2`, 'g')
    const rewrite = (text: string) =>
      Object.entries(names).reduce(
        (result, [from, to]) =>
          result.replace(reference(from), (_, lead, quote, dot) => `${lead}${quote}${dot ?? ''}${to}${quote}`),
        text,
      )
    for (const name of LINKED) {
      const text = rewrite(await readFile(path.join(built, name), 'utf8'))
      for (const original of [...LEAVES, ...LINKED]) {
        if (reference(original).test(text)) {
          throw new KitError(`${name} still names ${original} after the rewrite`, 'The toolchain changed its output')
        }
      }
      await write(name, text)
    }

    // The vendors the toolchain's loader would map, and the one import map that replaces it.
    const imports = await copyVendors(
      path.join(built),
      out,
      toolchainImports(await readFile(path.join(built, 'import-map-loader.js'), 'utf8')),
    )
    imports['node:fs/promises'] = `${BASE}empty.mjs`
    const importMap = JSON.stringify({ imports })
    const importScript = `<script type="importmap">${importMap}</script>`
    const mapHash = createHash('sha256').update(importMap).digest('base64')

    await cp(path.join(built, 'composeResources'), path.join(out, 'composeResources'), { recursive: true })
    await mkdir(path.join(out, 'fonts'))
    await cp(at(`${FONTS}/bungee_regular.ttf`), path.join(out, 'fonts/bungee.ttf'))
    await cp(at(`${FONTS}/share_tech_mono_regular.ttf`), path.join(out, 'fonts/share-tech-mono.ttf'))
    await cp(at(`${PAGE}/loader.js`), path.join(out, 'loader.js'))
    await cp(at(`${PAGE}/empty.mjs`), path.join(out, 'empty.mjs'))
    const page = await readFile(at(`${PAGE}/index.html`), 'utf8')
    if (!page.includes(IMPORT_MAP_MARK)) throw new KitError(`${PAGE}/index.html has no ${IMPORT_MAP_MARK}`)
    await writeFile(path.join(out, 'index.html'), page.replace(IMPORT_MAP_MARK, importScript))

    const wasm: Record<string, number> = {}
    for (const name of ['web.wasm', 'skiko.wasm']) wasm[names[name]!] = (await stat(path.join(out, names[name]!))).size
    await writeFile(path.join(out, 'sizes.json'), `${JSON.stringify({ entry: names['web.mjs'], wasm }, null, 2)}\n`)

    const immutable = Object.values(names)
    await writeFile(path.join(out, '_headers.app'), headersBlock([mapHash], immutable))

    // The cap of Workers Static Assets.
    const files = await filesUnder(out)
    const over: string[] = []
    let total = 0
    for (const file of files) {
      const size = (await stat(file)).size
      total += size
      if (size > MAX_FILE) over.push(`${path.relative(out, file)} (${(size / 1024 / 1024).toFixed(1)} MiB)`)
    }
    if (over.length > 0) {
      throw new KitError(`Over the 25 MiB a Workers Static Assets file may be: ${over.join(', ')}`)
    }

    if (ctx.args.site) {
      const dist = at(SITE_DIST)
      try {
        await stat(path.join(dist, '_headers'))
      } catch {
        throw new KitError('site/dist has no _headers', 'Run `astro build` in site/ first', ExitCode.precondition)
      }
      const app = path.join(dist, 'app')
      await rm(app, { recursive: true, force: true })
      await cp(out, app, { recursive: true, filter: (source) => path.basename(source) !== '_headers.app' })
      const headers = await readFile(path.join(dist, '_headers'), 'utf8')
      const block = await readFile(path.join(out, '_headers.app'), 'utf8')
      await writeFile(path.join(dist, '_headers'), headers.split('\n# The web app')[0]!.trimEnd() + '\n' + block)
    }

    const sizes = Object.fromEntries(
      await Promise.all(
        ['web.wasm', 'skiko.wasm', 'web.mjs'].map(async (name) => [
          name,
          (await stat(path.join(out, names[name]!))).size,
        ]),
      ),
    )
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ out: OUT, files: files.length, bytes: total, sizes, names })}\n`)
      return
    }
    const mib = (bytes: number) => `${(bytes / 1024 / 1024).toFixed(1)} MiB`
    ctx.log.success(
      `wrote ${OUT}: ${files.length} files, ${mib(total)}; web.wasm ${mib(sizes['web.wasm'])}, skiko.wasm ${mib(sizes['skiko.wasm'])}`,
    )
    if (ctx.args.site) ctx.log.success(`copied into ${SITE_DIST}/app`)
  },
})
