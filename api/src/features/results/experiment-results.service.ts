import {
  type AdminExperimentResults,
  type AdminExperimentResultsQuery,
  type ExperimentArmResult,
  ExperimentResultsState,
} from '@pocketvcr/shared'
import { AppError, ErrorCode } from '../../errors'
import {
  RcChart,
  RcChartsReader,
  RcChartsError,
  type RcChartTotals,
  type RcDays,
  type RcSegmentOption,
  type RcSegmentTotal,
  revenueCatCredentials,
} from '../../lib/revenuecat-charts'
import { D1RemoteConfigHistoryRepo } from '../config/remote-config.history.repo'
import { ExperimentResultsCache, type StoredResults } from './experiment-results.cache'
import { BriefHoldSeconds, holdSeconds, resultsWindow } from './experiment-results.window'
import { attributeOf, matchExperimentSegment } from './experiment-results.segment'

/**
 * Lists the variants of an experiment as stored, in order. Skips anything that is not
 * an arm with a variant.
 */
function variantsOf(experiment: unknown): string[] {
  if (typeof experiment !== 'object' || experiment === null) return []
  const arms = (experiment as { arms?: unknown }).arms
  if (!Array.isArray(arms)) return []
  const variants = arms.flatMap((arm: unknown) =>
    typeof arm === 'object' && arm !== null && typeof (arm as { variant?: unknown }).variant === 'string'
      ? [(arm as { variant: string }).variant]
      : [],
  )
  return [...new Set(variants)]
}

/**
 * Totals of the charts read, split by the attribute. Purchases must split. The others may not.
 */
type ArmTotals = { purchases: RcChartTotals; revenue: RcChartTotals | null; customers: RcChartTotals | null }

/**
 * Chooses how to tell a chart's segments apart as arms: by display name when any segment's display
 * name is a variant, else by id. Names are checked first across the whole chart, so a positional id
 * (`0`, `1`) is never mistaken for an all-digit variant that another segment names.
 */
const armsBy = (variants: string[], totals: RcChartTotals) => {
  const byName = totals.segments.some(({ name }) => variants.includes(name))
  return (segment: RcSegmentTotal): string | undefined => {
    const label = byName ? segment.name : segment.id
    return label !== null && variants.includes(label) ? label : undefined
  }
}

/**
 * Whether purchases split by segment but the arms cannot be told apart: there are two or more
 * segments and none is an arm. A single segment that is no arm is the "no value" bucket of an
 * experiment whose customers carry no attribute yet. That case is `ok`, with everything in no arm.
 */
export const unmatched = (variants: string[], purchases: RcChartTotals): boolean => {
  const armOf = armsBy(variants, purchases)
  return purchases.segments.length >= 2 && purchases.segments.every((segment) => armOf(segment) === undefined)
}

/**
 * Returns each arm's totals, in the arms' order, from the segments that match its variant by id or
 * display name (0 when none does). `other` holds what fell under any other value or RevenueCat's
 * own "Other", or null when nothing did.
 */
function armsOf(
  variants: string[],
  { purchases, revenue, customers }: ArmTotals,
): Pick<AdminExperimentResults, 'arms' | 'other'> {
  const of = (totals: RcChartTotals | null, variant: string) => {
    if (totals === null) return null
    const armOf = armsBy(variants, totals)
    return totals.segments.reduce((sum, segment) => (armOf(segment) === variant ? sum + segment.value : sum), 0)
  }
  const rest = (totals: RcChartTotals | null) => {
    if (totals === null) return null
    const armOf = armsBy(variants, totals)
    return totals.segments.reduce(
      (sum, segment) => (armOf(segment) === undefined ? sum + segment.value : sum),
      totals.other,
    )
  }
  const arms: ExperimentArmResult[] = variants.map((variant) => ({
    variant,
    purchases: of(purchases, variant) ?? 0,
    revenue: of(revenue, variant),
    customers: of(customers, variant),
  }))
  const other = { purchases: rest(purchases) ?? 0, revenue: rest(revenue), customers: rest(customers) }
  const any = other.purchases !== 0 || (other.revenue ?? 0) !== 0 || (other.customers ?? 0) !== 0
  return { arms, other: any ? other : null }
}

/**
 * Returns how a read failed, for `refreshFailed`. Returns null for no failure, or for a state
 * that is not a failure.
 */
function failureOf(
  failed: Pick<AdminExperimentResults, 'state' | 'fetchedAt' | 'retryAfterSeconds'> | null,
): AdminExperimentResults['refreshFailed'] {
  if (failed === null) return null
  const { state, fetchedAt, retryAfterSeconds } = failed
  if (state === ExperimentResultsState.Ok || state === ExperimentResultsState.NotConnected) return null
  return { state, fetchedAt, retryAfterSeconds }
}

const earliest = (...days: (string | null | undefined)[]): string | null =>
  days.reduce<string | null>((first, day) => (day == null || (first !== null && first <= day) ? first : day), null)

const stateOf = (error: RcChartsError): ExperimentResultsState => {
  switch (error.reason) {
    case 'unauthorized':
      return ExperimentResultsState.Unauthorized
    case 'rate_limited':
      return ExperimentResultsState.RateLimited
    case 'segment_refused':
      return ExperimentResultsState.NoSegment
    case 'bad_request':
    case 'unreadable':
    case 'upstream':
      return ExperimentResultsState.Upstream
  }
}

/**
 * Reads purchases per arm of an experiment from RevenueCat's charts, split by the attribute
 * `exp_<key>`, and caches them in KV. Asks RevenueCat which segments the purchases chart offers
 * (kept a day), then reads purchases, revenue and new customers split by the attribute's segment,
 * one after another, stopping at the first refusal. That is at most four calls a view, and up to
 * eight requests when each is a 429 the reader retries once. Every outcome is an answer with an
 * `ExperimentResultsState`: a missing key or project is `not_connected` with no call made, and a
 * RevenueCat failure is its own state, never a 500. Every answer but `not_connected` is kept for
 * `holdSeconds`, so views in the meantime make no call. A refresh skips the hold, once a minute.
 */
export class ExperimentResultsService {
  constructor(
    private readonly history: D1RemoteConfigHistoryRepo,
    private readonly cache: ExperimentResultsCache,
    /**
     * Null when the api holds no RevenueCat key or project id.
     */
    private readonly reader: RcChartsReader | null,
    private readonly now: () => number = Date.now,
  ) {}

  /**
   * Builds the service over `env`'s bindings, with no reader when `env` holds no
   * RevenueCat key or project.
   */
  static from(env: Cloudflare.Env): ExperimentResultsService {
    const credentials = revenueCatCredentials(env)
    return new ExperimentResultsService(
      new D1RemoteConfigHistoryRepo(env.DB),
      new ExperimentResultsCache(env.CONFIG),
      credentials === null ? null : new RcChartsReader(credentials),
    )
  }

  async results(key: string, asked: AdminExperimentResultsQuery): Promise<AdminExperimentResults> {
    const keys = await this.history.experimentKeys()
    const span = keys.includes(key) ? await this.history.experimentSpan(key) : undefined
    if (span === undefined) throw new AppError(ErrorCode.NotFound, `No experiment ${key} was ever published`, 404)
    const now = this.now()
    const { from, to, ttlSeconds } = resultsWindow(asked, span.firstPublishedAt, now)
    const window = { from, to }
    const variants = variantsOf(span.experiment)
    const blank = { window, arms: [], other: null, incompleteFrom: null, fetchedAt: now, retryAfterSeconds: null }

    if (this.reader === null) {
      return {
        ...blank,
        state: ExperimentResultsState.NotConnected,
        cached: false,
        refreshLimited: false,
        refreshFailed: null,
      }
    }

    let refresh = asked.refresh === '1'
    // A KV that fails gives `unknown`: the refresh goes ahead, since nothing says one was made, and
    // with KV down every view reads RevenueCat anyway. Its own 429 bounds that.
    const refreshLimited = refresh && (await this.cache.takeRefresh(key)) === 'held'
    if (refreshLimited) refresh = false
    if (!refresh) {
      // While a failure is held RevenueCat is not asked again. An `ok` copy that still lasts is served
      // over it, saying the read after it failed.
      const [kept, failed] = await Promise.all([
        this.cache.results(key, variants, from, to),
        this.cache.failure(key, variants, from, to),
      ])
      if (kept !== null) return { ...kept, cached: true, refreshLimited, refreshFailed: failureOf(failed) }
      if (failed !== null) return { ...failed, cached: true, refreshLimited }
      if (refreshLimited) {
        // Refreshed within the minute and nothing kept (a write that failed, or two at once): the api's
        // own limit, answered without a call.
        return {
          ...blank,
          state: ExperimentResultsState.RateLimited,
          retryAfterSeconds: BriefHoldSeconds,
          cached: false,
          refreshFailed: null,
          refreshLimited,
        }
      }
    }

    const read = await this.read(this.reader, key, variants, window, refresh)
    const body: StoredResults = { ...blank, ...read }
    const hold = holdSeconds(body, ttlSeconds)
    if (hold !== null) await this.cache.putResults(key, variants, body, hold)
    if (body.state !== ExperimentResultsState.Ok) {
      // A failed refresh never takes the place of numbers still kept: they are served, with how it failed.
      const kept = await this.cache.results(key, variants, from, to)
      if (kept !== null) return { ...kept, cached: true, refreshLimited, refreshFailed: failureOf(body) }
    }
    return { ...body, cached: false, refreshLimited, refreshFailed: null }
  }

  private async read(
    reader: RcChartsReader,
    key: string,
    variants: string[],
    days: RcDays,
    refresh: boolean,
  ): Promise<Partial<StoredResults> & Pick<StoredResults, 'state'>> {
    try {
      const options = await this.segments(reader, refresh)
      const segment = matchExperimentSegment(options, key)
      if (segment === null) {
        // The ids offered name dimensions (country, store, an attribute), never a customer. No API key is logged.
        console.warn({
          message: 'RevenueCat offers no segment for the attribute',
          attribute: attributeOf(key),
          offered: options.map(({ id }) => id),
        })
        return { state: ExperimentResultsState.NoSegment }
      }
      const query = { segment: segment.id }
      const purchases = await reader.totals(RcChart.Purchases, days, query)
      if (unmatched(variants, purchases)) {
        // Segment names are the attribute's values, the variants: no customer is named.
        console.warn({
          message: 'RevenueCat split the purchases under no value that is an arm',
          attribute: attributeOf(key),
          segments: purchases.segments.map(({ id, name }) => (id === null ? name : `${id} (${name})`)),
        })
        return { state: ExperimentResultsState.Unmatched }
      }
      const revenue = await this.secondary(() => reader.totals(RcChart.Revenue, days, query, 'revenue'))
      const customers = await this.secondary(() => reader.totals(RcChart.CustomersNew, days, query))
      return {
        state: ExperimentResultsState.Ok,
        ...armsOf(variants, { purchases, revenue, customers }),
        incompleteFrom: earliest(purchases.incompleteFrom, revenue?.incompleteFrom, customers?.incompleteFrom),
      }
    } catch (error) {
      if (!(error instanceof RcChartsError)) throw error
      console.warn({ message: 'RevenueCat chart read failed', key, status: error.status, reason: error.reason })
      return {
        state: stateOf(error),
        retryAfterSeconds: error.reason === 'rate_limited' ? error.retryAfterSeconds : null,
      }
    }
  }

  /**
   * Returns the purchases chart's segments, from the cache unless `refresh`.
   */
  private async segments(reader: RcChartsReader, refresh: boolean): Promise<RcSegmentOption[]> {
    const kept = refresh ? null : await this.cache.options(RcChart.Purchases)
    if (kept !== null) return kept
    const options = await reader.segments(RcChart.Purchases)
    await this.cache.putOptions(RcChart.Purchases, options)
    return options
  }

  /**
   * Reads revenue or new customers. Returns null ("Not split") when RevenueCat refuses that
   * chart the segment or answers it in a shape the reader does not read. Any other failure
   * becomes the answer's failure.
   */
  private async secondary(read: () => Promise<RcChartTotals>): Promise<RcChartTotals | null> {
    try {
      return await read()
    } catch (error) {
      if (error instanceof RcChartsError && (error.reason === 'segment_refused' || error.reason === 'unreadable')) {
        console.warn({ message: 'RevenueCat chart not split', status: error.status, reason: error.reason })
        return null
      }
      throw error
    }
  }
}
