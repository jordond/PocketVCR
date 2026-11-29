import type { AnalyticsMetricId } from '@pocketvcr/shared'
import { DayMs, utcDay, WeekMs } from '../../../lib/time'
import { type Span, WeekShift, weekIndex, weekStart } from '../analytics.window'
import type { Cohort, Metric, MetricContext } from './metric'
import { tile } from './shapes'
import { type Alias, all, type Clause, eventTable, identifier, int, nothing, propIs, share, sql, within } from './sql'

/**
 * Builds the SQL of `weekIndex` for the column `ts` of `alias`.
 */
const weekOf = (alias: Alias): Clause => sql`((${identifier(alias)}.ts + ${int(WeekShift)}) / ${int(WeekMs)})`

/**
 * Takes the devices first opened on a day at least `after` days before the window's end, and
 * returns the share that was active `after` days later.
 */
async function returnedAfter(context: MetricContext, span: Span, after: number): Promise<number | null> {
  // A cohort whose day `after` has not ended yet cannot have returned.
  const cohortSpan = {
    start: span.start,
    end: Math.min(span.end, (Math.floor(context.window.now / DayMs) - after) * DayMs),
  }
  if (cohortSpan.end <= cohortSpan.start) return null
  const first = within(context, cohortSpan, ['app_opened'], propIs('days', '0', 'f'), 'f')
  const platform = context.window.platform === 'all' ? nothing : sql` AND e.platform = f.platform`
  const day = int(DayMs)
  const query = sql`WITH first AS (
         SELECT f.install, f.platform, MIN(f.ts) / ${day} AS day FROM ${eventTable} f
          WHERE ${first} GROUP BY f.install
       )
       SELECT COUNT(*) AS size,
              SUM(EXISTS (SELECT 1 FROM ${eventTable} e
                           WHERE e.install = f.install AND e.debug = 0${platform}
                             AND e.ts >= (f.day + ${int(after)}) * ${day}
                             AND e.ts < (f.day + ${int(after)} + 1) * ${day})) AS returned
         FROM first f`
  const row = await context.db
    .prepare(query.sql)
    .bind(...query.params)
    .first<{ size: number; returned: number | null }>()
  return share(row?.returned ?? 0, row?.size ?? 0)
}

/**
 * Number of weekly cohorts the retention table shows, whatever the range.
 */
const CohortWeeks = 8

async function weeklyCohorts(context: MetricContext): Promise<Cohort> {
  const thisWeek = weekIndex(context.window.now)
  const firstWeek = thisWeek - (CohortWeeks - 1)
  const span = { start: weekStart(firstWeek), end: weekStart(thisWeek) + WeekMs }
  const first = within(context, span, ['app_opened'], propIs('days', '0', 'f'), 'f')
  const rows = await all<{ cohort: number; week: number; n: number }>(
    context,
    sql`WITH first AS (
       SELECT f.install, MIN(${weekOf('f')}) AS cohort FROM ${eventTable} f
        WHERE ${first} GROUP BY f.install
     )
     SELECT f.cohort AS cohort, ${weekOf('e')} AS week, COUNT(DISTINCT e.install) AS n
       FROM first f JOIN ${eventTable} e ON e.install = f.install
      WHERE e.debug = 0 AND e.ts >= ${span.start} AND e.ts < ${span.end}
      GROUP BY f.cohort, week`,
  )
  const cohorts = Array.from({ length: CohortWeeks }, (_, index) => {
    const cohort = firstWeek + index
    const mine = new Map(rows.filter((row) => row.cohort === cohort).map((row) => [row.week - cohort, row.n]))
    return {
      start: utcDay(weekStart(cohort)),
      size: mine.get(0) ?? 0,
      returned: Array.from({ length: CohortWeeks }, (_, k) => (cohort + k > thisWeek ? null : (mine.get(k) ?? 0))),
    }
  })
  return { kind: 'cohort', cohorts }
}

export const retentionMetrics: Record<Extract<AnalyticsMetricId, `retention.${string}`>, Metric> = {
  'retention.days': async (context) => ({
    kind: 'tiles',
    tiles: await Promise.all(
      [1, 7, 30].map((after) =>
        tile(context, `day_${after}`, 'percent', (span) => returnedAfter(context, span, after)),
      ),
    ),
  }),
  'retention.weekly': weeklyCohorts,
}
