import { ConditionIdPattern } from '@pocketvcr/shared'
import { isObject, type JsonObject } from './json'

/**
 * Matches a slug: lower-case letters and digits in words joined by single hyphens, like
 * `horror-launch`. Promo ids and condition ids follow the same rule. The shared package
 * defines it for conditions.
 */
export const SlugPattern = ConditionIdPattern

export const SlugMessage = 'Use lower-case letters and digits, with single hyphens between words.'

/**
 * Returns the first of `base`, `base-2`, `base-3`... that is not in `taken`.
 */
export function freeId(base: string, taken: readonly string[]): string {
  if (!taken.includes(base)) return base
  for (let n = 2; ; n++) if (!taken.includes(`${base}-${n}`)) return `${base}-${n}`
}

/**
 * Returns the id for a copy of the entry `id`, free among `taken`: `id-copy`, then `id-copy-2` and
 * so on. A copy of a copy is named from the original, so it reads `id-copy-2`, not `id-copy-copy`.
 */
export const copyId = (id: string, taken: readonly string[]): string =>
  freeId(`${id.replace(/-copy(?:-\d+)?$/, '')}-copy`, taken)

/**
 * Returns `list` with the item at `from` moved to `to`, or `list` itself when
 * either is out of range.
 */
export function moveItem<T>(list: T[], from: number, to: number): T[] {
  if (from === to || from < 0 || to < 0 || from >= list.length || to >= list.length) return list
  const moved = [...list]
  const [item] = moved.splice(from, 1)
  moved.splice(to, 0, item as T)
  return moved
}

export type DraftEntry<K extends string> = JsonObject & Record<K, string>

/**
 * Reads and writes one list of the draft document (the promos, the conditions, the experiments) for
 * its screen. An entry is kept as its JSON object, so a field the form does not know is carried
 * unchanged, and an entry the form cannot read keeps its place in `raw`.
 */
export type EntityList<T> = {
  /**
   * Returns the list as it is, every entry in its place. An index here matches the one the
   * publish check names.
   */
  raw: (document: JsonObject) => unknown[]
  is: (item: unknown) => item is T
  as: (item: unknown) => T | null
  id: (entry: T) => string
  /**
   * Returns the entries the form can read, in order. Their indexes differ from the list's.
   */
  of: (document: JsonObject) => T[]
  /**
   * Returns `document` with the list replaced by `list` and every other key unchanged.
   */
  with: (document: JsonObject, list: unknown[]) => JsonObject
}

/**
 * Builds the list that `read` reads from a document and `write` writes back. A string `idField`
 * identifies its entries.
 */
export function entityList<K extends string>(options: {
  idField: K
  read: (document: JsonObject) => unknown
  write: (document: JsonObject, list: unknown[]) => JsonObject
}): EntityList<DraftEntry<K>> {
  const { idField, read, write } = options
  const is = (item: unknown): item is DraftEntry<K> => isObject(item) && typeof item[idField] === 'string'
  const raw = (document: JsonObject): unknown[] => {
    const list = read(document)
    return Array.isArray(list) ? list : []
  }
  return {
    raw,
    is,
    as: (item) => (is(item) ? item : null),
    id: (entry) => entry[idField],
    of: (document) => raw(document).filter(is),
    with: write,
  }
}
