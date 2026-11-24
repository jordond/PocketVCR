// Reads the built site, so `astro build` runs first: the `test` script does that.
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import path from 'node:path'
import { describe, expect, test } from 'vite-plus/test'
import { legal, site } from '../src/site'

const dist = path.join(import.meta.dirname, '../dist')
const read = (file: string): string => readFileSync(path.join(dist, file), 'utf8')
const attr = (html: string, tag: RegExp): string | undefined => tag.exec(html)?.[1]

describe('index.html', () => {
  const html = read('index.html')

  test('has one h1', () => {
    expect(html.match(/<h1[\s>]/g)).toHaveLength(1)
  })

  test('names its canonical URL', () => {
    expect(attr(html, /<link rel="canonical" href="([^"]+)"/)).toBe(`${site.url}/`)
  })

  test('has an absolute og:image', () => {
    expect(attr(html, /<meta property="og:image" content="([^"]+)"/)).toBe(`${site.url}/og.png`)
  })

  test('has JSON-LD that parses', () => {
    const json = attr(html, /<script type="application\/ld\+json">([\s\S]*?)<\/script>/)
    const graph = (JSON.parse(json ?? '') as { '@graph': { '@type': string }[] })['@graph']
    expect(graph.map((node) => node['@type'])).toEqual(['WebSite', 'SoftwareApplication'])
  })

  test('ships no script', () => {
    const scripts = html.match(/<script[^>]*>/g) ?? []
    expect(scripts.filter((tag) => !tag.includes('application/ld+json'))).toEqual([])
  })

  test('names icons that exist', () => {
    const icons = [...html.matchAll(/<link rel="(?:icon|apple-touch-icon|manifest)" href="([^"]+)"/g)].map((m) => m[1])
    expect(icons).toHaveLength(4)
    for (const icon of icons) expect(existsSync(path.join(dist, icon ?? '')), icon).toBe(true)
  })
})

test('the manifest names icons that exist', () => {
  const manifest = JSON.parse(read('site.webmanifest')) as { icons: { src: string }[] }
  expect(manifest.icons).toHaveLength(4)
  for (const icon of manifest.icons) expect(existsSync(path.join(dist, icon.src)), icon.src).toBe(true)
})

test('the og image exists', () => {
  expect(existsSync(path.join(dist, site.ogImage))).toBe(true)
})

test('robots.txt names the sitemap', () => {
  expect(read('robots.txt')).toContain(`Sitemap: ${site.url}/sitemap-index.xml`)
})

test('the sitemap lists the home page, the help page and the legal pages', () => {
  const urls = [...read('sitemap-0.xml').matchAll(/<loc>([^<]+)<\/loc>/g)].map((m) => m[1])
  const pages = ['/', site.helpUrl, ...legal.pages.map((page) => page.href)]
  expect(urls.toSorted()).toEqual(pages.map((href) => site.url + href).toSorted())
})

describe('help.html', () => {
  const html = read('help.html')

  test('has one h1', () => {
    expect(html.match(/<h1[\s>]/g)).toHaveLength(1)
  })

  test('names its canonical URL', () => {
    expect(attr(html, /<link rel="canonical" href="([^"]+)"/)).toBe(site.url + site.helpUrl)
  })

  test('names the contact address', () => {
    expect(html).toContain(`mailto:${site.contactEmail}`)
  })

  test('links to the legal pages', () => {
    for (const page of legal.pages) expect(html).toContain(`href="${page.href}"`)
  })

  test('ships no script', () => {
    expect(html.match(/<script[^>]*>/g)).toBeNull()
  })
})

describe.each(legal.pages)('$href', ({ href, title }) => {
  const html = read(`${href.slice(1)}.html`)

  test('has one h1, its title', () => {
    expect(html.match(/<h1[^>]*>([^<]*)<\/h1>/g)).toHaveLength(1)
    expect(attr(html, /<h1[^>]*>([^<]*)<\/h1>/)).toBe(title)
  })

  test('names its canonical URL', () => {
    expect(attr(html, /<link rel="canonical" href="([^"]+)"/)).toBe(site.url + href)
  })

  test('gives the date it was last updated', () => {
    expect(attr(html, /<time datetime="([^"]+)"/)).toBe(legal.updated)
  })

  test('links to the other legal pages', () => {
    for (const page of legal.pages) expect(html).toContain(`href="${page.href}"`)
  })

  test('ships no script', () => {
    expect(html.match(/<script[^>]*>/g)).toBeNull()
  })
})

test('the privacy policy and the deletion page name the privacy address', () => {
  for (const file of ['privacy.html', 'data-deletion.html']) expect(read(file)).toContain(`mailto:${site.privacyEmail}`)
})

test('the home page links to every legal page and the help page', () => {
  for (const href of [site.helpUrl, ...legal.pages.map((page) => page.href)]) {
    expect(read('index.html')).toContain(`href="${href}"`)
  }
})

test('llms.txt opens with the name', () => {
  expect(read('llms.txt').startsWith(`# ${site.name}\n`)).toBe(true)
})

test('the 404 page is not indexed', () => {
  expect(read('404.html')).toMatch(/<meta name="robots" content="noindex, nofollow"/)
})

test('no client JavaScript is built', () => {
  const files = readdirSync(dist, { recursive: true, encoding: 'utf8' })
  expect(files.filter((file) => /\.m?js$/.test(file))).toEqual([])
})
