import type { ExperimentResultsState } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import {
  FinishedTtlSeconds,
  holdSeconds,
  InProgressTtlSeconds,
  MaxWindowDays,
  resultsWindow,
} from './experiment-results.window'

describe('holdSeconds', () => {
  const answer = (
    state: ExperimentResultsState,
    fields: { incompleteFrom?: string; retryAfterSeconds?: number } = {},
  ) => ({ state, incompleteFrom: fields.incompleteFrom ?? null, retryAfterSeconds: fields.retryAfterSeconds ?? null })

  test('holds ok a day for finished days, and an hour while today or an incomplete day is in it', () => {
    expect(holdSeconds(answer('ok'), FinishedTtlSeconds)).toBe(FinishedTtlSeconds)
    expect(holdSeconds(answer('ok'), InProgressTtlSeconds)).toBe(InProgressTtlSeconds)
    expect(holdSeconds(answer('ok', { incompleteFrom: '2026-11-10' }), FinishedTtlSeconds)).toBe(InProgressTtlSeconds)
  })

  test('holds rate_limited for its Retry-After, at least the minute KV allows', () => {
    expect(holdSeconds(answer('rate_limited', { retryAfterSeconds: 200 }), FinishedTtlSeconds)).toBe(200)
    expect(holdSeconds(answer('rate_limited', { retryAfterSeconds: 5 }), FinishedTtlSeconds)).toBe(60)
    expect(holdSeconds(answer('rate_limited'), FinishedTtlSeconds)).toBe(60)
  })

  test('holds a failure briefly, and no split an hour', () => {
    expect(holdSeconds(answer('upstream'), FinishedTtlSeconds)).toBe(60)
    expect(holdSeconds(answer('unauthorized'), FinishedTtlSeconds)).toBe(300)
    expect(holdSeconds(answer('no_segment'), FinishedTtlSeconds)).toBe(3_600)
    expect(holdSeconds(answer('unmatched'), FinishedTtlSeconds)).toBe(3_600)
    expect(holdSeconds(answer('not_connected'), FinishedTtlSeconds)).toBeNull()
  })
})

const now = Date.UTC(2026, 10, 22, 15, 30)
const firstPublished = Date.UTC(2026, 10, 2, 23, 59)

describe('resultsWindow', () => {
  test('runs from the first version that carried the experiment to today, UTC, cached for an hour', () => {
    expect(resultsWindow({}, firstPublished, now)).toEqual({
      from: '2026-11-02',
      to: '2026-11-22',
      ttlSeconds: InProgressTtlSeconds,
    })
  })

  test('takes the days asked for, and caches a window of finished days for a day', () => {
    expect(resultsWindow({ from: '2026-10-01', to: '2026-11-10' }, firstPublished, now)).toEqual({
      from: '2026-10-01',
      to: '2026-11-10',
      ttlSeconds: FinishedTtlSeconds,
    })
  })

  test('never reads past today', () => {
    expect(resultsWindow({ to: '2027-01-01' }, firstPublished, now).to).toBe('2026-11-22')
  })

  test('moves from up to keep the window inside the longest read', () => {
    const window = resultsWindow({ from: '2020-01-01' }, firstPublished, now)
    const days = (Date.parse(window.to) - Date.parse(window.from)) / 86_400_000 + 1
    expect(days).toBe(MaxWindowDays)
  })

  test('refuses a from after to', () => {
    expect(() => resultsWindow({ from: '2026-11-20', to: '2026-11-10' }, firstPublished, now)).toThrow(
      'from (2026-11-20) is after to (2026-11-10)',
    )
  })

  test('starts at to when the experiment was first published after it', () => {
    expect(resultsWindow({ to: '2026-11-01' }, firstPublished, now)).toMatchObject({
      from: '2026-11-01',
      to: '2026-11-01',
    })
  })
})
