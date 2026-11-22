import { z } from 'zod'
import { notAnObjectKey } from './merge-config'
import { Audiences, InstantPattern, isInstant, Placements, PromoTags } from './remote-config'
import { parseTarget } from './store-target'

/**
 * The strict reading of one promo for publishing (docs/api.md, "Publishing"), and of the patch an
 * experiment's arm makes to one. `publish-config.ts` checks the promos of a document with it, and
 * `publish-targeting.ts` checks every promo an arm patches, as patched.
 */

export const named = (values: readonly string[]): string => values.join(', ')

/** A null reads as absent, so the field's default applies. */
export const nullAsAbsent = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value) => (value === null ? undefined : value), schema)

export const oneOf = <const T extends readonly [string, ...string[]]>(values: T, what: string) =>
  z.enum(values, { error: (issue) => `${String(issue.input)} is not ${what} this release names (${named(values)})` })

export const publishInstant = z
  .string()
  .regex(InstantPattern, 'an ISO-8601 instant, such as 2026-12-01T00:00:00Z')
  .refine(isInstant, {
    error: (issue) =>
      `${String(issue.input)} is not an instant that exists (a month, day, hour or second out of range, or a fraction of more than 9 digits)`,
  })

export const publishTarget = z.string().refine((text) => parseTarget(text) !== null, {
  error: (issue) => `${String(issue.input)} is not a store target this release knows`,
})

// Required, with no default (a default would let an empty list through before `.min` runs): a promo
// that names no placement shows nowhere, and one that leaves the field out is a no-op.
const placements = z
  .array(oneOf(Placements, 'a placement'), {
    error: (issue) => (issue.input == null ? 'a promo names the placements it shows on' : undefined),
  })
  .min(1, 'a promo names at least one placement')

/** The fields of a promo an arm may also change, as the publish check reads them. */
const patchable = {
  placements,
  tag: nullAsAbsent(oneOf(PromoTags, 'a tag').default('none')),
  audience: nullAsAbsent(oneOf(Audiences, 'an audience').default('anyone')),
  from: nullAsAbsent(publishInstant.optional()),
  to: nullAsAbsent(publishInstant.optional()),
  dismissible: nullAsAbsent(z.boolean().default(true)),
  keepAfterTap: nullAsAbsent(z.boolean().default(false)),
}

export const PublishPromo = z
  .strictObject({
    id: z.string().min(1, 'a promo needs an id').check(notAnObjectKey('a promo id')),
    target: publishTarget,
    ...patchable,
    /** Shown when any of these conditions matches; none, or an empty list, is everyone. Stored only. */
    conditionIds: nullAsAbsent(z.array(z.string()).optional()).transform((ids) =>
      ids === undefined || ids.length === 0 ? undefined : ids,
    ),
  })
  .check((ctx) => {
    const { from, to } = ctx.value
    if (from !== undefined && to !== undefined && Date.parse(from) >= Date.parse(to)) {
      ctx.issues.push({ code: 'custom', input: ctx.value, path: ['to'], message: `${to} is not after from (${from})` })
    }
  })
export type PublishPromo = z.output<typeof PublishPromo>

/**
 * What an arm changes on one promo: any of the [patchable] fields, none of them defaulted, so a field
 * the arm leaves out keeps the promo's. Not `id`, not `target`, not `conditionIds`: a different target
 * or audience of conditions is a different promo.
 */
export const PublishPromoPatch = z.preprocess(
  (value, ctx) => {
    if (typeof value !== 'object' || value === null || Array.isArray(value)) return value
    const rest: Record<string, unknown> = { ...value }
    for (const key of ['id', 'target', 'conditionIds']) {
      if (!Object.hasOwn(rest, key)) continue
      ctx.issues.push({
        code: 'custom',
        input: value,
        path: [key],
        message: `an arm cannot change a promo's ${key}: a different ${key === 'id' ? 'id' : key === 'target' ? 'target' : 'audience'} is a different promo, made beside it with conditionIds`,
      })
      delete rest[key]
    }
    return rest
  },
  z.strictObject({
    placements: placements.optional(),
    tag: oneOf(PromoTags, 'a tag').optional(),
    audience: oneOf(Audiences, 'an audience').optional(),
    from: publishInstant.optional(),
    to: publishInstant.optional(),
    dismissible: z.boolean().optional(),
    keepAfterTap: z.boolean().optional(),
  }),
)
export type PublishPromoPatch = z.output<typeof PublishPromoPatch>
