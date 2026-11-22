import { z } from 'zod'
import { Audiences, InstantPattern, isInstant, Placements, PromoTags, ShelfButtonStyles } from './remote-config'
import type { StoredRemoteConfig } from './stored-config'
import { parseTarget } from './store-target'

/**
 * The check a whole document passes before it is published (docs/api.md, "Publishing"). The served
 * reader is lenient so that an older app reads a newer document; this is strict so that an operator
 * learns of a mistake before any app does. Run on the merged document, never on the partial alone.
 *
 * - An unknown key is an error, at every level: a misspelt field would otherwise be dropped silently.
 * - A placement key, a promo's placement, tag and audience must be ones this release names
 *   ([Placements], [PromoTags], [Audiences]); a placement's style one its placement knows
 *   ([PlacementStyles]).
 * - Every promo target and featured target must pass [parseTarget] against the catalog.
 * - A promo names at least one placement.
 * - Promo ids are unique, and a promo's `from` is before its `to`, both instants that exist ([isInstant]).
 * - `experiments` is empty or absent until milestone 6.
 * - `schema` is [PublishSchema]: this release writes no other.
 * - A null where the served reader has a default reads as that default, and a null placement as no
 *   entry, so a merged `null` puts a field back to its default.
 *
 * What passes is written in the served shape with every default filled in, which is what is stored.
 */

/** The `schema` this release publishes. */
export const PublishSchema = 1

/** The styles each placement knows. A style on any other placement is an error at publish. */
export const PlacementStyles: Record<(typeof Placements)[number], readonly string[]> = {
  shelf_button: ShelfButtonStyles,
  shelf_flyer: [],
  copy_ready: [],
  store_top: [],
}

const named = (values: readonly string[]): string => values.join(', ')

/** A null reads as absent, so the field's default applies. */
const nullAsAbsent = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value) => (value === null ? undefined : value), schema)

const oneOf = <const T extends readonly [string, ...string[]]>(values: T, what: string) =>
  z.enum(values, { error: (issue) => `${String(issue.input)} is not ${what} this release names (${named(values)})` })

const instant = z
  .string()
  .regex(InstantPattern, 'an ISO-8601 instant, such as 2026-12-01T00:00:00Z')
  .refine(isInstant, {
    error: (issue) =>
      `${String(issue.input)} is not an instant that exists (a month, day, hour or second out of range, or a fraction of more than 9 digits)`,
  })

const target = z.string().refine((text) => parseTarget(text) !== null, {
  error: (issue) => `${String(issue.input)} is not a store target this release knows`,
})

const PublishPlacement = z.strictObject({
  enabled: nullAsAbsent(z.boolean().default(true)),
  style: nullAsAbsent(z.string().optional()),
})

const PublishPromo = z
  .strictObject({
    id: z.string().min(1, 'a promo needs an id'),
    target,
    // Required, with no default (a default would let an empty list through before `.min` runs): a
    // promo that names no placement shows nowhere, and one that leaves the field out is a no-op.
    placements: z
      .array(oneOf(Placements, 'a placement'), {
        error: (issue) => (issue.input == null ? 'a promo names the placements it shows on' : undefined),
      })
      .min(1, 'a promo names at least one placement'),
    tag: nullAsAbsent(oneOf(PromoTags, 'a tag').default('none')),
    audience: nullAsAbsent(oneOf(Audiences, 'an audience').default('anyone')),
    from: nullAsAbsent(instant.optional()),
    to: nullAsAbsent(instant.optional()),
    dismissible: nullAsAbsent(z.boolean().default(true)),
    keepAfterTap: nullAsAbsent(z.boolean().default(false)),
  })
  .check((ctx) => {
    const { from, to } = ctx.value
    if (from !== undefined && to !== undefined && Date.parse(from) >= Date.parse(to)) {
      ctx.issues.push({ code: 'custom', input: ctx.value, path: ['to'], message: `${to} is not after from (${from})` })
    }
  })

/** zod's record drops a `__proto__` key without a word; this names it as the unknown placement it is. */
const refusingProto = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value, ctx) => {
    if (typeof value === 'object' && value !== null && Object.hasOwn(value, '__proto__')) {
      ctx.issues.push({
        code: 'custom',
        input: value,
        path: ['__proto__'],
        message: `__proto__ is not a placement this release names (${named(Placements)})`,
      })
    }
    return value
  }, schema)

const PublishStore = z.strictObject({
  placements: nullAsAbsent(
    refusingProto(
      z
        .record(z.string(), PublishPlacement.nullable())
        .default({})
        .check((ctx) => {
          for (const [key, placement] of Object.entries(ctx.value)) {
            // Own keys only: `constructor` or `toString` would otherwise read through the prototype.
            const styles = Object.hasOwn(PlacementStyles, key)
              ? (PlacementStyles as Record<string, readonly string[]>)[key]
              : undefined
            if (styles === undefined) {
              ctx.issues.push({
                code: 'custom',
                input: key,
                path: [key],
                message: `${key} is not a placement this release names (${named(Placements)})`,
              })
            } else if (placement?.style !== undefined && !styles.includes(placement.style)) {
              ctx.issues.push({
                code: 'custom',
                input: placement.style,
                path: [key, 'style'],
                message:
                  styles.length === 0
                    ? `${key} has no styles, so ${placement.style} is not one`
                    : `${placement.style} is not a style of ${key} (${named(styles)})`,
              })
            }
          }
        })
        // A null placement is no entry: the app keeps its own default for it.
        .transform((placements) =>
          Object.fromEntries(
            Object.entries(placements).filter(
              (entry): entry is [string, z.output<typeof PublishPlacement>] => entry[1] !== null,
            ),
          ),
        ),
    ),
  ),
  promos: nullAsAbsent(
    z
      .array(PublishPromo)
      .default([])
      .check((ctx) => {
        const seen = new Set<string>()
        ctx.value.forEach((promo, index) => {
          if (seen.has(promo.id)) {
            ctx.issues.push({
              code: 'custom',
              input: promo.id,
              path: [index, 'id'],
              message: `${promo.id} is the id of an earlier promo: ids are unique`,
            })
          }
          seen.add(promo.id)
        })
      }),
  ),
  featured: nullAsAbsent(z.array(target).default([])),
})

/** The strict reading of a whole document for publishing. Its output is the served shape, defaults filled. */
export const PublishRemoteConfig = z.strictObject({
  schema: nullAsAbsent(
    z.literal(PublishSchema, { error: `this release publishes schema ${PublishSchema} only` }).default(PublishSchema),
  ),
  store: nullAsAbsent(PublishStore.prefault({})),
  // None until milestone 6. The stored `experiments` will be the experiments themselves, under this
  // key, and the resolver will write the served assignments from them: a row with assignments written
  // by hand now would be misread then.
  experiments: nullAsAbsent(
    z
      .array(z.unknown())
      .max(0, 'experiments cannot be published yet: they arrive with experiments themselves (milestone 6)')
      .default([])
      .transform((): never[] => []),
  ),
})

/**
 * One problem the check found: where, as the keys and list indexes down to the field
 * (`['store', 'promos', 0, 'target']`), and what, in the words of the message.
 */
export type PublishProblem = { path: (string | number)[]; message: string }

export type PublishResult =
  | { ok: true; config: StoredRemoteConfig }
  | { ok: false; message: string; problems: PublishProblem[] }

/**
 * [document], the merged one, checked for publishing: the document to store, or a message that names
 * every problem with its path, one a line, and the same problems one by one for a form to show at
 * their fields.
 */
export function checkForPublish(document: unknown): PublishResult {
  const result = PublishRemoteConfig.safeParse(document)
  if (!result.success) {
    const problems = result.error.issues.map((issue) => ({
      path: issue.path.map((key) => (typeof key === 'symbol' ? String(key) : key)),
      message: issue.message,
    }))
    return { ok: false, message: z.prettifyError(result.error), problems }
  }
  return { ok: true, config: result.data }
}
