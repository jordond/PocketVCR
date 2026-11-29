import { type AnalyticsPlatform, type AnalyticsRange, AnalyticsRangeDays } from '@pocketvcr/shared'
import { DayMs, WeekMs } from '../../lib/time'

/**
 * Epoch milliseconds, `end` exclusive.
 */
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
  const end = (Math.floor(now / DayMs) + 1) * DayMs
  const start = end - days * DayMs
  return { now, current: { start, end }, previous: { start: start - days * DayMs, end: start }, days, platform }
}

/**
 * Each day of `span`, as its start in epoch milliseconds.
 */
export const daysOf = (span: Span): number[] =>
  Array.from({ length: Math.round((span.end - span.start) / DayMs) }, (_, index) => span.start + index * DayMs)

/**
 * Weeks run Monday to Sunday, UTC: 1970-01-01 was a Thursday, so the count is moved by three days.
 */
export const WeekShift = 3 * DayMs
export const weekIndex = (ms: number): number => Math.floor((ms + WeekShift) / WeekMs)
export const weekStart = (index: number): number => index * WeekMs - WeekShift
