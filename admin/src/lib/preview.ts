import { type Placement, parseTarget, type StoreTarget } from '@pocketvcr/shared'
import { showInstant } from './datetime'
import { isObject, type JsonObject } from './json'
import { asPromo, rawPromos } from './promo-draft'

/*
 * Works out what a placement shows a guest or a member. Mirrors the app's `StoreDisplay.shown`
 * (`core/model/config/PlacementShown.kt`) for the facts a preview can know: the store is open, the
 * customer owns nothing (a member owns only the card), nothing was put away, and the store stocks
 * and prices everything it sells. Under those facts it follows the app's order of checks. An off
 * placement shows nothing. Otherwise it shows the first promo on it whose target parses, whose
 * audience includes the customer, whose dates include `now`, and whose target the customer does not
 * own. Otherwise it shows the placement's own content.
 */

export type Viewer = 'guest' | 'member'

export type Facts = { viewer: Viewer; now: number }

export type Shown =
  | { kind: 'promo'; promo: JsonObject & { id: string }; index: number; target: StoreTarget; tag: string }
  | { kind: 'built-in'; target: StoreTarget }
  | { kind: 'nothing'; reason: string }

/**
 * Whether `placement` is on in `document`. As in the app, it is on unless its entry says otherwise.
 */
export function placementEnabled(document: JsonObject, placement: Placement): boolean {
  const store = document.store
  const placements = isObject(store) && isObject(store.placements) ? store.placements : {}
  const entry = placements[placement]
  return !(isObject(entry) && entry.enabled === false)
}

/**
 * Returns why `promo` would not be shown to the customer of `facts` on a placement it is on,
 * or null when it would.
 */
export function refusal(promo: JsonObject, facts: Facts): string | null {
  const target = typeof promo.target === 'string' ? parseTarget(promo.target) : null
  if (target === null) return "its target is not in this release's catalog"
  const audience = promo.audience ?? 'anyone'
  if (audience === 'guest' && facts.viewer === 'member') return 'it is for guests'
  if (audience === 'member' && facts.viewer === 'guest') return 'it is for members'
  if (audience !== 'anyone' && audience !== 'guest' && audience !== 'member') {
    return `the app does not know the audience ${JSON.stringify(audience)}`
  }
  const from = typeof promo.from === 'string' ? Date.parse(promo.from) : Number.NaN
  const to = typeof promo.to === 'string' ? Date.parse(promo.to) : Number.NaN
  if (!Number.isNaN(from) && facts.now < from) return `it starts ${showInstant(from)}`
  if (!Number.isNaN(to) && facts.now >= to) return `it ended ${showInstant(to)}`
  if (target.type === 'card' && facts.viewer === 'member') return 'a member already has the card'
  return null
}

/**
 * Returns the placement's own content when no promo is on it: the store on the button, the card for
 * a guest after a copy.
 */
function builtIn(placement: Placement, viewer: Viewer): StoreTarget | null {
  switch (placement) {
    case 'shelf_button':
      return { type: 'store', text: 'store' }
    case 'copy_ready':
      return viewer === 'guest' ? { type: 'card', text: 'card' } : null
    case 'shelf_flyer':
    case 'store_top':
      return null
  }
}

const NothingOwn: Record<Placement, string> = {
  shelf_button: '',
  shelf_flyer: 'no promo on it passes, and the flyer has nothing of its own',
  copy_ready: 'no promo on it passes, and a member is offered nothing of its own',
  store_top: 'no promo on it passes, and the store keeps its own banner',
}

export function shown(document: JsonObject, placement: Placement, facts: Facts): Shown {
  if (!placementEnabled(document, placement)) return { kind: 'nothing', reason: 'the placement is switched off' }
  for (const [index, item] of rawPromos(document).entries()) {
    const promo = asPromo(item)
    if (promo === null) continue
    const on = Array.isArray(promo.placements) && promo.placements.includes(placement)
    if (!on || refusal(promo, facts) !== null) continue
    const target = parseTarget(promo.target as string)
    if (target === null) continue
    const tag = typeof promo.tag === 'string' ? promo.tag : 'none'
    return { kind: 'promo', promo, index, target, tag }
  }
  const own = builtIn(placement, facts.viewer)
  return own === null ? { kind: 'nothing', reason: NothingOwn[placement] } : { kind: 'built-in', target: own }
}

/**
 * Whether `placement` shows the promo at `index` of `document`'s promos list (its raw index) under
 * `facts`, and if not, why: the placement is off, the promo is not on it, the app refuses it, or an
 * earlier promo is shown first.
 */
export function promoOnPlacement(
  document: JsonObject,
  index: number,
  placement: Placement,
  facts: Facts,
): { shown: true } | { shown: false; reason: string } {
  const promo = asPromo(rawPromos(document)[index])
  if (promo === null) return { shown: false, reason: 'the promo is not in the draft' }
  if (!placementEnabled(document, placement)) return { shown: false, reason: 'the placement is switched off' }
  if (!Array.isArray(promo.placements) || !promo.placements.includes(placement)) {
    return { shown: false, reason: 'the promo is not on this placement' }
  }
  const refused = refusal(promo, facts)
  if (refused !== null) return { shown: false, reason: refused }
  const first = shown(document, placement, facts)
  if (first.kind === 'promo' && first.index !== index) {
    return { shown: false, reason: `${first.promo.id} is earlier in the list and is shown first` }
  }
  return { shown: true }
}
