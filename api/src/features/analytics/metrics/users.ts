import type { AnalyticsMetricId } from '@pocketvcr/shared'
import type { Metric } from './metric'
import { activeDevicesTile, breakdown, buckets, dailyDevices, newDevicesTile, tile } from './shapes'
import { devices, propIs, sql } from './sql'

export const usersMetrics: Record<Extract<AnalyticsMetricId, `users.${string}`>, Metric> = {
  'users.tiles': async (context) => ({
    kind: 'tiles',
    tiles: await Promise.all([
      activeDevicesTile(context),
      newDevicesTile(context),
      tile(context, 'members', 'count', (span) => devices(context, span, [], sql`standing <> ${'guest'}`)),
    ]),
  }),
  'users.newDevices': async (context) => ({
    kind: 'timeseries',
    buckets: buckets(context),
    series: [
      {
        key: 'new_devices',
        unit: 'count',
        values: await dailyDevices(context, ['app_opened'], propIs('days', '0')),
      },
    ],
  }),
  'users.standing': (context) => breakdown(context, [], sql`standing`),
  'users.forms': (context) => breakdown(context, [], sql`form`),
  'users.languages': (context) => breakdown(context, [], sql`language`),
}
