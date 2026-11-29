import { z } from 'zod'
import { ConditionCriteria, PublishCondition } from './conditions'
import { isObject, nullAsAbsent } from './lenient'
import { type PublishPromo, PublishPromo as PromoCheck, PublishPromoPatch } from './publish-promo'
import { PlacementStyles } from './remote-config'
import { overrideLeaf } from './resolve-config'
import { issuePath, named, notAnObjectKey, percentBound, repeatedIn, uniqueBy } from './strict'

/*
 * Checks the stored-only sections for publishing: `conditions`, `overrides` and `experiments`, and
 * how they refer to each other and to the promos. `publish-config.ts` reads each section with the
 * schemas here, then runs `checkTargeting` over the whole document.
 */

/**
 * Matches an experiment's key or an arm's variant: lower-case words joined by `_` or `-`, such
 * as `flyer_after_tap`.
 */
export const ExperimentKeyPattern = /^[a-z0-9]+(?:[_-][a-z0-9]+)*$/

/*
 * Applies RevenueCat's limits on custom subscriber attributes, from its documentation
 * (https://www.revenuecat.com/docs/customers/customer-attributes). A key has at most 40 characters,
 * starts with a letter and holds letters, digits, `-` and `_`. A value has at most 500 characters.
 * A customer has at most 50 custom attributes. The app reports an arm as `exp_<key>` = variant and
 * never clears one, so a customer's attributes are a lifetime budget: one for every distinct
 * experiment key the customer was ever in, never freed. RevenueCat silently refuses a key past the
 * 50. So there are two caps. `ExperimentsMax` limits one document, which keeps a single publish
 * small. `ExperimentKeysEverMax` limits the distinct keys ever published, which keeps every
 * customer inside the 50. Reuse a retired key only for the same test: its attribute is still set on
 * the customers who were in it.
 */

/**
 * Maximum key length: `exp_` plus 36 characters is RevenueCat's 40.
 */
export const ExperimentKeyMax = 36

/**
 * Maximum variant length, well inside RevenueCat's 500 for a value.
 */
export const VariantMax = 40

export const ExperimentsMax = 20

/**
 * Maximum distinct experiment keys ever published, across the whole history. Each key can
 * become a permanent attribute on a customer, and this leaves room under RevenueCat's 50
 * for other attributes.
 */
export const ExperimentKeysEverMax = 40

/**
 * Returns the problem, if any, with `keys` (the document's experiment keys, in order) given `ever`,
 * the keys of every version published before. The distinct total must not exceed
 * `ExperimentKeysEverMax`. Reusing a key in `ever` costs nothing.
 */
export function experimentKeysProblem(
  keys: readonly string[],
  ever: Iterable<string>,
): { path: Path; message: string } | null {
  const seen = new Set(ever)
  const before = seen.size
  for (const [index, key] of keys.entries()) {
    if (seen.has(key)) continue
    seen.add(key)
    if (seen.size > ExperimentKeysEverMax) {
      return {
        path: ['experiments', index, 'key'],
        message: `${key} would be experiment key ${seen.size} ever published, past the cap of ${ExperimentKeysEverMax} (${before} so far): each key can stay on a customer as a RevenueCat attribute for good, so reuse a retired key only for the same test, or drop a new one`,
      }
    }
  }
  return null
}

const slug = (what: string, max: number) =>
  z
    .string()
    .regex(ExperimentKeyPattern, `${what} is lower-case words joined by _ or -, as flyer_after_tap`)
    .max(max, `${what} is at most ${max} characters`)
    .check(notAnObjectKey(what))

export const PublishConditions = nullAsAbsent(z.array(PublishCondition).default([]).check(uniqueBy('id', 'condition')))

/**
 * Maps dot path to condition id to value. A null for a path or for one of its conditions means no
 * entry, so the dashboard removes an override by sending `null` over the merge. A path left with no
 * condition is dropped.
 */
export const PublishOverrides = nullAsAbsent(
  z
    .record(z.string(), z.record(z.string(), z.unknown()).nullable())
    .default({})
    .transform((overrides) => {
      const kept: Record<string, Record<string, unknown>> = {}
      for (const [path, byCondition] of Object.entries(overrides)) {
        if (byCondition === null) continue
        const entries = Object.entries(byCondition).filter(([, value]) => value !== null && value !== undefined)
        if (entries.length > 0) kept[path] = Object.fromEntries(entries)
      }
      return kept
    }),
)

const PublishArm = z.strictObject({
  variant: slug('a variant', VariantMax),
  /**
   * Half-open: buckets `min` to `max - 1`.
   */
  percent: z.strictObject({ min: percentBound, max: percentBound }).check((ctx) => {
    if (ctx.value.min >= ctx.value.max) {
      ctx.issues.push({
        code: 'custom',
        input: ctx.value,
        path: ['max'],
        message: `percent.max (${ctx.value.max}) is not above percent.min (${ctx.value.min}): an arm holds at least one bucket`,
      })
    }
  }),
  overrides: z.record(z.string(), z.unknown()).optional(),
  promos: z.record(z.string(), PublishPromoPatch).optional(),
})

/**
 * Refuses the served shape of an assignment in the stored list, and says what the stored shape is.
 */
const refusingAssignments = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value, ctx) => {
    if (isObject(value) && 'variant' in value && !('arms' in value)) {
      ctx.issues.push({
        code: 'custom',
        input: value,
        message:
          'this is an assignment, { key, variant }, which the server writes for each install. A stored experiment is { key, conditionIds?, enabled?, arms: [{ variant, percent: { min, max }, overrides?, promos? }] }',
      })
      return undefined
    }
    return value
  }, schema)

const PublishExperiment = refusingAssignments(
  z
    .strictObject({
      key: slug('an experiment key', ExperimentKeyMax),
      enabled: z.boolean().optional(),
      /**
       * Audience: an install is in the experiment only when one of these conditions matches. None,
       * or an empty list, means everyone.
       */
      conditionIds: z
        .array(z.string())
        .optional()
        .transform((ids) => (ids === undefined || ids.length === 0 ? undefined : ids)),
      arms: z.array(PublishArm).min(1, 'an experiment has at least one arm'),
    })
    .check((ctx) => {
      const repeated = repeatedIn('variant', 'arm')
      ctx.value.arms.forEach((arm, index) => {
        const message = repeated(arm.variant)
        if (message !== null) {
          ctx.issues.push({ code: 'custom', input: arm.variant, path: ['arms', index, 'variant'], message })
        }
        const before = ctx.value.arms[index - 1]
        if (before !== undefined && arm.percent.min < before.percent.max) {
          ctx.issues.push({
            code: 'custom',
            input: arm.percent,
            path: ['arms', index, 'percent', 'min'],
            message: `percent.min (${arm.percent.min}) is below the arm before's max (${before.percent.max}): arms ascend and do not overlap`,
          })
        }
      })
    }),
)

export const PublishExperiments = nullAsAbsent(
  z
    .array(PublishExperiment)
    .max(
      ExperimentsMax,
      `a document holds at most ${ExperimentsMax} experiments: each is an attribute on a customer for good`,
    )
    .default([])
    .check(uniqueBy('key', 'experiment')),
)

type Conditions = z.output<typeof PublishConditions>
type Overrides = z.output<typeof PublishOverrides>
type Experiments = z.output<typeof PublishExperiments>

export type Targeted = {
  store: { promos: PublishPromo[] }
  conditions: Conditions
  overrides: Overrides
  experiments: Experiments
}

type Path = (string | number)[]

/**
 * Returns what is wrong with `value` at the leaf `path`, or null when an override may set it there.
 */
export function leafProblem(path: string, value: unknown): string | null {
  const leaf = overrideLeaf(path)
  if (leaf === null) {
    return `${path} is not a leaf an override can set: store.placements.<placement>.enabled or .style, for a placement this release names`
  }
  if (leaf.field === 'enabled') return typeof value === 'boolean' ? null : `${path} takes true or false`
  const styles = PlacementStyles[leaf.placement]
  if (typeof value === 'string' && styles.includes(value)) return null
  return styles.length === 0
    ? `${leaf.placement} has no styles, so ${JSON.stringify(value)} is not one`
    : `${JSON.stringify(value)} is not a style of ${leaf.placement} (${named(styles)})`
}

/**
 * Checks how the parts of `document` refer to each other. Every condition id named must exist.
 * Every override path must be a leaf, with a value the leaf accepts. Every promo an arm patches
 * must exist and pass the promo check as patched. Calls `problem` for each failure with its
 * path in the document.
 */
export function checkTargeting(document: Targeted, problem: (path: Path, message: string) => void): void {
  const conditions = new Set(document.conditions.map(({ id }) => id))
  const known = (ids: readonly string[] | undefined, at: Path) =>
    (ids ?? []).forEach((id, index) => {
      if (!conditions.has(id)) problem([...at, index], `${id} is not the id of a condition in conditions`)
    })

  document.store.promos.forEach((promo, index) => known(promo.conditionIds, ['store', 'promos', index, 'conditionIds']))

  for (const [path, byCondition] of Object.entries(document.overrides)) {
    for (const [id, value] of Object.entries(byCondition)) {
      if (!conditions.has(id)) problem(['overrides', path, id], `${id} is not the id of a condition in conditions`)
      const wrong = leafProblem(path, value)
      if (wrong !== null) problem(['overrides', path, id], wrong)
    }
  }

  const promos = new Map(document.store.promos.map((promo) => [promo.id, promo]))
  document.experiments.forEach((experiment, index) => {
    const at: Path = ['experiments', index]
    known(experiment.conditionIds, [...at, 'conditionIds'])
    experiment.arms.forEach((arm, armIndex) => {
      const armAt: Path = [...at, 'arms', armIndex]
      for (const [path, value] of Object.entries(arm.overrides ?? {})) {
        const wrong = leafProblem(path, value)
        if (wrong !== null) problem([...armAt, 'overrides', path], wrong)
      }
      for (const [id, patch] of Object.entries(arm.promos ?? {})) {
        const promo = promos.get(id)
        if (promo === undefined) {
          problem([...armAt, 'promos', id], `${id} is not the id of a promo in store.promos`)
          continue
        }
        promoProblems({ ...promo, ...patch }, [...armAt, 'promos', id], 'as this arm patches it', problem)
      }
    })
  })

  // An install in two experiments gets both arms' patches, the later's over the earlier's, so each
  // pair of arms that patch one promo must leave it a promo that passes too.
  for (const { earlier, later, index } of meetingPairs(document)) {
    later.arms.forEach((laterArm, armIndex) => {
      for (const [id, patch] of Object.entries(laterArm.promos ?? {})) {
        const promo = promos.get(id)
        if (promo === undefined) continue
        for (const earlierArm of earlier.arms) {
          const before = earlierArm.promos?.[id]
          if (before === undefined) continue
          promoProblems(
            { ...promo, ...before, ...patch },
            ['experiments', index, 'arms', armIndex, 'promos', id],
            `${earlier.key} and ${later.key} patch the same promo and their audiences are not known to be separate; with ${earlier.key}'s arm ${earlierArm.variant} and this arm together`,
            problem,
          )
        }
      }
    })
  }
}

function promoProblems(promo: unknown, at: Path, why: string, problem: (path: Path, message: string) => void) {
  const result = PromoCheck.safeParse(promo)
  if (result.success) return
  for (const issue of result.error.issues) {
    problem([...at, ...issuePath(issue)], `${why}: ${issue.message}`)
  }
}

/**
 * Returns what an experiment changes: leaf paths, and `<promo id>.<field>` for a promo field.
 */
function touches(experiment: Experiments[number]): Set<string> {
  const touched = new Set<string>()
  for (const arm of experiment.arms) {
    for (const path of Object.keys(arm.overrides ?? {})) touched.add(path)
    for (const [id, patch] of Object.entries(arm.promos ?? {})) {
      for (const field of Object.keys(patch)) touched.add(`store.promos[${id}].${field}`)
    }
  }
  return touched
}

/**
 * Checks whether two conditions can never match the same request: they require a
 * different membership, or platforms with none in common. Anything else may overlap, as
 * far as a check can tell.
 */
function disjoint(a: z.output<typeof ConditionCriteria>, b: z.output<typeof ConditionCriteria>): boolean {
  if (a.member !== undefined && b.member !== undefined && a.member !== b.member) return true
  if (a.platforms !== undefined && b.platforms !== undefined) {
    return !a.platforms.some((platform) => b.platforms?.includes(platform))
  }
  return false
}

/**
 * Checks whether two audiences may share an install. An audience is a list of condition ids, and
 * none means everyone. They share an install unless every pair of their conditions is `disjoint`.
 */
function audiencesMeet(document: Targeted) {
  const criteria = new Map(document.conditions.map((condition) => [condition.id, condition.criteria]))
  const audience = (ids: readonly string[] | undefined) =>
    (ids ?? []).flatMap((id) => {
      const found = criteria.get(id)
      return found === undefined ? [] : [found]
    })
  return (a: readonly string[] | undefined, b: readonly string[] | undefined): boolean => {
    const left = audience(a)
    const right = audience(b)
    if (left.length === 0 || right.length === 0) return true
    return left.some((one) => right.some((other) => !disjoint(one, other)))
  }
}

/**
 * Yields each pair of enabled experiments in `document` whose audiences may share an
 * install (`audiencesMeet`): the later one, with its index in the list, paired with each
 * earlier one in list order.
 */
function* meetingPairs(
  document: Targeted,
): Generator<{ earlier: Experiments[number]; later: Experiments[number]; index: number }> {
  const meet = audiencesMeet(document)
  const enabled = document.experiments
    .map((experiment, index) => ({ experiment, index }))
    .filter(({ experiment }) => experiment.enabled !== false)
  for (const [at, { experiment: later, index }] of enabled.entries()) {
    for (const { experiment: earlier } of enabled.slice(0, at)) {
      if (meet(earlier.conditionIds, later.conditionIds)) yield { earlier, later, index }
    }
  }
}

/**
 * Returns the warnings for a document that passed. They are reported, not refused, because the
 * operator may intend them:
 * - two enabled experiments that may share installs and change the same leaf or promo field: the
 *   later in the list wins for an install in both
 * - an enabled experiment's arm that sets a leaf a condition override sets too: arms apply after the
 *   overrides, so the arm wins, and an override meant as an off switch is undone for its installs.
 */
export function experimentWarnings(document: Targeted): { path: Path; message: string }[] {
  const warnings: { path: Path; message: string }[] = []
  document.experiments.forEach((experiment, index) => {
    if (experiment.enabled === false) return
    experiment.arms.forEach((arm, armIndex) => {
      for (const path of Object.keys(arm.overrides ?? {})) {
        const byCondition = document.overrides[path]
        if (byCondition === undefined) continue
        warnings.push({
          path: ['experiments', index, 'arms', armIndex, 'overrides', path],
          message: `${experiment.key}'s arm ${arm.variant} sets ${path}, which the override for ${Object.keys(byCondition).join(', ')} sets too: the arm applies after the override and wins`,
        })
      }
    })
  })
  for (const { earlier, later, index } of meetingPairs(document)) {
    const changes = touches(later)
    const shared = [...touches(earlier)].filter((path) => changes.has(path))
    if (shared.length === 0) continue
    warnings.push({
      path: ['experiments', index],
      message: `${later.key} and ${earlier.key} may share installs and both change ${shared.join(', ')}: for an install in both, ${later.key}, the later in the list, wins`,
    })
  }
  return warnings
}
