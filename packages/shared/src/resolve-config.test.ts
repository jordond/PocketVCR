import { describe, expect, test } from 'vite-plus/test'
import { bucketOf } from './conditions'
import { checkForPublish } from './publish-config'
import { DefaultRemoteConfig, RemoteConfig } from './remote-config'
import { experimentSeed, resolveRemoteConfig, servedRemoteConfig } from './resolve-config'
import { readStoredRemoteConfig } from './stored-config'

const Now = Date.parse('2026-12-01T12:00:00Z')

const promo = (id: string, fields: Record<string, unknown> = {}) => ({
  id,
  target: 'card',
  placements: ['shelf_flyer'],
  ...fields,
})

const guests = { id: 'guests', label: 'Guests', criteria: { member: false } }
const ios = { id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } }
const everyone = { id: 'everyone', label: 'Everyone', criteria: {} }

const resolve = (document: Record<string, unknown>, facts: Record<string, unknown> = {}, now = Now) =>
  resolveRemoteConfig(readStoredRemoteConfig(document), facts, now)

/**
 * Finds an install id whose bucket for `seed` is in [min, max). Counts up to find it, so the
 * test has no randomness.
 */
function installIn(seed: string, min: number, max: number): string {
  for (let at = 0; ; at++) {
    const bucket = bucketOf(seed, `install-${at}`)
    if (bucket >= min && bucket < max) return `install-${at}`
  }
}

const flyerTest = {
  key: 'flyer_after_tap',
  arms: [
    { variant: 'put_away', percent: { min: 0, max: 50 } },
    {
      variant: 'keep',
      percent: { min: 50, max: 100 },
      overrides: { 'store.placements.shelf_button.style': 'foot' },
      promos: { launch: { keepAfterTap: true } },
    },
  ],
}

describe('a document with no targeting', () => {
  test('serves as it is stored, whatever the facts', () => {
    const stored = { store: { promos: [promo('a')], featured: ['card'] } }

    expect(resolve(stored, { platform: 'ios', member: true, install: 'x' }).config).toEqual(RemoteConfig.parse(stored))
  })

  test('a row published in the served shape before targeting serves as it did', () => {
    const row = checkForPublish({})
    if (!row.ok) throw new Error(row.message)
    const served = { ...DefaultRemoteConfig, experiments: [] }

    expect(resolve(DefaultRemoteConfig).config).toEqual(served)
    expect(resolve(row.config).config).toEqual(served)
  })
})

describe('condition overrides', () => {
  const document = {
    conditions: [ios, guests],
    overrides: {
      'store.placements.shelf_flyer.enabled': { guests: false, ios: true },
      'store.placements.shelf_button.style': { guests: 'foot' },
    },
    store: { placements: { shelf_flyer: { enabled: true } } },
  }

  test('take the value of the first condition in the list that matches, not the first in the override', () => {
    const resolved = resolve(document, { platform: 'ios', member: false })

    expect(resolved.matched).toEqual(['ios', 'guests'])
    expect(resolved.config.store.placements.shelf_flyer).toEqual({ enabled: true })
    expect(resolved.overrides).toEqual([
      { path: 'store.placements.shelf_flyer.enabled', conditionId: 'ios' },
      { path: 'store.placements.shelf_button.style', conditionId: 'guests' },
    ])
  })

  test('take the next that matches when the first does not', () => {
    const resolved = resolve(document, { platform: 'android', member: false })

    expect(resolved.config.store.placements.shelf_flyer).toEqual({ enabled: false })
    expect(resolved.config.store.placements.shelf_button).toEqual({ enabled: true, style: 'foot' })
  })

  test('leave the base where no condition matches, or a fact is missing', () => {
    expect(resolve(document, { platform: 'android', member: true }).config.store.placements).toEqual({
      shelf_flyer: { enabled: true },
    })
    expect(resolve(document, {}).config.store.placements).toEqual({ shelf_flyer: { enabled: true } })
  })

  test('skip a path that is not a leaf and a value of the wrong type, and apply the rest', () => {
    const resolved = resolve(
      {
        conditions: [everyone],
        overrides: {
          'store.promos': { everyone: [] },
          'store.placements.copy_ready.enabled': { everyone: 'no' },
          'store.placements.store_top.enabled': { everyone: false },
        },
      },
      {},
    )

    expect(resolved.skipped).toEqual(['store.promos', 'store.placements.copy_ready.enabled'])
    expect(resolved.config.store.placements).toEqual({ store_top: { enabled: false } })
  })
})

describe('promo conditions', () => {
  const document = {
    conditions: [ios, guests],
    store: {
      promos: [
        promo('all'),
        promo('guests', { conditionIds: ['guests'] }),
        promo('either', { conditionIds: ['ios', 'guests'] }),
      ],
    },
  }

  test('a promo with conditions is served when any matches, and one with none to everyone', () => {
    expect(resolve(document, { platform: 'ios', member: true }).config.store.promos.map(({ id }) => id)).toEqual([
      'all',
      'either',
    ])
    expect(resolve(document, { member: false }).config.store.promos.map(({ id }) => id)).toEqual([
      'all',
      'guests',
      'either',
    ])
  })

  test('a promo is dropped when none matches, or its condition is not in the list', () => {
    const resolved = resolve(
      { ...document, store: { promos: [...document.store.promos, promo('gone', { conditionIds: ['nobody'] })] } },
      { platform: 'android', member: true },
    )

    expect(resolved.droppedPromos).toEqual(['guests', 'either', 'gone'])
    expect(resolved.config.store.promos.map(({ id }) => id)).toEqual(['all'])
  })
})

describe('experiments', () => {
  const document = { experiments: [flyerTest], store: { promos: [promo('launch')] } }
  const keeper = installIn(experimentSeed('flyer_after_tap'), 50, 100)
  const putter = installIn(experimentSeed('flyer_after_tap'), 0, 50)

  test('an install in an arm gets its overrides, its promo patches and its assignment', () => {
    const resolved = resolve(document, { install: keeper })

    expect(resolved.config.experiments).toEqual([{ key: 'flyer_after_tap', variant: 'keep' }])
    expect(resolved.config.store.placements.shelf_button).toEqual({ enabled: true, style: 'foot' })
    expect(resolved.config.store.promos[0]?.keepAfterTap).toBe(true)
    expect(resolved.experiments).toEqual([
      {
        key: 'flyer_after_tap',
        bucket: bucketOf(experimentSeed('flyer_after_tap'), keeper),
        variant: 'keep',
        reason: 'in',
      },
    ])
  })

  test('an install in a control arm gets only its assignment', () => {
    const resolved = resolve(document, { install: putter })

    expect(resolved.config.experiments).toEqual([{ key: 'flyer_after_tap', variant: 'put_away' }])
    expect(resolved.config.store.placements).toEqual({})
    expect(resolved.config.store.promos[0]?.keepAfterTap).toBe(false)
  })

  test('the same install is in the same arm on every request', () => {
    expect(resolve(document, { install: keeper }).config).toEqual(resolve(document, { install: keeper }).config)
  })

  test('a request with no install id is in no experiment', () => {
    const resolved = resolve(document, {})

    expect(resolved.config.experiments).toEqual([])
    expect(resolved.experiments).toEqual([
      { key: 'flyer_after_tap', bucket: null, variant: null, reason: 'no-install' },
    ])
  })

  test('an install outside the audience is in no experiment', () => {
    const resolved = resolve(
      { ...document, conditions: [guests], experiments: [{ ...flyerTest, conditionIds: ['guests'] }] },
      { install: keeper, member: true },
    )

    expect(resolved.config.experiments).toEqual([])
    expect(resolved.experiments[0]?.reason).toBe('audience')
    expect(
      resolve(
        { ...document, conditions: [guests], experiments: [{ ...flyerTest, conditionIds: ['guests'] }] },
        { install: keeper, member: false },
      ).config.experiments,
    ).toEqual([{ key: 'flyer_after_tap', variant: 'keep' }])
  })

  test('an install whose bucket falls between the arms is in no experiment', () => {
    const gappy = { key: 'gap', arms: [{ variant: 'low', percent: { min: 0, max: 10 } }] }
    const install = installIn(experimentSeed('gap'), 10, 100)
    const resolved = resolve({ experiments: [gappy] }, { install })

    expect(resolved.config.experiments).toEqual([])
    expect(resolved.experiments).toEqual([
      { key: 'gap', bucket: bucketOf(experimentSeed('gap'), install), variant: null, reason: 'no-arm' },
    ])
  })

  test('a disabled experiment puts no install in an arm', () => {
    const resolved = resolve({ ...document, experiments: [{ ...flyerTest, enabled: false }] }, { install: keeper })

    expect(resolved.config.experiments).toEqual([])
    expect(resolved.experiments[0]?.reason).toBe('disabled')
  })

  test('two experiments on one leaf: the later in the list wins', () => {
    const first = {
      key: 'first',
      arms: [
        { variant: 'off', percent: { min: 0, max: 100 }, overrides: { 'store.placements.shelf_flyer.enabled': false } },
      ],
    }
    const second = {
      key: 'second',
      arms: [
        { variant: 'on', percent: { min: 0, max: 100 }, overrides: { 'store.placements.shelf_flyer.enabled': true } },
      ],
    }

    expect(resolve({ experiments: [first, second] }, { install: 'x' }).config.store.placements.shelf_flyer).toEqual({
      enabled: true,
    })
    expect(resolve({ experiments: [second, first] }, { install: 'x' }).config.store.placements.shelf_flyer).toEqual({
      enabled: false,
    })
  })

  test('buckets one install apart for each experiment, by its key', () => {
    const halves = (key: string) => ({
      key,
      arms: [
        { variant: 'a', percent: { min: 0, max: 50 } },
        { variant: 'b', percent: { min: 50, max: 100 } },
      ],
    })
    const keys = ['one', 'two', 'three', 'four', 'five', 'six']
    const variants = (install: string) =>
      resolve({ experiments: keys.map(halves) }, { install }).config.experiments.map(({ variant }) => variant)

    const differ = Array.from({ length: 20 }, (_, at) => variants(`install-${at}`)).some(
      (each) => new Set(each).size > 1,
    )
    expect(differ).toBe(true)
  })

  test('a 50/50 split of 1,000 installs lands within a few percent of each half', () => {
    const counts: Record<string, number> = {}
    for (let at = 0; at < 1000; at++) {
      const [assignment] = resolve(
        { experiments: [flyerTest], store: { promos: [promo('launch')] } },
        {
          install: `00000000-0000-4000-8000-${String(at).padStart(12, '0')}`,
        },
      ).config.experiments
      if (assignment !== undefined) counts[assignment.variant] = (counts[assignment.variant] ?? 0) + 1
    }

    expect((counts.keep ?? 0) + (counts.put_away ?? 0)).toBe(1000)
    expect(Math.abs((counts.keep ?? 0) - 500)).toBeLessThan(50)
  })
})

describe('the order of resolution', () => {
  test('condition overrides, then arm overrides over them, then arm patches, then the promos whose conditions failed are dropped', () => {
    const resolved = resolve(
      {
        conditions: [everyone, guests],
        overrides: { 'store.placements.shelf_flyer.enabled': { everyone: false } },
        experiments: [
          {
            key: 'flyer',
            arms: [
              {
                variant: 'on',
                percent: { min: 0, max: 100 },
                overrides: { 'store.placements.shelf_flyer.enabled': true },
                promos: { gated: { tag: 'new' }, open: { tag: 'pick' } },
              },
            ],
          },
        ],
        store: { promos: [promo('gated', { conditionIds: ['guests'] }), promo('open')] },
      },
      { install: 'x', member: true },
    )

    expect(resolved.config.store.placements.shelf_flyer).toEqual({ enabled: true })
    expect(resolved.config.store.promos).toEqual([
      { ...promo('open'), tag: 'pick', audience: 'anyone', dismissible: true, keepAfterTap: false },
    ])
    expect(resolved.droppedPromos).toEqual(['gated'])
  })
})

describe('the served document', () => {
  test('parses as the served schema and carries no server-only key', () => {
    const served = servedRemoteConfig(
      readStoredRemoteConfig({
        conditions: [guests],
        overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
        experiments: [flyerTest],
        store: { promos: [promo('launch', { conditionIds: ['guests'] })] },
      }),
      { install: 'x', member: false },
      Now,
    )
    const text = JSON.stringify(served)

    expect(RemoteConfig.parse(served)).toEqual(served)
    expect(Object.keys(served).sort()).toEqual(['experiments', 'schema', 'store'])
    for (const key of ['conditions', 'overrides', 'conditionIds', 'arms', 'percent', 'criteria']) {
      expect(text).not.toContain(`"${key}"`)
    }
  })
})
