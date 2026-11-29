import type { Placement } from '@pocketvcr/shared'
import { isObject, type JsonObject } from './json'

/**
 * Returns the entry `document` has for `placement`, or undefined when it has none and the
 * app's default applies.
 */
export function placementEntry(document: JsonObject, placement: Placement): JsonObject | undefined {
  const store = document.store
  if (!isObject(store) || !isObject(store.placements)) return undefined
  const entry = store.placements[placement]
  return isObject(entry) ? entry : undefined
}

/**
 * Returns `document` with `placement`'s entry set to `entry`, or removed when `entry` is undefined,
 * which gives the placement back to the app's default. A publish sends a removed entry as `null`.
 */
export function withPlacement(document: JsonObject, placement: Placement, entry: JsonObject | undefined): JsonObject {
  const store = isObject(document.store) ? document.store : {}
  const placements = { ...(isObject(store.placements) ? store.placements : {}) }
  if (entry === undefined) delete placements[placement]
  else placements[placement] = entry
  return { ...document, store: { ...store, placements } }
}
