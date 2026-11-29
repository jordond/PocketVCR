import type { AnalyticsMetricId, AnalyticsTile, AnalyticsUnit } from '@pocketvcr/shared'
import { RcChart } from '../../../lib/revenuecat-charts'
import { DayMs, utcDay } from '../../../lib/time'
import type { Span } from '../analytics.window'
import { type Metric, type MetricContext, MetricUnavailable, type Tiles } from './metric'
import { breakdown, MostRows } from './shapes'
import { all, eventTable, int, prop, propIs, sql, within } from './sql'

async function revenueTotals({ revenuecat, window }: MetricContext): Promise<Tiles> {
  if (revenuecat === null) throw new MetricUnavailable('not_connected')
  const days = (span: Span) => ({ from: utcDay(span.start), to: utcDay(span.end - DayMs) })
  const read = async (chart: RcChart, span: Span, measure?: string): Promise<number> =>
    (await revenuecat.totals(chart, days(span), {}, measure)).total
  try {
    const charts: [string, AnalyticsUnit, RcChart, string | undefined][] = [
      ['revenue', 'usd', RcChart.Revenue, 'revenue'],
      ['purchases', 'count', RcChart.Purchases, undefined],
      ['new_customers', 'count', RcChart.CustomersNew, undefined],
    ]
    const tiles: AnalyticsTile[] = []
    // Reads the charts one after another, because RevenueCat rate limits them.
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

export const revenueMetrics: Record<Extract<AnalyticsMetricId, `revenue.${string}`>, Metric> = {
  'revenue.totals': revenueTotals,
  'revenue.items': (context) => breakdown(context, ['purchase_finished'], prop('item'), propIs('outcome', 'bought')),
  'revenue.purchaseOutcomes': (context) => breakdown(context, ['purchase_finished'], prop('outcome')),
  'revenue.purchaseFailures': (context) =>
    breakdown(context, ['purchase_finished'], prop('failure'), propIs('outcome', 'failed')),
  'revenue.restores': (context) => breakdown(context, ['restore_finished'], prop('outcome')),
  'revenue.experiments': async (context) => {
    // Counts installs per arm, the denominator of an experiment's results. The arms
    // ride on `app_opened`.
    const scope = within(context, context.window.current, ['app_opened'])
    const rows = await all<Record<string, string | number | null>>(
      context,
      sql`SELECT arm.key AS experiment, arm.value AS arm, COUNT(DISTINCT install) AS devices
         FROM ${eventTable}, json_each(${prop('arms')}) AS arm
        WHERE ${scope}
        GROUP BY experiment, arm ORDER BY experiment, arm LIMIT ${int(MostRows * 2)}`,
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
}
