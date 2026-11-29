import { z } from 'zod'
import { parseJsonOr } from './json'
import { utcDay } from './time'

/*
 * Reads RevenueCat's Charts API, with `segment` and `filters`:
 * `GET https://api.revenuecat.com/v2/projects/{project}/charts/{chart}` and its `/options`.
 * Uses bearer auth with a v2 secret key that holds `charts_metrics:charts:read`, and a 10 s
 * timeout. Retries a 429 once when its `Retry-After` is at most 5 s, since the charts allow 25
 * calls a minute and a longer wait cannot buy one. Every failure is an `RcChartsError` with a
 * reason the caller can show. Reads only totals per day: nothing about a customer is asked for or
 * kept.
 *
 * Reads defensively. RevenueCat's docs describe a segmented answer only as "segment information",
 * so `readChart` takes a value's segment as an index into `segments` or as its name, and treats
 * anything else as an `upstream` error rather than guessing.
 */

const RcApiBase = 'https://api.revenuecat.com/v2'

/**
 * Charts the results read. Only one-time purchases are sold.
 */
export const RcChart = {
  Purchases: 'non-subscription_purchases',
  Revenue: 'revenue',
  CustomersNew: 'customers_new',
} as const
export type RcChart = (typeof RcChart)[keyof typeof RcChart]

/**
 * Why a read failed: refused for the key (401, 403), over the rate (429), a 400 that names the segment
 * asked for (`segment_refused`), any other 400 (`bad_request`), an answer in a shape the reader does
 * not read (`unreadable`), or no answer or a 5xx (`upstream`).
 */
type RcChartsReason = 'unauthorized' | 'rate_limited' | 'segment_refused' | 'bad_request' | 'unreadable' | 'upstream'

export class RcChartsError extends Error {
  constructor(
    /**
     * The HTTP status, or 0 when nothing answered.
     */
    readonly status: number,
    readonly reason: RcChartsReason,
    readonly retryAfterSeconds: number | null,
    message: string,
  ) {
    super(message)
    this.name = 'RcChartsError'
  }
}

export type RcCredentials = { apiKey: string; projectId: string }

const isSet = (value: string | undefined): value is string => value !== undefined && value.trim() !== ''

/**
 * Returns the RevenueCat key and project of `env`, or null when either is unset or blank. Every
 * RevenueCat-backed answer reports null as `not_connected`.
 */
export const revenueCatCredentials = (env: Cloudflare.Env): RcCredentials | null =>
  isSet(env.REVENUECAT_API_KEY) && isSet(env.REVENUECAT_PROJECT_ID)
    ? { apiKey: env.REVENUECAT_API_KEY.trim(), projectId: env.REVENUECAT_PROJECT_ID.trim() }
    : null

/**
 * Whole UTC days as `YYYY-MM-DD`, both included, like RevenueCat's `start_date` and `end_date`.
 */
export type RcDays = { from: string; to: string }

type RcChartFilter = { name: string; values: string[] }

type RcChartQuery = { segment?: string; filters?: RcChartFilter[] }

/**
 * One segment a chart can be split by, as `/options` lists it.
 */
export type RcSegmentOption = { id: string; displayName: string }

/**
 * One segment's total, with its display name and its id when RevenueCat gave one apart from the name.
 */
export type RcSegmentTotal = { id: string | null; name: string; value: number }

/**
 * A chart's answer reduced to one measure summed over the window. Holds a total per segment in the
 * order first seen, the amount RevenueCat put in its own "Other" segment, the sum of all of them
 * (of the whole chart when it is not split), and the first incomplete day.
 */
export type RcChartTotals = {
  segments: RcSegmentTotal[]
  other: number
  total: number
  incompleteFrom: string | null
}

type Sleep = (ms: number) => Promise<void>

const delay: Sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

const TimeoutMs = 10_000
const MaxAttempts = 2
const MaxRetryAfterSeconds = 5
/**
 * RevenueCat names resolutions by index, and `0` is a day (the options endpoint's own example).
 */
const DailyResolution = '0'
const Currency = 'USD'
const NeverAnswered = 0

const SegmentOption = z.object({ id: z.string(), display_name: z.string().optional() })

const ChartOptions = z.object({
  // An entry that is not an object with an id is skipped, not a failure: only the ids are read.
  segments: z.array(z.unknown()).nullish(),
})

/**
 * A cohort is a day's start in whole epoch seconds. Bounded to 2000 to 2100, so a value in milliseconds
 * or far out of range is an unreadable answer rather than a RangeError or a day the wire refuses.
 */
const Cohort = z.number().int().min(946_684_800).max(4_102_444_800)

const ChartValue = z.object({
  cohort: Cohort,
  measure: z.number().int().nonnegative().default(0),
  value: z.number().nullable(),
  incomplete: z.boolean().default(false),
  segment: z.union([z.number().int().nonnegative(), z.string()]).nullish(),
})

const SegmentDescriptor = z.object({
  display_name: z.string(),
  id: z.string().optional(),
  is_other: z.boolean().optional(),
  is_total: z.boolean().optional(),
})

const ChartData = z.object({
  measures: z.array(z.object({ display_name: z.string() })).default([]),
  values: z.array(ChartValue),
  segments: z.array(SegmentDescriptor).nullish(),
})
type ChartData = z.infer<typeof ChartData>

const Refusal = z.object({ message: z.string() })

const utcDayOfSeconds = (epochSeconds: number): string => utcDay(epochSeconds * 1000)

/**
 * Reads `Retry-After` as whole seconds, rounded up. Returns null when it is absent or not
 * a number of seconds.
 */
const retryAfterSeconds = (response: Response): number | null => {
  const header = response.headers.get('retry-after')
  if (header === null || header.trim() === '') return null
  const seconds = Math.ceil(Number(header))
  return Number.isFinite(seconds) && seconds >= 0 ? seconds : null
}

const reasonFor = (status: number): RcChartsReason => {
  if (status === 429) return 'rate_limited'
  if (status === 401 || status === 403) return 'unauthorized'
  if (status === 400) return 'bad_request'
  return 'upstream'
}

type Exchange = { response: Response; body: unknown }

/**
 * Key used to pick a measure from a chart's measures: its display name, normalised to lower-case
 * words joined by `_`. The first measure is used when none has that name.
 */
const measureKey = (displayName: string): string =>
  displayName
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')

export class RcChartsReader {
  constructor(
    private readonly credentials: RcCredentials,
    private readonly fetchImpl: typeof fetch = (input, init) => fetch(input, init),
    private readonly sleep: Sleep = delay,
  ) {}

  async segments(chart: RcChart): Promise<RcSegmentOption[]> {
    const { body } = await this.get(`${this.base(chart)}/options`, chart)
    const parsed = ChartOptions.safeParse(body)
    if (!parsed.success)
      throw new RcChartsError(200, 'unreadable', null, `RC chart ${chart} options in an unexpected shape`)
    return (parsed.data.segments ?? []).flatMap((entry) => {
      const option = SegmentOption.safeParse(entry)
      return option.success ? [{ id: option.data.id, displayName: option.data.display_name ?? option.data.id }] : []
    })
  }

  /**
   * Reads `chart` over `days`, daily, in US dollars, split by `query`'s segment and narrowed by its
   * filters. Sums one measure over the days (the one named `measure`, else the first).
   */
  async totals(chart: RcChart, days: RcDays, query: RcChartQuery = {}, measure?: string): Promise<RcChartTotals> {
    const params = new URLSearchParams({
      start_date: days.from,
      end_date: days.to,
      resolution: DailyResolution,
      currency: Currency,
    })
    if (query.segment !== undefined) params.set('segment', query.segment)
    if (query.filters !== undefined && query.filters.length > 0) params.set('filters', JSON.stringify(query.filters))
    const exchange = await this.get(`${this.base(chart)}?${params.toString()}`, chart, query.segment)
    const parsed = ChartData.safeParse(exchange.body)
    if (!parsed.success) {
      throw new RcChartsError(exchange.response.status, 'unreadable', null, `RC chart ${chart} in an unexpected shape`)
    }
    return sum(chart, parsed.data, measure, query.segment !== undefined)
  }

  private base(chart: RcChart): string {
    return `${RcApiBase}/projects/${encodeURIComponent(this.credentials.projectId)}/charts/${chart}`
  }

  private async get(url: string, chart: RcChart, segment?: string): Promise<Exchange> {
    for (let attempt = 1; ; attempt++) {
      const exchange = await this.send(url)
      if (exchange.response.ok) return exchange
      const wait = retryAfterSeconds(exchange.response)
      const retry =
        exchange.response.status === 429 && attempt < MaxAttempts && wait !== null && wait <= MaxRetryAfterSeconds
      if (!retry) throw refusal(chart, exchange, segment)
      await this.sleep(wait * 1000)
    }
  }

  private async send(url: string): Promise<Exchange> {
    try {
      const response = await this.fetchImpl(url, {
        headers: { Authorization: `Bearer ${this.credentials.apiKey}`, Accept: 'application/json' },
        signal: AbortSignal.timeout(TimeoutMs),
      })
      return { response, body: parseJsonOr(await response.text(), null) }
    } catch (error) {
      const name = error instanceof Error ? error.name : 'unknown'
      throw new RcChartsError(NeverAnswered, 'upstream', null, `RC chart request failed: ${name}`)
    }
  }
}

/**
 * Whether a 400's `message` is about the `segment` asked for: it names the segment's id, or speaks of
 * segments, as RevenueCat's refusal of one does ("lists the supported segments").
 */
const namesSegment = (message: string, segment: string | undefined): boolean =>
  segment !== undefined && (message.toLowerCase().includes(segment.toLowerCase()) || /\bsegment/i.test(message))

function refusal(chart: RcChart, { response, body }: Exchange, segment: string | undefined): RcChartsError {
  const parsed = Refusal.safeParse(body)
  const message = parsed.success ? parsed.data.message : `RC chart ${chart} failed: ${response.status}`
  const reason = reasonFor(response.status)
  return new RcChartsError(
    response.status,
    reason === 'bad_request' && parsed.success && namesSegment(message, segment) ? 'segment_refused' : reason,
    retryAfterSeconds(response),
    message,
  )
}

function sum(chart: RcChart, data: ChartData, measure: string | undefined, segmented: boolean): RcChartTotals {
  const named =
    measure === undefined ? -1 : data.measures.findIndex((each) => measureKey(each.display_name) === measure)
  const index = Math.max(named, 0)
  const segments = data.segments ?? []
  const totals: RcChartTotals = { segments: [], other: 0, total: 0, incompleteFrom: null }
  const byNames = new Map<string, RcSegmentTotal>()
  let firstIncomplete: number | null = null
  for (const point of data.values) {
    if (point.measure !== index) continue
    if (point.incomplete && (firstIncomplete === null || point.cohort < firstIncomplete)) firstIncomplete = point.cohort
    const value = point.value ?? 0
    if (!segmented) {
      totals.total += value
      continue
    }
    const segment = segmentOf(chart, point.segment, segments)
    if (segment === 'total') continue
    if (segment === 'other') totals.other += value
    else {
      const id = JSON.stringify([segment.id, segment.name])
      const kept = byNames.get(id) ?? { ...segment, value: 0 }
      if (!byNames.has(id)) {
        byNames.set(id, kept)
        totals.segments.push(kept)
      }
      kept.value += value
    }
    totals.total += value
  }
  totals.incompleteFrom = firstIncomplete === null ? null : utcDayOfSeconds(firstIncomplete)
  return totals
}

type Descriptor = z.infer<typeof SegmentDescriptor>

/**
 * Resolves a value's segment: an index into `segments`, or its name. Anything else is not read.
 */
function segmentOf(
  chart: RcChart,
  segment: number | string | null | undefined,
  segments: Descriptor[],
): { id: string | null; name: string } | 'other' | 'total' {
  if (typeof segment === 'string') return { id: null, name: segment }
  const descriptor = typeof segment === 'number' ? segments[segment] : undefined
  if (descriptor === undefined) {
    throw new RcChartsError(200, 'unreadable', null, `RC chart ${chart} split in an unexpected shape`)
  }
  if (descriptor.is_total === true) return 'total'
  if (descriptor.is_other === true) return 'other'
  const { id, display_name: name } = descriptor
  return { id: id === undefined || id === name ? null : id, name }
}
