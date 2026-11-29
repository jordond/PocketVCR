import { z } from 'zod'
import { PrototypeKeys } from './merge-config'
import { parseTarget } from './store-target'

/*
 * The building blocks of the publish check (docs/api.md, "Publishing"), shared by the promo, the
 * document and the targeting checks.
 */

export const named = (values: readonly string[]): string => values.join(', ')

export const oneOf = <const T extends readonly [string, ...string[]]>(values: T, what: string) =>
  z.enum(values, { error: (issue) => `${String(issue.input)} is not ${what} this release names (${named(values)})` })

export const publishTarget = z.string().refine((text) => parseTarget(text) !== null, {
  error: (issue) => `${String(issue.input)} is not a store target this release knows`,
})

/**
 * A check for an id that becomes a key of an object in the document (a condition id, a promo id, an
 * experiment key, a variant): not one of `PrototypeKeys`, which the merge skips, so an entry under one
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

export const percentBound = z.number().int().min(0).max(100)

/**
 * A tracker of the values of `field` down one list of `what`s, in order: the message for a value an
 * earlier item already had, or null for one met the first time.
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
 * A check of a list of `what`s that no two share a value of `field`, each repeat reported at
 * `[index, field]`.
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
 * A zod issue's path as the check reports one: keys and list indexes, a symbol key as its text.
 */
export const issuePath = (issue: z.core.$ZodIssue): (string | number)[] =>
  issue.path.map((key) => (typeof key === 'symbol' ? String(key) : key))
