import { z } from 'zod'
import { PrototypeKeys } from './merge-config'
import { parseTarget } from './store-target'

/*
 * Building blocks for the publish check, shared by the promo, document and targeting checks.
 */

export const named = (values: readonly string[]): string => values.join(', ')

export const oneOf = <const T extends readonly [string, ...string[]]>(values: T, what: string) =>
  z.enum(values, { error: (issue) => `${String(issue.input)} is not ${what} this release names (${named(values)})` })

export const publishTarget = z.string().refine((text) => parseTarget(text) !== null, {
  error: (issue) => `${String(issue.input)} is not a store target this release knows`,
})

/**
 * Checks an id that becomes an object key in the document (a condition id, a promo id, an
 * experiment key, a variant). Refuses any of `PrototypeKeys`: the merge skips those, so an entry
 * under one could never be changed or removed again.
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

export const percentBound = z.number().int().min(0).max(100)

/**
 * Tracks the values of `field` down one list of `what`s, in order. Returns the message for a value
 * an earlier item already had, or null for a first occurrence.
 */
export function repeatedIn(field: string, what: string): (value: string) => string | null {
  const seen = new Set<string>()
  return (value) => {
    const repeated = seen.has(value)
    seen.add(value)
    return repeated ? `${value} is the ${field} of an earlier ${what}: ${field}s are unique` : null
  }
}

/**
 * Checks that no two items in a list of `what`s share a value of `field`. Reports each repeat
 * at `[index, field]`.
 */
export const uniqueBy =
  <K extends string>(field: K, what: string) =>
  (ctx: z.core.ParsePayload<readonly Record<K, string>[]>): void => {
    const repeated = repeatedIn(field, what)
    ctx.value.forEach((item, index) => {
      const message = repeated(item[field])
      if (message !== null) ctx.issues.push({ code: 'custom', input: item[field], path: [index, field], message })
    })
  }

/**
 * Formats a zod issue's path the way the check reports one: keys and list indexes, with a
 * symbol key as its text.
 */
export const issuePath = (issue: z.core.$ZodIssue): (string | number)[] =>
  issue.path.map((key) => (typeof key === 'symbol' ? String(key) : key))
