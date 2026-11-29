import type { AnalyticsMetricId } from '@pocketvcr/shared'
import type { Metric } from './metric'
import { Activation, breakdown, funnelOfAll, funnelOfNew, MostRows } from './shapes'
import { all, eventTable, int, prop, propIs, sql, within } from './sql'

export const funnelsMetrics: Record<Extract<AnalyticsMetricId, `funnels.${string}`>, Metric> = {
  'funnels.activation': (context) => funnelOfNew(context, Activation),
  'funnels.export': (context) =>
    funnelOfAll(context, [
      { key: 'copy_started', name: 'export_started' },
      { key: 'copy_made', name: 'export_finished', where: propIs('outcome', 'done') },
      { key: 'copy_saved', name: 'copy_saved' },
    ]),
  'funnels.exportOutcomes': (context) => breakdown(context, ['export_finished'], prop('outcome')),
  'funnels.exportErrors': (context) =>
    breakdown(context, ['export_finished'], prop('error'), propIs('outcome', 'failed')),
  'funnels.store': (context) =>
    funnelOfAll(context, [
      { key: 'store_opened', name: 'store_opened' },
      { key: 'item_viewed', name: 'store_item_viewed' },
      { key: 'purchase_started', name: 'purchase_started' },
      { key: 'bought', name: 'purchase_finished', where: propIs('outcome', 'bought') },
    ]),
  'funnels.doors': (context) => breakdown(context, ['store_opened'], prop('door')),
  'funnels.gates': async (context) => {
    const scope = within(context, context.window.current, ['gate_shown', 'gate_closed'])
    const rows = await all<Record<string, string | number | null>>(
      context,
      sql`SELECT ${prop('gate')} AS gate,
              SUM(name = ${'gate_shown'}) AS shown,
              SUM(name = ${'gate_closed'} AND ${propIs('outcome', 'bought')}) AS bought,
              SUM(name = ${'gate_closed'} AND ${propIs('outcome', 'not_now')}) AS not_now,
              SUM(name = ${'gate_closed'} AND ${propIs('outcome', 'dismissed')}) AS dismissed
         FROM ${eventTable} WHERE ${scope} GROUP BY gate ORDER BY shown DESC`,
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
      sql`SELECT ${prop('promo')} AS promo, ${prop('placement')} AS placement,
              COUNT(DISTINCT CASE WHEN name = ${'promo_shown'} THEN install END) AS devices,
              SUM(name = ${'promo_shown'}) AS shown,
              SUM(name = ${'promo_tapped'}) AS tapped,
              SUM(name = ${'promo_put_away'}) AS put_away
         FROM ${eventTable} WHERE ${scope}
        GROUP BY promo, placement ORDER BY shown DESC LIMIT ${int(MostRows)}`,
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
}
