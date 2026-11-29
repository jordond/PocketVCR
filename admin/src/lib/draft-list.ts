import { ConditionIdPattern } from '@pocketvcr/shared'
import { isObject, type JsonObject } from './json'

/**
 * A slug: lower-case letters and digits in words joined by single hyphens, as `horror-launch`. Promo
 * ids and condition ids follow the same rule, which the shared package holds for conditions.
 */
export const SlugPattern = ConditionIdPattern

export const SlugMessage = 'Use lower-case letters and digits, with single hyphens between words.'

/**
 * The first of `base`, `base-2`, `base-3`… that none of `taken` is.
 */
export function freeId(base: string, taken: readonly string[]): string {
  if (!taken.includes(base)) return base
  for (let n = 2; ; n++) if (!taken.includes(`${base}-${n}`)) return `${base}-${n}`
}

/**
 * The id of a copy of the entry `id`, free among `taken`: `id-copy`, then `id-copy-2` and on. A copy
 * of a copy is named from the original, so it reads `id-copy-2`, not `id-copy-copy`.
 */
export const copyId = (id: string, taken: readonly string[]): string =>
  freeId(`${id.replace(/-copy(?:-\d+)?$/, '')}-copy`, taken)

/**
 * `list` with the item at `from` moved to `to`. `list` itself when either is out of range.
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
 * One list of the draft document (the promos, the conditions, the experiments) as its screen reads
 * and writes it. An entry is kept as the JSON object it is, so a field the form does not know is
 * carried as it was, and an entry that is not one the form can read keeps its place in `raw`.
 */
export type EntityList<T> = {
  /**
   * The list as it is, every entry in its place: an index here is the one the publish check names.
   */
  raw: (document: JsonObject) => unknown[]
  is: (item: unknown) => item is T
  as: (item: unknown) => T | null
  id: (entry: T) => string
  /**
   * The entries the form can read, in their order. Their indexes are not the list's.
   */
  of: (document: JsonObject) => T[]
  /**
   * `document` with the list replaced by `list`, every other key as it was.
   */
  with: (document: JsonObject, list: unknown[]) => JsonObject
}

/**
 * The list read by `read` from a document and written back by `write`, whose entries are told by a
 * string `idField`.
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
