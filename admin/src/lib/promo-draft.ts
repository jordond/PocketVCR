import { parseTarget } from '@pocketvcr/shared'
import type { Problem } from './draft'
import { copyId, type DraftEntry, entityList, freeId, SlugMessage, SlugPattern } from './draft-list'
import { isObject, type JsonObject } from './json'

/**
 * One promo of the draft's `store.promos`, as the promos screen edits it. A promo is kept as its
 * JSON object from the document, so a field this screen does not know is carried unchanged.
 */
export type DraftPromo = DraftEntry<'id'>

export const promoList = entityList({
  idField: 'id',
  read: (document) => (isObject(document.store) ? document.store.promos : undefined),
  write: (document, promos) => ({
    ...document,
    store: { ...(isObject(document.store) ? document.store : {}), promos },
  }),
})

export const { raw: rawPromos, as: asPromo, of: promosOf, with: withPromos } = promoList

export function idProblem(id: string, others: string[]): string | null {
  if (id === '') return 'A promo needs an id.'
  if (!SlugPattern.test(id)) return SlugMessage
  if (others.includes(id)) return `Another promo has the id ${id}. Each id is used once.`
  return null
}

/**
 * Builds a new promo with every field written as the publish check fills it in, so a promo
 * published and read back reads the same. It names no placement yet: the form asks for one
 * before it can publish.
 */
export function newPromo(taken: string[]): DraftPromo {
  return {
    id: freeId('new-promo', taken),
    target: 'store',
    placements: [],
    tag: 'none',
    audience: 'anyone',
    dismissible: true,
    keepAfterTap: false,
  }
}

/**
 * Copies `promo` under a free id made from its own, to go after it.
 */
export const duplicatePromo = (promo: DraftPromo, taken: string[]): DraftPromo => ({
  ...structuredClone(promo),
  id: copyId(promo.id, taken),
})

/**
 * Assigns the React keys of the promo forms, so a form's own state (a date still being typed, a
 * rename under way) belongs to one promo and does not show against another after a delete or a
 * move. A promo is keyed by its id. An entry with no id, or with the id of an earlier entry (one
 * being typed, or two the JSON tab left that way), is keyed by its position. A promo whose id is
 * being typed keeps the key it had, so the field being typed in is not remounted on each keystroke.
 * `ids` holds each entry's id by position, null for an entry that is not a promo.
 */
export class PromoFormKeys {
  private readonly keys = new Map<string, string>()
  private made = 0

  private slot = (id: string, index: number, ids: readonly (string | null)[]): string =>
    id === '' || ids.indexOf(id) < index ? `#${index}` : `id:${id}`

  /**
   * Returns the form key for the promo `id` at `index`, creating one the first
   * time it is asked for.
   */
  keyOf(id: string, index: number, ids: readonly (string | null)[]): string {
    const slot = this.slot(id, index, ids)
    const known = this.keys.get(slot)
    if (known !== undefined) return known
    const key = `promo-form-${++this.made}`
    this.keys.set(slot, key)
    return key
  }

  /**
   * Records that the promo at `index` changed its id from `from` to `to`, so
   * its form keeps its key.
   */
  renamed(from: string, to: string, index: number, ids: readonly (string | null)[]): void {
    if (from === to) return
    const key = this.keyOf(from, index, ids)
    const after = ids.map((each, at) => (at === index ? to : each))
    this.keys.delete(this.slot(from, index, ids))
    this.keys.set(this.slot(to, index, after), key)
  }
}

/**
 * Applies the editor's own rule on ids, on top of the publish check's (an id, used once). A promo
 * not yet published takes a slug. A published promo keeps whatever id it has, since changing it
 * shows the promo again to everyone who put it away.
 */
export function idProblems(draft: JsonObject, published: DraftPromo[]): Problem[] {
  return rawPromos(draft).flatMap((item, index) => {
    const promo = asPromo(item)
    return promo === null || promo.id === '' || isPublished(promo.id, published) || SlugPattern.test(promo.id)
      ? []
      : [{ path: `store.promos.${index}.id`, message: SlugMessage }]
  })
}

export const isPublished = (id: string, published: DraftPromo[]): boolean => published.some((promo) => promo.id === id)

export type PromoStatus = 'live' | 'scheduled' | 'ended' | 'off-catalog' | 'nowhere'

export const PromoStatusLabel: Record<PromoStatus, string> = {
  live: 'Live',
  scheduled: 'Scheduled',
  ended: 'Ended',
  'off-catalog': 'Off the catalog',
  nowhere: 'On no placement',
}

/**
 * Returns the status of `promo` at `now`: off the catalog when this release does not know
 * its target, on no placement when it names none, ended after its `to`, scheduled before its
 * `from`, else live. Live means only that its dates include `now`. The preview says whether
 * a placement shows it.
 */
export function promoStatus(promo: JsonObject, now: number): PromoStatus {
  if (typeof promo.target !== 'string' || parseTarget(promo.target) === null) return 'off-catalog'
  if (!Array.isArray(promo.placements) || promo.placements.length === 0) return 'nowhere'
  const to = typeof promo.to === 'string' ? Date.parse(promo.to) : Number.NaN
  const from = typeof promo.from === 'string' ? Date.parse(promo.from) : Number.NaN
  if (!Number.isNaN(to) && now >= to) return 'ended'
  if (!Number.isNaN(from) && now < from) return 'scheduled'
  return 'live'
}
