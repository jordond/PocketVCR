import { describe, expect, test } from 'vitest'
import { makeApp } from '../index'
import { Audience, ellipticKey, expiredToken, Operator, strangerKey, testKeys, token } from '../test/access'
import { bindings } from '../test/bindings'
import { cfAccess, DevActor, devBypassOpen } from './cf-access'

const app = makeApp(cfAccess(testKeys))

const me = (headers: Record<string, string>, over: Partial<Cloudflare.Env> = {}) =>
  Promise.resolve(app.request('https://admin.pocketvcr.com/api/me', { headers }, bindings(over)))

const withToken = async (signed: Promise<string> | string, over: Partial<Cloudflare.Env> = {}) =>
  me({ 'Cf-Access-Jwt-Assertion': await signed }, over)

const code = async (response: Response): Promise<string> =>
  ((await response.json()) as { error: { code: string } }).error.code

describe('cfAccess', () => {
  test('admits a valid token and takes its email as the actor', async () => {
    const response = await withToken(token())

    expect(response.status).toBe(200)
    expect(await response.json()).toEqual({ actor: Operator })
  })

  test('answers 401 with no token, in the api error shape', async () => {
    const response = await me({})

    expect(response.status).toBe(401)
    expect(await response.json()).toEqual({ error: { code: 'UNAUTHORIZED', message: 'No Cloudflare Access session' } })
  })

  test('answers 403 for an expired token', async () => {
    const response = await withToken(expiredToken())

    expect(response.status).toBe(403)
    expect(await code(response)).toBe('FORBIDDEN')
  })

  test('answers 403 for a token for another audience', async () => {
    expect((await withToken(token({ audience: 'another-application' }))).status).toBe(403)
  })

  test('answers 403 for a token from another issuer', async () => {
    expect((await withToken(token({ issuer: 'https://elsewhere.cloudflareaccess.com' }))).status).toBe(403)
  })

  test('answers 403 for a token in another algorithm, or signed by another key', async () => {
    expect((await withToken(token({ alg: 'ES256', key: ellipticKey }))).status).toBe(403)
    expect((await withToken(token({ key: strangerKey }))).status).toBe(403)
  })

  test('answers 403 for a token that names no email, and for one that is not a token', async () => {
    expect((await withToken(token({ email: null }))).status).toBe(403)
    expect((await withToken('not.a.token')).status).toBe(403)
  })

  test("refuses a valid token on a Worker configured with another application's audience", async () => {
    const response = await withToken(token(), { CF_ACCESS_AUD: 'another-application-aud' })

    expect(response.status).toBe(403)
  })

  test('refuses a valid token when the audience or the team is blank outside the dev bypass', async () => {
    expect((await withToken(token(), { CF_ACCESS_AUD: '' })).status).toBe(403)
    expect((await withToken(token(), { CF_ACCESS_AUD: '   ' })).status).toBe(403)
    expect((await withToken(token(), { CF_ACCESS_TEAM_DOMAIN: '' })).status).toBe(403)
    expect((await withToken(token(), { CF_ACCESS_TEAM_DOMAIN: '   ' })).status).toBe(403)
  })

  test('refuses a valid token on a Worker configured with a team whose keys it cannot find', async () => {
    const response = await withToken(token(), { CF_ACCESS_TEAM_DOMAIN: 'another-team.cloudflareaccess.com' })

    expect(response.status).toBe(403)
    expect(await code(response)).toBe('FORBIDDEN')
  })

  test('refuses every request on a Worker whose team secret or audience was never set', async () => {
    const absent = (...keys: string[]) =>
      Object.fromEntries(keys.map((key) => [key, undefined])) as unknown as Partial<Cloudflare.Env>
    const unset = [
      absent('CF_ACCESS_TEAM_DOMAIN'),
      absent('CF_ACCESS_AUD'),
      absent('CF_ACCESS_TEAM_DOMAIN', 'CF_ACCESS_AUD'),
    ]
    for (const over of unset) {
      const verified = await withToken(token(), over)
      expect(verified.status).toBe(403)
      expect(await verified.json()).toEqual({
        error: { code: 'FORBIDDEN', message: 'Cloudflare Access is not configured' },
      })
      expect((await me({}, over)).status).toBe(401)
      expect((await me({}, { ...over, ENVIRONMENT: 'dev' })).status).toBe(401)
    }
  })
})

describe('the dev bypass', () => {
  test('stays shut in production with a real audience', async () => {
    expect((await me({})).status).toBe(401)
  })

  test('stays shut when ENVIRONMENT says dev but an audience is configured', async () => {
    expect((await me({}, { ENVIRONMENT: 'dev' })).status).toBe(401)
    expect((await me({}, { ENVIRONMENT: 'dev', CF_ACCESS_AUD: 'another-application-aud' })).status).toBe(401)
  })

  test('stays shut when the audience is blank but ENVIRONMENT is production', async () => {
    expect((await me({}, { CF_ACCESS_AUD: '' })).status).toBe(401)
  })

  test('opens only when ENVIRONMENT is dev and the audience is blank', async () => {
    const response = await me({}, { ENVIRONMENT: 'dev', CF_ACCESS_AUD: '' })

    expect(response.status).toBe(200)
    expect(await response.json()).toEqual({ actor: DevActor })
  })

  test('is decided by both values exactly', () => {
    expect(devBypassOpen({ ENVIRONMENT: 'dev', CF_ACCESS_AUD: '' })).toBe(true)
    expect(devBypassOpen({ ENVIRONMENT: 'dev', CF_ACCESS_AUD: ' ' })).toBe(false)
    expect(devBypassOpen({ ENVIRONMENT: 'Dev', CF_ACCESS_AUD: '' })).toBe(false)
    expect(devBypassOpen({ ENVIRONMENT: 'production', CF_ACCESS_AUD: '' })).toBe(false)
    expect(devBypassOpen({ ENVIRONMENT: 'dev', CF_ACCESS_AUD: Audience })).toBe(false)
  })
})
