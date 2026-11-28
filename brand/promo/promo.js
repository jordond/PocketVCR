// The promo film's clock (promo.css says how the film works). `kit promo` loads a page with `?t=0`
// and calls `seek` for each frame; opened by hand, the page plays in a loop, and `?t=12.5` holds it
// at one moment.
//
// A phone holds a <video data-at data-for>: a clip `kit promo` cut from a screen recording, played
// from its first frame to its last over `data-for` seconds, starting `data-at` seconds into its
// scene, whatever the clip's own length. Before that it holds its first frame and after it its
// last. With no clip in build/promo/clips it shows its poster, the still.
const DURATION = 30
const film = document.querySelector('.film')
const seconds = (element, name) => parseFloat(getComputedStyle(element).getPropertyValue(name))

const clips = [...document.querySelectorAll('video[data-at]')].map((video) => {
  const scene = video.closest('.sc')
  return {
    video,
    from: seconds(scene, '--t0'),
    to: seconds(scene, '--t0') + seconds(scene, '--len'),
    at: Number(video.dataset.at),
    lasts: Number(video.dataset.for),
  }
})

/** Puts one clip at its frame for film time `now`. Resolves once the frame is there. */
function place({ video, from, to, at, lasts }, now) {
  if (!(video.duration > 0) || video.seeking || now < from - 0.1 || now > to + 0.1) return undefined
  const progress = Math.min(1, Math.max(0, (now - from - at) / lasts))
  const target = progress * (video.duration - 1 / 60)
  if (Math.abs(video.currentTime - target) < 1 / 240) return undefined
  return new Promise((resolve) => {
    video.addEventListener('seeked', () => requestAnimationFrame(resolve), { once: true })
    video.currentTime = target
  })
}

/** Sets the film to `now` seconds. The promise resolves once every clip on screen shows its frame. */
window.seek = (now) => {
  film.style.setProperty('--t', `${now.toFixed(4)}s`)
  return Promise.all(clips.map((clip) => place(clip, now)))
}

// Resolves once the four faces, every picture and every clip are in (or a clip is known missing),
// so a frame is never taken without them.
window.ready = Promise.all([
  ...['Bungee', 'Rubik', 'Permanent Marker', 'Share Tech Mono'].map((family) => document.fonts.load(`500 20px '${family}'`)),
  ...[...document.images].map((image) => image.decode().catch(() => undefined)),
  ...clips.map(
    ({ video }) =>
      new Promise((resolve) => {
        if (video.readyState >= 2 || video.error !== null) return resolve()
        video.addEventListener('loadeddata', resolve, { once: true })
        video.addEventListener('error', resolve, { once: true })
      }),
  ),
]).then(() => document.fonts.ready)

const held = new URLSearchParams(location.search).get('t')
if (held !== null) {
  window.ready.then(() => window.seek(Number(held) || 0))
} else {
  const started = performance.now()
  const tick = (now) => {
    window.seek(((now - started) / 1000) % DURATION)
    requestAnimationFrame(tick)
  }
  requestAnimationFrame(tick)
}
