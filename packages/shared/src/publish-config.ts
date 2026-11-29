import { z } from 'zod'
import { isObject, nullAsAbsent } from './lenient'
import { PublishPromo } from './publish-promo'
import {
  checkTargeting,
  experimentKeysProblem,
  experimentWarnings,
  PublishConditions,
  PublishExperiments,
  PublishOverrides,
} from './publish-targeting'
import { PlacementStyles, Placements } from './remote-config'
import { issuePath, named, publishTarget as target, uniqueBy } from './strict'

/*
 * Checks a whole document before it is published. The served reader is lenient so that an older app
 * reads a newer document. This check is strict so that an operator learns of a mistake before any
 * app does. Run it on the merged document, never on the partial alone.
 *
 * - An unknown key is an error, at every level: a misspelt field would otherwise be dropped silently.
 * - A placement key, a promo's placement, tag and audience must be ones this release names
 *   (`Placements`, `PromoTags`, `Audiences`). A placement's style one its placement knows
 *   (`PlacementStyles`).
 * - Every promo target and featured target must pass `parseTarget` against the catalog.
 * - A promo names at least one placement.
 * - Promo ids are unique, and a promo's `from` is before its `to`, both instants that exist (`isInstant`).
 * - `conditions`, `overrides` and `experiments`, the stored-only sections, pass the checks of
 *   `publish-targeting.ts`, and every id, path and promo they name exists.
 * - `schema` is `PublishSchema`: this release writes no other.
 * - A null where the served reader has a default reads as that default, a null placement as no
 *   entry, and a null override as no override, so a merged `null` puts a field back to its default.
 *
 * A passing document is written in the stored shape with every default filled in, and
 * that is what is stored.
 */

export const PublishSchema = 1

const PublishPlacement = z.strictObject({
  enabled: nullAsAbsent(z.boolean().default(true)),
  style: nullAsAbsent(z.string().optional()),
})

/**
 * Refuses a `__proto__` key by name as an unknown placement. zod's record would drop it silently.
 */
const refusingProto = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value, ctx) => {
    if (isObject(value) && Object.hasOwn(value, '__proto__')) {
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
            // Reads own keys only: `constructor` or `toString` would otherwise read
            // through the prototype.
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
  promos: nullAsAbsent(z.array(PublishPromo).default([]).check(uniqueBy('id', 'promo'))),
  featured: nullAsAbsent(z.array(target).default([])),
})

/**
 * Reads a whole document strictly for publishing. Outputs the stored shape with defaults filled.
 */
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

export type PublishedRemoteConfig = z.output<typeof PublishRemoteConfig>

/**
 * Describes one problem the check found. `path` lists the keys and list indexes down to the field
 * (`['store', 'promos', 0, 'target']`), and `message` says what is wrong.
 */
export type PublishProblem = { path: (string | number)[]; message: string }

/**
 * Flags something that passed but deserves a look: two experiments that may share installs and
 * change the same thing. Reported with the result and never a reason to refuse.
 */
export type PublishWarning = PublishProblem

/**
 * Carries what the check needs from the history besides the document: the experiment keys of every
 * version published before, from D1 (`D1RemoteConfigHistoryRepo.experimentKeys`). Empty when
 * omitted, as in a check that cannot read the history. The api and `kit config` always pass it.
 */
export type PublishHistory = { experimentKeysEverPublished?: Iterable<string> }

export type PublishResult =
  | { ok: true; config: PublishedRemoteConfig; warnings: PublishWarning[] }
  | { ok: false; message: string; problems: PublishProblem[] }

/**
 * Checks `document`, the merged one, for publishing. Returns the document to store, or a message
 * that names every problem with its path, one per line, plus the same problems as a list so a form
 * can show each at its field.
 */
export function checkForPublish(document: unknown, history: PublishHistory = {}): PublishResult {
  const result = PublishRemoteConfig.safeParse(document)
  if (!result.success) {
    const problems = result.error.issues.map((issue) => ({ path: issuePath(issue), message: issue.message }))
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
