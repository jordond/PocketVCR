import type {
  AnalyticsBreakdownBody,
  AnalyticsCohortBody,
  AnalyticsFunnelBody,
  AnalyticsMetricId,
  AnalyticsTableBody,
  AnalyticsTile,
  AnalyticsTilesBody,
  AnalyticsTimeseriesBody,
  AnalyticsUnit,
  EventName,
} from '@pocketvcr/shared'
import { RcChart, type RcChartsReader } from '../../lib/revenuecat-charts'
import { EventTable } from '../events/events.repo'
import {
  Day,
  dayLabel,
  daysOf,
  type MetricWindow,
  type Span,
  Week,
  weekIndex,
  weekSql,
  weekStart,
} from './analytics.window'

/**
 * Every metric of the dashboard's Analytics pages, computed from D1 `pocketvcr-analytics`
 * (docs/admin.md, "Analytics"). Each is one or a few statements over `event`; none reads a row a
 * debug build sent. A device is an analytics ID.
 */

type Stamped = 'metricId' | 'generatedAt' | 'cached' | 'window'
type Tiles = Omit<AnalyticsTilesBody, Stamped>
type Timeseries = Omit<AnalyticsTimeseriesBody, Stamped>
type Breakdown = Omit<AnalyticsBreakdownBody, Stamped>
type Funnel = Omit<AnalyticsFunnelBody, Stamped>
type Cohort = Omit<AnalyticsCohortBody, Stamped>
type Table = Omit<AnalyticsTableBody, Stamped>
export type MetricPayload = Tiles | Timeseries | Breakdown | Funnel | Cohort | Table

/** A metric RevenueCat could not answer: no key, or a failed read. */
export class MetricUnavailable extends Error {
  constructor(
    readonly kind: 'not_connected' | 'unavailable',
    readonly reason?: string,
  ) {
    super(reason ?? kind)
  }
}

export type MetricContext = { db: D1Database; window: MetricWindow; revenuecat: RcChartsReader | null }
type Metric = (context: MetricContext) => Promise<MetricPayload>

type Param = string | number

/** A fragment of a WHERE clause with the values it binds. */
type Clause = { sql: string; params: Param[] }

const quoted = (names: readonly EventName[]): string => names.map((name) => `'${name}'`).join(', ')

/**
 * The rows of [names] in [span] on the window's platform, never a debug build's. [table] qualifies
 * the columns in a join.
 */
function within({ window }: MetricContext, span: Span, names: readonly EventName[] = [], table = ''): Clause {
  const parts = [`${table}debug = 0`, `${table}ts >= ?`, `${table}ts < ?`]
  const params: Param[] = [span.start, span.end]
  if (names.length > 0) parts.unshift(`${table}name IN (${quoted(names)})`)
  if (window.platform !== 'all') {
    parts.push(`${table}platform = ?`)
    params.push(window.platform)
  }
  return { sql: parts.join(' AND '), params }
}

/** The property [key] of a row's `props`. Keys are this file's own, never a caller's. */
const prop = (key: string, table = ''): string => `json_extract(${table}props, '$.${key}')`

/** The devices whose first open fell in [span]: an `app_opened` on day nought. */
function newDevices(context: MetricContext, span: Span): Clause {
  const scope = within(context, span, ['app_opened'])
  return {
    sql: `SELECT DISTINCT install FROM ${EventTable} WHERE ${scope.sql} AND ${prop('days')} = '0'`,
    params: scope.params,
  }
}

async function all<T>({ db }: MetricContext, sql: string, params: Param[]): Promise<T[]> {
  return (
    await db
      .prepare(sql)
      .bind(...params)
      .all<T>()
  ).results
}

async function one({ db }: MetricContext, sql: string, params: Param[]): Promise<number> {
  const row = await db
    .prepare(sql)
    .bind(...params)
    .first<{ n: number | null }>()
  return row?.n ?? 0
}

const devices = (context: MetricContext, span: Span, names: readonly EventName[] = [], extra = ''): Promise<number> => {
  const scope = within(context, span, names)
  return one(context, `SELECT COUNT(DISTINCT install) AS n FROM ${EventTable} WHERE ${scope.sql}${extra}`, scope.params)
}

const events = (context: MetricContext, span: Span, names: readonly EventName[], extra = ''): Promise<number> => {
  const scope = within(context, span, names)
  return one(context, `SELECT COUNT(*) AS n FROM ${EventTable} WHERE ${scope.sql}${extra}`, scope.params)
}

const share = (part: number, whole: number): number | null => (whole > 0 ? part / whole : null)

/** A tile from one number a span: this window's and the one before. */
async function tile(
  context: MetricContext,
  key: string,
  unit: AnalyticsUnit,
  read: (span: Span) => Promise<number | null>,
): Promise<AnalyticsTile> {
  const [value, previous] = await Promise.all([read(context.window.current), read(context.window.previous)])
  return { key, unit, value, previous }
}

/** The most rows a breakdown or a table answers with. */
const MostRows = 50

/**
 * Events of [names] grouped by [expression], with how many there were and from how many devices,
 * the busiest first.
 */
async function breakdown(
  context: MetricContext,
  names: readonly EventName[],
  expression: string,
  extra = '',
): Promise<Breakdown> {
  const scope = within(context, context.window.current, names)
  const rows = await all<{ k: string | number | null; events: number; devices: number }>(
    context,
    `SELECT ${expression} AS k, COUNT(*) AS events, COUNT(DISTINCT install) AS devices
       FROM ${EventTable} WHERE ${scope.sql}${extra}
      GROUP BY k ORDER BY devices DESC, events DESC LIMIT ${MostRows}`,
    scope.params,
  )
  return {
    kind: 'breakdown',
    series: [
      { key: 'devices', unit: 'count' },
      { key: 'events', unit: 'count' },
    ],
    rows: rows
      .filter((row) => row.k !== null)
      .map((row) => ({ key: String(row.k), values: { devices: row.devices, events: row.events } })),
  }
}

/** For events of [name] that carry flags: how many devices, and how many events, had each flag set. */
async function flags(context: MetricContext, name: EventName, keys: readonly string[]): Promise<Breakdown> {
  const scope = within(context, context.window.current, [name])
  const columns = keys
    .flatMap((key) => [
      `COUNT(DISTINCT CASE WHEN ${prop(key)} THEN install END) AS "${key}_devices"`,
      `SUM(CASE WHEN ${prop(key)} THEN 1 ELSE 0 END) AS "${key}_events"`,
    ])
    .join(', ')
  const [row] = await all<Record<string, number | null>>(
    context,
    `SELECT ${columns} FROM ${EventTable} WHERE ${scope.sql}`,
    scope.params,
  )
  return {
    kind: 'breakdown',
    series: [
      { key: 'devices', unit: 'count' },
      { key: 'events', unit: 'count' },
    ],
    rows: keys
      .map((key) => ({ key, values: { devices: row?.[`${key}_devices`] ?? 0, events: row?.[`${key}_events`] ?? 0 } }))
      .sort((a, b) => b.values.devices - a.values.devices),
  }
}

/** One series a day from `(day, n)` rows, with nought for a day that has none. */
function daily(span: Span, rows: { day: number; n: number }[]): number[] {
  const byDay = new Map(rows.map((row) => [row.day, row.n]))
  return daysOf(span).map((start) => byDay.get(start / Day) ?? 0)
}

async function dailyDevices(context: MetricContext, names: readonly EventName[], extra = ''): Promise<number[]> {
  const scope = within(context, context.window.current, names)
  const rows = await all<{ day: number; n: number }>(
    context,
    `SELECT ts / ${Day} AS day, COUNT(DISTINCT install) AS n FROM ${EventTable} WHERE ${scope.sql}${extra} GROUP BY day`,
    scope.params,
  )
  return daily(context.window.current, rows)
}

async function dailyEvents(context: MetricContext, names: readonly EventName[], extra = ''): Promise<number[]> {
  const scope = within(context, context.window.current, names)
  const rows = await all<{ day: number; n: number }>(
    context,
    `SELECT ts / ${Day} AS day, COUNT(*) AS n FROM ${EventTable} WHERE ${scope.sql}${extra} GROUP BY day`,
    scope.params,
  )
  return daily(context.window.current, rows)
}

const buckets = (context: MetricContext): string[] => daysOf(context.window.current).map(dayLabel)

/**
 * A funnel among the devices that are new in the window: how many of them did each of [steps] in
 * it. The steps are not held to their order: a device that did a later one without an earlier is
 * counted at the later.
 */
async function funnelOfNew(
  context: MetricContext,
  steps: { key: string; name: EventName; extra?: string }[],
): Promise<Funnel> {
  const span = context.window.current
  const cohort = newDevices(context, span)
  const counts = await Promise.all(
    steps.map((step) => {
      const scope = within(context, span, [step.name])
      return one(
        context,
        `SELECT COUNT(DISTINCT install) AS n FROM ${EventTable}
          WHERE ${scope.sql}${step.extra ?? ''} AND install IN (${cohort.sql})`,
        [...scope.params, ...cohort.params],
      )
    }),
  )
  const size = await one(context, `SELECT COUNT(*) AS n FROM (${cohort.sql})`, cohort.params)
  return {
    kind: 'funnel',
    steps: [
      { key: 'new_devices', count: size },
      ...steps.map((step, index) => ({ key: step.key, count: counts[index] ?? 0 })),
    ],
  }
}

/** A funnel among every device active in the window. */
async function funnelOfAll(
  context: MetricContext,
  steps: { key: string; name: EventName; extra?: string }[],
): Promise<Funnel> {
  const counts = await Promise.all(
    steps.map((step) => devices(context, context.window.current, [step.name], step.extra ?? '')),
  )
  return { kind: 'funnel', steps: steps.map((step, index) => ({ key: step.key, count: counts[index] ?? 0 })) }
}

const Activation = [
  { key: 'intro_finished', name: 'intro_finished' },
  { key: 'videos_picked', name: 'videos_picked' },
  { key: 'tape_created', name: 'tape_created' },
  { key: 'tape_played', name: 'tape_played' },
  { key: 'copy_made', name: 'export_finished', extra: ` AND ${prop('outcome')} = 'done'` },
] satisfies { key: string; name: EventName; extra?: string }[]

/** Of the devices first opened on a day at least [after] days before the window's end, the share active [after] days later. */
async function returnedAfter(context: MetricContext, span: Span, after: number): Promise<number | null> {
  // A cohort whose day [after] has not ended yet cannot have returned.
  const cohortSpan = {
    start: span.start,
    end: Math.min(span.end, (Math.floor(context.window.now / Day) - after) * Day),
  }
  if (cohortSpan.end <= cohortSpan.start) return null
  const first = within(context, cohortSpan, ['app_opened'], 'f.')
  const platform = context.window.platform === 'all' ? '' : ' AND e.platform = f.platform'
  const row = await context.db
    .prepare(
      `WITH first AS (
         SELECT f.install, f.platform, MIN(f.ts) / ${Day} AS day FROM ${EventTable} f
          WHERE ${first.sql} AND ${prop('days', 'f.')} = '0' GROUP BY f.install
       )
       SELECT COUNT(*) AS size,
              SUM(EXISTS (SELECT 1 FROM ${EventTable} e
                           WHERE e.install = f.install AND e.debug = 0${platform}
                             AND e.ts >= (f.day + ${after}) * ${Day} AND e.ts < (f.day + ${after} + 1) * ${Day})) AS returned
         FROM first f`,
    )
    .bind(...first.params)
    .first<{ size: number; returned: number | null }>()
  return share(row?.returned ?? 0, row?.size ?? 0)
}

/** How many weekly cohorts the retention table shows, whatever the range. */
const CohortWeeks = 8

async function weeklyCohorts(context: MetricContext): Promise<Cohort> {
  const thisWeek = weekIndex(context.window.now)
  const firstWeek = thisWeek - (CohortWeeks - 1)
  const span = { start: weekStart(firstWeek), end: weekStart(thisWeek) + Week }
  const first = within(context, span, ['app_opened'], 'f.')
  const rows = await all<{ cohort: number; week: number; n: number }>(
    context,
    `WITH first AS (
       SELECT f.install, MIN(${weekSql('f.')}) AS cohort FROM ${EventTable} f
        WHERE ${first.sql} AND ${prop('days', 'f.')} = '0' GROUP BY f.install
     )
     SELECT f.cohort AS cohort, ${weekSql('e.')} AS week, COUNT(DISTINCT e.install) AS n
       FROM first f JOIN ${EventTable} e ON e.install = f.install
      WHERE e.debug = 0 AND e.ts >= ? AND e.ts < ?
      GROUP BY f.cohort, week`,
    [...first.params, span.start, span.end],
  )
  const cohorts = Array.from({ length: CohortWeeks }, (_, index) => {
    const cohort = firstWeek + index
    const mine = new Map(rows.filter((row) => row.cohort === cohort).map((row) => [row.week - cohort, row.n]))
    return {
      start: dayLabel(weekStart(cohort)),
      size: mine.get(0) ?? 0,
      returned: Array.from({ length: CohortWeeks }, (_, k) => (cohort + k > thisWeek ? null : (mine.get(k) ?? 0))),
    }
  })
  return { kind: 'cohort', cohorts }
}

async function revenueTotals({ revenuecat, window }: MetricContext): Promise<Tiles> {
  if (revenuecat === null) throw new MetricUnavailable('not_connected')
  const days = (span: Span) => ({ from: dayLabel(span.start), to: dayLabel(span.end - Day) })
  const read = async (chart: RcChart, span: Span, measure?: string): Promise<number> =>
    (await revenuecat.totals(chart, days(span), {}, measure)).total
  try {
    const charts: [string, AnalyticsUnit, RcChart, string | undefined][] = [
      ['revenue', 'usd', RcChart.Revenue, 'revenue'],
      ['purchases', 'count', RcChart.Purchases, undefined],
      ['new_customers', 'count', RcChart.CustomersNew, undefined],
    ]
    const tiles: AnalyticsTile[] = []
    // One after another: RevenueCat's charts are rate limited.
    for (const [key, unit, chart, measure] of charts) {
      tiles.push({
        key,
        unit,
        value: await read(chart, window.current, measure),
        previous: await read(chart, window.previous, measure),
      })
    }
    return { kind: 'tiles', tiles }
  } catch (error) {
    throw new MetricUnavailable('unavailable', error instanceof Error ? error.message : String(error))
  }
}

export const Metrics: Record<AnalyticsMetricId, Metric> = {
  'overview.tiles': async (context) => ({
    kind: 'tiles',
    tiles: await Promise.all([
      tile(context, 'active_devices', 'count', (span) => devices(context, span)),
      tile(context, 'new_devices', 'count', (span) =>
        devices(context, span, ['app_opened'], ` AND ${prop('days')} = '0'`),
      ),
      tile(context, 'tapes_played', 'count', (span) => events(context, span, ['tape_played'])),
      tile(context, 'copies_made', 'count', (span) =>
        events(context, span, ['export_finished'], ` AND ${prop('outcome')} = 'done'`),
      ),
      tile(context, 'purchases', 'count', (span) =>
        events(context, span, ['purchase_finished'], ` AND ${prop('outcome')} = 'bought'`),
      ),
    ]),
  }),
  'overview.activeDevices': async (context) => ({
    kind: 'timeseries',
    buckets: buckets(context),
    series: [{ key: 'active_devices', unit: 'count', values: await dailyDevices(context, []) }],
  }),
  'overview.activation': (context) => funnelOfNew(context, Activation),
  'overview.platforms': (context) => breakdown(context, [], 'platform'),

  'users.tiles': async (context) => ({
    kind: 'tiles',
    tiles: await Promise.all([
      tile(context, 'active_devices', 'count', (span) => devices(context, span)),
      tile(context, 'new_devices', 'count', (span) =>
        devices(context, span, ['app_opened'], ` AND ${prop('days')} = '0'`),
      ),
      tile(context, 'members', 'count', (span) => devices(context, span, [], ` AND standing <> 'guest'`)),
    ]),
  }),
  'users.newDevices': async (context) => ({
    kind: 'timeseries',
    buckets: buckets(context),
    series: [
      {
        key: 'new_devices',
        unit: 'count',
        values: await dailyDevices(context, ['app_opened'], ` AND ${prop('days')} = '0'`),
      },
    ],
  }),
  'users.standing': (context) => breakdown(context, [], 'standing'),
  'users.forms': (context) => breakdown(context, [], 'form'),
  'users.languages': (context) => breakdown(context, [], 'language'),

  'engagement.tiles': async (context) => {
    const perDay = async (span: Span) => {
      const days = Math.round((span.end - span.start) / Day)
      const scope = within(context, span)
      const total = await one(
        context,
        `SELECT SUM(n) AS n FROM (SELECT COUNT(DISTINCT install) AS n FROM ${EventTable} WHERE ${scope.sql} GROUP BY ts / ${Day})`,
        scope.params,
      )
      return total / days
    }
    const monthly = (span: Span) => devices(context, { start: span.end - 28 * Day, end: span.end })
    const sessions = (span: Span) => {
      const scope = within(context, span)
      return one(context, `SELECT COUNT(DISTINCT session) AS n FROM ${EventTable} WHERE ${scope.sql}`, scope.params)
    }
    return {
      kind: 'tiles',
      tiles: await Promise.all([
        tile(context, 'daily_devices', 'ratio', perDay),
        tile(context, 'weekly_devices', 'count', (span) =>
          devices(context, { start: span.end - 7 * Day, end: span.end }),
        ),
        tile(context, 'monthly_devices', 'count', monthly),
        tile(context, 'stickiness', 'percent', async (span) => share(await perDay(span), await monthly(span))),
        tile(context, 'sessions_a_device', 'ratio', async (span) =>
          share(await sessions(span), await devices(context, span)),
        ),
      ]),
    }
  },
  'engagement.daysActive': async (context) => {
    const span = { start: context.window.current.end - 28 * Day, end: context.window.current.end }
    const scope = within(context, span)
    const rows = await all<{ k: number; devices: number }>(
      context,
      `SELECT days AS k, COUNT(*) AS devices
         FROM (SELECT COUNT(DISTINCT ts / ${Day}) AS days FROM ${EventTable} WHERE ${scope.sql} GROUP BY install)
        GROUP BY days ORDER BY days`,
      scope.params,
    )
    return {
      kind: 'breakdown',
      series: [{ key: 'devices', unit: 'count' }],
      rows: rows.map((row) => ({ key: String(row.k), values: { devices: row.devices } })),
    }
  },
  'engagement.topScreens': (context) => breakdown(context, ['screen_view'], prop('screen')),
  'engagement.lastScreens': async (context) => {
    // The last screen of each session: where sessions end.
    const scope = within(context, context.window.current, ['screen_view'])
    const rows = await all<{ k: string; n: number }>(
      context,
      `SELECT k, COUNT(*) AS n FROM (
         SELECT ${prop('screen')} AS k, MAX(ts) FROM ${EventTable} WHERE ${scope.sql} GROUP BY session
       ) GROUP BY k ORDER BY n DESC LIMIT ${MostRows}`,
      scope.params,
    )
    return {
      kind: 'breakdown',
      series: [{ key: 'sessions', unit: 'count' }],
      rows: rows.map((row) => ({ key: row.k, values: { sessions: row.n } })),
    }
  },
  'engagement.deck': async (context) => ({
    kind: 'tiles',
    tiles: await Promise.all([
      tile(context, 'tapes_played', 'count', (span) => events(context, span, ['tape_played'])),
      // A sitting is recorded when the tape comes out, so one the system ended has none.
      tile(context, 'plays_with_a_sitting', 'percent', async (span) =>
        share(await events(context, span, ['deck_session']), await events(context, span, ['tape_played'])),
      ),
      tile(context, 'watched_to_the_end', 'percent', async (span) =>
        share(
          await events(context, span, ['deck_session'], ` AND ${prop('ended')}`),
          await events(context, span, ['deck_session']),
        ),
      ),
      tile(context, 'used_fullscreen', 'percent', async (span) =>
        share(
          await events(context, span, ['deck_session'], ` AND ${prop('fullscreen')}`),
          await events(context, span, ['deck_session']),
        ),
      ),
      tile(context, 'opened_the_remote', 'percent', async (span) =>
        share(
          await events(context, span, ['deck_session'], ` AND ${prop('remote')}`),
          await events(context, span, ['deck_session']),
        ),
      ),
    ]),
  }),
  'engagement.watched': (context) => breakdown(context, ['deck_session'], prop('watched')),

  'retention.days': async (context) => ({
    kind: 'tiles',
    tiles: await Promise.all(
      [1, 7, 30].map((after) =>
        tile(context, `day_${after}`, 'percent', (span) => returnedAfter(context, span, after)),
      ),
    ),
  }),
  'retention.weekly': weeklyCohorts,

  'funnels.activation': (context) => funnelOfNew(context, Activation),
  'funnels.export': (context) =>
    funnelOfAll(context, [
      { key: 'copy_started', name: 'export_started' },
      { key: 'copy_made', name: 'export_finished', extra: ` AND ${prop('outcome')} = 'done'` },
      { key: 'copy_saved', name: 'copy_saved' },
    ]),
  'funnels.exportOutcomes': (context) => breakdown(context, ['export_finished'], prop('outcome')),
  'funnels.exportErrors': (context) =>
    breakdown(context, ['export_finished'], prop('error'), ` AND ${prop('outcome')} = 'failed'`),
  'funnels.store': (context) =>
    funnelOfAll(context, [
      { key: 'store_opened', name: 'store_opened' },
      { key: 'item_viewed', name: 'store_item_viewed' },
      { key: 'purchase_started', name: 'purchase_started' },
      { key: 'bought', name: 'purchase_finished', extra: ` AND ${prop('outcome')} = 'bought'` },
    ]),
  'funnels.doors': (context) => breakdown(context, ['store_opened'], prop('door')),
  'funnels.gates': async (context) => {
    const scope = within(context, context.window.current, ['gate_shown', 'gate_closed'])
    const rows = await all<Record<string, string | number | null>>(
      context,
      `SELECT ${prop('gate')} AS gate,
              SUM(name = 'gate_shown') AS shown,
              SUM(name = 'gate_closed' AND ${prop('outcome')} = 'bought') AS bought,
              SUM(name = 'gate_closed' AND ${prop('outcome')} = 'not_now') AS not_now,
              SUM(name = 'gate_closed' AND ${prop('outcome')} = 'dismissed') AS dismissed
         FROM ${EventTable} WHERE ${scope.sql} GROUP BY gate ORDER BY shown DESC`,
      scope.params,
    )
    return {
      kind: 'table',
      columns: [
        { key: 'gate', unit: 'text' },
        { key: 'shown', unit: 'count' },
        { key: 'bought', unit: 'count' },
        { key: 'not_now', unit: 'count' },
        { key: 'dismissed', unit: 'count' },
      ],
      rows,
    }
  },
  'funnels.promos': async (context) => {
    const scope = within(context, context.window.current, ['promo_shown', 'promo_tapped', 'promo_put_away'])
    const rows = await all<Record<string, string | number | null>>(
      context,
      `SELECT ${prop('promo')} AS promo, ${prop('placement')} AS placement,
              COUNT(DISTINCT CASE WHEN name = 'promo_shown' THEN install END) AS devices,
              SUM(name = 'promo_shown') AS shown,
              SUM(name = 'promo_tapped') AS tapped,
              SUM(name = 'promo_put_away') AS put_away
         FROM ${EventTable} WHERE ${scope.sql}
        GROUP BY promo, placement ORDER BY shown DESC LIMIT ${MostRows}`,
      scope.params,
    )
    return {
      kind: 'table',
      columns: [
        { key: 'promo', unit: 'text' },
        { key: 'placement', unit: 'text' },
        { key: 'devices', unit: 'count' },
        { key: 'shown', unit: 'count' },
        { key: 'tapped', unit: 'count' },
        { key: 'put_away', unit: 'count' },
      ],
      rows,
    }
  },

  'revenue.totals': revenueTotals,
  'revenue.items': (context) =>
    breakdown(context, ['purchase_finished'], prop('item'), ` AND ${prop('outcome')} = 'bought'`),
  'revenue.purchaseOutcomes': (context) => breakdown(context, ['purchase_finished'], prop('outcome')),
  'revenue.purchaseFailures': (context) =>
    breakdown(context, ['purchase_finished'], prop('failure'), ` AND ${prop('outcome')} = 'failed'`),
  'revenue.restores': (context) => breakdown(context, ['restore_finished'], prop('outcome')),
  'revenue.experiments': async (context) => {
    // Installs per arm, the denominator of an experiment's results: the arms ride on `app_opened`.
    const scope = within(context, context.window.current, ['app_opened'])
    const rows = await all<Record<string, string | number | null>>(
      context,
      `SELECT arm.key AS experiment, arm.value AS arm, COUNT(DISTINCT install) AS devices
         FROM ${EventTable}, json_each(${prop('arms')}) AS arm
        WHERE ${scope.sql}
        GROUP BY experiment, arm ORDER BY experiment, arm LIMIT ${MostRows * 2}`,
      scope.params,
    )
    return {
      kind: 'table',
      columns: [
        { key: 'experiment', unit: 'text' },
        { key: 'arm', unit: 'text' },
        { key: 'devices', unit: 'count' },
      ],
      rows,
    }
  },

  'features.look': (context) =>
    flags(context, 'look_saved', ['tracking', 'wear', 'speed', 'shape', 'glass', 'format', 'reset']),
  'features.label': (context) => flags(context, 'label_saved', ['title', 'sleeve', 'artwork', 'date']),
  'features.exportQuality': (context) => breakdown(context, ['export_started'], prop('quality')),
  'features.exportOptions': (context) => flags(context, 'export_started', ['text', 'watermark']),
  'features.edits': (context) => breakdown(context, ['tape_edited'], prop('action')),
  'features.settings': (context) =>
    breakdown(context, ['setting_changed'], `${prop('key')} || ' = ' || ${prop('value')}`),
  'features.deckStyles': (context) => breakdown(context, ['deck_style_changed'], prop('value')),
  'features.soundSets': (context) => breakdown(context, ['sound_set_changed'], prop('value')),
  'features.appIcons': (context) => breakdown(context, ['app_icon_changed'], prop('value')),

  'platform.versions': (context) => breakdown(context, [], `version || ' (' || build || ')'`),
  'platform.os': (context) => breakdown(context, [], `platform || ' ' || os`),
  'platform.failures': async (context) => ({
    kind: 'timeseries',
    buckets: buckets(context),
    series: [
      { key: 'playback_failed', unit: 'count', values: await dailyEvents(context, ['playback_failed']) },
      {
        key: 'copy_failed',
        unit: 'count',
        values: await dailyEvents(context, ['export_finished'], ` AND ${prop('outcome')} = 'failed'`),
      },
    ],
  }),
  'platform.devices': async (context) => {
    const scope = within(context, context.window.current)
    const rows = await all<Record<string, string | number | null>>(
      context,
      `SELECT model, platform,
              COUNT(DISTINCT install) AS devices,
              SUM(name = 'tape_played') AS plays,
              SUM(name = 'playback_failed') AS playback_failed,
              SUM(name = 'export_started') AS copies,
              SUM(name = 'export_finished' AND ${prop('outcome')} = 'failed') AS copy_failed
         FROM ${EventTable} WHERE ${scope.sql}
        GROUP BY model, platform ORDER BY devices DESC LIMIT ${MostRows}`,
      scope.params,
    )
    return {
      kind: 'table',
      columns: [
        { key: 'model', unit: 'text' },
        { key: 'platform', unit: 'text' },
        { key: 'devices', unit: 'count' },
        { key: 'plays', unit: 'count' },
        { key: 'playback_failed', unit: 'count' },
        { key: 'copies', unit: 'count' },
        { key: 'copy_failed', unit: 'count' },
      ],
      rows,
    }
  },
}
