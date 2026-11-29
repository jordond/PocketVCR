import { afterEach, describe, expect, test, vi } from 'vitest'
import { ApiError, getMe, getStoredConfig } from './api'

/**
 * Stubs fetch with one answer and records what it was asked.
 */
function answer(response: Response | Error) {
  const fetch = vi.fn(async (_input: RequestInfo | URL, _init?: RequestInit) => {
    if (response instanceof Error) throw response
    return response
  })
  vi.stubGlobal('fetch', fetch)
  return fetch
}

async function failure(call: Promise<unknown>): Promise<ApiError> {
  const error = await call.then(
    () => undefined,
    (err: unknown) => err,
  )
  if (!(error instanceof ApiError)) throw new Error(`expected an ApiError, got ${String(error)}`)
  return error
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('the api client', () => {
  test('calls its own origin under /api with the session cookie, and reads the answer', async () => {
    const fetch = answer(Response.json({ actor: 'ops@pocketvcr.com' }))

    expect(await getMe()).toEqual({ actor: 'ops@pocketvcr.com' })
    expect(fetch.mock.calls[0]?.[0]).toBe('/api/me')
    expect(fetch.mock.calls[0]?.[1]).toMatchObject({ credentials: 'same-origin' })
  })

  test("surfaces an error in the api's shape as its code and message", async () => {
    answer(Response.json({ error: { code: 'UNAUTHORIZED', message: 'No Cloudflare Access session' } }, { status: 401 }))

    const error = await failure(getStoredConfig())

    expect(error).toMatchObject({ status: 401, code: 'UNAUTHORIZED', message: 'No Cloudflare Access session' })
  })

  test('names the status of an error whose body is not in that shape', async () => {
    answer(new Response('<html>bad gateway</html>', { status: 502 }))

    const error = await failure(getStoredConfig())

    expect(error).toMatchObject({ status: 502, code: 'HTTP_ERROR', message: 'The request failed with status 502.' })
  })

  test('refuses a success whose body is not the expected shape', async () => {
    answer(Response.json({ config: [], version: 'one' }))

    expect(await failure(getStoredConfig())).toMatchObject({ code: 'UNEXPECTED_RESPONSE' })
  })

  test('says how to sign in again when the request gets no answer', async () => {
    answer(new TypeError('Failed to fetch'))

    const error = await failure(getMe())

    expect(error.code).toBe('NETWORK')
    expect(error.message).toContain('reload the page to sign in again')
  })
})
