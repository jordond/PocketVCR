import { z } from 'zod'
import { publishInstant } from './instant'
import { isObject, nullAsAbsent } from './lenient'
import { Audiences, Placements, PromoTags } from './remote-config'
import type { PromoPatchField } from './resolve-config'
import { notAnObjectKey, oneOf, publishTarget } from './strict'

/*
 * Reads one promo strictly for publishing, and the patch an experiment's arm makes to one.
 * `publish-config.ts` checks a document's promos with it, and `publish-targeting.ts` checks every
 * promo an arm patches, as patched.
 */

// Required, with no default (a default would let an empty list through before `.min` runs): a promo
// that names no placement shows nowhere, and one that leaves the field out is a no-op.
const placements = z
  .array(oneOf(Placements, 'a placement'), {
    error: (issue) => (issue.input == null ? 'a promo names the placements it shows on' : undefined),
  })
  .min(1, 'a promo names at least one placement')

/**
 * Promo fields an arm may also change (`PromoPatchFields`), each as a patch reads it: no default,
 * no null. A patch is stored in this key order.
 */
const patchFields = {
  placements,
  tag: oneOf(PromoTags, 'a tag'),
  audience: oneOf(Audiences, 'an audience'),
  from: publishInstant,
  to: publishInstant,
  dismissible: z.boolean(),
  keepAfterTap: z.boolean(),
} satisfies Record<PromoPatchField, z.ZodType>

/**
 * Same fields as the promo check reads them, with defaults filled. Stored in this key order.
 */
const patchable = {
  placements: patchFields.placements,
  tag: nullAsAbsent(patchFields.tag.default('none')),
  audience: nullAsAbsent(patchFields.audience.default('anyone')),
  from: nullAsAbsent(patchFields.from.optional()),
  to: nullAsAbsent(patchFields.to.optional()),
  dismissible: nullAsAbsent(patchFields.dismissible.default(true)),
  keepAfterTap: nullAsAbsent(patchFields.keepAfterTap.default(false)),
} satisfies Record<PromoPatchField, z.ZodType>

export const PublishPromo = z
  .strictObject({
    id: z.string().min(1, 'a promo needs an id').check(notAnObjectKey('a promo id')),
    target: publishTarget,
    ...patchable,
    /**
     * Shows the promo when any of these conditions matches. None, or an empty list, means
     * everyone. Stored only.
     */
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
 * Describes what an arm changes on one promo: any of the `patchable` fields, none defaulted, so a
 * field the arm leaves out keeps the promo's value. An arm cannot change `id`, `target` or
 * `conditionIds`, because a different target or audience makes a different promo.
 */
export const PublishPromoPatch = z.preprocess((value, ctx) => {
  if (!isObject(value)) return value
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
}, z.strictObject(patchFields).partial())
export type PublishPromoPatch = z.output<typeof PublishPromoPatch>
