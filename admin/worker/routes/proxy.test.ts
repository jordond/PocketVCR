import { AdminHeader } from '@pocketvcr/shared'
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { makeApp } from '../index'
import { cfAccess } from '../middleware/cf-access'
import { Operator, testKeys, token } from '../test/access'
import { bindings, fakeApi } from '../test/bindings'
import { upstreamUrl } from './proxy'

const app = makeApp(cfAccess(testKeys))
const Origin = 'https://admin.pocketvcr.com'

/**
 * Calls `path` on the dashboard, signed in, against a fake api that records what it received.
 */
async function call(path: string, init: RequestInit = {}, answer?: (request: Request) => Response) {
  const { api, received } = fakeApi(answer)
  const headers = new Headers(init.headers)
  headers.set('Cf-Access-Jwt-Assertion', await token())
  const response = await app.request(`${Origin}${path}`, { ...init, headers }, bindings({ API: api }))
  return { response, received }
}

describe('the proxy', () => {
  test('maps /api/* to the api /v1/admin/*, keeping the query string', async () => {
    const { response, received } = await call('/api/config/history?limit=5')

    expect(response.status).toBe(200)
    expect(received.map((each) => [each.method, each.url])).toEqual([
      ['GET', 'https://api.internal/v1/admin/config/history?limit=5'],
    ])
  })

  test("stamps the internal secret and the verified actor, the Worker's and no one else's", async () => {
    const { received } = await call('/api/config')

    expect(received[0]?.headers.get(AdminHeader.InternalSecret)).toBe(env.INTERNAL_API_SECRET)
    expect(received[0]?.headers.get(AdminHeader.Actor)).toBe(Operator)
  })

  test('sends the secret blank, never a guess, on a Worker whose secret was never set', async () => {
    const { api, received } = fakeApi()
    const { INTERNAL_API_SECRET: _, ...unset } = bindings({ API: api })
    const headers = { 'Cf-Access-Jwt-Assertion': await token(), 'X-Internal-Secret': 'guessed' }

    await app.request(`${Origin}/api/config`, { headers }, unset)

    expect(received[0]?.headers.get(AdminHeader.InternalSecret)).toBe('')
  })

  test("strips the caller's credentials and every Cloudflare Access header", async () => {
    const { received } = await call('/api/config', {
      headers: {
        Cookie: 'CF_Authorization=session; __cf_bm=x',
        Authorization: 'Bearer something',
        'Cf-Access-Client-Id': 'id',
        'Cf-Access-Client-Secret': 'secret',
        'X-Kept': 'yes',
      },
    })

    const headers = received[0]?.headers
    for (const name of [
      'cookie',
      'authorization',
      'cf-access-jwt-assertion',
      'cf-access-client-id',
      'cf-access-client-secret',
    ]) {
      expect(headers?.has(name), name).toBe(false)
    }
    expect(headers?.get('X-Kept')).toBe('yes')
  })

  test('replaces a spoofed X-Admin-Actor and X-Internal-Secret, whatever their case', async () => {
    const { received } = await call('/api/config', {
      headers: { 'x-admin-actor': 'someone-else@example.com', 'X-INTERNAL-SECRET': 'guess' },
    })

    expect(received[0]?.headers.get(AdminHeader.Actor)).toBe(Operator)
    expect(received[0]?.headers.get(AdminHeader.InternalSecret)).toBe(env.INTERNAL_API_SECRET)
  })

  test("passes the operator's address on, for the api's rate limit", async () => {
    const { received } = await call('/api/config', { headers: { 'cf-connecting-ip': '198.51.100.20' } })

    expect(received[0]?.headers.get('cf-connecting-ip')).toBe('198.51.100.20')
  })

  test('passes a write on with its body, and the answer back as the api gave it', async () => {
    const { response, received } = await call(
      '/api/config',
      { method: 'PUT', body: '{"config":{}}', headers: { Origin, 'content-type': 'application/json' } },
      () => Response.json({ error: { code: 'BAD_REQUEST', message: 'no' } }, { status: 400 }),
    )

    expect(received[0]).toMatchObject({ method: 'PUT', body: '{"config":{}}' })
    expect(response.status).toBe(400)
    expect(await response.json()).toEqual({ error: { code: 'BAD_REQUEST', message: 'no' } })
  })

  test('answers /api/me itself, without the api', async () => {
    const { response, received } = await call('/api/me')

    expect(await response.json()).toEqual({ actor: Operator })
    expect(received).toEqual([])
  })

  test('never calls the api without a verified session', async () => {
    const { api, received } = fakeApi()

    const response = await app.request(`${Origin}/api/config`, {}, bindings({ API: api }))

    expect(response.status).toBe(401)
    expect(received).toEqual([])
  })
})

describe('a path that tries to leave /api/', () => {
  test('cannot reach another api route', async () => {
    for (const path of [
      '/api/..%2f..%2fhealth',
      '/api/config%2F..%2F..%2Fv1%2Fconfig',
      '/api/%2e%2e%2fhealth',
      '/api/config%5c..%5chealth',
      '/api//v1/config',
    ]) {
      const { response, received } = await call(path)
      expect(received, path).toEqual([])
      expect(response.status, path).toBe(404)
    }
  })

  test('resolved by the URL parser lands outside /api/ and gets the page, not the api', async () => {
    for (const path of ['/api/%2e%2e/%2e%2e/health', '/api/config/.%2e/.%2e/v1/config', '/api/../v1/config']) {
      const { response, received } = await call(path)
      expect(received, path).toEqual([])
      expect(response.headers.get('content-type'), path).toMatch(/^text\/html/)
    }
  })

  test('resolved by the URL parser inside /api/ stays under /v1/admin/', async () => {
    const { received } = await call('/api/config/.%2e/audit')

    expect(received.map((each) => each.url)).toEqual(['https://api.internal/v1/admin/audit'])
  })

  test('maps only under /v1/admin/', () => {
    expect(upstreamUrl(`${Origin}/api/config`)?.href).toBe('https://api.internal/v1/admin/config')
    expect(upstreamUrl(`${Origin}/api`)).toBeNull()
    expect(upstreamUrl(`${Origin}/apiconfig`)).toBeNull()
    expect(upstreamUrl(`${Origin}/api/..%2fconfig`)).toBeNull()
  })
})

describe('a change from another origin', () => {
  test('is refused with 403 and never reaches the api', async () => {
    for (const headers of [
      { Origin: 'https://evil.example' },
      { 'Sec-Fetch-Site': 'cross-site' },
      { Origin, 'Sec-Fetch-Site': 'same-site' },
      {},
    ]) {
      const { response, received } = await call('/api/config', { method: 'PUT', body: '{}', headers })
      expect(response.status, JSON.stringify(headers)).toBe(403)
      expect(received).toEqual([])
    }
  })

  test('from this origin goes through', async () => {
    for (const headers of [
      { Origin },
      { 'Sec-Fetch-Site': 'same-origin' },
      { Origin, 'Sec-Fetch-Site': 'same-origin' },
    ]) {
      const { response } = await call('/api/config/rollback', { method: 'POST', body: '{"version":1}', headers })
      expect(response.status, JSON.stringify(headers)).toBe(200)
    }
  })

  test('a read from anywhere is let through to the gate', async () => {
    const { response } = await call('/api/config', { headers: { Origin: 'https://evil.example' } })

    expect(response.status).toBe(200)
  })
})

describe('the Worker', () => {
  test('sends a content security policy of its own origin only', async () => {
    const { response } = await call('/api/me')

    const policy = response.headers.get('Content-Security-Policy') ?? ''
    expect(policy).toContain("default-src 'self'")
    expect(policy).toContain("frame-ancestors 'none'")
    expect(policy).not.toMatch(/unsafe-inline|unsafe-eval|https?:/)
  })

  test('answers a throw with a bare 500 that has neither the message nor the stack', async () => {
    const { response } = await call('/api/config', {}, () => {
      throw new Error('api blew up at /secret/path')
    })

    expect(response.status).toBe(500)
    const text = await response.text()
    expect(JSON.parse(text)).toEqual({ error: { code: 'INTERNAL', message: 'Internal error' } })
    expect(text).not.toContain('blew up')
  })
})
