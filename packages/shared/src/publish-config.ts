import { z } from 'zod'
import { named, nullAsAbsent, PublishPromo, publishTarget as target } from './publish-promo'
import {
  checkTargeting,
  experimentKeysProblem,
  experimentWarnings,
  PublishConditions,
  PublishExperiments,
  PublishOverrides,
} from './publish-targeting'
import { PlacementStyles, Placements } from './remote-config'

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
 * - `conditions`, `overrides` and `experiments`, the stored-only sections, pass the checks of
 *   `publish-targeting.ts`, and every id, path and promo they name exists.
 * - `schema` is [PublishSchema]: this release writes no other.
 * - A null where the served reader has a default reads as that default, a null placement as no
 *   entry, and a null override as no override, so a merged `null` puts a field back to its default.
 *
 * What passes is written in the stored shape with every default filled in, which is what is stored.
 */

/** The `schema` this release publishes. */
export const PublishSchema = 1

export { PlacementStyles }

const PublishPlacement = z.strictObject({
  enabled: nullAsAbsent(z.boolean().default(true)),
  style: nullAsAbsent(z.string().optional()),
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

/** The strict reading of a whole document for publishing. Its output is the stored shape, defaults filled. */
export const PublishRemoteConfig = z
  .strictObject({
    schema: nullAsAbsent(
      z.literal(PublishSchema, { error: `this release publishes schema ${PublishSchema} only` }).default(PublishSchema),
    ),
    store: nullAsAbsent(PublishStore.prefault({})),
    conditions: PublishConditions,
    overrides: PublishOverrides,
    experiments: PublishExperiments,
  })
  .check((ctx) => {
    checkTargeting(ctx.value, (path, message) => ctx.issues.push({ code: 'custom', input: ctx.value, path, message }))
  })

/** What passes the check is stored as this: the stored shape, every default filled in. */
export type PublishedRemoteConfig = z.output<typeof PublishRemoteConfig>

/**
 * One problem the check found: where, as the keys and list indexes down to the field
 * (`['store', 'promos', 0, 'target']`), and what, in the words of the message.
 */
export type PublishProblem = { path: (string | number)[]; message: string }

/**
 * What passed and is still worth a look: two experiments that may share installs and change the same
 * thing. Said with the result and never a reason to refuse.
 */
export type PublishWarning = PublishProblem

/**
 * What the check needs of the history beside the document: the experiment keys of every version
 * published before, from D1 (`D1RemoteConfigHistoryRepo.experimentKeys`). Empty when not given, as on
 * a check that cannot read the history; the api and `kit config` always give it.
 */
export type PublishHistory = { experimentKeysEverPublished?: Iterable<string> }

export type PublishResult =
  | { ok: true; config: PublishedRemoteConfig; warnings: PublishWarning[] }
  | { ok: false; message: string; problems: PublishProblem[] }

/**
 * [document], the merged one, checked for publishing: the document to store, or a message that names
 * every problem with its path, one a line, and the same problems one by one for a form to show at
 * their fields.
 */
export function checkForPublish(document: unknown, history: PublishHistory = {}): PublishResult {
  const result = PublishRemoteConfig.safeParse(document)
  if (!result.success) {
    const problems = result.error.issues.map((issue) => ({
      path: issue.path.map((key) => (typeof key === 'symbol' ? String(key) : key)),
      message: issue.message,
    }))
    return { ok: false, message: z.prettifyError(result.error), problems }
  }
  const keys = experimentKeysProblem(
    result.data.experiments.map(({ key }) => key),
    history.experimentKeysEverPublished ?? [],
  )
  if (keys !== null) {
    return {
      ok: false,
      message: `✖ ${keys.message}\n  → at experiments[${String(keys.path[1])}].key`,
      problems: [keys],
    }
  }
  return { ok: true, config: result.data, warnings: experimentWarnings(result.data) }
}
