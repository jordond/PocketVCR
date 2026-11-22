import type { ExperimentResultsState } from '@pocketvcr/shared'
import { AppError, ErrorCode } from '../../errors'

/**
 * The longest window read, in days. RevenueCat's docs give no limit on a daily chart's range; a year
 * is assumed to be inside it (docs/api.md, "Results"), and is longer than any test should run.
 */
export const MaxWindowDays = 366

/** How long a window that includes today is cached: RevenueCat's numbers for today still move. */
export const InProgressTtlSeconds = 3_600
/** How long a window of finished days is cached. */
export const FinishedTtlSeconds = 86_400

/** KV's shortest expiry, and how long `upstream` and a `rate_limited` that named no longer wait are held. */
export const BriefHoldSeconds = 60
/** How long `unauthorized` is held: a new key is a secret pushed, minutes of the owner's, and Refresh skips it. */
export const RefusedHoldSeconds = 300
/**
 * How long `no_segment` and `unmatched` are held. RevenueCat offers the attribute's segment only once
 * customers in production carry it, and its numbers lag by hours, so asking again sooner than an hour
 * learns nothing and spends calls on every view; Refresh skips the hold, once a minute.
 */
export const NoSplitHoldSeconds = 3_600

/**
 * How long an answer is kept: `ok` for [windowTtl], but an hour whenever RevenueCat marks a day
 * incomplete; a failure briefly, so views in the meantime call nothing (`rate_limited` for its
 * Retry-After); `not_connected` not at all, since it costs no call. Null is not kept.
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

const DayMs = 86_400_000

/** [epochMs]'s day, UTC, as `YYYY-MM-DD`. */
export const dayOf = (epochMs: number): string => new Date(epochMs).toISOString().slice(0, 10)

const epochOf = (day: string): number => Date.parse(`${day}T00:00:00Z`)

export type ResultsWindow = { from: string; to: string; ttlSeconds: number }

/**
 * The days to read, UTC, both included. `to` is today unless an earlier day is asked for, and never
 * after today. `from` is the day the first version carrying the experiment was published unless
 * another is asked for, and is moved up so the window is at most [MaxWindowDays]. A `from` after
 * `to` is a 400.
 */
export function resultsWindow(
  asked: { from?: string | undefined; to?: string | undefined },
  firstPublishedAt: number,
  now: number,
): ResultsWindow {
  const today = dayOf(now)
  const to = asked.to === undefined || asked.to > today ? today : asked.to
  const from = asked.from ?? (dayOf(firstPublishedAt) > to ? to : dayOf(firstPublishedAt))
  if (from > to) throw new AppError(ErrorCode.BadRequest, `from (${from}) is after to (${to})`, 400)
  const earliest = dayOf(epochOf(to) - (MaxWindowDays - 1) * DayMs)
  return {
    from: from < earliest ? earliest : from,
    to,
    ttlSeconds: to === today ? InProgressTtlSeconds : FinishedTtlSeconds,
  }
}
