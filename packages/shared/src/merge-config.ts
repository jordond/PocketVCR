import type { z } from 'zod'

/**
 * How a publish lands on the stored document (docs/api.md, "Publishing"): the partial an operator
 * sends is merged over the latest stored document, never put in its place, so a tool that knows only
 * some of the fields cannot erase the rest.
 *
 * - A plain object merges key by key: a key the partial leaves out keeps its stored value.
 * - An array or a scalar replaces the stored value whole, so `"promos": []` clears the promos.
 * - `null` is a value like any other and replaces what is stored. The publish check then reads it as
 *   the field's default, so `null` puts a field back to its default and a placement back to the
 *   app's own (`"placements": { "shelf_flyer": null }`).
 *
 * The api's publish service and `kit config set` both call this, so the two write paths cannot drift.
 */

/** Keys never copied: a document is JSON from outside, and these would reach an object's prototype. */
export const PrototypeKeys: ReadonlySet<string> = new Set(['__proto__', 'constructor', 'prototype'])

/**
 * A check for an id that becomes a key of an object in the document (a condition id, a promo id, an
 * experiment key, a variant): not one of [PrototypeKeys], which the merge skips, so an entry under one
 * could never be changed or removed again.
 */
export const notAnObjectKey =
  (what: string) =>
  (ctx: z.core.ParsePayload<string>): void => {
    if (PrototypeKeys.has(ctx.value)) {
      ctx.issues.push({
        code: 'custom',
        input: ctx.value,
        message: `${ctx.value} cannot be ${what}: a publish cannot change an entry under that key`,
      })
    }
  }

const isPlainObject = (value: unknown): value is Record<string, unknown> => {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) return false
  const prototype = Object.getPrototypeOf(value) as unknown
  return prototype === Object.prototype || prototype === null
}

/** [partial] merged over [stored]. Neither is changed. */
export function mergeConfig(stored: unknown, partial: unknown): unknown {
  if (!isPlainObject(stored) || !isPlainObject(partial)) return partial
  const merged: Record<string, unknown> = { ...stored }
  for (const key of Object.keys(partial)) {
    if (PrototypeKeys.has(key)) continue
    // Own keys only, so a key such as `toString` never reads the prototype's.
    merged[key] = mergeConfig(Object.hasOwn(stored, key) ? stored[key] : undefined, partial[key])
  }
  return merged
}
