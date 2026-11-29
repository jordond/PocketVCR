import { bucketOf, type ConfigFacts, matchesCondition } from './conditions'
import { type Assignment, type Placement, type PlacementConfig, Placements, RemoteConfig } from './remote-config'
import type { StoredPromo, StoredRemoteConfig } from './stored-config'

/*
 * Resolves the stored document for one request. The Worker, `kit config simulate` and the
 * dashboard's simulator call this one function, so what they show is what an app is sent. It is
 * pure: the time is passed in, and nothing is read or written.
 *
 * Steps, in order:
 * 1. the base, the stored document's `schema` and `store`
 * 2. the condition overrides: for each leaf, the value of the first condition, in the order of the
 *    `conditions` list, that matches and names the leaf
 * 3. the experiments, in list order: an install in an arm gets the arm's overrides, then its promo
 *    patches, and `{ key, variant }` is added to the served `experiments`. A later experiment that
 *    changes the same leaf or promo field wins
 * 4. the promos whose `conditionIds` name no condition that matched are dropped
 * 5. the result is parsed as the served schema, which strips every server-only key.
 */

/**
 * Promo fields an arm may change. Not `id` or `target`: a different target makes a different promo.
 */
export const PromoPatchFields = ['tag', 'audience', 'placements', 'from', 'to', 'dismissible', 'keepAfterTap'] as const
export type PromoPatchField = (typeof PromoPatchFields)[number]

export const OverrideFields = ['enabled', 'style'] as const
export type OverrideField = (typeof OverrideFields)[number]

/**
 * Names a leaf an override can set: `store.placements.<placement>.<field>`.
 */
export type OverrideLeaf = { placement: Placement; field: OverrideField }

const LeafPath = /^store\.placements\.([^.]+)\.([^.]+)$/

/**
 * Returns the leaf that `path` names, or null when an override may not set it.
 */
export function overrideLeaf(path: string): OverrideLeaf | null {
  const parts = LeafPath.exec(path)
  if (parts === null) return null
  const [, placement, field] = parts
  if (!(Placements as readonly string[]).includes(placement ?? '')) return null
  if (!(OverrideFields as readonly string[]).includes(field ?? '')) return null
  return { placement: placement as Placement, field: field as OverrideField }
}

const leafTakes = (leaf: OverrideLeaf, value: unknown): boolean =>
  leaf.field === 'enabled' ? typeof value === 'boolean' : typeof value === 'string'

/**
 * Returns the seed an experiment buckets installs by: its key, salted so that no condition's
 * percent seed (its id, or a seed of its own) can equal it. Without the salt, a percent
 * condition that used the experiment's seed as its audience would put every install it admits on
 * the same side of the split.
 */
export const experimentSeed = (key: string): string => `exp:${key}`

export type ExperimentReason =
  | 'in'
  | 'disabled'
  /**
   * The request sent no install id, so it cannot be bucketed.
   */
  | 'no-install'
  | 'audience'
  /**
   * The install's bucket is in no arm's range.
   */
  | 'no-arm'
  /**
   * An earlier experiment has the same key. Only the first counts.
   */
  | 'repeated'

export type ExperimentOutcome = { key: string; bucket: number | null; variant: string | null; reason: ExperimentReason }

/**
 * Reports what the resolver decided, alongside the served document. For the simulators.
 * The Worker ignores it.
 */
export type Resolution = {
  config: RemoteConfig
  /**
   * Ids of the conditions that matched, in list order.
   */
  matched: string[]
  /**
   * Lists each leaf a condition override set, with the condition that won it.
   */
  overrides: { path: string; conditionId: string }[]
  experiments: ExperimentOutcome[]
  /**
   * Ids of the promos dropped because none of their conditions matched.
   */
  droppedPromos: string[]
  /**
   * Override and arm paths left unapplied: not a leaf this release knows, or a
   * value of the wrong type.
   */
  skipped: string[]
}

type PlacementMap = Record<string, PlacementConfig>

/**
 * Sets `path` to `value` in `placements` when it is a leaf that takes it. False when not.
 */
function setLeaf(placements: PlacementMap, path: string, value: unknown): boolean {
  const leaf = overrideLeaf(path)
  if (leaf === null || !leafTakes(leaf, value)) return false
  placements[leaf.placement] = { ...(placements[leaf.placement] ?? { enabled: true }), [leaf.field]: value }
  return true
}

/**
 * Returns `promo` with the fields of `patch` that an arm may change applied.
 */
function patched(promo: StoredPromo, patch: Record<string, unknown>): StoredPromo {
  const next: Record<string, unknown> = { ...promo }
  for (const field of PromoPatchFields) if (Object.hasOwn(patch, field)) next[field] = patch[field]
  return next as StoredPromo
}

/**
 * Resolves `stored` for a request with `facts` at `now` (epoch ms). Returns the result
 * with what was decided.
 */
export function resolveRemoteConfig(stored: StoredRemoteConfig, facts: ConfigFacts, now: number): Resolution {
  const matched = stored.conditions.filter((condition) => matchesCondition(condition, facts, now)).map(({ id }) => id)
  const matches = new Set(matched)
  const placements: PlacementMap = { ...stored.store.placements }
  let promos: StoredPromo[] = [...stored.store.promos]
  const skipped: string[] = []

  const overrides: Resolution['overrides'] = []
  for (const [path, byCondition] of Object.entries(stored.overrides)) {
    const winner = stored.conditions.find(({ id }) => matches.has(id) && Object.hasOwn(byCondition, id))
    if (winner === undefined) continue
    if (setLeaf(placements, path, byCondition[winner.id])) overrides.push({ path, conditionId: winner.id })
    else skipped.push(path)
  }

  const assignments: Assignment[] = []
  const experiments: ExperimentOutcome[] = []
  const seen = new Set<string>()
  for (const experiment of stored.experiments) {
    const { key } = experiment
    const outcome = (reason: ExperimentReason, bucket: number | null = null, variant: string | null = null) =>
      experiments.push({ key, bucket, variant, reason })
    if (seen.has(key)) {
      outcome('repeated')
      continue
    }
    seen.add(key)
    if (!experiment.enabled) {
      outcome('disabled')
      continue
    }
    if (facts.install === undefined) {
      outcome('no-install')
      continue
    }
    const audience = experiment.conditionIds ?? []
    if (audience.length > 0 && !audience.some((id) => matches.has(id))) {
      outcome('audience')
      continue
    }
    const bucket = bucketOf(experimentSeed(key), facts.install)
    const arm = experiment.arms.find(({ percent }) => bucket >= percent.min && bucket < percent.max)
    if (arm === undefined) {
      outcome('no-arm', bucket)
      continue
    }
    for (const [path, value] of Object.entries(arm.overrides ?? {})) {
      if (!setLeaf(placements, path, value)) skipped.push(`experiments.${key}.${arm.variant}.overrides.${path}`)
    }
    for (const [id, patch] of Object.entries(arm.promos ?? {})) {
      promos = promos.map((promo) => (promo.id === id ? patched(promo, patch) : promo))
    }
    assignments.push({ key, variant: arm.variant })
    outcome('in', bucket, arm.variant)
  }

  const droppedPromos: string[] = []
  promos = promos.filter((promo) => {
    const ids = promo.conditionIds ?? []
    const shown = ids.length === 0 || ids.some((id) => matches.has(id))
    if (!shown) droppedPromos.push(promo.id)
    return shown
  })

  const config = RemoteConfig.parse({
    schema: stored.schema,
    store: { placements, promos, featured: stored.store.featured },
    experiments: assignments,
  })
  return { config, matched, overrides, experiments, droppedPromos, skipped }
}

/**
 * Returns what the Worker serves for `stored` to a request with `facts` at `now`: resolved and
 * stripped to the served shape.
 */
export function servedRemoteConfig(stored: StoredRemoteConfig, facts: ConfigFacts, now: number): RemoteConfig {
  return resolveRemoteConfig(stored, facts, now).config
}
