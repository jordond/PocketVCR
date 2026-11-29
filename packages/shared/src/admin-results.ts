import { z } from 'zod'
import { ExperimentKeyMax, ExperimentKeyPattern } from './publish-targeting'

/*
 * Defines the wire shape for `GET /v1/admin/experiments/:key/results`: purchases per arm of one
 * experiment. The api reads them from RevenueCat's charts, segmented by the `exp_<key>`
 * attribute the app sets, and caches the answer. Like every admin shape, it is outside the
 * contract and the app never sees it.
 */

/**
 * Outcome of the read. The page shows every state except `ok` with what to do next,
 * and none returns a 500:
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

/**
 * Whole UTC day, as `YYYY-MM-DD`.
 */
const Day = z.iso.date()

/**
 * Query: `?from=&to=&refresh=`. Both dates are whole UTC days and optional. `refresh=1` skips the
 * cache, at most once a minute.
 */
export const AdminExperimentResultsQuery = z.strictObject({
  from: Day.optional(),
  to: Day.optional(),
  refresh: z.enum(['0', '1']).optional(),
})
export type AdminExperimentResultsQuery = z.infer<typeof AdminExperimentResultsQuery>

export const AdminExperimentKeyParam = z.strictObject({
  key: z.string().regex(ExperimentKeyPattern).max(ExperimentKeyMax),
})

/**
 * Totals for one arm over the window. A null means RevenueCat would not split that
 * chart by the attribute.
 */
export const ExperimentArmResult = z.object({
  variant: z.string(),
  purchases: z.number(),
  /**
   * Gross revenue, in US dollars.
   */
  revenue: z.number().nullable(),
  /**
   * Counts customers first seen in the window. No other denominator is read.
   */
  customers: z.number().nullable(),
})
export type ExperimentArmResult = z.infer<typeof ExperimentArmResult>

export const AdminExperimentResults = z.object({
  state: z.enum(ExperimentResultsState),
  /**
   * Window that was read: whole UTC days, both ends included.
   */
  window: z.object({ from: Day, to: Day }),
  /**
   * Lists every arm of the experiment as last published, in order. Empty unless `state` is `ok`.
   */
  arms: z.array(ExperimentArmResult),
  /**
   * Totals RevenueCat split under a value that matches no arm: no value, a renamed
   * arm, or its own "Other".
   */
  other: ExperimentArmResult.omit({ variant: true }).nullable(),
  /**
   * First day RevenueCat reports as incomplete, or null when every day is complete.
   */
  incompleteFrom: Day.nullable(),
  /**
   * Time RevenueCat was read, in epoch ms. Earlier than now when `cached`.
   */
  fetchedAt: z.number(),
  cached: z.boolean(),
  /**
   * True when a refresh was requested within a minute of the last one and was skipped. The
   * answer is the cached one (`cached`), or `rate_limited` for a minute when nothing is cached.
   * No call is made either way.
   */
  refreshLimited: z.boolean().default(false),
  /**
   * For `rate_limited`: seconds RevenueCat asked to wait, when it said.
   */
  retryAfterSeconds: z.number().int().nullable().default(null),
  /**
   * Set when an `ok` answer is cached (`cached`) and the read after it failed. Says how it failed.
   * The cached numbers are served while they last, and RevenueCat is not asked again while the
   * failure is held. Null otherwise.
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
 * Prefixes every key the results keep in KV `CONFIG`, next to the stored document
 * (`RemoteConfigKey`). Neither prefix contains the other, so nothing that reads the document by
 * name, or lists it as `kit config` does (`--prefix remote_config`), can hit one of these keys.
 * This file's test checks that.
 */
export const ResultsKvPrefix = 'results:'
