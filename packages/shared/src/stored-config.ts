import { z } from 'zod'
import { StoredCondition } from './conditions'
import { isObject, nullAsAbsent, orAbsent, skipping, skippingRecord } from './lenient'
import { DefaultRemoteConfig, PlacementConfig, Promo } from './remote-config'

/*
 * The stored document (docs/api.md, "Targeting"). Stored is not served: the stored
 * document is the served `RemoteConfig`'s `schema` and `store`, with a promo's `conditionIds`, plus
 * what only the server reads: `conditions`, `overrides` and the `experiments` themselves. The Worker
 * resolves it for each request (`resolveRemoteConfig`) and parses the result as the served schema,
 * which strips everything server-only, so the app is sent a plain document and the arms it is in.
 *
 * Read as leniently as the served reader, and failing closed: a part that does not read is skipped,
 * and what was aimed at it reaches no one. A promo whose `conditionIds` is not a list of strings is
 * skipped. A condition with no criteria is skipped, so what names it matches no one. An experiment that
 * does not read puts no install in an arm. A document published before targeting, in the served
 * shape, reads with no conditions, overrides or experiments, and serves as it did.
 */

/**
 * The KV key of the latest stored document, in the `CONFIG` namespace.
 */
export const RemoteConfigKey = 'remote_config'

/**
 * What KV keeps beside the document: which history row it is and when it was published, in epoch ms.
 */
export type StoredMetadata = { version: number; publishedAt: number }

/**
 * A promo as stored: the served one, and the conditions it is shown on (any of them, and none is everyone).
 */
export const StoredPromo = Promo.extend({ conditionIds: nullAsAbsent(z.array(z.string()).optional()) })
export type StoredPromo = z.output<typeof StoredPromo>

/**
 * One arm of an experiment: its share of the 100 buckets, and what it changes for the installs in it.
 */
export const StoredArm = z.object({
  variant: z.string(),
  /**
   * Half-open: an install whose bucket is at least `min` and below `max` is in the arm.
   */
  percent: z.object({ min: z.number(), max: z.number() }),
  /**
   * Dot path of a leaf to its value, as `overrides` has, for this arm alone.
   */
  overrides: nullAsAbsent(z.record(z.string(), z.unknown()).optional()),
  /**
   * Promo id to the fields this arm changes on it.
   */
  promos: nullAsAbsent(z.record(z.string(), z.record(z.string(), z.unknown())).optional()),
})
export type StoredArm = z.output<typeof StoredArm>

/**
 * An experiment as stored. The served `experiments` is the list of arms the Worker put an install in.
 */
export const StoredExperiment = z.object({
  key: z.string(),
  /**
   * False keeps the experiment and puts no install in it.
   */
  enabled: nullAsAbsent(z.boolean().default(true)),
  /**
   * The audience: an install is in the experiment only when one of them matches. None is everyone.
   */
  conditionIds: nullAsAbsent(z.array(z.string()).optional()),
  arms: z.array(StoredArm),
})
export type StoredExperiment = z.output<typeof StoredExperiment>

const StoredStore = z.object({
  placements: skippingRecord(PlacementConfig),
  promos: skipping(StoredPromo),
  featured: skipping(z.string()),
})

/**
 * The stored document, read leniently, as the Worker resolves it.
 */
export const StoredRemoteConfig = z.object({
  schema: orAbsent(z.int32().default(1)),
  store: z.preprocess((value) => (isObject(value) ? value : undefined), StoredStore.prefault({})),
  /**
   * In priority order: for an override, the first that matches wins.
   */
  conditions: skipping(StoredCondition),
  /**
   * Dot path of a leaf to condition id to the leaf's value while that condition matches.
   */
  overrides: skippingRecord(z.record(z.string(), z.unknown())),
  experiments: skipping(StoredExperiment),
})
export type StoredRemoteConfig = z.output<typeof StoredRemoteConfig>

/**
 * What an absent or unreadable stored document reads as: the served default, nothing server-only.
 */
export const DefaultStoredRemoteConfig: StoredRemoteConfig = StoredRemoteConfig.parse(DefaultRemoteConfig)

/**
 * `input` as a stored document, or the default when it is not one (not a JSON object, or absent).
 * The Worker serves what this gives, so a stored document that cannot be read serves the default
 * rather than an error.
 */
export function readStoredRemoteConfig(input: unknown): StoredRemoteConfig {
  if (!isObject(input)) return DefaultStoredRemoteConfig
  const result = StoredRemoteConfig.safeParse(input)
  return result.success ? result.data : DefaultStoredRemoteConfig
}
