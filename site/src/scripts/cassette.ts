// Moves a cassette drawn by Cassette.astro: the packs trade tape as `played` moves, the hubs turn,
// their teeth smear into a ring at speed, and the name is written line by line (Cassette.kt's
// drawReelWindows and drawName).

import { TapeReels } from './reels'
import { set } from './motion'

const UnitsPerMm = 66 / TapeReels.FullRadiusMm
const Centres = { supply: 80, 'take-up': 294 } as const

export interface CassetteView {
  /**
   * Sets `played` from 0 to 1, each hub's turns, and the blur of the teeth from 0 to 1.
   */
  reels(played: number, supplyTurns: number, takeUpTurns: number, blur: number): void
  /**
   * Sets how much of the name is written, from 0 to 1.
   */
  name(reveal: number): void
  /**
   * Sets the offset shadow, in the cassette's units.
   */
  shadow(units: number): void
}

export function cassetteView(svg: SVGSVGElement): CassetteView {
  const reels = (['supply', 'take-up'] as const).map((side) => {
    const group = svg.querySelector(`[data-reel="${side}"]`)
    return {
      side,
      edge: group?.querySelector('[data-edge]'),
      pack: group?.querySelector('[data-pack]'),
      hub: group?.querySelector('[data-hub]'),
      blur: group?.querySelector('[data-blur]'),
    }
  })
  const name = svg.querySelector<SVGTextElement>('[data-name]')
  const clip = svg.querySelector('[data-name-clip]')
  const shadow = svg.querySelector('[data-shadow]')
  // Left edge of the name's line, measured once its face has loaded (`lineReveal` over
  // the measured widths).
  let nameLeft = 120
  let nameWidth = 0
  const measure = () => {
    try {
      nameWidth = name?.getComputedTextLength() ?? 0
      nameLeft = Number(name?.getAttribute('x') ?? 120)
    } catch {
      nameWidth = 0
    }
  }
  measure()
  void document.fonts?.ready.then(measure)

  return {
    reels(played, supplyTurns, takeUpTurns, blur) {
      for (const reel of reels) {
        const share = reel.side === 'supply' ? 1 - played : played
        const radius = TapeReels.packRadiusMm(share) * UnitsPerMm
        set(reel.pack, 'r', radius.toFixed(2))
        set(reel.edge, 'r', (radius + 1.5).toFixed(2))
        const turns = reel.side === 'supply' ? supplyTurns : takeUpTurns
        const degrees = (((turns % 1) + 1) % 1) * 360
        set(reel.hub, 'transform', `translate(${Centres[reel.side]} 87) rotate(${degrees.toFixed(1)})`)
        set(reel.hub, 'opacity', (1 - blur).toFixed(2))
        set(reel.blur, 'opacity', blur.toFixed(2))
      }
    },
    name(reveal) {
      if (nameWidth === 0) measure()
      const written = reveal >= 1 ? 374 : reveal * nameWidth
      set(clip, 'x', '0')
      set(clip, 'width', (nameLeft + written).toFixed(1))
    },
    shadow(units) {
      set(shadow, 'visibility', units > 0 ? 'visible' : 'hidden')
      set(shadow, 'transform', `translate(${units.toFixed(2)} ${units.toFixed(2)})`)
    },
  }
}
