import { type AnalyticsPlatform, type AnalyticsRange, AnalyticsRangeDays } from '@pocketvcr/shared'

export const Day = 24 * 60 * 60 * 1000
export const Week = 7 * Day

/** Epoch milliseconds, `end` exclusive. */
export type Span = { start: number; end: number }

/**
 * What a metric is computed for: the window, the one before it of the same length, and the platform.
 * Days are UTC. The window ends with today, which is part of a day until midnight UTC.
 */
export type MetricWindow = {
  now: number
  current: Span
  previous: Span
  days: number
  platform: AnalyticsPlatform
}

export function windowOf(range: AnalyticsRange, platform: AnalyticsPlatform, now: number): MetricWindow {
  const days = AnalyticsRangeDays[range]
  const end = (Math.floor(now / Day) + 1) * Day
  const start = end - days * Day
  return { now, current: { start, end }, previous: { start: start - days * Day, end: start }, days, platform }
}

/** A UTC day as `YYYY-MM-DD`. */
export const dayLabel = (ms: number): string => new Date(ms).toISOString().slice(0, 10)

/** Each day of [span], as its start in epoch milliseconds. */
export const daysOf = (span: Span): number[] =>
  Array.from({ length: Math.round((span.end - span.start) / Day) }, (_, index) => span.start + index * Day)

/** Weeks run Monday to Sunday, UTC: 1970-01-01 was a Thursday, so the count is moved by three days. */
const WeekShift = 3 * Day
export const weekIndex = (ms: number): number => Math.floor((ms + WeekShift) / Week)
export const weekStart = (index: number): number => index * Week - WeekShift
/** The SQL of [weekIndex] for the column `ts`, qualified by [table]. */
export const weekSql = (table = ''): string => `((${table}ts + ${WeekShift}) / ${Week})`
