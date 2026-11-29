import type { AnalyticsMetricId } from '@pocketvcr/shared'
import { DayMs } from '../../../lib/time'
import type { Span } from '../analytics.window'
import type { Metric } from './metric'
import { breakdown, MostRows, tilesOf } from './shapes'
import { all, devices, events, eventTable, int, one, prop, share, sql, within } from './sql'

export const engagementMetrics: Record<Extract<AnalyticsMetricId, `engagement.${string}`>, Metric> = {
  'engagement.tiles': async (context) => {
    const perDay = async (span: Span) => {
      const days = Math.round((span.end - span.start) / DayMs)
      const total = await one(
        context,
        sql`SELECT SUM(n) AS n FROM (
              SELECT COUNT(DISTINCT install) AS n FROM ${eventTable} WHERE ${within(context, span)} GROUP BY ts / ${int(DayMs)}
            )`,
      )
      return total / days
    }
    const sessions = (span: Span) =>
      one(context, sql`SELECT COUNT(DISTINCT session) AS n FROM ${eventTable} WHERE ${within(context, span)}`)
    const units = {
      daily_devices: 'ratio',
      weekly_devices: 'count',
      monthly_devices: 'count',
      stickiness: 'percent',
      sessions_a_device: 'ratio',
    } as const
    return {
      kind: 'tiles',
      tiles: await tilesOf(context, units, async (span) => {
        const [daily, weekly, monthly, sittings, active] = await Promise.all([
          perDay(span),
          devices(context, { start: span.end - 7 * DayMs, end: span.end }),
          devices(context, { start: span.end - 28 * DayMs, end: span.end }),
          sessions(span),
          devices(context, span),
        ])
        return {
          daily_devices: daily,
          weekly_devices: weekly,
          monthly_devices: monthly,
          stickiness: share(daily, monthly),
          sessions_a_device: share(sittings, active),
        }
      }),
    }
  },
  'engagement.daysActive': async (context) => {
    const span = { start: context.window.current.end - 28 * DayMs, end: context.window.current.end }
    const rows = await all<{ k: number; devices: number }>(
      context,
      sql`SELECT days AS k, COUNT(*) AS devices
         FROM (
           SELECT COUNT(DISTINCT ts / ${int(DayMs)}) AS days FROM ${eventTable} WHERE ${within(context, span)} GROUP BY install
         )
        GROUP BY days ORDER BY days`,
    )
    return {
      kind: 'breakdown',
      series: [{ key: 'devices', unit: 'count' }],
      rows: rows.map((row) => ({ key: String(row.k), values: { devices: row.devices } })),
    }
  },
  'engagement.topScreens': (context) => breakdown(context, ['screen_view'], prop('screen')),
  'engagement.lastScreens': async (context) => {
    // Finds the last screen of each session, where the session ends. SQLite takes the bare column
    // `k` from the row that holds `MAX(ts)`.
    const rows = await all<{ k: string; n: number }>(
      context,
      sql`SELECT k, COUNT(*) AS n FROM (
         SELECT ${prop('screen')} AS k, MAX(ts) FROM ${eventTable}
          WHERE ${within(context, context.window.current, ['screen_view'])} GROUP BY session
       ) GROUP BY k ORDER BY n DESC LIMIT ${int(MostRows)}`,
    )
    return {
      kind: 'breakdown',
      series: [{ key: 'sessions', unit: 'count' }],
      rows: rows.map((row) => ({ key: row.k, values: { sessions: row.n } })),
    }
  },
  'engagement.deck': async (context) => {
    const units = {
      tapes_played: 'count',
      plays_with_a_sitting: 'percent',
      watched_to_the_end: 'percent',
      used_fullscreen: 'percent',
      opened_the_remote: 'percent',
    } as const
    return {
      kind: 'tiles',
      tiles: await tilesOf(context, units, async (span) => {
        const [plays, sittings, ended, fullscreen, remote] = await Promise.all([
          events(context, span, ['tape_played']),
          events(context, span, ['deck_session']),
          events(context, span, ['deck_session'], prop('ended')),
          events(context, span, ['deck_session'], prop('fullscreen')),
          events(context, span, ['deck_session'], prop('remote')),
        ])
        return {
          tapes_played: plays,
          // A sitting is recorded when the tape comes out, so a play the system ended has none.
          plays_with_a_sitting: share(sittings, plays),
          watched_to_the_end: share(ended, sittings),
          used_fullscreen: share(fullscreen, sittings),
          opened_the_remote: share(remote, sittings),
        }
      }),
    }
  },
  'engagement.watched': (context) => breakdown(context, ['deck_session'], prop('watched')),
}
