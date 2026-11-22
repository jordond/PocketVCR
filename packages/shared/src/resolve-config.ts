import { bucketOf, type ConfigFacts, matchesCondition } from './conditions'
import { type Assignment, type Placement, type PlacementConfig, Placements, RemoteConfig } from './remote-config'
import type { StoredPromo, StoredRemoteConfig } from './stored-config'

/**
 * The resolver (docs/api.md, "Serving"): the stored document as it applies to one request. The Worker,
 * `kit config simulate` and the dashboard's simulator call this one function, so what they show is
 * what an app is sent. It is pure: the time is passed in, and nothing is read or written.
 *
 * In one order:
 * 1. the base, the stored document's `schema` and `store`;
 * 2. the condition overrides: for each leaf, the value of the first condition, in the order of the
 *    `conditions` list, that matches and names the leaf;
 * 3. the experiments, in list order: an install in an arm gets the arm's overrides, then its promo
 *    patches, and `{ key, variant }` is added to the served `experiments`. A later experiment that
 *    changes the same leaf or promo field wins;
 * 4. the promos whose `conditionIds` name no condition that matched are dropped;
 * 5. the result is parsed as the served schema, which strips every server-only key.
 */

/** The fields of a promo an arm may change. Not `id` or `target`: a different target is a different promo. */
export const PromoPatchFields = ['tag', 'audience', 'placements', 'from', 'to', 'dismissible', 'keepAfterTap'] as const
export type PromoPatchField = (typeof PromoPatchFields)[number]

/** The fields of a placement an override may set. */
export const OverrideFields = ['enabled', 'style'] as const
export type OverrideField = (typeof OverrideFields)[number]

/** A leaf an override names: `store.placements.<placement>.<field>`. */
export type OverrideLeaf = { placement: Placement; field: OverrideField }

const LeafPath = /^store\.placements\.([^.]+)\.([^.]+)$/

/** The leaf [path] names, or null when it is not one an override may set. */
export function overrideLeaf(path: string): OverrideLeaf | null {
  const parts = LeafPath.exec(path)
  if (parts === null) return null
  const [, placement, field] = parts
  if (!(Placements as readonly string[]).includes(placement ?? '')) return null
  if (!(OverrideFields as readonly string[]).includes(field ?? '')) return null
  return { placement: placement as Placement, field: field as OverrideField }
}

/** Whether [value] is of the type the served reader takes at [leaf]. */
const leafTakes = (leaf: OverrideLeaf, value: unknown): boolean =>
  leaf.field === 'enabled' ? typeof value === 'boolean' : typeof value === 'string'

/**
 * The seed an experiment buckets installs by: its key, salted, so that no condition's percent seed (its
 * id, or a seed of its own) can equal it. A percent condition with the experiment's own seed as its
 * audience would otherwise put every install it lets in on the same side of the split.
 */
export const experimentSeed = (key: string): string => `exp:${key}`

/** Why an install is in an experiment's arm or is not. */
export type ExperimentReason =
  /** In the arm named. */
  | 'in'
  /** The experiment is switched off. */
  | 'disabled'
  /** The request sent no install id, so it can be bucketed in nothing. */
  | 'no-install'
  /** None of the experiment's audience conditions matched. */
  | 'audience'
  /** The install's bucket is in no arm's range. */
  | 'no-arm'
  /** An earlier experiment has the same key; only the first counts. */
  | 'repeated'

export type ExperimentOutcome = { key: string; bucket: number | null; variant: string | null; reason: ExperimentReason }

/** What the resolver decided, beside the served document, for the simulators. The Worker ignores it. */
export type Resolution = {
  /** The served document. */
  config: RemoteConfig
  /** The ids of the conditions that matched, in list order. */
  matched: string[]
  /** Each leaf a condition override set, with the condition that won it. */
  overrides: { path: string; conditionId: string }[]
  experiments: ExperimentOutcome[]
  /** The ids of the promos dropped because none of their conditions matched. */
  droppedPromos: string[]
  /** The override and arm paths left unapplied: not a leaf this release knows, or a value of the wrong type. */
  skipped: string[]
}

type PlacementMap = Record<string, PlacementConfig>

/** Sets [path] to [value] in [placements] when it is a leaf that takes it; false when not. */
function setLeaf(placements: PlacementMap, path: string, value: unknown): boolean {
  const leaf = overrideLeaf(path)
  if (leaf === null || !leafTakes(leaf, value)) return false
  placements[leaf.placement] = { ...(placements[leaf.placement] ?? { enabled: true }), [leaf.field]: value }
  return true
}

/** [promo] with the fields of [patch] that an arm may change. */
function patched(promo: StoredPromo, patch: Record<string, unknown>): StoredPromo {
  const next: Record<string, unknown> = { ...promo }
  for (const field of PromoPatchFields) if (Object.hasOwn(patch, field)) next[field] = patch[field]
  return next as StoredPromo
}

/** [stored] as it applies to a request with [facts] at [now] (epoch ms), with what was decided. */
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

/** What the Worker serves for [stored] to a request with [facts] at [now]: resolved and stripped to the served shape. */
export function servedRemoteConfig(stored: StoredRemoteConfig, facts: ConfigFacts, now: number): RemoteConfig {
  return resolveRemoteConfig(stored, facts, now).config
}
