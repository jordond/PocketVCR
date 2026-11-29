import type { AnalyticsTile, AnalyticsUnit, EventName } from '@pocketvcr/shared'
import { DayMs, utcDay } from '../../../lib/time'
import { daysOf, type Span } from '../analytics.window'
import type { Breakdown, Funnel, MetricContext } from './metric'
import {
  all,
  type Clause,
  devices,
  eventTable,
  int,
  join,
  newDevices,
  nothing,
  one,
  prop,
  propIs,
  sql,
  within,
} from './sql'

/**
 * Builds a tile from one number per span: this window's and the previous window's.
 */
export async function tile(
  context: MetricContext,
  key: string,
  unit: AnalyticsUnit,
  read: (span: Span) => Promise<number | null>,
): Promise<AnalyticsTile> {
  const [value, previous] = await Promise.all([read(context.window.current), read(context.window.previous)])
  return { key, unit, value, previous }
}

/**
 * Builds tiles from one read per span that answers every tile's number at once, for tiles that
 * share their counts. Returns the tiles in the order of `units`.
 */
export async function tilesOf<Key extends string>(
  context: MetricContext,
  units: Readonly<Record<Key, AnalyticsUnit>>,
  read: (span: Span) => Promise<Record<Key, number | null>>,
): Promise<AnalyticsTile[]> {
  const [current, previous] = await Promise.all([read(context.window.current), read(context.window.previous)])
  return (Object.keys(units) as Key[]).map((key) => ({
    key,
    unit: units[key],
    value: current[key],
    previous: previous[key],
  }))
}

export const activeDevicesTile = (context: MetricContext): Promise<AnalyticsTile> =>
  tile(context, 'active_devices', 'count', (span) => devices(context, span))

export const newDevicesTile = (context: MetricContext): Promise<AnalyticsTile> =>
  tile(context, 'new_devices', 'count', (span) => devices(context, span, ['app_opened'], propIs('days', '0')))

export const MostRows = 50

/**
 * Groups events of `names` that meet `where` by `expression`. Returns the event count and the
 * device count for each group, busiest first.
 */
export async function breakdown(
  context: MetricContext,
  names: readonly EventName[],
  expression: Clause,
  where: Clause = nothing,
): Promise<Breakdown> {
  const rows = await all<{ k: string | number | null; events: number; devices: number }>(
    context,
    sql`SELECT ${expression} AS k, COUNT(*) AS events, COUNT(DISTINCT install) AS devices
       FROM ${eventTable} WHERE ${within(context, context.window.current, names, where)}
      GROUP BY k ORDER BY devices DESC, events DESC LIMIT ${int(MostRows)}`,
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

/**
 * Counts, for events of `name` that carry flags, the devices and the events that had each flag set.
 * Names the columns by the flag's position in `keys`, so no key becomes SQL text.
 */
export async function flags(context: MetricContext, name: EventName, keys: readonly string[]): Promise<Breakdown> {
  const columns = keys.flatMap((key, index) => [
    sql`COUNT(DISTINCT CASE WHEN ${prop(key)} THEN install END) AS devices_${int(index)}`,
    sql`SUM(CASE WHEN ${prop(key)} THEN 1 ELSE 0 END) AS events_${int(index)}`,
  ])
  const [row] = await all<Record<string, number | null>>(
    context,
    sql`SELECT ${join(columns, ', ')} FROM ${eventTable} WHERE ${within(context, context.window.current, [name])}`,
  )
  return {
    kind: 'breakdown',
    series: [
      { key: 'devices', unit: 'count' },
      { key: 'events', unit: 'count' },
    ],
    rows: keys
      .map((key, index) => ({
        key,
        values: { devices: row?.[`devices_${index}`] ?? 0, events: row?.[`events_${index}`] ?? 0 },
      }))
      .sort((a, b) => b.values.devices - a.values.devices),
  }
}

/**
 * Builds one daily series from `(day, n)` rows, with zero for a day that has no row.
 */
function daily(span: Span, rows: { day: number; n: number }[]): number[] {
  const byDay = new Map(rows.map((row) => [row.day, row.n]))
  return daysOf(span).map((start) => byDay.get(start / DayMs) ?? 0)
}

export async function dailyDevices(
  context: MetricContext,
  names: readonly EventName[],
  where: Clause = nothing,
): Promise<number[]> {
  const rows = await all<{ day: number; n: number }>(
    context,
    sql`SELECT ts / ${int(DayMs)} AS day, COUNT(DISTINCT install) AS n
          FROM ${eventTable} WHERE ${within(context, context.window.current, names, where)} GROUP BY day`,
  )
  return daily(context.window.current, rows)
}

export async function dailyEvents(
  context: MetricContext,
  names: readonly EventName[],
  where: Clause = nothing,
): Promise<number[]> {
  const rows = await all<{ day: number; n: number }>(
    context,
    sql`SELECT ts / ${int(DayMs)} AS day, COUNT(*) AS n
          FROM ${eventTable} WHERE ${within(context, context.window.current, names, where)} GROUP BY day`,
  )
  return daily(context.window.current, rows)
}

export const buckets = (context: MetricContext): string[] => daysOf(context.window.current).map(utcDay)

/**
 * Builds a funnel over the devices that are new in the window, counting how many did each of
 * `steps` in it. Step order is not enforced: a device that did a later step without an earlier one
 * counts at the later step.
 */
export async function funnelOfNew(context: MetricContext, steps: readonly FunnelStep[]): Promise<Funnel> {
  const span = context.window.current
  const cohort = newDevices(context, span)
  const counts = await Promise.all(
    steps.map((step) =>
      one(
        context,
        sql`SELECT COUNT(DISTINCT install) AS n FROM ${eventTable}
          WHERE ${within(context, span, [step.name], step.where)} AND install IN (${cohort})`,
      ),
    ),
  )
  const size = await one(context, sql`SELECT COUNT(*) AS n FROM (${cohort})`)
  return {
    kind: 'funnel',
    steps: [
      { key: 'new_devices', count: size },
      ...steps.map((step, index) => ({ key: step.key, count: counts[index] ?? 0 })),
    ],
  }
}

/**
 * Builds a funnel over every device active in the window.
 */
export async function funnelOfAll(context: MetricContext, steps: readonly FunnelStep[]): Promise<Funnel> {
  const counts = await Promise.all(
    steps.map((step) => devices(context, context.window.current, [step.name], step.where)),
  )
  return { kind: 'funnel', steps: steps.map((step, index) => ({ key: step.key, count: counts[index] ?? 0 })) }
}

/**
 * One funnel step: the devices that sent `name`, among the rows that meet `where`.
 */
type FunnelStep = { key: string; name: EventName; where?: Clause }

export const Activation: readonly FunnelStep[] = [
  { key: 'intro_finished', name: 'intro_finished' },
  { key: 'videos_picked', name: 'videos_picked' },
  { key: 'tape_created', name: 'tape_created' },
  { key: 'tape_played', name: 'tape_played' },
  { key: 'copy_made', name: 'export_finished', where: propIs('outcome', 'done') },
]
