// The publish service against the local D1 and KV of wrangler.jsonc, emptied and migrated before
// every test (src/test/setup.ts).
import { DefaultRemoteConfig, readStoredRemoteConfig, RemoteConfig } from '@pocketvcr/shared'
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { AppError } from '../../errors'
import { D1RemoteConfigHistoryRepo } from './remote-config.history.repo'
import { KvRemoteConfigRepo } from './remote-config.kv'
import { RemoteConfigService } from './remote-config.service'

const At = Date.UTC(2026, 10, 21, 12)

function make(kv: KVNamespace = env.CONFIG) {
  const history = new D1RemoteConfigHistoryRepo(env.DB)
  let clock = At
  const service = new RemoteConfigService(new KvRemoteConfigRepo(kv), history, () => clock++)
  return { history, service, served: new KvRemoteConfigRepo(env.CONFIG) }
}

/** The local KV, with every write failing. */
const failingWrites = (): KVNamespace =>
  new Proxy(env.CONFIG, {
    get: (target, key) =>
      key === 'put'
        ? () => Promise.reject(new Error('KV is down'))
        : (Reflect.get(target, key) as unknown as (...args: unknown[]) => unknown).bind(target),
  })

const promo = (id: string, target = 'card') => ({ id, target, placements: ['shelf_flyer'] })

/** The message of the AppError [run] throws. */
async function refusal(run: Promise<unknown>): Promise<AppError> {
  const error = await run.then(
    () => undefined,
    (err: unknown) => err,
  )
  if (!(error instanceof AppError)) throw new Error(`expected an AppError, got ${String(error)}`)
  return error
}

describe('publish', () => {
  test('over nothing published, writes the partial with every default filled to D1 and KV', async () => {
    const { history, service, served } = make()

    const published = await service.publish({ store: { featured: ['card'] } }, { actor: 'cli:me', note: 'first' })

    // The stored shape: the served sections with their defaults, and no targeting.
    const expected = { ...RemoteConfig.parse({ store: { featured: ['card'] } }), conditions: [], overrides: {} }
    expect(published).toEqual({ version: 1, config: expected, publishedAt: At, warnings: [] })
    expect(await history.history(10)).toEqual([
      { version: 1, data: expected, actor: 'cli:me', note: 'first', createdAt: At },
    ])
    expect(await served.read()).toEqual({
      config: readStoredRemoteConfig(expected),
      metadata: { version: 1, publishedAt: At },
    })
  })

  test('merges over the newest row: objects merge, arrays and scalars replace, null resets', async () => {
    const { service } = make()
    await service.publish(
      {
        store: {
          placements: { shelf_flyer: { enabled: false }, copy_ready: { enabled: false } },
          promos: [promo('a'), promo('b')],
          featured: ['card'],
        },
      },
      { actor: null },
    )

    const { config } = await service.publish(
      { store: { placements: { shelf_flyer: null, store_top: { enabled: false } }, promos: [promo('c')] } },
      { actor: null },
    )

    expect(config.store.placements).toEqual({ copy_ready: { enabled: false }, store_top: { enabled: false } })
    expect(config.store.promos.map((each) => each.id)).toEqual(['c'])
    expect(config.store.featured).toEqual(['card'])
  })

  test('merges over D1 and not over KV, which may be behind', async () => {
    const { service, served } = make()
    await service.publish({ store: { featured: ['card'] } }, { actor: null })
    await served.put(DefaultRemoteConfig, { version: 0, publishedAt: 0 })

    const { config } = await service.publish({ schema: 1 }, { actor: null })

    expect(config.store.featured).toEqual(['card'])
  })

  test('refuses a merged document that does not pass, naming each problem, and writes nothing', async () => {
    const { history, service, served } = make()

    const error = await refusal(
      service.publish(
        { store: { placements: { shelf_sign: {} }, promos: [promo('a', 'pack:Laserdisc'), promo('a')] } },
        { actor: null },
      ),
    )

    expect(error.status).toBe(400)
    expect(error.code).toBe('BAD_REQUEST')
    expect(error.message).toContain('shelf_sign is not a placement')
    expect(error.message).toContain('pack:Laserdisc is not a store target')
    expect(error.message).toContain('a is the id of an earlier promo')
    expect(await history.history(10)).toEqual([])
    expect((await served.read()).metadata).toBeNull()
  })

  test('checks the whole document, so a valid partial over an invalid row is refused', async () => {
    const { history, service } = make()
    await history.append(
      { store: { promos: [promo('old', 'pack:Laserdisc')] } },
      { actor: null, note: null, createdAt: 0 },
    )

    const error = await refusal(service.publish({ store: { featured: ['card'] } }, { actor: null }))

    expect(error.message).toContain('pack:Laserdisc')
  })

  test('appends to D1 before it writes KV: a failed KV write leaves the row and reaches the caller', async () => {
    const { history, service, served } = make(failingWrites())

    await expect(service.publish({ store: { featured: ['card'] } }, { actor: null })).rejects.toThrow('KV is down')

    expect((await history.history(10)).map((row) => row.version)).toEqual([1])
    expect((await served.read()).metadata).toBeNull()
  })

  test('a publish after a failed KV write brings KV level', async () => {
    await make(failingWrites())
      .service.publish({ store: { featured: ['card'] } }, { actor: null })
      .catch(() => undefined)
    const { service, served } = make()

    await service.publish({ schema: 1 }, { actor: null })

    expect(await served.read()).toMatchObject({ config: { store: { featured: ['card'] } }, metadata: { version: 2 } })
  })
})

describe('two publishes at once', () => {
  test('leave KV on the newer row when the older one writes KV last', async () => {
    const history = new D1RemoteConfigHistoryRepo(env.DB)
    const newer = RemoteConfig.parse({ store: { featured: ['store'] } })
    // Before this publish's KV write lands, another publishes and writes KV first: this one's write
    // then lands last, with the older row.
    let raced = false
    const overtaken = new Proxy(env.CONFIG, {
      get: (target, key) =>
        key === 'put'
          ? async (...put: Parameters<KVNamespace['put']>) => {
              if (!raced) {
                raced = true
                const version = await history.append(newer, { actor: null, note: 'the other', createdAt: At + 10 })
                await new KvRemoteConfigRepo(env.CONFIG).put(newer, { version, publishedAt: At + 10 })
              }
              return target.put(...put)
            }
          : (Reflect.get(target, key) as unknown as (...args: unknown[]) => unknown).bind(target),
    })
    const { service, served } = make(overtaken)

    const published = await service.publish({ store: { featured: ['card'] } }, { actor: null })

    expect(published.version).toBe(1)
    expect(await served.read()).toEqual({
      config: readStoredRemoteConfig(newer),
      metadata: { version: 2, publishedAt: At + 10 },
    })
  })
})

describe('rollback', () => {
  test('re-appends that version whole, with a note, and serves it', async () => {
    const { history, service, served } = make()
    const first = await service.publish({ store: { featured: ['card'], promos: [promo('a')] } }, { actor: null })
    await service.publish({ store: { featured: ['store'] } }, { actor: null })

    const rolled = await service.rollback(first.version, { actor: 'cli:me' })

    expect(rolled.version).toBe(3)
    expect(rolled.config).toEqual(first.config)
    const [newest] = await history.history(1)
    expect(newest).toMatchObject({ version: 3, actor: 'cli:me', note: 'rollback to v1', data: first.config })
    expect(await served.read()).toMatchObject({ config: first.config, metadata: { version: 3 } })
  })

  test('replaces rather than merges', async () => {
    const { service } = make()
    const first = await service.publish({ store: { featured: ['card'] } }, { actor: null })
    await service.publish({ store: { placements: { shelf_flyer: { enabled: false } } } }, { actor: null })

    const { config } = await service.rollback(first.version, { actor: null })

    expect(config.store.placements).toEqual({})
  })

  test('refuses a version that does not exist, writing nothing', async () => {
    const { history, service } = make()

    const error = await refusal(service.rollback(7, { actor: null }))

    expect(error.status).toBe(404)
    expect(await history.history(10)).toEqual([])
  })

  test('refuses a version that no longer passes the check', async () => {
    const { history, service } = make()
    await history.append({ store: { featured: ['pack:Laserdisc'] } }, { actor: null, note: null, createdAt: 0 })

    const error = await refusal(service.rollback(1, { actor: null }))

    expect(error.status).toBe(400)
    expect((await history.history(10)).length).toBe(1)
  })
})

describe('versions', () => {
  test('lists the newest first, up to the limit', async () => {
    const { service } = make()
    for (const featured of ['card', 'store', 'own_the_store']) {
      await service.publish({ store: { featured: [featured] } }, { actor: null, note: featured })
    }

    expect((await service.versions(2)).map((row) => [row.version, row.note])).toEqual([
      [3, 'own_the_store'],
      [2, 'store'],
    ])
  })
})

describe('a publish made over a version that has since been replaced', () => {
  /** A history whose first conditional append is overtaken: [other] publishes just before it lands. */
  function overtaken(other: () => Promise<unknown>) {
    const history = new D1RemoteConfigHistoryRepo(env.DB)
    let raced = false
    const appendIfNewest = history.appendIfNewest.bind(history)
    history.appendIfNewest = async (...args) => {
      if (!raced) {
        raced = true
        await other()
      }
      return appendIfNewest(...args)
    }
    let clock = At
    return new RemoteConfigService(new KvRemoteConfigRepo(env.CONFIG), history, () => clock++)
  }

  test('without a base of its own, is merged again over the newer one, so both changes survive', async () => {
    const { service: other } = make()
    await other.publish({ store: { featured: ['card'] } }, { actor: 'a' })
    const service = overtaken(() =>
      other.publish({ store: { placements: { shelf_flyer: { enabled: false } } } }, { actor: 'b' }),
    )

    const published = await service.publish({ store: { promos: [promo('p')] } }, { actor: 'c' })

    expect(published.version).toBe(3)
    expect(published.config.store.featured).toEqual(['card'])
    expect(published.config.store.placements).toEqual({ shelf_flyer: { enabled: false } })
    expect(published.config.store.promos.map((each) => each.id)).toEqual(['p'])
  })

  test('with a stale base, is refused with 409 CONFLICT and writes neither row', async () => {
    const { history, service } = make()
    await service.publish({ store: { featured: ['card'] } }, { actor: null })
    await service.publish({ store: { featured: ['store'] } }, { actor: null })

    const error = await refusal(service.publish({ schema: 1 }, { actor: null }, 1))

    expect(error.status).toBe(409)
    expect(error.code).toBe('CONFLICT')
    expect(error.message).toContain('v2 is the newest')
    expect((await history.history(10)).map((row) => row.version)).toEqual([2, 1])
    const audit = await env.DB.prepare('SELECT count(*) AS n FROM admin_audit').first<{ n: number }>()
    expect(audit?.n).toBe(2)
  })

  test('with a base that is overtaken between the read and the write, is refused with 409', async () => {
    const { service: other } = make()
    await other.publish({ store: { featured: ['card'] } }, { actor: null })
    const service = overtaken(() => other.publish({ store: { featured: ['store'] } }, { actor: null }))

    const error = await refusal(service.publish({ schema: 1 }, { actor: null }, 1))

    expect(error.status).toBe(409)
    expect((await other.versions(10)).map((row) => row.version)).toEqual([2, 1])
  })

  test('with the current base, publishes; null and 0 mean nothing published', async () => {
    const { service } = make()

    expect((await service.publish({ schema: 1 }, { actor: null }, null)).version).toBe(1)
    expect((await service.publish({ schema: 1 }, { actor: null }, 1)).version).toBe(2)
    expect((await refusal(service.publish({ schema: 1 }, { actor: null }, 0))).status).toBe(409)
  })

  test('a rollback with a stale base is refused too', async () => {
    const { service } = make()
    await service.publish({ store: { featured: ['card'] } }, { actor: null })
    await service.publish({ store: { featured: ['store'] } }, { actor: null })

    expect((await refusal(service.rollback(1, { actor: null }, 1))).status).toBe(409)
    expect((await service.rollback(1, { actor: null }, 2)).version).toBe(3)
  })
})
