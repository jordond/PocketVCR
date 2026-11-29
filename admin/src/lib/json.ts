export type JsonObject = Record<string, unknown>

/**
 * Whether `value` is a plain object: not null, not a list.
 */
export const isObject = (value: unknown): value is JsonObject =>
  typeof value === 'object' && value !== null && !Array.isArray(value)

/**
 * Whether `a` and `b` are the same JSON value. A key whose value is undefined equals an absent key,
 * since neither is written when the document is sent.
 */
export function sameJson(a: unknown, b: unknown): boolean {
  if (a === b) return true
  if (Array.isArray(a) && Array.isArray(b)) {
    return a.length === b.length && a.every((item, index) => sameJson(item, b[index]))
  }
  if (isObject(a) && isObject(b)) {
    const keys = new Set([...Object.keys(a), ...Object.keys(b)])
    for (const key of keys) if (!sameJson(a[key], b[key])) return false
    return true
  }
  return false
}

/**
 * Returns the keys of `a` in order, then those only `b` has, so a diff lists a
 * document in reading order.
 */
export const unionKeys = (a: JsonObject | undefined, b: JsonObject | undefined): string[] => [
  ...new Set([...Object.keys(a ?? {}), ...Object.keys(b ?? {})]),
]

/**
 * Returns `value` as JSON would carry it. Drops keys whose value is undefined, at every level.
 */
export function withoutUndefined<T>(value: T): T {
  if (Array.isArray(value)) return value.map(withoutUndefined) as T
  if (isObject(value)) {
    return Object.fromEntries(
      Object.entries(value)
        .filter(([, each]) => each !== undefined)
        .map(([key, each]) => [key, withoutUndefined(each)]),
    ) as T
  }
  return value
}

/**
 * Formats `value` as one line of text for a diff or a list. A string is shown as it is,
 * anything else as JSON.
 */
export function showJson(value: unknown): string {
  if (value === undefined) return 'Not set'
  if (typeof value === 'string') return value
  return JSON.stringify(value)
}
