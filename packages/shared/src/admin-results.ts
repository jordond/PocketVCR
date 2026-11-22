import { z } from 'zod'
import { ExperimentKeyMax, ExperimentKeyPattern } from './publish-targeting'

/**
 * The wire shape of `GET /v1/admin/experiments/:key/results`: purchases per arm of one experiment,
 * which the api reads from RevenueCat's charts segmented by the attribute `exp_<key>` the app sets
 *, and caches. Outside the contract, as every admin shape is: the app never sees it.
 */

/**
 * What the read came to. Every one but `ok` is drawn on the page with what to do, never a 500:
 * - `not_connected`: the api has no RevenueCat key or project id.
 * - `no_segment`: RevenueCat offers no segment for the attribute, as when no purchase in production
 *   has carried it yet.
 * - `unauthorized`: RevenueCat refused the key.
 * - `rate_limited`: RevenueCat's charts allow 25 calls a minute, and this one went past it.
 * - `upstream`: RevenueCat did not answer, refused the request for another reason than the segment,
 *   or answered in a shape the api does not read.
 * - `unmatched`: RevenueCat split the purchases, but under no value that is one of the arms, so the
 *   api cannot tell which arm is which.
 */
export const ExperimentResultsState = {
  Ok: 'ok',
  NotConnected: 'not_connected',
  NoSegment: 'no_segment',
  Unmatched: 'unmatched',
  Unauthorized: 'unauthorized',
  RateLimited: 'rate_limited',
  Upstream: 'upstream',
} as const
export type ExperimentResultsState = (typeof ExperimentResultsState)[keyof typeof ExperimentResultsState]

/** A whole day, UTC, as `YYYY-MM-DD`. */
const Day = z.iso.date()

/** `?from=&to=&refresh=`: whole days, UTC, both optional; `refresh=1` skips the cache, at most once a minute. */
export const AdminExperimentResultsQuery = z.strictObject({
  from: Day.optional(),
  to: Day.optional(),
  refresh: z.enum(['0', '1']).optional(),
})
export type AdminExperimentResultsQuery = z.infer<typeof AdminExperimentResultsQuery>

/** The `:key` of the results route: an experiment key as the publish check allows one. */
export const AdminExperimentKeyParam = z.strictObject({
  key: z.string().regex(ExperimentKeyPattern).max(ExperimentKeyMax),
})

/** One arm's totals over the window. A null is a chart RevenueCat would not split by the attribute. */
export const ExperimentArmResult = z.object({
  variant: z.string(),
  purchases: z.number(),
  /** Gross revenue, in US dollars. */
  revenue: z.number().nullable(),
  /** Customers first seen in the window, the only denominator read. */
  customers: z.number().nullable(),
})
export type ExperimentArmResult = z.infer<typeof ExperimentArmResult>

export const AdminExperimentResults = z.object({
  state: z.enum(ExperimentResultsState),
  /** The window read, whole days, UTC, both ends included. */
  window: z.object({ from: Day, to: Day }),
  /** Every arm of the experiment as last published, in its order. Empty unless `state` is `ok`. */
  arms: z.array(ExperimentArmResult),
  /** What RevenueCat split under a value that is no arm: no value, an arm since renamed, its own "Other". */
  other: ExperimentArmResult.omit({ variant: true }).nullable(),
  /** The first day RevenueCat says is not complete yet, or null when every day is. */
  incompleteFrom: Day.nullable(),
  /** When RevenueCat was read, in epoch ms: earlier than now when `cached`. */
  fetchedAt: z.number(),
  cached: z.boolean(),
  /**
   * True when a refresh was asked for within a minute of the last one, and so not made: the answer is
   * the one kept (`cached`), or, with nothing kept, `rate_limited` for a minute with no call made.
   */
  refreshLimited: z.boolean().default(false),
  /** For `rate_limited`: how long RevenueCat asked to wait, in seconds, when it said. */
  retryAfterSeconds: z.number().int().nullable().default(null),
  /**
   * With an `ok` answer kept (`cached`): the read after it failed, and how. The kept numbers are served
   * while they last, and RevenueCat is not asked again while the failure is held. Null otherwise.
   */
  refreshFailed: z
    .object({
      state: z.enum([
        ExperimentResultsState.NoSegment,
        ExperimentResultsState.Unmatched,
        ExperimentResultsState.Unauthorized,
        ExperimentResultsState.RateLimited,
        ExperimentResultsState.Upstream,
      ]),
      fetchedAt: z.number(),
      retryAfterSeconds: z.number().int().nullable(),
    })
    .nullable()
    .default(null),
})
export type AdminExperimentResults = z.infer<typeof AdminExperimentResults>

/**
 * The prefix of every key the results keep in KV `CONFIG`, beside the stored document
 * (`RemoteConfigKey`). Neither is a prefix of the other, so nothing that reads the document, by name
 * or as `kit config` lists it (`--prefix remote_config`), can meet one of these; the test of this
 * file holds it.
 */
export const ResultsKvPrefix = 'results:'
