// Reads the built site, so `astro build` runs first: the `test` script does that.
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs'
import { gzipSync } from 'node:zlib'
import path from 'node:path'
import { describe, expect, test } from 'vite-plus/test'
import { legal, liveStores, site, stores } from '../src/site'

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

  // The deck and the stages need one script, bundled by Astro so
  // that `script-src 'self'` holds. Nothing inline, nothing from elsewhere.
  test('ships only its own bundled script', () => {
    const scripts = (html.match(/<script[^>]*>/g) ?? []).filter((tag) => !tag.includes('application/ld+json'))
    expect(scripts).toHaveLength(1)
    expect(scripts[0]).toMatch(/^<script type="module" src="\/_astro\/[\w.-]+\.js">$/)
  })

  test('its script is under 12 KB gzipped', () => {
    const src = attr(html, /<script type="module" src="([^"]+)"/) ?? ''
    expect(gzipSync(readFileSync(path.join(dist, src))).length).toBeLessThan(12 * 1024)
  })

  test('plays footage that exists, under 1.5 MB, on a poster that exists', () => {
    const sources = [...html.matchAll(/<source src="([^"]+)" type="video\/(webm|mp4)"/g)].map((m) => m[1] ?? '')
    expect(sources).toEqual(['/video/lake-vhs.webm', '/video/lake-vhs.mp4'])
    for (const source of sources) expect(statSync(path.join(dist, source)).size).toBeLessThan(1.5 * 1024 * 1024)
    const poster = attr(html, /<video[^>]* poster="([^"]+)"/) ?? ''
    expect(existsSync(path.join(dist, poster)), poster).toBe(true)
    // Reduced motion is the script's to honour: the footage never starts on its own.
    expect(html).not.toMatch(/<video[^>]* autoplay/)
  })

  // The tape opens on the rewind logo, drawn on a canvas over the footage and hidden from a
  // screen reader, which hears the tube's label.
  test('has the ident canvas after the footage, in the tube', () => {
    expect(html).toMatch(/<\/video>\s*<canvas[^>]*data-ident[^>]*>/)
    expect(attr(html, /<canvas([^>]*data-ident[^>]*)>/)).toMatch(/aria-hidden="true"/)
  })

  test('the deck renders its rest frame with no script: playing, with working keys', () => {
    expect(html).toMatch(/data-status[^>]*>\s*PLAY SP\s*</)
    expect(html).toMatch(/data-osd="top-left"[^>]*>\s*PLAY\s*</)
    for (const name of ['Rewind', 'Pause', 'Fast forward', 'Eject']) {
      expect(html).toMatch(new RegExp(`<button[^>]*aria-label="${name}"`))
    }
    expect(html).toMatch(
      /<button[^>]*data-key="play"[^>]*aria-pressed="true"|<button[^>]*aria-pressed="true"[^>]*data-key="play"/,
    )
  })

  test('each intro stage renders its rest frame with no script', () => {
    expect(html.match(/data-stage="(pick|pop|copy)"/g)).toEqual([
      'data-stage="pick"',
      'data-stage="pop"',
      'data-stage="copy"',
    ])
    // Pick a video: the name is written in full (TapeWind's still tape).
    expect(html).toMatch(/data-name-clip[^>]*width="374"|width="374"[^>]*data-name-clip/)
    // Pop it in: DeckLoop.RestPhase, the first playing step.
    expect(html).toMatch(/data-status[^>]*>\s*PLAY SP\s*<\/text>[\s\S]*data-counter[^>]*>\s*0:00:01\s*</)
    // Make a copy: the counter at its rest second.
    expect(html).toMatch(/data-osd="bottom-left"[^>]*>\s*0:00:24\s*</)
  })

  test("the intro cards carry the app's words", () => {
    for (const words of [
      'Step 1 of 3',
      'Pick a video',
      'Any video on this device becomes a tape.',
      'Pop it in',
      'Press play and watch it on the VCR.',
      'Make a copy',
      'Save it with the VHS look and share it.',
    ]) {
      expect(html.replace(/\s+/g, ' ')).toContain(words)
    }
  })

  // The web app sends phones to #get. A store without a listing is not a link that goes nowhere: it
  // says it is coming soon and is announced as unavailable, and a listing turns it into a link.
  test('offers each store at #get, as a link only once it has a listing', () => {
    const get = /<div[^>]*id="get"[^>]*>([\s\S]*?)<\/div>/.exec(html)?.[1] ?? ''
    expect(get).not.toMatch(/href="#"/)
    for (const store of stores) {
      if (store.url === null) {
        const soon = new RegExp(
          `<span[^>]*aria-disabled="true"[^>]*>\\s*${store.name}\\s*<small[^>]*>Coming soon</small>`,
        )
        expect(get).toMatch(soon)
        expect(get).not.toMatch(/<span[^>]*tabindex/)
      } else {
        expect(get).toContain(`href="${store.url}"`)
      }
    }
  })

  test('keeps main out of the banner', () => {
    const header = /<header[\s>][\s\S]*?<\/header>/.exec(html)?.[0] ?? ''
    expect(header).not.toBe('')
    expect(header).not.toContain('<main')
    expect(html.match(/<main[\s>]/g)).toHaveLength(1)
  })

  test('links to the source code from the footer', () => {
    const footer = /<footer[\s>][\s\S]*?<\/footer>/.exec(html)?.[0] ?? ''
    expect(footer).toMatch(new RegExp(`<a[^>]*href="${site.sourceUrl}"[^>]*>Source code</a>`))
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

test('the sitemap lists the home page, the help page, the legal pages and the web app', () => {
  const urls = [...read('sitemap-0.xml').matchAll(/<loc>([^<]+)<\/loc>/g)].map((m) => m[1])
  const pages = ['/', site.helpUrl, ...legal.pages.map((page) => page.href), '/app/']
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

test('llms.txt links only the stores with a listing', () => {
  const text = read('llms.txt')
  for (const store of stores) {
    if (store.url === null) expect(text).not.toContain(`[${store.name}]`)
  }
  for (const { name, url } of liveStores()) expect(text).toContain(`[${name}](${url})`)
  expect(text).not.toMatch(/\]\((#|null)\)/)
})

test('the 404 page is not indexed', () => {
  expect(read('404.html')).toMatch(/<meta name="robots" content="noindex, nofollow"/)
})

test('the only client JavaScript built is the home page script', () => {
  const files = readdirSync(dist, { recursive: true, encoding: 'utf8' }).filter((file) => /\.m?js$/.test(file))
  expect(files).toHaveLength(1)
  expect(read('index.html')).toContain(`/${files[0]}`)
})
