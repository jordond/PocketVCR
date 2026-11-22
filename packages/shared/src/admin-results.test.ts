import { describe, expect, test } from 'vite-plus/test'
import {
  AdminExperimentKeyParam,
  AdminExperimentResults,
  AdminExperimentResultsQuery,
  RemoteConfigKey,
  ResultsKvPrefix,
} from './index'

describe('AdminExperimentResultsQuery', () => {
  test('reads whole days and a refresh, all optional', () => {
    expect(AdminExperimentResultsQuery.parse({})).toEqual({})
    expect(AdminExperimentResultsQuery.parse({ from: '2026-11-01', to: '2026-11-21', refresh: '1' })).toEqual({
      from: '2026-11-01',
      to: '2026-11-21',
      refresh: '1',
    })
  })

  test('refuses a time of day, a day that does not exist, another refresh and an unknown key', () => {
    for (const query of [
      { from: '2026-11-01T00:00:00Z' },
      { to: '2026-02-30' },
      { from: 'yesterday' },
      { refresh: 'true' },
      { segment: 'country' },
    ]) {
      expect(AdminExperimentResultsQuery.safeParse(query).success).toBe(false)
    }
  })
})

describe('AdminExperimentKeyParam', () => {
  test('takes an experiment key and refuses anything else', () => {
    expect(AdminExperimentKeyParam.parse({ key: 'flyer_after_tap' })).toEqual({ key: 'flyer_after_tap' })
    for (const key of ['Flyer', 'a b', '../config', '', 'x'.repeat(37)]) {
      expect(AdminExperimentKeyParam.safeParse({ key }).success).toBe(false)
    }
  })
})

describe('AdminExperimentResults', () => {
  test('reads every state, unmatched among them', () => {
    for (const state of [
      'ok',
      'not_connected',
      'no_segment',
      'unmatched',
      'unauthorized',
      'rate_limited',
      'upstream',
    ]) {
      const body = { state, window: { from: '2026-11-01', to: '2026-11-21' }, arms: [], other: null }
      expect(
        AdminExperimentResults.safeParse({ ...body, incompleteFrom: null, fetchedAt: 1, cached: false }).success,
      ).toBe(true)
    }
  })

  test('fills what an older api leaves out', () => {
    const body = {
      state: 'not_connected',
      window: { from: '2026-11-01', to: '2026-11-21' },
      arms: [],
      other: null,
      incompleteFrom: null,
      fetchedAt: 1,
      cached: false,
    }
    expect(AdminExperimentResults.parse(body)).toEqual({
      ...body,
      refreshLimited: false,
      retryAfterSeconds: null,
      refreshFailed: null,
    })
  })

  test('says how a refresh failed while it serves the copy kept, and only as a failure', () => {
    const body = {
      state: 'ok',
      window: { from: '2026-11-01', to: '2026-11-21' },
      arms: [],
      other: null,
      incompleteFrom: null,
      fetchedAt: 1,
      cached: true,
    }
    const failed = { state: 'rate_limited', fetchedAt: 2, retryAfterSeconds: 40 }
    expect(AdminExperimentResults.parse({ ...body, refreshFailed: failed }).refreshFailed).toEqual(failed)
    expect(AdminExperimentResults.safeParse({ ...body, refreshFailed: { ...failed, state: 'ok' } }).success).toBe(false)
  })
})

describe('ResultsKvPrefix', () => {
  test('is apart from the stored document: neither key is a prefix of the other', () => {
    expect(ResultsKvPrefix.startsWith(RemoteConfigKey)).toBe(false)
    expect(RemoteConfigKey.startsWith(ResultsKvPrefix)).toBe(false)
  })
})
