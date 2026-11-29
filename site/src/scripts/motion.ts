// Runs the page's one animation loop. Each part of the page registers a frame for an element, and
// the frame is drawn only while that element is on screen: an IntersectionObserver adds and removes
// it, and a single requestAnimationFrame loop runs while any frame is live. The browser does not
// run the loop in a hidden tab. With reduced motion a part draws its rest frame and registers
// nothing that only decorates (the app's rule: nothing loops, the keys still work).

import { noiseRects, type NoiseBars } from './noise'

export const reducedMotion = (): boolean => matchMedia('(prefers-reduced-motion: reduce)').matches

type Frame = (now: number) => void

const live = new Set<Frame>()
const framesOf = new Map<Element, Frame[]>()
const hiddenOf = new Map<Element, () => void>()
let request = 0

function tick(now: number): void {
  for (const frame of live) frame(now)
  request = live.size > 0 ? requestAnimationFrame(tick) : 0
}

const observer =
  typeof IntersectionObserver === 'undefined'
    ? null
    : new IntersectionObserver((entries) => {
        for (const entry of entries) {
          for (const frame of framesOf.get(entry.target) ?? []) {
            if (entry.isIntersecting) live.add(frame)
            else live.delete(frame)
          }
          if (!entry.isIntersecting) hiddenOf.get(entry.target)?.()
        }
        if (live.size > 0 && request === 0) request = requestAnimationFrame(tick)
      })

/**
 * Draws `frame` on every animation frame while `element` is on screen, and calls `hidden` as it leaves.
 */
export function whileOnScreen(element: Element, frame: Frame, hidden?: () => void): void {
  if (hidden) hiddenOf.set(element, hidden)
  const frames = framesOf.get(element)
  if (frames) frames.push(frame)
  else {
    framesOf.set(element, [frame])
    observer?.observe(element)
  }
}

/**
 * Returns a loop's phase at `now`, from 0 up to 1, for a loop `millis` long.
 */
export const loop = (now: number, millis: number): number => (now % millis) / millis

const SvgNs = 'http://www.w3.org/2000/svg'

/**
 * Draws `bars` into an SVG group over a picture `width` by `height`, reusing the group's rects: a
 * dark ground and pale streaks, as the app's NoiseBarOverlay draws them. Null clears the group.
 */
export function paintNoise(group: SVGGElement, bars: NoiseBars | null, width: number, height: number, now: number) {
  const rects = bars ? noiseRects(bars, width, height, now) : []
  while (group.childElementCount < rects.length) group.append(document.createElementNS(SvgNs, 'rect'))
  const nodes = group.children
  for (let i = 0; i < nodes.length; i++) {
    const node = nodes[i] as SVGRectElement
    const rect = rects[i]
    if (!rect) {
      node.setAttribute('visibility', 'hidden')
      continue
    }
    node.setAttribute('visibility', 'visible')
    node.setAttribute('x', rect.x.toFixed(1))
    node.setAttribute('y', rect.y.toFixed(1))
    node.setAttribute('width', rect.width.toFixed(1))
    node.setAttribute('height', rect.height.toFixed(1))
    if (rect.alpha === null) {
      node.setAttribute('fill', '#101010')
      node.removeAttribute('fill-opacity')
    } else {
      node.setAttribute('fill', '#ededed')
      node.setAttribute('fill-opacity', rect.alpha.toFixed(2))
    }
  }
}

/**
 * Sets an attribute only when it changes, so a still frame writes nothing.
 */
export function set(element: Element | null | undefined, name: string, value: string): void {
  if (element && element.getAttribute(name) !== value) element.setAttribute(name, value)
}

export function text(element: Element | null | undefined, value: string): void {
  if (element && element.textContent !== value) element.textContent = value
}
