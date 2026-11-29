import { z } from 'zod'
import { StoredCondition } from './conditions'
import { isObject, nullAsAbsent, orAbsent, skipping, skippingRecord } from './lenient'
import { DefaultRemoteConfig, PlacementConfig, Promo } from './remote-config'

/*
 * Defines the stored document, which differs from the served one. It holds the served
 * `RemoteConfig`'s `schema` and `store`, a promo's `conditionIds`, and the sections only the server
 * reads: `conditions`, `overrides` and the `experiments` themselves. The Worker resolves it for
 * each request (`resolveRemoteConfig`) and parses the result as the served schema, which strips
 * everything server-only. The app receives a plain document and the arms it is in.
 *
 * The reader is as lenient as the served reader, and fails closed: a part that does not parse is
 * skipped, and whatever targeted it reaches no one. A promo whose `conditionIds` is not a list
 * of strings is skipped. A condition with no criteria is skipped, so anything that names it
 * matches no one. An experiment that does not parse puts no install in an arm. A document
 * published before targeting, in the served shape, reads with no conditions, overrides or
 * experiments, and serves as it did.
 */

/**
 * KV key of the latest stored document, in the `CONFIG` namespace.
 */
export const RemoteConfigKey = 'remote_config'

/**
 * Metadata KV keeps with the document: its history row and its publish time in epoch ms.
 */
export type StoredMetadata = { version: number; publishedAt: number }

/**
 * Stored promo: the served promo plus the conditions it is shown on. Any one matching is enough,
 * and none means everyone.
 */
export const StoredPromo = Promo.extend({ conditionIds: nullAsAbsent(z.array(z.string()).optional()) })
export type StoredPromo = z.output<typeof StoredPromo>

/**
 * Describes one arm of an experiment: its share of the 100 buckets, and what it
 * changes for its installs.
 */
export const StoredArm = z.object({
  variant: z.string(),
  /**
   * Half-open: an install whose bucket is at least `min` and below `max` is in the arm.
   */
  percent: z.object({ min: z.number(), max: z.number() }),
  /**
   * Maps a leaf's dot path to its value, like `overrides`, for this arm only.
   */
  overrides: nullAsAbsent(z.record(z.string(), z.unknown()).optional()),
  /**
   * Maps promo id to the fields this arm changes on it.
   */
  promos: nullAsAbsent(z.record(z.string(), z.record(z.string(), z.unknown())).optional()),
})
export type StoredArm = z.output<typeof StoredArm>

/**
 * Stored experiment. The served `experiments` lists only the arms the Worker put an install in.
 */
export const StoredExperiment = z.object({
  key: z.string(),
  /**
   * False keeps the experiment and puts no install in it.
   */
  enabled: nullAsAbsent(z.boolean().default(true)),
  /**
   * Audience: an install is in the experiment only when one of these conditions matches.
   * None means everyone.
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
 * Reads the stored document leniently, as the Worker resolves it.
 */
export const StoredRemoteConfig = z.object({
  schema: orAbsent(z.int32().default(1)),
  store: z.preprocess((value) => (isObject(value) ? value : undefined), StoredStore.prefault({})),
  /**
   * Listed in priority order. For an override, the first condition that matches wins.
   */
  conditions: skipping(StoredCondition),
  /**
   * Maps a leaf's dot path to condition id to the leaf's value while that condition matches.
   */
  overrides: skippingRecord(z.record(z.string(), z.unknown())),
  experiments: skipping(StoredExperiment),
})
export type StoredRemoteConfig = z.output<typeof StoredRemoteConfig>

/**
 * Default stored document, used when the stored one is absent or unreadable: the served default
 * with nothing server-only.
 */
export const DefaultStoredRemoteConfig: StoredRemoteConfig = StoredRemoteConfig.parse(DefaultRemoteConfig)

/**
 * Reads `input` as a stored document. Returns the default when it is not one (not a JSON object, or
 * absent). The Worker serves the result, so an unreadable stored document serves the default
 * instead of an error.
 */
export function readStoredRemoteConfig(input: unknown): StoredRemoteConfig {
  if (!isObject(input)) return DefaultStoredRemoteConfig
  const result = StoredRemoteConfig.safeParse(input)
  return result.success ? result.data : DefaultStoredRemoteConfig
}
