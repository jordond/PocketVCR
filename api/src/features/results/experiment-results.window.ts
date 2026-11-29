import type { ExperimentResultsState } from '@pocketvcr/shared'
import { AppError, ErrorCode } from '../../errors'
import { DayMs, utcDay } from '../../lib/time'

/**
 * Longest window read, in days. RevenueCat's docs give no limit on a daily chart's range. A year is
 * assumed to be within it, and is longer than any test should run.
 */
export const MaxWindowDays = 366

/**
 * Cache time for a window that includes today, since RevenueCat's numbers for today still move.
 */
export const InProgressTtlSeconds = 3_600
export const FinishedTtlSeconds = 86_400

/**
 * KV's shortest expiry. Also the hold for `upstream` and for a `rate_limited` that
 * named no longer wait.
 */
export const BriefHoldSeconds = 60
/**
 * Hold for `unauthorized`. Fixing the key means pushing a secret, which takes the operator minutes,
 * and Refresh skips the hold.
 */
const RefusedHoldSeconds = 300
/**
 * Hold for `no_segment` and `unmatched`. RevenueCat offers the attribute's segment only once
 * customers in production carry it, and its numbers lag by hours, so asking again sooner than an
 * hour learns nothing and spends calls on every view. Refresh skips the hold, once a minute.
 */
const NoSplitHoldSeconds = 3_600

/**
 * Returns how long to keep an answer. `ok` is kept for `windowTtl`, or an hour whenever
 * RevenueCat marks a day incomplete. A failure is kept briefly, so views in the meantime call
 * nothing (`rate_limited` for its Retry-After). `not_connected` is not kept, since it costs no
 * call. Null means not kept.
 */
export function holdSeconds(
  answer: { state: ExperimentResultsState; incompleteFrom: string | null; retryAfterSeconds: number | null },
  windowTtl: number,
): number | null {
  switch (answer.state) {
    case 'ok':
      return answer.incompleteFrom === null ? windowTtl : InProgressTtlSeconds
    case 'rate_limited':
      return Math.max(BriefHoldSeconds, answer.retryAfterSeconds ?? 0)
    case 'upstream':
      return BriefHoldSeconds
    case 'unauthorized':
      return RefusedHoldSeconds
    case 'no_segment':
    case 'unmatched':
      return NoSplitHoldSeconds
    case 'not_connected':
      return null
  }
}

const epochOf = (day: string): number => Date.parse(`${day}T00:00:00Z`)

type ResultsWindow = { from: string; to: string; ttlSeconds: number }

/**
 * Returns the days to read, UTC, both included. `to` is today unless an earlier day is asked for,
 * and never after today. `from` is the day the first version carrying the experiment was published
 * unless another is asked for, and is moved up so the window is at most `MaxWindowDays`. A `from`
 * after `to` gets a 400.
 */
export function resultsWindow(
  asked: { from?: string | undefined; to?: string | undefined },
  firstPublishedAt: number,
  now: number,
): ResultsWindow {
  const today = utcDay(now)
  const to = asked.to === undefined || asked.to > today ? today : asked.to
  const from = asked.from ?? (utcDay(firstPublishedAt) > to ? to : utcDay(firstPublishedAt))
  if (from > to) throw new AppError(ErrorCode.BadRequest, `from (${from}) is after to (${to})`, 400)
  const earliest = utcDay(epochOf(to) - (MaxWindowDays - 1) * DayMs)
  return {
    from: from < earliest ? earliest : from,
    to,
    ttlSeconds: to === today ? InProgressTtlSeconds : FinishedTtlSeconds,
  }
}
