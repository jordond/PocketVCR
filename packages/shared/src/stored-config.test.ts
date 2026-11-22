import { describe, expect, test } from 'vite-plus/test'
import { RequestHeader } from './headers'
import { DefaultRemoteConfig } from './remote-config'
import { DefaultStoredRemoteConfig, factsFromHeaders, readStoredRemoteConfig } from './stored-config'

describe('readStoredRemoteConfig', () => {
  test('reads anything that is not an object as the default', () => {
    for (const input of [undefined, null, 'text', 3, [], [{}]]) {
      expect(readStoredRemoteConfig(input)).toEqual(DefaultStoredRemoteConfig)
    }
  })

  test('reads a document in the served shape with no conditions, overrides or experiments', () => {
    expect(readStoredRemoteConfig(DefaultRemoteConfig)).toEqual({
      ...DefaultRemoteConfig,
      conditions: [],
      overrides: {},
      experiments: [],
    })
  })

  test('keeps the server-only sections for the resolver, and a criterion as written', () => {
    const stored = readStoredRemoteConfig({
      conditions: [{ id: 'guests', label: 'Guests', criteria: { member: false, later: 1 } }],
      overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
      experiments: [{ key: 'k', arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] }],
      store: { promos: [{ id: 'p', target: 'card', conditionIds: ['guests'] }], featured: ['card'] },
    })

    expect(stored.conditions).toEqual([{ id: 'guests', label: 'Guests', criteria: { member: false, later: 1 } }])
    expect(stored.overrides).toEqual({ 'store.placements.shelf_flyer.enabled': { guests: false } })
    expect(stored.experiments).toEqual([
      { key: 'k', enabled: true, arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] },
    ])
    expect(stored.store.promos[0]?.conditionIds).toEqual(['guests'])
  })

  test('skips what does not read, so what was aimed at it reaches no one', () => {
    const stored = readStoredRemoteConfig({
      conditions: [{ id: 'no-criteria' }, 'text'],
      overrides: { 'store.placements.shelf_flyer.enabled': 'off' },
      experiments: [{ key: 'assignment', variant: 'keep' }],
      store: { promos: [{ id: 'p', target: 'card', conditionIds: 'guests' }] },
    })

    expect(stored.conditions).toEqual([])
    expect(stored.overrides).toEqual({})
    expect(stored.experiments).toEqual([])
    expect(stored.store.promos).toEqual([])
  })
})

describe('factsFromHeaders', () => {
  const headers = (values: Record<string, string>) => (name: string) => new Headers(values).get(name)

  test('reads each fact from its header, in any case', () => {
    const facts = factsFromHeaders(
      headers({
        'x-pvcr-install': 'abc',
        [RequestHeader.Platform]: 'ios',
        [RequestHeader.Version]: '1.2.0',
        [RequestHeader.Build]: '42',
        [RequestHeader.Locale]: 'en-CA',
        [RequestHeader.Member]: 'true',
      }),
    )

    expect(facts).toEqual({
      install: 'abc',
      platform: 'ios',
      version: '1.2.0',
      build: '42',
      locale: 'en-CA',
      member: true,
    })
  })

  test('leaves out a fact the request did not send, sent empty, or a membership that is not true or false', () => {
    expect(factsFromHeaders(headers({ [RequestHeader.Platform]: ' ', [RequestHeader.Member]: 'yes' }))).toEqual({})
    expect(factsFromHeaders(headers({ [RequestHeader.Member]: 'false' }))).toEqual({ member: false })
  })
})
