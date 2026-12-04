import { readFileSync } from 'node:fs'
import { describe, expect, test } from 'vite-plus/test'
import { AnalyticsFixturesDirectory } from './contract'
import { EventBatch, EventLimits, EventNames, EventProps, readEvent, readEventBatch } from './analytics-events'

// Checks the usage counts' contract with the app. The app's AnalyticsContractTest writes every
// event and compares it with events.json.
const directory = new URL(`../../../${AnalyticsFixturesDirectory}/`, import.meta.url)
const read = (name: string): unknown => JSON.parse(readFileSync(new URL(name, directory), 'utf8'))

type Batch = { debug: boolean; events: { id: string; name: string; ts: number; props: Record<string, unknown> }[] }

const everyEvent = read('events.json') as Batch
const now = everyEvent.events[0]?.ts ?? 0

describe('events.json', () => {
  test('is a batch, and every event in it is stored', () => {
    const result = readEventBatch(everyEvent, now)

    expect(result?.dropped).toBe(0)
    expect(result?.events.map((event) => event.id)).toEqual(everyEvent.events.map((event) => event.id))
  })

  test('holds every event this release names', () => {
    expect([...new Set(everyEvent.events.map((event) => event.name))].sort()).toEqual([...EventNames].sort())
  })

  test('carries every property of every event, so the app is held to each', () => {
    for (const name of EventNames) {
      const sent = new Set(
        everyEvent.events.filter((event) => event.name === name).flatMap((e) => Object.keys(e.props)),
      )
      expect([...sent].sort(), name).toEqual(Object.keys(EventProps[name].shape).sort())
    }
  })

  test('fits one batch', () => {
    expect(everyEvent.events.length).toBeLessThanOrEqual(EventLimits.batchEvents)
  })
})

describe('dropped.json', () => {
  const expected = read('dropped.expected.json') as { now: number; stored: string[]; dropped: number }

  test('keeps the events it can read and drops the rest, one by one', () => {
    const result = readEventBatch(read('dropped.json'), expected.now)

    expect(result?.events.map((event) => event.id)).toEqual(expected.stored)
    expect(result?.dropped).toBe(expected.dropped)
  })
})

describe('skewed.json', () => {
  const expected = read('skewed.expected.json') as {
    now: number
    stored: { id: string; ts: number }[]
    dropped: number
  }

  test("moves each time by the error of the phone's clock, and then judges its age", () => {
    const result = readEventBatch(read('skewed.json'), expected.now)

    expect(result?.events.map(({ id, ts }) => ({ id, ts }))).toEqual(expected.stored)
    expect(result?.dropped).toBe(expected.dropped)
  })

  test("leaves the times of a clock within five minutes of the server's as they are", () => {
    const batch = { ...everyEvent, sent: now + EventLimits.clockSkewMs, events: everyEvent.events.slice(0, 1) }

    expect(readEventBatch(batch, now)?.events[0]?.ts).toBe(everyEvent.events[0]?.ts)
  })
})

describe('not-a-batch.json', () => {
  test('is refused whole', () => {
    expect(readEventBatch(read('not-a-batch.json'), now)).toBeNull()
  })
})

describe('a batch', () => {
  const batch = { ...everyEvent, events: everyEvent.events.slice(0, 1) }

  test.each([
    ['an install that is not a UUID', { install: 'me' }],
    ['a version with a name in it', { version: '1.2.0-beta' }],
    ['a build that is not a number', { build: 'debug' }],
    ['a model with a line break', { model: 'SM-F966B\nX' }],
    ['a language with its region', { language: 'en-CA' }],
    ['no events', { events: [] }],
    ['more events than a batch holds', { events: Array(EventLimits.batchEvents + 1).fill(everyEvent.events[0]) }],
  ])('with %s is refused', (_, change) => {
    expect(EventBatch.safeParse({ ...batch, ...change }).success).toBe(false)
  })

  test("without `debug` is not a debug build's", () => {
    const { debug: _, ...rest } = batch
    expect(EventBatch.parse(rest).debug).toBe(false)
  })
})

describe('an event', () => {
  const event = everyEvent.events[0]

  test('is read at the edges of its allowed age', () => {
    expect(readEvent({ ...event, ts: now - EventLimits.maxAgeMs }, now)).not.toBeNull()
    expect(readEvent({ ...event, ts: now - EventLimits.maxAgeMs - 1 }, now)).toBeNull()
    expect(readEvent({ ...event, ts: now + EventLimits.maxAheadMs }, now)).not.toBeNull()
    expect(readEvent({ ...event, ts: now + EventLimits.maxAheadMs + 1 }, now)).toBeNull()
  })

  test('of a copy takes every quality the app counts, and no other', () => {
    const started = everyEvent.events.find((sent) => sent.name === 'export_started')
    expect(started).toBeDefined()
    for (const quality of ['480', '720', '1080', '2160']) {
      expect(readEvent({ ...started, props: { ...started?.props, quality } }, now)).not.toBeNull()
    }
    expect(readEvent({ ...started, props: { ...started?.props, quality: '4320' } }, now)).toBeNull()
  })

  test("named after an object's own key is not an event", () => {
    expect(readEvent({ ...event, name: 'constructor', props: {} }, now)).toBeNull()
    expect(readEvent({ ...event, name: '__proto__', props: {} }, now)).toBeNull()
  })
})
