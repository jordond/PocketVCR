// Tests /v1/admin/config and /v1/admin/audit through the Worker's AdminApi entrypoint, against the
// local KV and D1, emptied and migrated before every test (src/test/setup.ts).
import { AdminErrorBody, AdminHeader, checkForPublish, RemoteConfig } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'

const Operator = 'ops@pocketvcr.com'

const call = (method: string, path: string, body?: unknown, headers: Record<string, string> = {}) =>
  exports.AdminApi.fetch(
    new Request(`https://api.internal${path}`, {
      method,
      headers: {
        'cf-connecting-ip': '192.0.2.50',
        'content-type': 'application/json',
        [AdminHeader.InternalSecret]: env.INTERNAL_API_SECRET,
        [AdminHeader.Actor]: Operator,
        ...headers,
      },
      ...(body === undefined ? {} : { body: typeof body === 'string' ? body : JSON.stringify(body) }),
    }),
  )

const json = async (response: Response): Promise<Record<string, unknown>> =>
  (await response.json()) as Record<string, unknown>

const flyerOff = { store: { placements: { shelf_flyer: { enabled: false } } } }

describe('GET /v1/admin/config', () => {
  test('answers {} at version null while nothing is published', async () => {
    const response = await call('GET', '/v1/admin/config')

    expect(response.status).toBe(200)
    expect(await response.json()).toEqual({
      config: {},
      version: null,
      publishedAt: null,
      actor: null,
      note: null,
      served: null,
      experimentKeys: { keys: [], cap: 40 },
    })
  })

  test('answers the stored document from D1, with its version, time, actor and note', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff, note: 'flyer off' })

    const body = await json(await call('GET', '/v1/admin/config'))

    expect(body).toMatchObject({ version: 1, actor: Operator, note: 'flyer off', config: RemoteConfig.parse(flyerOff) })
    expect(typeof body.publishedAt).toBe('number')
  })

  test('answers the stored document whole, server-only keys and all, and not KV', async () => {
    await env.DB.prepare('INSERT INTO remote_config (data, actor, note, created_at) VALUES (?, ?, ?, ?)')
      .bind(JSON.stringify({ schema: 1, conditions: [{ id: 'later' }] }), 'cli:me', null, 5)
      .run()

    const body = await json(await call('GET', '/v1/admin/config'))

    expect(body).toEqual({
      config: { schema: 1, conditions: [{ id: 'later' }] },
      version: 1,
      publishedAt: 5,
      actor: 'cli:me',
      note: null,
      served: null,
      experimentKeys: { keys: [], cap: 40 },
    })
  })

  test('names the version KV serves, the same as the newest after a publish', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff })

    const body = await json(await call('GET', '/v1/admin/config'))

    expect(body.served).toEqual({ version: 1, publishedAt: body.publishedAt })
  })

  test('names the version KV serves when it is behind the newest', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff })
    await env.DB.prepare('INSERT INTO remote_config (data, actor, note, created_at) VALUES (?, ?, ?, ?)')
      .bind(JSON.stringify({ schema: 1 }), 'cli:me', null, 9)
      .run()

    const body = await json(await call('GET', '/v1/admin/config'))

    expect(body).toMatchObject({ version: 2, served: { version: 1 } })
  })
})

describe('PUT /v1/admin/config', () => {
  test('publishes, and GET /v1/config serves it', async () => {
    const response = await call('PUT', '/v1/admin/config', { config: flyerOff })

    expect(response.status).toBe(200)
    expect(await json(response)).toMatchObject({ version: 1, config: RemoteConfig.parse(flyerOff) })
    const served = await exports.default.fetch(
      new Request('https://api.pocketvcr.com/v1/config', { headers: { 'cf-connecting-ip': '192.0.2.51' } }),
    )
    expect(served.headers.get('X-PVCR-Config-Version')).toBe('1')
    expect(await served.json()).toEqual(RemoteConfig.parse(flyerOff))
  })

  test('records the actor and the note in the history', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff, note: 'flyer off' })

    const body = await json(await call('GET', '/v1/admin/config/history'))

    expect(body.versions).toEqual([{ version: 1, publishedAt: expect.any(Number), actor: Operator, note: 'flyer off' }])
  })

  test('refuses a document that does not pass with 400, naming every problem with its path, and writes nothing', async () => {
    const response = await call('PUT', '/v1/admin/config', {
      config: { store: { placements: { shelf_sign: {} }, featured: ['pack:Laserdisc'] } },
    })

    expect(response.status).toBe(400)
    const { error } = (await response.json()) as { error: { code: string; message: string } }
    expect(error.code).toBe('BAD_REQUEST')
    expect(error.message).toContain('shelf_sign is not a placement')
    expect(error.message).toContain('store.placements')
    expect(error.message).toContain('pack:Laserdisc is not a store target')
    expect(error.message).toContain('store.featured[0]')
    expect(await json(await call('GET', '/v1/admin/config'))).toMatchObject({ version: null })
  })

  test("sends the refused publish's problems one by one beside the message", async () => {
    const config = { store: { placements: { shelf_sign: {} }, featured: ['pack:Laserdisc'] } }
    const checked = checkForPublish(config, { experimentKeysEverPublished: [] })
    if (checked.ok) throw new Error('the document was meant not to pass')

    const response = await call('PUT', '/v1/admin/config', { config })

    const { error } = AdminErrorBody.parse(await response.json())
    expect(error.message).toBe(checked.message)
    expect(error.problems).toEqual(checked.problems)
    expect(error.problems.map(({ path }) => path)).toEqual([
      ['store', 'placements', 'shelf_sign'],
      ['store', 'featured', 0],
    ])
  })

  test('refuses a body that is not JSON, not an object, or has an unknown key', async () => {
    for (const body of ['{not json', { config: [] }, { config: {}, actor: 'someone else' }, {}]) {
      const response = await call('PUT', '/v1/admin/config', body)
      expect(response.status).toBe(400)
      expect(await json(response)).toMatchObject({ error: { code: 'BAD_REQUEST' } })
    }
  })
})

describe('a change with baseVersion', () => {
  test('is published while its base is the newest version', async () => {
    expect((await call('PUT', '/v1/admin/config', { config: flyerOff, baseVersion: null })).status).toBe(200)
    expect((await call('PUT', '/v1/admin/config', { config: flyerOff, baseVersion: 1 })).status).toBe(200)
    expect((await call('POST', '/v1/admin/config/rollback', { version: 1, baseVersion: 2 })).status).toBe(200)
  })

  test('is refused with 409 CONFLICT when its base is stale, and writes neither the version nor the audit row', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff })
    await call('PUT', '/v1/admin/config', { config: { store: { featured: ['card'] } } })

    for (const [path, body] of [
      ['/v1/admin/config', { config: { store: { featured: ['store'] } }, baseVersion: 1 }],
      ['/v1/admin/config', { config: { store: { featured: ['store'] } }, baseVersion: 0 }],
      ['/v1/admin/config/rollback', { version: 1, baseVersion: 1 }],
    ] as const) {
      const response = await call(path.endsWith('rollback') ? 'POST' : 'PUT', path, body)
      expect(response.status).toBe(409)
      expect(await json(response)).toMatchObject({ error: { code: 'CONFLICT' } })
    }
    expect(await json(await call('GET', '/v1/admin/config'))).toMatchObject({ version: 2 })
    expect((await json(await call('GET', '/v1/admin/audit'))).entries).toHaveLength(2)
  })
})

describe('POST /v1/admin/config/rollback', () => {
  test('publishes that version again, noted, and serves it', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff })
    await call('PUT', '/v1/admin/config', { config: { store: { featured: ['card'] } } })

    const response = await call('POST', '/v1/admin/config/rollback', { version: 1 })

    expect(response.status).toBe(200)
    expect(await json(response)).toMatchObject({ version: 3, config: RemoteConfig.parse(flyerOff) })
    expect(await json(await call('GET', '/v1/admin/config'))).toMatchObject({
      version: 3,
      note: 'rollback to v1',
      actor: Operator,
    })
  })

  test('answers 404 for a version that does not exist', async () => {
    const response = await call('POST', '/v1/admin/config/rollback', { version: 9 })

    expect(response.status).toBe(404)
    expect(await json(response)).toMatchObject({ error: { code: 'NOT_FOUND' } })
  })

  test('refuses a version that no longer passes with 400 and its problems one by one, and writes nothing', async () => {
    const stale = { schema: 1, store: { placements: { shelf_sign: {} } } }
    await env.DB.prepare('INSERT INTO remote_config (data, actor, note, created_at) VALUES (?, ?, ?, ?)')
      .bind(JSON.stringify(stale), 'cli:me', null, 5)
      .run()
    const checked = checkForPublish(stale, { experimentKeysEverPublished: [] })
    if (checked.ok) throw new Error('the document was meant not to pass')

    const response = await call('POST', '/v1/admin/config/rollback', { version: 1 })

    expect(response.status).toBe(400)
    const { error } = AdminErrorBody.parse(await response.json())
    expect(error.code).toBe('BAD_REQUEST')
    expect(error.message).toBe(checked.message)
    expect(error.problems).toEqual(checked.problems)
    expect(error.problems.map(({ path }) => path)).toEqual([['store', 'placements', 'shelf_sign']])
    expect(await json(await call('GET', '/v1/admin/config'))).toMatchObject({ version: 1 })
  })
})

describe('GET /v1/admin/config/history', () => {
  test('lists newest first, up to the limit, and refuses a limit out of range', async () => {
    for (const featured of ['card', 'store', 'own_the_store']) {
      await call('PUT', '/v1/admin/config', { config: { store: { featured: [featured] } }, note: featured })
    }

    const body = await json(await call('GET', '/v1/admin/config/history?limit=2'))

    expect((body.versions as { version: number; note: string }[]).map((row) => [row.version, row.note])).toEqual([
      [3, 'own_the_store'],
      [2, 'store'],
    ])
    expect((await call('GET', '/v1/admin/config/history?limit=0')).status).toBe(400)
    expect((await call('GET', '/v1/admin/config/history?limit=1000')).status).toBe(400)
  })

  test('lists the next page with before: the versions older than it', async () => {
    for (const featured of ['card', 'store', 'own_the_store']) {
      await call('PUT', '/v1/admin/config', { config: { store: { featured: [featured] } }, note: featured })
    }

    const body = await json(await call('GET', '/v1/admin/config/history?limit=5&before=3'))

    expect((body.versions as { version: number }[]).map((row) => row.version)).toEqual([2, 1])
    expect((await call('GET', '/v1/admin/config/history?before=0')).status).toBe(400)
  })
})

describe('GET /v1/admin/config/versions/:version', () => {
  test('answers that version with its document as written', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff, note: 'flyer off' })
    await call('PUT', '/v1/admin/config', { config: { store: { featured: ['card'] } } })

    const body = await json(await call('GET', '/v1/admin/config/versions/1'))

    expect(body).toEqual({
      version: 1,
      publishedAt: expect.any(Number),
      actor: Operator,
      note: 'flyer off',
      config: { ...RemoteConfig.parse(flyerOff), conditions: [], overrides: {} },
    })
  })

  test('answers 404 for a version that does not exist, and 400 for one that is not a version', async () => {
    const missing = await call('GET', '/v1/admin/config/versions/9')
    expect(missing.status).toBe(404)
    expect(await json(missing)).toMatchObject({ error: { code: 'NOT_FOUND' } })
    expect((await call('GET', '/v1/admin/config/versions/zero')).status).toBe(400)
    expect((await call('GET', '/v1/admin/config/versions/0')).status).toBe(400)
  })
})

describe('GET /v1/admin/audit', () => {
  test('lists a row for each publish and rollback, newest first, with the version each wrote', async () => {
    await call('PUT', '/v1/admin/config', { config: flyerOff, note: 'flyer off' })
    await call('POST', '/v1/admin/config/rollback', { version: 1 })

    const body = await json(await call('GET', '/v1/admin/audit'))

    expect(body.entries).toEqual([
      {
        id: 2,
        at: expect.any(Number),
        actor: Operator,
        eventType: 'config.rollback',
        subjectId: 'remote_config',
        data: { version: 2, note: 'rollback to v1' },
      },
      {
        id: 1,
        at: expect.any(Number),
        actor: Operator,
        eventType: 'config.publish',
        subjectId: 'remote_config',
        data: { version: 1, note: 'flyer off' },
      },
    ])
  })

  test('lists the next page with before: the rows older than that id', async () => {
    for (const featured of ['card', 'store', 'own_the_store']) {
      await call('PUT', '/v1/admin/config', { config: { store: { featured: [featured] } } })
    }

    const body = await json(await call('GET', '/v1/admin/audit?limit=1&before=3'))

    expect((body.entries as { id: number }[]).map((entry) => entry.id)).toEqual([2])
  })

  test('writes no row for a publish that was refused', async () => {
    await call('PUT', '/v1/admin/config', { config: { store: { featured: ['pack:Laserdisc'] } } })

    expect(await json(await call('GET', '/v1/admin/audit'))).toEqual({ entries: [] })
  })
})
