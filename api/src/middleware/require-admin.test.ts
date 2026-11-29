// Tests the gate of /v1/admin/* on a bare app and through the Worker's own fetch handler.
import { AdminHeader } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { Hono } from 'hono'
import { describe, expect, test } from 'vitest'
import type { AdminEnv } from '../env'
import { actorOf, requireAdmin, secretMatches } from './require-admin'

const Secret = env.INTERNAL_API_SECRET

/**
 * Builds a bare app with one gated route that answers the actor, over `bindings`.
 */
const gated = (headers: Record<string, string>, bindings: Partial<Cloudflare.Env> = {}): Promise<Response> => {
  const app = new Hono<AdminEnv>().use('*', requireAdmin).get('/who', (c) => c.json({ actor: c.var.actor }))
  return Promise.resolve(app.request('/who', { headers }, { ...env, ...bindings }))
}

const unauthorized = { error: { code: 'UNAUTHORIZED', message: 'Unauthorized' } }

describe('requireAdmin', () => {
  test('refuses a request with no secret, in the error shape', async () => {
    const response = await gated({})

    expect(response.status).toBe(401)
    expect(await response.json()).toEqual(unauthorized)
  })

  test('refuses a wrong secret, one a character short, and one a character long', async () => {
    for (const presented of ['wrong', Secret.slice(0, -1), `${Secret}x`, Secret.toUpperCase()]) {
      expect((await gated({ [AdminHeader.InternalSecret]: presented })).status).toBe(401)
    }
  })

  test('admits the right secret and records the actor it names', async () => {
    const response = await gated({ [AdminHeader.InternalSecret]: Secret, [AdminHeader.Actor]: '  ops@pocketvcr.com ' })

    expect(response.status).toBe(200)
    expect(await response.json()).toEqual({ actor: 'ops@pocketvcr.com' })
  })

  test('names an actor that is absent or blank admin:unknown', async () => {
    for (const headers of [{}, { [AdminHeader.Actor]: '   ' }]) {
      const response = await gated({ [AdminHeader.InternalSecret]: Secret, ...headers })
      expect(await response.json()).toEqual({ actor: 'admin:unknown' })
    }
  })

  test('fails closed: with the secret unset, empty or blank, nothing is admitted, an empty header neither', async () => {
    for (const unset of [undefined, '', '   ']) {
      const bindings = { INTERNAL_API_SECRET: unset as unknown as string }
      for (const presented of ['', '   ', Secret]) {
        expect((await gated({ [AdminHeader.InternalSecret]: presented }, bindings)).status).toBe(401)
      }
      expect((await gated({}, bindings)).status).toBe(401)
    }
  })
})

describe('secretMatches', () => {
  test('matches only the same text', async () => {
    expect(await secretMatches('abc', 'abc')).toBe(true)
    expect(await secretMatches('abd', 'abc')).toBe(false)
    expect(await secretMatches(undefined, 'abc')).toBe(false)
    expect(await secretMatches('', '')).toBe(false)
  })
})

describe('actorOf', () => {
  test('cuts a long actor to 200 characters', () => {
    expect(actorOf('a'.repeat(500))).toHaveLength(200)
  })
})

describe('/v1/admin on the AdminApi entrypoint', () => {
  const get = (path: string, headers: Record<string, string> = {}) =>
    exports.AdminApi.fetch(
      new Request(`https://api.internal${path}`, { headers: { 'cf-connecting-ip': '192.0.2.40', ...headers } }),
    )

  test('refuses every admin path without the secret, a route or not', async () => {
    for (const path of ['/v1/admin', '/v1/admin/config', '/v1/admin/audit', '/v1/admin/nothing-here']) {
      const response = await get(path)
      expect(response.status, path).toBe(401)
      expect(await response.json()).toEqual(unauthorized)
    }
  })

  test('serves the config with the secret, and an unknown admin path is a 404 only then', async () => {
    expect((await get('/v1/admin/config', { [AdminHeader.InternalSecret]: Secret })).status).toBe(200)
    expect((await get('/v1/admin/nothing-here', { [AdminHeader.InternalSecret]: Secret })).status).toBe(404)
  })

  test('serves nothing but the admin routes', async () => {
    for (const path of ['/v1/config', '/health']) {
      expect((await get(path, { [AdminHeader.InternalSecret]: Secret })).status, path).toBe(404)
    }
  })
})

describe('/v1/admin on the public handler', () => {
  const get = (path: string, headers: Record<string, string> = {}) =>
    exports.default.fetch(
      new Request(`https://api.pocketvcr.com${path}`, { headers: { 'cf-connecting-ip': '192.0.2.41', ...headers } }),
    )

  test('is the ordinary 404, even with the right secret', async () => {
    for (const path of ['/v1/admin', '/v1/admin/config', '/v1/admin/audit', '/v1/admin/config/history']) {
      for (const headers of [{}, { [AdminHeader.InternalSecret]: Secret, [AdminHeader.Actor]: 'ops' }]) {
        const response = await get(path, headers)
        expect(response.status, path).toBe(404)
        expect(await response.json()).toEqual({ error: { code: 'NOT_FOUND', message: 'Not found' } })
      }
    }
  })

  test('leaves the public routes open', async () => {
    expect((await get('/v1/config')).status).toBe(200)
    expect((await get('/health')).status).toBe(200)
  })
})
