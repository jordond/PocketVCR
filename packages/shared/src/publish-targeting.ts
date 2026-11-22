import { z } from 'zod'
import { ConditionCriteria, PublishCondition } from './conditions'
import { notAnObjectKey } from './merge-config'
import { named, nullAsAbsent, type PublishPromo, PublishPromo as PromoCheck, PublishPromoPatch } from './publish-promo'
import { PlacementStyles } from './remote-config'
import { overrideLeaf } from './resolve-config'

/**
 * The publish check of the stored-only sections (docs/api.md, "Publishing"): `conditions`,
 * `overrides` and `experiments`, and how they name each other and the promos. `publish-config.ts`
 * reads each section with the schemas here, then runs [checkTargeting] over the whole document.
 */

/** An experiment's key or an arm's variant: lower-case words joined by `_` or `-`, as `flyer_after_tap`. */
export const ExperimentKeyPattern = /^[a-z0-9]+(?:[_-][a-z0-9]+)*$/

/*
 * RevenueCat's limits on custom subscriber attributes, from its documentation
 * (https://www.revenuecat.com/docs/customers/customer-attributes): a key of at most 40 characters that
 * starts with a letter and holds letters, digits, `-` and `_`; a value of at most 500 characters; at
 * most 50 custom attributes a customer. The app reports an arm as `exp_<key>` = variant and never
 * clears one, so a customer's attributes are a lifetime budget: one for every distinct
 * experiment key it was ever in, never freed. A key over the 50 is refused by RevenueCat without a
 * word. So there are two caps: [ExperimentsMax] on one document, which keeps a single publish small,
 * and [ExperimentKeysEverMax] on the distinct keys ever published, which is what keeps every customer
 * inside the 50. A retired key is reused only for the same test: its attribute still sits on the
 * customers who were in it.
 */

/** The longest key: `exp_` and 36 characters is RevenueCat's 40. */
export const ExperimentKeyMax = 36

/** The longest variant, well inside RevenueCat's 500 for a value. */
export const VariantMax = 40

/** The most experiments one document holds. */
export const ExperimentsMax = 20

/**
 * The most distinct experiment keys ever published, across the whole history: each can become an
 * attribute on a customer for good, and this leaves room under RevenueCat's 50 for other attributes.
 */
export const ExperimentKeysEverMax = 40

/**
 * The problem, if any, of [keys] (the document's experiment keys, in order) over [ever], the keys of
 * every version published before: the distinct total may not pass [ExperimentKeysEverMax]. Reusing a
 * key in [ever] costs nothing.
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

const bound = z.number().int().min(0).max(100)

/** A condition, with ids unique across the list. */
export const PublishConditions = nullAsAbsent(
  z
    .array(PublishCondition)
    .default([])
    .check((ctx) => {
      const seen = new Set<string>()
      ctx.value.forEach((condition, index) => {
        if (seen.has(condition.id)) {
          ctx.issues.push({
            code: 'custom',
            input: condition.id,
            path: [index, 'id'],
            message: `${condition.id} is the id of an earlier condition: ids are unique`,
          })
        }
        seen.add(condition.id)
      })
    }),
)

/**
 * Dot path to condition id to value. A null for a path or for one of its conditions is no entry, so
 * the dashboard removes an override by sending `null` over the merge; a path left with no condition is
 * dropped.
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
  /** Half-open: buckets `min` to `max - 1`. */
  percent: z.strictObject({ min: bound, max: bound }).check((ctx) => {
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

/** The served shape of one assignment, refused in the stored list with what the stored shape is. */
const refusingAssignments = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value, ctx) => {
    if (typeof value === 'object' && value !== null && 'variant' in value && !('arms' in value)) {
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
      /** The audience: in the experiment only when one of them matches. None, or an empty list, is everyone. */
      conditionIds: z
        .array(z.string())
        .optional()
        .transform((ids) => (ids === undefined || ids.length === 0 ? undefined : ids)),
      arms: z.array(PublishArm).min(1, 'an experiment has at least one arm'),
    })
    .check((ctx) => {
      const variants = new Set<string>()
      ctx.value.arms.forEach((arm, index) => {
        if (variants.has(arm.variant)) {
          ctx.issues.push({
            code: 'custom',
            input: arm.variant,
            path: ['arms', index, 'variant'],
            message: `${arm.variant} is the variant of an earlier arm: variants are unique`,
          })
        }
        variants.add(arm.variant)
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

/** The experiments, with keys unique across the list. */
export const PublishExperiments = nullAsAbsent(
  z
    .array(PublishExperiment)
    .max(
      ExperimentsMax,
      `a document holds at most ${ExperimentsMax} experiments: each is an attribute on a customer for good`,
    )
    .default([])
    .check((ctx) => {
      const seen = new Set<string>()
      ctx.value.forEach((experiment, index) => {
        if (seen.has(experiment.key)) {
          ctx.issues.push({
            code: 'custom',
            input: experiment.key,
            path: [index, 'key'],
            message: `${experiment.key} is the key of an earlier experiment: keys are unique`,
          })
        }
        seen.add(experiment.key)
      })
    }),
)

type Conditions = z.output<typeof PublishConditions>
type Overrides = z.output<typeof PublishOverrides>
type Experiments = z.output<typeof PublishExperiments>

/** The parts of a read document [checkTargeting] looks at. */
export type Targeted = {
  store: { promos: PublishPromo[] }
  conditions: Conditions
  overrides: Overrides
  experiments: Experiments
}

type Path = (string | number)[]

/** What is wrong with [value] at the leaf [path], or null when an override may set it there. */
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
 * The problems of how [document]'s parts name each other: every condition id named exists, every
 * override path is a leaf and its value one the leaf takes, every promo an arm patches exists and
 * passes the promo check as patched. Each is passed to [problem] with its path from the document.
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
  const meet = audiencesMeet(document)
  const enabled = document.experiments
    .map((experiment, index) => ({ experiment, index }))
    .filter(({ experiment }) => experiment.enabled !== false)
  enabled.forEach(({ experiment: later, index }, at) => {
    for (const { experiment: earlier } of enabled.slice(0, at)) {
      if (!meet(earlier.conditionIds, later.conditionIds)) continue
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
  })
}

/** The promo check's problems of [promo], each passed to [problem] under [at], its message after [why]. */
function promoProblems(promo: unknown, at: Path, why: string, problem: (path: Path, message: string) => void) {
  const result = PromoCheck.safeParse(promo)
  if (result.success) return
  for (const issue of result.error.issues) {
    problem(
      [...at, ...issue.path.map((key) => (typeof key === 'symbol' ? String(key) : key))],
      `${why}: ${issue.message}`,
    )
  }
}

/** What each experiment changes: leaf paths, and `<promo id>.<field>` for a promo field. */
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
 * Whether two conditions can never match one request: they ask for a different membership, or for
 * platforms that have none in common. Anything else may overlap, as far as a check can tell.
 */
function disjoint(a: z.output<typeof ConditionCriteria>, b: z.output<typeof ConditionCriteria>): boolean {
  if (a.member !== undefined && b.member !== undefined && a.member !== b.member) return true
  if (a.platforms !== undefined && b.platforms !== undefined) {
    return !a.platforms.some((platform) => b.platforms?.includes(platform))
  }
  return false
}

/**
 * Whether two audiences, lists of condition ids (none is everyone), may share an install: unless every
 * pair of their conditions is [disjoint].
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
 * The warnings of a document that passed, said and not refused, since the operator may mean them:
 * - two enabled experiments that may share installs and change the same leaf or promo field: the
 *   later in the list wins for an install in both;
 * - an enabled experiment's arm that sets a leaf a condition override sets too: arms apply after the
 *   overrides, so the arm wins, and an override meant as an off switch is undone for its installs.
 */
export function experimentWarnings(document: Targeted): { path: Path; message: string }[] {
  const overlap = audiencesMeet(document)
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
  const enabled = document.experiments
    .map((experiment, index) => ({ experiment, index }))
    .filter(({ experiment }) => experiment.enabled !== false)
  enabled.forEach(({ experiment: later, index }, at) => {
    const changes = touches(later)
    for (const { experiment: earlier } of enabled.slice(0, at)) {
      if (!overlap(earlier.conditionIds, later.conditionIds)) continue
      const shared = [...touches(earlier)].filter((path) => changes.has(path))
      if (shared.length === 0) continue
      warnings.push({
        path: ['experiments', index],
        message: `${later.key} and ${earlier.key} may share installs and both change ${shared.join(', ')}: for an install in both, ${later.key}, the later in the list, wins`,
      })
    }
  })
  return warnings
}
