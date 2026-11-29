/**
 * What the `site preview` workflow runs on a pull request, either side of the upload.
 *
 *   bun scripts/preview.ts shots
 *     After a build and before the upload. Serves `dist/`, takes a desktop and a phone screenshot
 *     of each page, and writes them into `dist/__screenshots__/`, so they are uploaded with the
 *     preview and the comment can link to them.
 *
 *   bun scripts/preview.ts comment
 *     After the upload. Reads PREVIEW_URL and HEAD_SHA and writes `comment.md`.
 */
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { createServer } from 'node:http'
import type { AddressInfo } from 'node:net'
import path from 'node:path'
import { chromium } from 'playwright'
import { CONTENT_TYPES } from '../src/lib/devMounts'

const DIST = path.join(import.meta.dirname, '../dist')
const SHOTS = '__screenshots__'
const COMMENT = path.join(import.meta.dirname, '../comment.md')

/**
 * Every page, in the order the comment shows them: the first in the open, the rest folded.
 */
const PAGES = [
  { name: 'home', path: '/', title: 'Home page' },
  { name: 'help', path: '/help', title: 'Help page' },
  { name: '404', path: '/no-such-page', title: '404 page' },
  { name: 'privacy', path: '/privacy', title: 'Privacy policy' },
  { name: 'terms', path: '/terms', title: 'Terms and conditions' },
  { name: 'data-deletion', path: '/data-deletion', title: 'Delete your data' },
] as const

// The two sizes the design was drawn at.
const VIEWS = [
  { name: 'desktop', width: 1440, height: 1060, scale: 1, shown: 480 },
  { name: 'mobile', width: 390, height: 844, scale: 2, shown: 200 },
] as const

const file = (page: string, view: string): string => `${page}-${view}.png`

/**
 * `dist/` as Workers Static Assets serves it: `/` is index.html, `/privacy` is privacy.html, an unknown path is the 404 page.
 */
function serve(): Promise<{ url: string; close: () => void }> {
  const server = createServer((req, res) => {
    const pathname = decodeURIComponent(new URL(req.url ?? '/', 'http://localhost').pathname)
    const named = pathname === '/' ? 'index.html' : pathname
    const wanted = path.join(DIST, path.extname(named) === '' ? `${named}.html` : named)
    const found = wanted.startsWith(DIST) && existsSync(wanted)
    const target = found ? wanted : path.join(DIST, '404.html')
    res.writeHead(found ? 200 : 404, {
      'Content-Type': CONTENT_TYPES[path.extname(target)] ?? 'application/octet-stream',
    })
    res.end(readFileSync(target))
  })
  return new Promise((resolve) => {
    server.listen(0, '127.0.0.1', () => {
      const { port } = server.address() as AddressInfo
      resolve({ url: `http://127.0.0.1:${port}`, close: () => server.close() })
    })
  })
}

async function shots(): Promise<void> {
  if (!existsSync(path.join(DIST, 'index.html'))) throw new Error('No dist/index.html: build the site first')
  const out = path.join(DIST, SHOTS)
  mkdirSync(out, { recursive: true })

  const site = await serve()
  const browser = await chromium.launch()
  try {
    for (const view of VIEWS) {
      const context = await browser.newContext({
        viewport: { width: view.width, height: view.height },
        deviceScaleFactor: view.scale,
      })
      const page = await context.newPage()
      for (const { name, path: route } of PAGES) {
        await page.goto(site.url + route, { waitUntil: 'networkidle' })
        await page.evaluate(() => document.fonts.ready)
        await page.screenshot({ path: path.join(out, file(name, view.name)), fullPage: true })
        console.log(`wrote ${SHOTS}/${file(name, view.name)}`)
      }
      await context.close()
    }
  } finally {
    await browser.close()
    site.close()
  }
}

function comment(): void {
  const preview = (process.env.PREVIEW_URL ?? '').replace(/\/$/, '')
  const sha = process.env.HEAD_SHA ?? ''
  if (preview === '') throw new Error('PREVIEW_URL is not set')

  // The commit in the query string keeps GitHub's image proxy from showing an older push's picture.
  const asset = (name: string): string => `${preview}/${SHOTS}/${name}?v=${sha.slice(0, 7)}`
  const img = (name: string, width: number): string =>
    existsSync(path.join(DIST, SHOTS, name))
      ? `<a href="${asset(name)}"><img src="${asset(name)}" width="${width}" alt="${name}"></a>`
      : '_missing_'
  const table = (page: string): string[] => [
    '<table>',
    `<tr>${VIEWS.map((view) => `<th>${view.name[0]?.toUpperCase()}${view.name.slice(1)}</th>`).join('')}</tr>`,
    `<tr>${VIEWS.map((view) => `<td valign="top">${img(file(page, view.name), view.shown)}</td>`).join('')}</tr>`,
    '</table>',
    '',
  ]

  const lines = [
    '### ✅ Site preview deployed',
    '',
    '| | |',
    '| --- | --- |',
    `| **URL** | ${preview} |`,
    `| **Commit** | ${sha} |`,
    '',
    '### 📸 Screenshots',
    '',
    ...PAGES.flatMap(({ name, title }, index) =>
      index === 0 ? table(name) : [`<details><summary>${title}</summary>`, '', ...table(name), '</details>', ''],
    ),
    '_Updates on every push to this pull request that changes the site._',
  ]
  writeFileSync(COMMENT, `${lines.join('\n')}\n`)
  console.log(`wrote ${path.basename(COMMENT)}`)
}

const command = process.argv[2]
if (command === 'shots') await shots()
else if (command === 'comment') comment()
else {
  console.error('Usage: preview.ts <shots|comment>')
  process.exit(1)
}
