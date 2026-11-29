// Tests the usage counts' route through the Worker's own app with the local bindings.
import { CoarseTimeEvents, EventLimits, EventsHeader, EventsStored } from '@pocketvcr/shared'
import { env } from 'cloudflare:workers'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { app } from '../../index'
import { testEnv } from '../../test/env'
import { EventsRepo } from './events.repo'

const fixtures = testEnv.TEST_ANALYTICS_FIXTURES

type Event = { id: string; name: string; session: string; ts: number; standing: string; props: object }
type Batch = { install: string; events: Event[] } & Record<string, unknown>

const fixture = (name: string): Batch => JSON.parse(fixtures[name] ?? 'null') as Batch
const everyEvent = fixture('events.json')
const Hour = 60 * 60 * 1000

/**
 * Time of the fixture's first event, a little past the hour, used as the Worker's clock.
 */
const Now = everyEvent.events[0]?.ts ?? 0

const send = (body: unknown, bindings: Cloudflare.Env = env, method = 'POST'): Promise<Response> =>
  Promise.resolve(
    app.request(
      '/v1/events',
      {
        method,
        headers: { 'cf-connecting-ip': '192.0.2.1', 'content-type': 'application/json' },
        body: typeof body === 'string' ? body : JSON.stringify(body),
      },
      bindings,
    ),
  )

// Sends `chunks` as a streamed body, which has no Content-Length. Calls `onPull`
// for each chunk read.
const sendChunked = (chunks: string[], onPull: () => void = () => {}): Promise<Response> => {
  const bytes = new TextEncoder()
  let next = 0
  const body = new ReadableStream<Uint8Array>({
    pull(controller) {
      const chunk = chunks[next++]
      if (chunk === undefined) return controller.close()
      onPull()
      controller.enqueue(bytes.encode(chunk))
    },
  })
  return Promise.resolve(
    app.request(
      '/v1/events',
      { method: 'POST', headers: { 'cf-connecting-ip': '192.0.2.1', 'content-type': 'application/json' }, body },
      env,
    ),
  )
}

type Row = { id: string; name: string; install: string; ts: number; received_at: number; debug: number; props: string }
const rows = async (): Promise<Row[]> =>
  (await env.ANALYTICS.prepare('SELECT * FROM event ORDER BY id').all<Row>()).results

const oneEvent = (change: Partial<Event> = {}): Batch => ({
  ...everyEvent,
  events: [{ ...(everyEvent.events[0] as Event), ...change }],
})

afterEach(() => {
  vi.useRealTimers()
  vi.restoreAllMocks()
})

const atFixtureTime = () => vi.useFakeTimers({ now: Now, toFake: ['Date'] })

describe('POST /v1/events', () => {
  test('stores every event of events.json and answers 204 with the header', async () => {
    atFixtureTime()

    const response = await send(everyEvent)

    expect(response.status).toBe(204)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    const stored = await rows()
    expect(stored.map((row) => row.id)).toEqual(everyEvent.events.map((event) => event.id).sort())
    expect(new Set(stored.map((row) => row.install))).toEqual(new Set([everyEvent.install]))
  })

  test('stores a batch sent twice once', async () => {
    atFixtureTime()

    await send(everyEvent)
    const again = await send(everyEvent)

    expect(again.status).toBe(204)
    expect(await rows()).toHaveLength(everyEvent.events.length)
  })

  test('stores the events of dropped.json it can read and drops the rest', async () => {
    const expected = JSON.parse(fixtures['dropped.expected.json'] ?? '{}') as { now: number; stored: string[] }
    vi.useFakeTimers({ now: expected.now, toFake: ['Date'] })

    const response = await send(fixture('dropped.json'))

    expect(response.status).toBe(204)
    expect((await rows()).map((row) => row.id)).toEqual([...expected.stored].sort())
  })

  test("stores the events of skewed.json at the times the server's clock gives them", async () => {
    const expected = JSON.parse(fixtures['skewed.expected.json'] ?? '{}') as {
      now: number
      stored: { id: string; ts: number }[]
    }
    vi.useFakeTimers({ now: expected.now, toFake: ['Date'] })

    await send(fixture('skewed.json'))

    expect((await rows()).map(({ id, ts }) => ({ id, ts }))).toEqual(expected.stored)
  })

  test('answers 204 to a batch none of whose events can be read: there is nothing to send again', async () => {
    atFixtureTime()

    const response = await send(oneEvent({ name: 'a_later_event' }))

    expect(response.status).toBe(204)
    expect(await rows()).toEqual([])
  })

  test.each([
    ['not-a-batch.json', fixture('not-a-batch.json')],
    ['a body that is not JSON', '{'],
    ['a list', []],
  ])('refuses %s with 400 and the header', async (_, body) => {
    const response = await send(body)

    expect(response.status).toBe(400)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    expect(await rows()).toEqual([])
  })

  test('refuses a body longer than a batch may be with 413 and the header', async () => {
    const response = await send(' '.repeat(EventLimits.batchBytes + 1))

    expect(response.status).toBe(413)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    expect(await response.json()).toEqual({ error: { code: 'PAYLOAD_TOO_LARGE', message: 'The batch is too large' } })
  })

  test('stores a batch sent chunked, with no Content-Length', async () => {
    atFixtureTime()
    const text = JSON.stringify(everyEvent)
    const half = Math.floor(text.length / 2)

    const response = await sendChunked([text.slice(0, half), text.slice(half)])

    expect(response.status).toBe(204)
    expect(await rows()).toHaveLength(everyEvent.events.length)
  })

  test('refuses a chunked body at the first chunk past the cap, without reading the rest', async () => {
    const chunk = ' '.repeat(16 * 1024)
    const chunks = Array.from({ length: 64 }, () => chunk)
    let pulled = 0

    const response = await sendChunked(chunks, () => pulled++)

    expect(response.status).toBe(413)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    expect(await response.json()).toEqual({ error: { code: 'PAYLOAD_TOO_LARGE', message: 'The batch is too large' } })
    expect(pulled * chunk.length).toBeLessThanOrEqual(EventLimits.batchBytes + 2 * chunk.length)
    expect(pulled).toBeLessThan(chunks.length)
  })

  test('stores a purchase with both times at the start of the hour', async () => {
    atFixtureTime()
    const purchase = everyEvent.events.find((event) => event.name === 'purchase_finished') as Event
    expect(CoarseTimeEvents).toContain('purchase_finished')

    await send({ ...everyEvent, events: [{ ...purchase, ts: Now + 61_000 }, everyEvent.events[0]] })

    const [first, second] = (await rows()).sort((a, b) => a.name.localeCompare(b.name))
    expect(first?.name).toBe('app_opened')
    expect(first?.ts).toBe(Now)
    expect(first?.received_at).toBe(Now)
    expect(second?.ts).toBe(Math.floor((Now + 61_000) / Hour) * Hour)
    expect(second?.received_at).toBe(Math.floor(Now / Hour) * Hour)
  })

  test("marks a debug build's events", async () => {
    atFixtureTime()

    await send({ ...oneEvent(), debug: true })

    expect((await rows())[0]?.debug).toBe(1)
  })

  // Stores `count` rows of the fixture's analytics ID with device time `ts`, received at `receivedAt`.
  const hold = async (count: number, ts: number, receivedAt: number, prefix = 'held') => {
    const insert = env.ANALYTICS.prepare(
      `INSERT INTO event (id, name, install, session, ts, received_at, platform, version, build, os, model, language, form, standing, props)
       VALUES (?, 'copy_saved', ?, 's', ?, ?, 'ios', '1.0', '1', '18', 'iPhone17,2', 'en', 'phone', 'guest', '{}')`,
    )
    for (let start = 0; start < count; start += 50) {
      await env.ANALYTICS.batch(
        Array.from({ length: Math.min(50, count - start) }, (_, i) =>
          insert.bind(`${prefix}-${start + i}`, everyEvent.install, ts, receivedAt),
        ),
      )
    }
  }
  const stored = async () => (await env.ANALYTICS.prepare('SELECT COUNT(*) AS n FROM event').first<{ n: number }>())?.n

  test("stores no more than a day's allowance for one analytics ID", async () => {
    atFixtureTime()
    await hold(EventLimits.perInstallPerDay - 1, Now, Now)

    const response = await send({ ...everyEvent, events: everyEvent.events.slice(0, 3) })

    expect(response.status).toBe(204)
    expect(await stored()).toBe(EventLimits.perInstallPerDay)
  })

  test('counts toward the allowance a row received a day ago with the oldest device time it can carry', async () => {
    atFixtureTime()
    const since = Now - 24 * Hour
    // The oldest an event may be on receipt, and an hour more for a purchase moved to its hour.
    await hold(EventLimits.perInstallPerDay - 1, since - EventLimits.maxAgeMs - Hour, since)
    // Received just before the day began: not counted, whatever its device time.
    await hold(5, since - 1, since - 1, 'older')

    const response = await send({ ...everyEvent, events: everyEvent.events.slice(0, 3) })

    expect(response.status).toBe(204)
    expect(await stored()).toBe(EventLimits.perInstallPerDay + 5)
  })

  test('answers 410 with the header while the route is retired, and stores nothing', async () => {
    atFixtureTime()

    const response = await send(everyEvent, { ...env, EVENTS_RETIRED: 'true' })

    expect(response.status).toBe(410)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    expect(await response.json()).toEqual({
      error: { code: 'GONE', message: 'Usage counts are no longer collected' },
    })
    expect(await rows()).toEqual([])
  })

  test('is charged to LIMIT_EVENTS alone, and its 429 carries the header and Retry-After', async () => {
    const shared = vi.fn(() => Promise.resolve({ success: true }))
    const response = await send(everyEvent, {
      ...env,
      LIMIT_IP: { limit: shared },
      LIMIT_EVENTS: { limit: () => Promise.resolve({ success: false }) },
    })

    expect(response.status).toBe(429)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    expect(response.headers.get('retry-after')).toBe('60')
    expect(shared).not.toHaveBeenCalled()
  })

  test('answers 500 with the header when the database fails, and says nothing of why', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    atFixtureTime()
    const broken = {
      prepare: () => {
        throw new Error('D1_ERROR: secret detail')
      },
    } as unknown as D1Database

    const response = await send(everyEvent, { ...env, ANALYTICS: broken })

    expect(response.status).toBe(500)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    expect(await response.text()).not.toContain('secret detail')
  })

  test('answers a method the route has not got with the header too', async () => {
    const response = await send(undefined, env, 'PUT')

    expect(response.status).toBe(404)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
  })

  test('stores no IP address', async () => {
    atFixtureTime()

    await send(oneEvent())

    expect(JSON.stringify(await rows())).not.toContain('192.0.2.1')
  })
})

describe('DELETE /v1/events', () => {
  test('erases the rows of that analytics ID and no other', async () => {
    atFixtureTime()
    const other = '33333333-3333-4333-8333-333333333333'
    await send(everyEvent)
    await send({ ...oneEvent({ id: '00000000-0000-4000-8000-999999999999' }), install: other })

    const response = await send({ install: everyEvent.install }, env, 'DELETE')

    expect(response.status).toBe(204)
    expect(response.headers.get(EventsHeader)).toBe(EventsStored)
    expect((await rows()).map((row) => row.install)).toEqual([other])
  })

  test('answers 204 for an ID with no rows', async () => {
    expect((await send({ install: everyEvent.install }, env, 'DELETE')).status).toBe(204)
  })

  test('refuses a body with no ID with 400', async () => {
    expect((await send({}, env, 'DELETE')).status).toBe(400)
  })

  test('still erases while the route is retired', async () => {
    atFixtureTime()
    await send(everyEvent)

    const response = await send({ install: everyEvent.install }, { ...env, EVENTS_RETIRED: 'true' }, 'DELETE')

    expect(response.status).toBe(204)
    expect(await rows()).toEqual([])
  })
})

describe('the prune', () => {
  test('deletes the rows older than 25 months and keeps the rest', async () => {
    atFixtureTime()
    await send({ ...everyEvent, events: everyEvent.events.slice(0, 2) })
    const old = everyEvent.events[0]?.id
    await env.ANALYTICS.prepare('UPDATE event SET ts = ? WHERE id = ?')
      .bind(Now - EventLimits.retentionMs - 1, old)
      .run()

    const pruned = await new EventsRepo(env.ANALYTICS).prune(Now)

    expect(pruned).toBe(1)
    expect((await rows()).map((row) => row.id)).toEqual([everyEvent.events[1]?.id])
  })
})
