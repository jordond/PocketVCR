import type { AnalyticsMetricId } from '@pocketvcr/shared'
import type { Metric } from './metric'
import { breakdown, buckets, dailyEvents, MostRows } from './shapes'
import { all, eventTable, int, propIs, sql, within } from './sql'

export const platformMetrics: Record<Extract<AnalyticsMetricId, `platform.${string}`>, Metric> = {
  'platform.versions': (context) => breakdown(context, [], sql`version || ' (' || build || ')'`),
  'platform.os': (context) => breakdown(context, [], sql`platform || ' ' || os`),
  'platform.failures': async (context) => ({
    kind: 'timeseries',
    buckets: buckets(context),
    series: [
      { key: 'playback_failed', unit: 'count', values: await dailyEvents(context, ['playback_failed']) },
      {
        key: 'copy_failed',
        unit: 'count',
        values: await dailyEvents(context, ['export_finished'], propIs('outcome', 'failed')),
      },
    ],
  }),
  'platform.devices': async (context) => {
    const scope = within(context, context.window.current)
    const rows = await all<Record<string, string | number | null>>(
      context,
      sql`SELECT model, platform,
              COUNT(DISTINCT install) AS devices,
              SUM(name = ${'tape_played'}) AS plays,
              SUM(name = ${'playback_failed'}) AS playback_failed,
              SUM(name = ${'export_started'}) AS copies,
              SUM(name = ${'export_finished'} AND ${propIs('outcome', 'failed')}) AS copy_failed
         FROM ${eventTable} WHERE ${scope}
        GROUP BY model, platform ORDER BY devices DESC LIMIT ${int(MostRows)}`,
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
