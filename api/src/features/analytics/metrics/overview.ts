import type { AnalyticsMetricId } from '@pocketvcr/shared'
import type { Metric } from './metric'
import {
  Activation,
  activeDevicesTile,
  breakdown,
  buckets,
  dailyDevices,
  funnelOfNew,
  newDevicesTile,
  tile,
} from './shapes'
import { events, propIs, sql } from './sql'

export const overviewMetrics: Record<Extract<AnalyticsMetricId, `overview.${string}`>, Metric> = {
  'overview.tiles': async (context) => ({
    kind: 'tiles',
    tiles: await Promise.all([
      activeDevicesTile(context),
      newDevicesTile(context),
      tile(context, 'tapes_played', 'count', (span) => events(context, span, ['tape_played'])),
      tile(context, 'copies_made', 'count', (span) =>
        events(context, span, ['export_finished'], propIs('outcome', 'done')),
      ),
      tile(context, 'purchases', 'count', (span) =>
        events(context, span, ['purchase_finished'], propIs('outcome', 'bought')),
      ),
    ]),
  }),
  'overview.activeDevices': async (context) => ({
    kind: 'timeseries',
    buckets: buckets(context),
    series: [{ key: 'active_devices', unit: 'count', values: await dailyDevices(context, []) }],
  }),
  'overview.activation': (context) => funnelOfNew(context, Activation),
  'overview.platforms': (context) => breakdown(context, [], sql`platform`),
}
