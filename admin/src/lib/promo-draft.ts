import { parseTarget } from '@pocketvcr/shared'
import type { Problem } from './draft'
import { isObject, type JsonObject } from './json'

/**
 * The promos of the draft, `store.promos`, as the promos screen edits them. A promo is kept as the
 * JSON object it is in the document, so a field this screen does not know is carried as it was.
 */
export type DraftPromo = JsonObject & { id: string }

/**
 * The `store.promos` list of [document] as it is, every entry in its place, so an index here is the
 * index the publish check names a problem by. An entry that is not a promo the form can read is kept.
 */
export function rawPromos(document: JsonObject): unknown[] {
  const store = document.store
  return isObject(store) && Array.isArray(store.promos) ? store.promos : []
}

/** [item] as a promo the form can edit: an object with a string id. Null for anything else. */
export const asPromo = (item: unknown): DraftPromo | null =>
  isObject(item) && typeof item.id === 'string' ? (item as DraftPromo) : null

/** The promos of [document] the form can read, in their order. Their indexes are not the list's. */
export function promosOf(document: JsonObject): DraftPromo[] {
  return rawPromos(document).flatMap((item) => {
    const promo = asPromo(item)
    return promo === null ? [] : [promo]
  })
}

/** [document] with its promos list replaced by [promos], every other key as it was. */
export function withPromos(document: JsonObject, promos: unknown[]): JsonObject {
  const store = isObject(document.store) ? document.store : {}
  return { ...document, store: { ...store, promos } }
}

/** A slug: lower-case letters and digits in words joined by single hyphens, as `horror-launch`. */
export const PromoIdPattern = /^[a-z0-9]+(?:-[a-z0-9]+)*$/

/** What is wrong with [id] for a promo among [others] (the other promos' ids), or null. */
export function idProblem(id: string, others: string[]): string | null {
  if (id === '') return 'A promo needs an id.'
  if (!PromoIdPattern.test(id)) return 'Use lower-case letters and digits, with single hyphens between words.'
  if (others.includes(id)) return `Another promo has the id ${id}. Each id is used once.`
  return null
}

/** The first of `base`, `base-2`, `base-3`… that none of [taken] is. */
export function freeId(base: string, taken: string[]): string {
  if (!taken.includes(base)) return base
  for (let n = 2; ; n++) if (!taken.includes(`${base}-${n}`)) return `${base}-${n}`
}

/**
 * A new promo, with every field written as the publish check fills it in, so a promo published and
 * read back reads the same. It names no placement yet: the form asks for one before it can publish.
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

/** A copy of [promo] under a free id made from its own, to go after it. */
export function duplicatePromo(promo: DraftPromo, taken: string[]): DraftPromo {
  const base = promo.id.replace(/-copy(?:-\d+)?$/, '')
  return { ...structuredClone(promo), id: freeId(`${base}-copy`, taken) }
}

/**
 * The keys the promo form is made under, so its own state (a date still being typed, a rename under
 * way) belongs to one promo and is not shown against another after a delete or a move. A promo is
 * keyed by its id; an entry with no id, or with the id of an earlier entry (one being typed, or two
 * left so by the JSON tab), by its position. A promo whose id is being typed keeps the key it had, so
 * the field being typed in is not made again on each key. [ids] is each entry's id by position, null
 * for an entry that is not a promo.
 */
export class PromoFormKeys {
  private readonly keys = new Map<string, string>()
  private made = 0

  private slot = (id: string, index: number, ids: readonly (string | null)[]): string =>
    id === '' || ids.indexOf(id) < index ? `#${index}` : `id:${id}`

  /** The key of the form for the promo [id] at [index]: one made for it the first time it is asked for. */
  keyOf(id: string, index: number, ids: readonly (string | null)[]): string {
    const slot = this.slot(id, index, ids)
    const known = this.keys.get(slot)
    if (known !== undefined) return known
    const key = `promo-form-${++this.made}`
    this.keys.set(slot, key)
    return key
  }

  /** The promo at [index] was given the id [to] in place of [from]: its form keeps its key. */
  renamed(from: string, to: string, index: number, ids: readonly (string | null)[]): void {
    if (from === to) return
    const key = this.keyOf(from, index, ids)
    const after = ids.map((each, at) => (at === index ? to : each))
    this.keys.delete(this.slot(from, index, ids))
    this.keys.set(this.slot(to, index, after), key)
  }
}

/** [list] with the item at [from] moved to [to]. */
export function moveItem<T>(list: T[], from: number, to: number): T[] {
  if (from === to || from < 0 || to < 0 || from >= list.length || to >= list.length) return list
  const moved = [...list]
  const [item] = moved.splice(from, 1)
  moved.splice(to, 0, item as T)
  return moved
}

/**
 * The editor's own rule on ids, beside the publish check's (an id, used once): a promo not yet
 * published takes a slug. One already published keeps whatever id it has, since changing it shows it
 * again to everyone who put it away.
 */
export function idProblems(draft: JsonObject, published: DraftPromo[]): Problem[] {
  return rawPromos(draft).flatMap((item, index) => {
    const promo = asPromo(item)
    return promo === null || promo.id === '' || isPublished(promo.id, published) || PromoIdPattern.test(promo.id)
      ? []
      : [
          {
            path: `store.promos.${index}.id`,
            message: 'Use lower-case letters and digits, with single hyphens between words.',
          },
        ]
  })
}

/** Whether [id] is the id of a promo of the published document, whose id then stays as it is. */
export const isPublished = (id: string, published: DraftPromo[]): boolean => published.some((promo) => promo.id === id)

/** Where a promo stands, as a chip on the rail. */
export type PromoStatus = 'live' | 'scheduled' | 'ended' | 'off-catalog' | 'nowhere'

export const PromoStatusLabel: Record<PromoStatus, string> = {
  live: 'Live',
  scheduled: 'Scheduled',
  ended: 'Ended',
  'off-catalog': 'Off the catalog',
  nowhere: 'On no placement',
}

/**
 * Where [promo] stands at [now]: off the catalog when its target is not one this release knows, on no
 * placement when it names none, ended after its `to`, scheduled before its `from`, else live. Live
 * says only that its dates hold: whether a placement shows it is the preview's to say.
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
