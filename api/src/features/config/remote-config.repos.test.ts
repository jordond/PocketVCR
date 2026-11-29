// Tests the two stores against the local D1 and KV, emptied and migrated before every test.
import {
  DefaultRemoteConfig,
  DefaultStoredRemoteConfig,
  readStoredRemoteConfig,
  RemoteConfigKey,
} from '@pocketvcr/shared'
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { seedVersion } from '../../test/history'
import { D1RemoteConfigHistoryRepo } from './remote-config.history.repo'
import { KvRemoteConfigRepo } from './remote-config.kv.repo'

describe('D1RemoteConfigHistoryRepo', () => {
  const repo = () => new D1RemoteConfigHistoryRepo(env.DB)

  test('has nothing before the first publish', async () => {
    expect(await repo().latest()).toBeUndefined()
    expect(await repo().history(5)).toEqual([])
    expect(await repo().at(1)).toBeUndefined()
  })

  test('reads rows back as written, with rising versions', async () => {
    const history = repo()

    const first = await seedVersion(env.DB, { schema: 1 }, { actor: 'cli:me', note: 'one', createdAt: 10 })
    const second = await seedVersion(
      env.DB,
      { store: { featured: ['card'] } },
      { actor: null, note: null, createdAt: 20 },
    )

    expect([first, second]).toEqual([1, 2])
    expect(await history.latest()).toEqual({
      version: 2,
      data: { store: { featured: ['card'] } },
      actor: null,
      note: null,
      createdAt: 20,
    })
    expect(await history.at(1)).toEqual({
      version: 1,
      data: { schema: 1 },
      actor: 'cli:me',
      note: 'one',
      createdAt: 10,
    })
    expect((await history.history(1)).map((row) => row.version)).toEqual([2])
  })

  test('refuses to change or delete a row: the table is append-only', async () => {
    await seedVersion(env.DB, { schema: 1 }, { actor: null, note: null, createdAt: 10 })

    await expect(env.DB.prepare("UPDATE remote_config SET note = 'x'").run()).rejects.toThrow('append-only')
    await expect(env.DB.prepare('DELETE FROM remote_config').run()).rejects.toThrow('append-only')
  })

  test('fills created_at when a row written by hand leaves it out', async () => {
    await env.DB.prepare("INSERT INTO remote_config (data) VALUES ('{}')").run()

    expect((await repo().latest())?.createdAt).toBeGreaterThan(Date.UTC(2026, 0, 1))
  })
})

describe('KvRemoteConfigRepo', () => {
  const repo = () => new KvRemoteConfigRepo(env.CONFIG)

  test('reads the default and no metadata when nothing is stored', async () => {
    expect(await repo().read()).toEqual({ config: DefaultStoredRemoteConfig, metadata: null })
  })

  test('reads back what it wrote, with its metadata', async () => {
    const config = { ...DefaultRemoteConfig, store: { ...DefaultRemoteConfig.store, featured: ['card'] } }
    await repo().put(config, { version: 4, publishedAt: 99 })

    expect(await repo().read()).toEqual({
      config: readStoredRemoteConfig(config),
      metadata: { version: 4, publishedAt: 99 },
    })
  })

  test('reads a value with no metadata, written by hand, with null metadata', async () => {
    await env.CONFIG.put(RemoteConfigKey, JSON.stringify({ store: { featured: ['card'] } }))

    expect(await repo().read()).toMatchObject({ config: { store: { featured: ['card'] } }, metadata: null })
  })

  test('reads a failed KV read as the default', async () => {
    const failing = { getWithMetadata: () => Promise.reject(new Error('KV is down')) } as unknown as KVNamespace

    expect(await new KvRemoteConfigRepo(failing).read()).toEqual({ config: DefaultStoredRemoteConfig, metadata: null })
  })
})
