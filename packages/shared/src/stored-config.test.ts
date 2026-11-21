import { describe, expect, test } from 'vite-plus/test'
import { RequestHeader } from './headers'
import { DefaultRemoteConfig } from './remote-config'
import { factsFromHeaders, readStoredRemoteConfig, resolveRemoteConfig, servedRemoteConfig } from './stored-config'

describe('readStoredRemoteConfig', () => {
  test('reads anything that is not an object as the default', () => {
    for (const input of [undefined, null, 'text', 3, [], [{}]]) {
      expect(readStoredRemoteConfig(input)).toEqual(DefaultRemoteConfig)
    }
  })

  test('keeps a server-only section for the resolver to read', () => {
    const stored = readStoredRemoteConfig({ conditions: [{ id: 'guests' }], store: { featured: ['card'] } })

    expect(stored.conditions).toEqual([{ id: 'guests' }])
    expect(stored.store.featured).toEqual(['card'])
  })
})

describe('servedRemoteConfig', () => {
  test('strips every server-only section', () => {
    const stored = readStoredRemoteConfig({
      conditions: [{ id: 'guests' }],
      overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
      store: { featured: ['card'] },
    })

    expect(servedRemoteConfig(stored, {})).toEqual({
      ...DefaultRemoteConfig,
      store: { ...DefaultRemoteConfig.store, featured: ['card'] },
    })
  })

  test('resolves to the stored document whatever the facts, until targeting', () => {
    const stored = readStoredRemoteConfig({ store: { featured: ['card'] } })

    expect(resolveRemoteConfig(stored, { platform: 'ios', member: true })).toBe(stored)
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
