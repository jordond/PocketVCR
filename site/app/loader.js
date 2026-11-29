// Loads the web app. This is a classic script in the page's head, so the phone check runs before
// anything else downloads. It then checks that the browser can run the app, tracks the download of
// the two .wasm files against sizes.json, and imports the app's entry. The app calls
// window.pvAppReady() once its first frame is drawn, which removes the loading screen.
;(() => {
  // Sends phones, tablets without a fine pointer, and windows narrower than an expanded one to the
  // site's download section. A tablet with a trackpad has a fine pointer and stays.
  const ExpandedWidth = 840
  if (!matchMedia('(any-pointer: fine)').matches || innerWidth < ExpandedWidth) {
    location.replace('/#get')
    return
  }

  const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)').matches

  // Probes for Wasm GC (a struct type) and exception handling (a function with try and
  // catch_all, and a tag).
  const gc = new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 3, 1, 0x5f, 0])
  const eh = new Uint8Array([
    0, 97, 115, 109, 1, 0, 0, 0, 1, 4, 1, 0x60, 0, 0, 3, 2, 1, 0, 13, 3, 1, 0, 0, 10, 8, 1, 6, 0, 6, 0x40, 0x19, 0x0b,
    0x0b,
  ])
  const supported = () => {
    try {
      return (
        typeof WebAssembly === 'object' &&
        WebAssembly.validate(gc) &&
        WebAssembly.validate(eh) &&
        typeof VideoEncoder === 'function' &&
        typeof VideoDecoder === 'function'
      )
    } catch {
      return false
    }
  }

  let splash
  let percentText
  let ready = false

  const fail = (reason) => {
    if (reason) console.error('PocketVCR could not start', reason)
    splash?.classList.add('failed')
  }

  window.pvAppReady = () => {
    if (ready) return
    ready = true
    if (!splash) return
    if (reducedMotion) {
      splash.remove()
      return
    }
    splash.classList.add('gone')
    setTimeout(() => splash.remove(), 220)
  }

  const show = (fraction) => {
    const percent = Math.min(100, Math.floor(fraction * 100))
    if (percentText) percentText.textContent = `${percent}%`
    if (percent >= 100) document.getElementById('deck')?.classList.add('loaded')
  }

  /**
   * Counts the bytes of each .wasm response as it streams in, against the sizes the assembly wrote
   * (Content-Length cannot be trusted: Cloudflare compresses the response). The vendor modules come
   * by import, which this does not see, and the app's resources load after the first frame.
   */
  const countDownloads = (sizes) => {
    const total = Object.values(sizes).reduce((sum, size) => sum + size, 0)
    if (total <= 0) return
    const loaded = {}
    const original = window.fetch
    window.fetch = async (input, init) => {
      const response = await original(input, init)
      const url = typeof input === 'string' ? input : input instanceof URL ? input.href : input.url
      const name = new URL(url, location.href).pathname.split('/').pop()
      if (!(name in sizes) || !response.body) return response
      const counter = new TransformStream({
        transform(chunk, controller) {
          loaded[name] = (loaded[name] ?? 0) + chunk.byteLength
          show(Object.values(loaded).reduce((sum, size) => sum + size, 0) / total)
          controller.enqueue(chunk)
        },
      })
      return new Response(response.body.pipeThrough(counter), {
        status: response.status,
        statusText: response.statusText,
        headers: response.headers,
      })
    }
  }

  const start = async () => {
    splash = document.getElementById('splash')
    percentText = document.getElementById('percent')
    if (!reducedMotion) {
      document.querySelectorAll('.bulbs').forEach((row) => {
        const bulbs = row.querySelectorAll('i')
        bulbs.forEach((bulb, index) => {
          bulb.style.animationDelay = `${(index * 1.4) / bulbs.length}s`
        })
      })
    }
    // Tells a browser that cannot run the app so, and downloads nothing.
    if (!supported()) {
      fail()
      return
    }
    try {
      const manifest = await (await fetch('/app/sizes.json', { cache: 'no-cache' })).json()
      countDownloads(manifest.wasm)
      await import(`/app/${manifest.entry}`)
    } catch (error) {
      fail(error)
    }
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => void start())
  else void start()
})()
