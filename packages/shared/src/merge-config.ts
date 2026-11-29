/*
 * Merges a publish into the stored document. The partial an operator sends is merged over the
 * latest stored document and never replaces it, so a tool that knows only some of the fields
 * cannot erase the rest.
 *
 * - A plain object merges key by key: a key the partial leaves out keeps its stored value.
 * - An array or a scalar replaces the stored value whole, so `"promos": []` clears the promos.
 * - `null` is a value like any other and replaces what is stored. The publish check then reads it as
 *   the field's default, so `null` puts a field back to its default and a placement back to the
 *   app's own (`"placements": { "shelf_flyer": null }`).
 *
 * The api's publish service and `kit config set` both call this, so the two write paths cannot drift.
 */

/**
 * Keys that are never copied. A document is JSON from outside, and these keys would reach
 * an object's prototype.
 */
export const PrototypeKeys: ReadonlySet<string> = new Set(['__proto__', 'constructor', 'prototype'])

const isPlainObject = (value: unknown): value is Record<string, unknown> => {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) return false
  const prototype = Object.getPrototypeOf(value) as unknown
  return prototype === Object.prototype || prototype === null
}

/**
 * Returns `partial` merged over `stored`. Changes neither.
 */
export function mergeConfig(stored: unknown, partial: unknown): unknown {
  if (!isPlainObject(stored) || !isPlainObject(partial)) return partial
  const merged: Record<string, unknown> = { ...stored }
  for (const key of Object.keys(partial)) {
    if (PrototypeKeys.has(key)) continue
    // Reads own keys only, so a key such as `toString` never reads the prototype's value.
    merged[key] = mergeConfig(Object.hasOwn(stored, key) ? stored[key] : undefined, partial[key])
  }
  return merged
}
