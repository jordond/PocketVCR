// Tests the dashboard's metrics through the admin app with the local bindings, over
// events a test seeds.
import {
  AdminAnalyticsMetric,
  AdminHeader,
  type AnalyticsBreakdownBody,
  type AnalyticsCohortBody,
  type AnalyticsFunnelBody,
  AnalyticsMetricIds,
  type AnalyticsTableBody,
  type AnalyticsTilesBody,
  type AnalyticsTimeseriesBody,
  type EventName,
} from '@pocketvcr/shared'
import { createExecutionContext, waitOnExecutionContext } from 'cloudflare:test'
import { env } from 'cloudflare:workers'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { adminApp, app } from '../../index'
import { testEnv } from '../../test/env'
import { metricKey } from './admin-analytics.routes'
import { DayMs, WeekMs } from '../../lib/time'
import { weekIndex, weekStart, windowOf } from './analytics.window'

/**
 * Noon UTC on a Wednesday, so "today" and "this week" are both part way through.
 */
const Now = Date.UTC(2026, 10, 25, 12)
const Today = Math.floor(Now / DayMs) * DayMs

const secret = env.INTERNAL_API_SECRET

type Seed = {
  name: EventName
  install?: string
  at?: number
  props?: object
  platform?: 'android' | 'ios'
  debug?: boolean
  session?: string
  standing?: string
  model?: string
  version?: string
  build?: string
  os?: string
  language?: string
  form?: string
}

let seeded = 0

/**
 * Writes `events` straight into the table, as the events route would have.
 */
async function seed(...events: Seed[]): Promise<void> {
  const insert = env.ANALYTICS.prepare(
    `INSERT INTO event (id, name, install, session, ts, received_at, platform, version, build, os, model, language, form, standing, debug, props)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
  )
  await env.ANALYTICS.batch(
    events.map((event) => {
      const at = event.at ?? Now
      const install = event.install ?? 'a'
      return insert.bind(
        `event-${seeded++}`,
        event.name,
        install,
        event.session ?? `${install}-session`,
        at,
        at,
        event.platform ?? 'android',
        event.version ?? '1.2.0',
        event.build ?? '42',
        event.os ?? '16',
        event.model ?? 'SM-F966B',
        event.language ?? 'en',
        event.form ?? 'phone',
        event.standing ?? 'guest',
        event.debug ? 1 : 0,
        JSON.stringify(event.props ?? {}),
      )
    }),
  )
}

const firstOpen = (install: string, at: number, extra: Partial<Seed> = {}): Seed => ({
  name: 'app_opened',
  install,
  at,
  props: { start: 'cold', days: '0', arms: {}, tapes: '0' },
  ...extra,
})

async function metric<T>(id: string, search = ''): Promise<T> {
  const context = createExecutionContext()
  const response = await adminApp.request(
    `/v1/admin/analytics/${id}${search}`,
    { headers: { [AdminHeader.InternalSecret]: secret, 'cf-connecting-ip': '192.0.2.1' } },
    env,
    context,
  )
  await waitOnExecutionContext(context)
  expect(response.status, await response.clone().text()).toBe(200)
  return (await response.json()) as T
}

const value = (body: AnalyticsTilesBody, key: string) => body.tiles.find((tile) => tile.key === key)
const row = (body: AnalyticsBreakdownBody, key: string) => body.rows.find((entry) => entry.key === key)?.values
const step = (body: AnalyticsFunnelBody, key: string) => body.steps.find((entry) => entry.key === key)?.count

beforeEach(() => {
  vi.useFakeTimers({ now: Now, toFake: ['Date'] })
})

afterEach(() => {
  vi.useRealTimers()
  vi.restoreAllMocks()
})

describe('GET /v1/admin/analytics/:metricId', () => {
  test("is the dashboard's alone: 404 on the public app, 401 without the secret", async () => {
    const outside = await app.request('/v1/admin/analytics/overview.tiles', {}, env)
    const unsigned = await adminApp.request('/v1/admin/analytics/overview.tiles', {}, env)

    expect(outside.status).toBe(404)
    expect(unsigned.status).toBe(401)
  })

  test.each([
    '/v1/admin/analytics/nope',
    '/v1/admin/analytics/overview.tiles?range=1y',
    '/v1/admin/analytics/overview.tiles?platform=web',
  ])('refuses %s with 400', async (path) => {
    const response = await adminApp.request(path, { headers: { [AdminHeader.InternalSecret]: secret } }, env)

    expect(response.status).toBe(400)
  })

  test.each(AnalyticsMetricIds.filter((id) => id !== 'revenue.totals'))(
    '%s answers in its shape over an empty table and over every event',
    async (id) => {
      const empty = await metric<unknown>(id, '?refresh=true')
      expect(AdminAnalyticsMetric.safeParse(empty).success).toBe(true)

      const everyEvent = JSON.parse(testEnv.TEST_ANALYTICS_FIXTURES['events.json'] ?? '{}') as {
        events: { name: EventName; props: object }[]
      }
      await seed(...everyEvent.events.map((event) => ({ name: event.name, props: event.props })))

      const filled = AdminAnalyticsMetric.parse(await metric<unknown>(id, '?refresh=true'))
      expect(filled.metricId).toBe(id)
      expect('window' in filled && filled.window).toEqual({ start: Today - 29 * DayMs, end: Today + DayMs })
    },
  )

  test("leaves out a debug build's events and another platform's", async () => {
    await seed(
      { name: 'tape_played', install: 'a' },
      { name: 'tape_played', install: 'b', platform: 'ios' },
      { name: 'tape_played', install: 'c', debug: true },
    )

    const all = await metric<AnalyticsTilesBody>('overview.tiles')
    const ios = await metric<AnalyticsTilesBody>('overview.tiles', '?platform=ios')

    expect(value(all, 'active_devices')?.value).toBe(2)
    expect(value(all, 'tapes_played')?.value).toBe(2)
    expect(value(ios, 'active_devices')?.value).toBe(1)
  })

  test('counts the window and the one before it apart', async () => {
    await seed(
      { name: 'tape_played', install: 'a', at: Today - 6 * DayMs },
      { name: 'tape_played', install: 'b', at: Today - 7 * DayMs },
      { name: 'tape_played', install: 'c', at: Today - 13 * DayMs },
      { name: 'tape_played', install: 'd', at: Today - 14 * DayMs },
    )

    const body = await metric<AnalyticsTilesBody>('overview.tiles', '?range=7d')

    expect(value(body, 'tapes_played')).toMatchObject({ value: 1, previous: 2 })
    expect(body.window).toEqual({ start: Today - 6 * DayMs, end: Today + DayMs })
  })

  test('overview.activeDevices has one bucket a day, with nought where nothing happened', async () => {
    await seed(
      { name: 'screen_view', install: 'a', at: Today },
      { name: 'screen_view', install: 'a', at: Today + 1000 },
      { name: 'screen_view', install: 'b', at: Today },
      { name: 'screen_view', install: 'a', at: Today - 2 * DayMs },
    )

    const body = await metric<AnalyticsTimeseriesBody>('overview.activeDevices', '?range=7d')

    expect(body.buckets).toHaveLength(7)
    expect(body.buckets.at(-1)).toBe('2026-11-25')
    expect(body.series[0]?.values).toEqual([0, 0, 0, 0, 1, 0, 2])
  })

  test('funnels.activation counts, of the devices new in the window, how many reached each step', async () => {
    await seed(
      firstOpen('new-1', Today),
      firstOpen('new-2', Today),
      { name: 'app_opened', install: 'old', props: { start: 'cold', days: '30+', arms: {}, tapes: '2-3' } },
      { name: 'intro_finished', install: 'new-1' },
      { name: 'intro_finished', install: 'new-2' },
      { name: 'videos_picked', install: 'new-1' },
      { name: 'tape_created', install: 'new-1' },
      { name: 'tape_played', install: 'new-1' },
      { name: 'tape_played', install: 'old' },
      { name: 'export_finished', install: 'new-1', props: { outcome: 'failed' } },
      { name: 'export_finished', install: 'old', props: { outcome: 'done' } },
    )

    const body = await metric<AnalyticsFunnelBody>('funnels.activation')

    expect(body.steps.map((entry) => entry.key)).toEqual([
      'new_devices',
      'intro_finished',
      'videos_picked',
      'tape_created',
      'tape_played',
      'copy_made',
    ])
    expect(body.steps.map((entry) => entry.count)).toEqual([2, 2, 1, 1, 1, 0])
  })

  test('funnels.store counts devices at each step of the way to a purchase', async () => {
    await seed(
      { name: 'store_opened', install: 'a', props: { door: 'flyer' } },
      { name: 'store_opened', install: 'b', props: { door: 'settings' } },
      { name: 'store_item_viewed', install: 'a', props: { item: 'card' } },
      { name: 'purchase_started', install: 'a', props: { item: 'card', from: 'card_page' } },
      { name: 'purchase_finished', install: 'a', props: { item: 'card', outcome: 'cancelled' } },
    )

    const body = await metric<AnalyticsFunnelBody>('funnels.store')
    const doors = await metric<AnalyticsBreakdownBody>('funnels.doors')

    expect(step(body, 'store_opened')).toBe(2)
    expect(step(body, 'purchase_started')).toBe(1)
    expect(step(body, 'bought')).toBe(0)
    expect(row(doors, 'flyer')).toEqual({ devices: 1, events: 1 })
  })

  test("funnels.gates sets each gate's closings beside its showings", async () => {
    await seed(
      { name: 'gate_shown', props: { gate: 'quality', screen: 'export' } },
      { name: 'gate_shown', props: { gate: 'quality', screen: 'export' } },
      { name: 'gate_closed', props: { gate: 'quality', outcome: 'not_now' } },
      { name: 'gate_closed', props: { gate: 'quality', outcome: 'bought' } },
      { name: 'gate_shown', props: { gate: 'shelf', screen: 'shelf' } },
    )

    const body = await metric<AnalyticsTableBody>('funnels.gates')

    expect(body.rows).toEqual([
      { gate: 'quality', shown: 2, bought: 1, not_now: 1, dismissed: 0 },
      { gate: 'shelf', shown: 1, bought: 0, not_now: 0, dismissed: 0 },
    ])
  })

  test('features.look counts the devices and the savings that moved each control', async () => {
    const look = (flags: object) => ({
      tracking: false,
      wear: false,
      speed: false,
      shape: false,
      glass: false,
      format: false,
      reset: false,
      ...flags,
    })
    await seed(
      { name: 'look_saved', install: 'a', props: look({ wear: true }) },
      { name: 'look_saved', install: 'a', props: look({ wear: true, tracking: true }) },
      { name: 'look_saved', install: 'b', props: look({ wear: true }) },
    )

    const body = await metric<AnalyticsBreakdownBody>('features.look')

    expect(row(body, 'wear')).toEqual({ devices: 2, events: 3 })
    expect(row(body, 'tracking')).toEqual({ devices: 1, events: 1 })
    expect(row(body, 'glass')).toEqual({ devices: 0, events: 0 })
  })

  test('features.exportOptions counts the copies started with each option, the leader and own text among them', async () => {
    await seed(
      {
        name: 'export_started',
        install: 'a',
        props: { quality: '1080', text: true, watermark: false, leader: true, own_text: true },
      },
      { name: 'export_started', install: 'a', props: { quality: '1080', text: false, watermark: false, leader: true } },
      { name: 'export_started', install: 'b', props: { quality: '720', text: false, watermark: true, leader: false } },
      { name: 'export_started', install: 'c', props: { quality: '720', text: false, watermark: true } },
    )

    const body = await metric<AnalyticsBreakdownBody>('features.exportOptions')

    expect(row(body, 'leader')).toEqual({ devices: 1, events: 2 })
    expect(row(body, 'watermark')).toEqual({ devices: 2, events: 2 })
    expect(row(body, 'text')).toEqual({ devices: 1, events: 1 })
    expect(row(body, 'own_text')).toEqual({ devices: 1, events: 1 })
  })

  test('revenue.experiments counts the installs in each arm from the arms on app_opened', async () => {
    const opened = (install: string, arms: object): Seed => ({
      name: 'app_opened',
      install,
      props: { start: 'warm', days: '1', arms, tapes: '1' },
    })
    await seed(
      opened('a', { 'shelf-button': 'flyer' }),
      opened('a', { 'shelf-button': 'flyer' }),
      opened('b', { 'shelf-button': 'foot' }),
      opened('c', { 'shelf-button': 'flyer', prices: 'high' }),
      opened('d', {}),
    )

    const body = await metric<AnalyticsTableBody>('revenue.experiments')

    expect(body.rows).toEqual([
      { experiment: 'prices', arm: 'high', devices: 1 },
      { experiment: 'shelf-button', arm: 'flyer', devices: 2 },
      { experiment: 'shelf-button', arm: 'foot', devices: 1 },
    ])
  })

  test('platform.devices sets failures beside plays and copies by model', async () => {
    await seed(
      { name: 'tape_played', install: 'a', model: 'SM-F966B' },
      { name: 'playback_failed', install: 'a', model: 'SM-F966B', props: { error: 'unsupported' } },
      { name: 'export_started', install: 'b', model: 'iPhone17,2', platform: 'ios' },
      { name: 'export_finished', install: 'b', model: 'iPhone17,2', platform: 'ios', props: { outcome: 'failed' } },
    )

    const body = await metric<AnalyticsTableBody>('platform.devices')

    expect(body.rows).toEqual(
      expect.arrayContaining([
        { model: 'SM-F966B', platform: 'android', devices: 1, plays: 1, playback_failed: 1, copies: 0, copy_failed: 0 },
        { model: 'iPhone17,2', platform: 'ios', devices: 1, plays: 0, playback_failed: 0, copies: 1, copy_failed: 1 },
      ]),
    )
  })

  test("retention.days is the share of a day's new devices active that many days later", async () => {
    const day = Today - 10 * DayMs
    await seed(
      firstOpen('a', day),
      firstOpen('b', day),
      firstOpen('c', day),
      firstOpen('d', day),
      { name: 'screen_view', install: 'a', at: day + DayMs + 5 },
      { name: 'screen_view', install: 'b', at: day + DayMs + 5 },
      { name: 'screen_view', install: 'a', at: day + 7 * DayMs },
      // The same day and the day after next are neither day 1 nor day 7.
      { name: 'screen_view', install: 'c', at: day + 1000 },
      { name: 'screen_view', install: 'c', at: day + 2 * DayMs },
    )

    const body = await metric<AnalyticsTilesBody>('retention.days')

    expect(value(body, 'day_1')?.value).toBe(0.5)
    expect(value(body, 'day_7')?.value).toBe(0.25)
    // No device in the window is thirty days old yet.
    expect(value(body, 'day_30')?.value).toBeNull()
  })

  test("retention.weekly follows each week's new devices through the weeks after", async () => {
    const thisWeek = weekIndex(Now)
    const twoBack = weekStart(thisWeek - 2)
    await seed(
      firstOpen('a', twoBack + DayMs),
      firstOpen('b', twoBack + 2 * DayMs),
      { name: 'screen_view', install: 'a', at: twoBack + WeekMs + DayMs },
      { name: 'screen_view', install: 'a', at: twoBack + 2 * WeekMs + DayMs },
      { name: 'screen_view', install: 'b', at: twoBack + 2 * WeekMs + DayMs },
    )

    const body = await metric<AnalyticsCohortBody>('retention.weekly')

    expect(body.cohorts).toHaveLength(8)
    const cohort = body.cohorts.at(-3)
    expect(cohort?.start).toBe('2026-11-09')
    expect(cohort?.size).toBe(2)
    expect(cohort?.returned.slice(0, 4)).toEqual([2, 1, 2, null])
    // This week's cohort has only its own week so far.
    expect(body.cohorts.at(-1)?.returned).toEqual([0, null, null, null, null, null, null, null])
  })

  test('engagement.tiles works out its ratios from the days, the devices and the sessions', async () => {
    await seed(
      { name: 'screen_view', install: 'a', session: 's1', at: Today - DayMs },
      { name: 'screen_view', install: 'a', session: 's2', at: Today },
      { name: 'screen_view', install: 'b', session: 's3', at: Today },
    )

    const body = await metric<AnalyticsTilesBody>('engagement.tiles', '?range=7d')

    expect(body.tiles.map((tile) => tile.key)).toEqual([
      'daily_devices',
      'weekly_devices',
      'monthly_devices',
      'stickiness',
      'sessions_a_device',
    ])
    // Three device-days over seven days, two devices in the week and in the 28 days, three sessions.
    expect(value(body, 'daily_devices')?.value).toBeCloseTo(3 / 7)
    expect(value(body, 'weekly_devices')?.value).toBe(2)
    expect(value(body, 'monthly_devices')?.value).toBe(2)
    expect(value(body, 'stickiness')?.value).toBeCloseTo(3 / 14)
    expect(value(body, 'sessions_a_device')?.value).toBe(1.5)
    expect(body.tiles.map((tile) => tile.previous)).toEqual([0, 0, 0, null, null])
  })

  test("engagement.deck sets each sitting's flags against the sittings, and the sittings against the plays", async () => {
    const sitting = (ended: boolean, fullscreen: boolean): Seed => ({
      name: 'deck_session',
      props: { watched: '50-75', ended, fullscreen, remote: false },
    })
    await seed(
      { name: 'tape_played' },
      { name: 'tape_played' },
      { name: 'tape_played' },
      { name: 'tape_played' },
      sitting(true, false),
      sitting(true, true),
      sitting(false, false),
    )

    const body = await metric<AnalyticsTilesBody>('engagement.deck')

    expect(body.tiles.map((tile) => [tile.key, tile.value])).toEqual([
      ['tapes_played', 4],
      ['plays_with_a_sitting', 0.75],
      ['watched_to_the_end', 2 / 3],
      ['used_fullscreen', 1 / 3],
      ['opened_the_remote', 0],
    ])
  })

  test('engagement.lastScreens counts the screen each session ended on', async () => {
    await seed(
      { name: 'screen_view', session: 's1', at: Now, props: { screen: 'shelf' } },
      { name: 'screen_view', session: 's1', at: Now + 1, props: { screen: 'player' } },
      { name: 'screen_view', session: 's2', at: Now, props: { screen: 'player' } },
      { name: 'screen_view', session: 's3', at: Now, props: { screen: 'store' } },
    )

    const body = await metric<AnalyticsBreakdownBody>('engagement.lastScreens')

    expect(body.rows).toEqual([
      { key: 'player', values: { sessions: 2 } },
      { key: 'store', values: { sessions: 1 } },
    ])
  })
})

describe('the metrics pinned to their numbers', () => {
  test('engagement.daysActive counts the devices by how many days of the last 28 each was active', async () => {
    await seed(
      { name: 'screen_view', install: 'a', at: Today },
      { name: 'tape_played', install: 'a', at: Today + 1000 },
      { name: 'screen_view', install: 'a', at: Today - DayMs },
      // The first day of the 28.
      { name: 'screen_view', install: 'a', at: Today - 27 * DayMs },
      { name: 'screen_view', install: 'b', at: Today - 3 * DayMs },
      { name: 'screen_view', install: 'c', at: Today - 3 * DayMs },
      // In the 30-day window, but the day before the 28.
      { name: 'screen_view', install: 'd', at: Today - 28 * DayMs },
      { name: 'screen_view', install: 'e', at: Today, debug: true },
    )

    const body = await metric<AnalyticsBreakdownBody>('engagement.daysActive')

    expect(body.rows).toEqual([
      { key: '1', values: { devices: 2 } },
      { key: '3', values: { devices: 1 } },
    ])
  })

  test('funnels.promos counts each promo at each placement, its devices only from its showings', async () => {
    const promoEvent = (name: EventName, install: string, promoId: string, placement: string): Seed => ({
      name,
      install,
      props: { promo: promoId, placement },
    })
    await seed(
      promoEvent('promo_shown', 'a', 'winter', 'shelf_flyer'),
      promoEvent('promo_shown', 'a', 'winter', 'shelf_flyer'),
      promoEvent('promo_shown', 'b', 'winter', 'shelf_flyer'),
      promoEvent('promo_tapped', 'a', 'winter', 'shelf_flyer'),
      promoEvent('promo_put_away', 'b', 'winter', 'shelf_flyer'),
      promoEvent('promo_shown', 'a', 'decks', 'card'),
      promoEvent('promo_shown', 'a', 'decks', 'card'),
      promoEvent('promo_tapped', 'c', 'decks', 'card'),
      promoEvent('promo_shown', 'c', 'winter', 'shelf_button'),
    )

    const body = await metric<AnalyticsTableBody>('funnels.promos')

    expect(body.rows).toEqual([
      { promo: 'winter', placement: 'shelf_flyer', devices: 2, shown: 3, tapped: 1, put_away: 1 },
      { promo: 'decks', placement: 'card', devices: 1, shown: 2, tapped: 1, put_away: 0 },
      { promo: 'winter', placement: 'shelf_button', devices: 1, shown: 1, tapped: 0, put_away: 0 },
    ])
  })

  test('users.tiles counts the active, the new and the members, this window and the one before', async () => {
    const before = Today - 30 * DayMs
    await seed(
      firstOpen('a', Today),
      { name: 'screen_view', install: 'b', standing: 'member' },
      { name: 'screen_view', install: 'b', standing: 'member' },
      { name: 'screen_view', install: 'c', standing: 'owner' },
      { name: 'screen_view', install: 'd', at: before, standing: 'member' },
      { name: 'screen_view', install: 'e', at: before },
    )

    const body = await metric<AnalyticsTilesBody>('users.tiles')

    expect(body.tiles).toEqual([
      { key: 'active_devices', unit: 'count', value: 3, previous: 2 },
      { key: 'new_devices', unit: 'count', value: 1, previous: 0 },
      { key: 'members', unit: 'count', value: 2, previous: 1 },
    ])
  })

  test("users.newDevices counts a day's devices on their first open", async () => {
    await seed(
      firstOpen('a', Today),
      firstOpen('a', Today + 1000),
      firstOpen('b', Today),
      firstOpen('c', Today - 2 * DayMs),
      { name: 'app_opened', install: 'd', props: { start: 'cold', days: '1', arms: {}, tapes: '0' } },
    )

    const body = await metric<AnalyticsTimeseriesBody>('users.newDevices', '?range=7d')

    expect(body.buckets.at(-1)).toBe('2026-11-25')
    expect(body.series).toEqual([{ key: 'new_devices', unit: 'count', values: [0, 0, 0, 0, 1, 0, 2] }])
  })

  test("platform.failures counts a day's failed plays and failed copies, every one", async () => {
    await seed(
      { name: 'playback_failed', install: 'a', props: { error: 'unsupported' } },
      { name: 'playback_failed', install: 'a', props: { error: 'unsupported' } },
      { name: 'playback_failed', install: 'b', at: Today - DayMs, props: { error: 'unsupported' } },
      { name: 'export_finished', install: 'a', props: { outcome: 'failed', error: 'no_space' } },
      { name: 'export_finished', install: 'a', props: { outcome: 'done' } },
    )

    const body = await metric<AnalyticsTimeseriesBody>('platform.failures', '?range=7d')

    expect(body.series).toEqual([
      { key: 'playback_failed', unit: 'count', values: [0, 0, 0, 0, 0, 1, 2] },
      { key: 'copy_failed', unit: 'count', values: [0, 0, 0, 0, 0, 0, 1] },
    ])
  })

  test('features.settings counts each setting at each value it was set to', async () => {
    await seed(
      { name: 'setting_changed', install: 'a', props: { key: 'default_speed', value: 'ep' } },
      { name: 'setting_changed', install: 'a', props: { key: 'default_speed', value: 'ep' } },
      { name: 'setting_changed', install: 'b', props: { key: 'default_speed', value: 'ep' } },
      { name: 'setting_changed', install: 'a', props: { key: 'default_speed', value: 'sp' } },
    )

    const body = await metric<AnalyticsBreakdownBody>('features.settings')

    expect(body.rows).toEqual([
      { key: 'default_speed = ep', values: { devices: 2, events: 3 } },
      { key: 'default_speed = sp', values: { devices: 1, events: 1 } },
    ])
  })

  test('funnels.export counts the devices at each step of a copy, and exportErrors why one failed', async () => {
    await seed(
      { name: 'export_started', install: 'a' },
      { name: 'export_started', install: 'b' },
      { name: 'export_started', install: 'c' },
      { name: 'export_finished', install: 'a', props: { outcome: 'done' } },
      { name: 'export_finished', install: 'b', props: { outcome: 'done' } },
      { name: 'export_finished', install: 'c', props: { outcome: 'failed', error: 'no_space' } },
      { name: 'export_finished', install: 'd', props: { outcome: 'failed', error: 'no_space' } },
      { name: 'export_finished', install: 'c', props: { outcome: 'failed', error: 'encoder' } },
      // A failure with no error is left out of the errors.
      { name: 'export_finished', install: 'c', props: { outcome: 'failed' } },
      { name: 'copy_saved', install: 'a' },
    )

    const funnel = await metric<AnalyticsFunnelBody>('funnels.export')
    const errors = await metric<AnalyticsBreakdownBody>('funnels.exportErrors')

    expect(funnel.steps).toEqual([
      { key: 'copy_started', count: 3 },
      { key: 'copy_made', count: 2 },
      { key: 'copy_saved', count: 1 },
    ])
    expect(errors.rows).toEqual([
      { key: 'no_space', values: { devices: 2, events: 2 } },
      { key: 'encoder', values: { devices: 1, events: 1 } },
    ])
  })

  test('platform.versions and platform.os name a version by its build and a system by its platform', async () => {
    await seed(
      { name: 'screen_view', install: 'a' },
      { name: 'screen_view', install: 'b' },
      { name: 'screen_view', install: 'c', version: '1.1.0', build: '40', platform: 'ios', os: '26' },
    )

    const versions = await metric<AnalyticsBreakdownBody>('platform.versions')
    const os = await metric<AnalyticsBreakdownBody>('platform.os')

    expect(versions.rows).toEqual([
      { key: '1.2.0 (42)', values: { devices: 2, events: 2 } },
      { key: '1.1.0 (40)', values: { devices: 1, events: 1 } },
    ])
    expect(os.rows).toEqual([
      { key: 'android 16', values: { devices: 2, events: 2 } },
      { key: 'ios 26', values: { devices: 1, events: 1 } },
    ])
  })

  // The most devices first, then the most events. An event without the property, or of another
  // name, is left out.
  test.each([
    ['engagement.topScreens', 'screen_view', 'screen'],
    ['engagement.watched', 'deck_session', 'watched'],
    ['funnels.exportOutcomes', 'export_finished', 'outcome'],
    ['funnels.doors', 'store_opened', 'door'],
    ['features.exportQuality', 'export_started', 'quality'],
    ['features.exportFormat', 'export_started', 'format'],
    ['features.edits', 'tape_edited', 'action'],
    ['features.deckStyles', 'deck_style_changed', 'value'],
    ['features.soundSets', 'sound_set_changed', 'value'],
    ['features.appIcons', 'app_icon_changed', 'value'],
  ] as const)('%s breaks %s down by its %s', async (id, name, key) => {
    await seed(
      { name, install: 'a', props: { [key]: 'one' } },
      { name, install: 'b', props: { [key]: 'one' } },
      { name, install: 'c', props: { [key]: 'two' } },
      { name, install: 'c', props: { [key]: 'two' } },
      { name, install: 'c', props: { [key]: 'two' } },
      { name, install: 'd', props: { [key]: 'three' } },
      { name, install: 'e', props: {} },
      { name: 'promo_shown', install: 'f', props: { [key]: 'one' } },
    )

    const body = await metric<AnalyticsBreakdownBody>(id)

    expect(body.rows).toEqual([
      { key: 'one', values: { devices: 2, events: 2 } },
      { key: 'two', values: { devices: 1, events: 3 } },
      { key: 'three', values: { devices: 1, events: 1 } },
    ])
  })

  test.each([
    ['users.standing', 'standing', ['member', 'guest', 'owner']],
    ['users.forms', 'form', ['tablet', 'phone', 'foldable']],
    ['users.languages', 'language', ['fr', 'en', 'de']],
  ] as const)('%s breaks every event down by its %s', async (id, column, [first, second, third]) => {
    await seed(
      { name: 'screen_view', install: 'a', [column]: first },
      { name: 'tape_played', install: 'b', [column]: first },
      { name: 'screen_view', install: 'c', [column]: second },
      { name: 'screen_view', install: 'c', [column]: second },
      { name: 'screen_view', install: 'c', [column]: second },
      { name: 'screen_view', install: 'd', [column]: third },
    )

    const body = await metric<AnalyticsBreakdownBody>(id)

    expect(body.rows).toEqual([
      { key: first, values: { devices: 2, events: 2 } },
      { key: second, values: { devices: 1, events: 3 } },
      { key: third, values: { devices: 1, events: 1 } },
    ])
  })
})

describe('the cache', () => {
  test('answers a second view from KV, and a refresh computes it again', async () => {
    await seed({ name: 'tape_played', install: 'a' })
    const first = await metric<AnalyticsTilesBody>('overview.tiles')
    await seed({ name: 'tape_played', install: 'b' })

    const second = await metric<AnalyticsTilesBody>('overview.tiles')
    const refreshed = await metric<AnalyticsTilesBody>('overview.tiles', '?refresh=true')

    expect(first.cached).toBe(false)
    expect(second.cached).toBe(true)
    expect(value(second, 'tapes_played')?.value).toBe(1)
    expect(refreshed.cached).toBe(false)
    expect(value(refreshed, 'tapes_played')?.value).toBe(2)
  })

  test('keeps a metric under a key no listing of the stored document meets', async () => {
    await metric('overview.tiles')

    const key = metricKey('overview.tiles', windowOf('30d', 'all', Now))
    expect(key.startsWith('analytics:')).toBe(true)
    expect(await env.CONFIG.get(key)).not.toBeNull()
    expect((await env.CONFIG.list({ prefix: 'remote_config' })).keys).toEqual([])
  })

  test('computes again when what KV holds is not a metric', async () => {
    await env.CONFIG.put(metricKey('overview.tiles', windowOf('30d', 'all', Now)), '{"kind":"tiles"}')
    await seed({ name: 'tape_played' })

    const body = await metric<AnalyticsTilesBody>('overview.tiles')

    expect(body.cached).toBe(false)
    expect(value(body, 'tapes_played')?.value).toBe(1)
  })
  test.each(['unavailable', 'not_connected'] as const)(
    'computes again when KV holds an answer of kind %s, which is never served as kept',
    async (kind) => {
      await env.CONFIG.put(
        metricKey('overview.tiles', windowOf('30d', 'all', Now)),
        JSON.stringify({ kind, metricId: 'overview.tiles', reason: 'RevenueCat answered 503' }),
      )
      await seed({ name: 'tape_played' })

      const body = await metric<AnalyticsTilesBody>('overview.tiles')

      expect(body.kind).toBe('tiles')
      expect(body.cached).toBe(false)
      expect(value(body, 'tapes_played')?.value).toBe(1)
    },
  )
})

describe('revenue.totals', () => {
  test('is not_connected without a RevenueCat key, and nothing is asked or cached', async () => {
    const body = await metric<{ kind: string }>('revenue.totals')

    expect(body).toEqual({ kind: 'not_connected', metricId: 'revenue.totals' })
    expect((await env.CONFIG.list({ prefix: 'analytics:' })).keys).toEqual([])
  })
})
