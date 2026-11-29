// Tests wrangler.jsonc as committed, which vite.config.ts reads in Node and hands in as
// TEST_WRANGLER. Covers the settings the gate depends on, so no deploy can lose one
// without a test failing.
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { devBypassOpen } from './middleware/cf-access'

type Committed = {
  account_id?: string
  workers_dev?: boolean
  preview_urls?: boolean
  vars?: Record<string, string>
  services?: { binding: string; service: string; entrypoint?: string }[]
  assets?: { run_worker_first?: string[] }
}

const committed = JSON.parse((env as unknown as { TEST_WRANGLER: string }).TEST_WRANGLER) as Committed

describe('wrangler.jsonc', () => {
  test('has no workers.dev address and no preview URLs', () => {
    expect(committed.workers_dev).toBe(false)
    expect(committed.preview_urls).toBe(false)
  })

  test('is production, with an audience that is not blank, so the dev bypass is shut', () => {
    const vars = committed.vars ?? {}
    expect(vars.ENVIRONMENT).toBe('production')
    expect(vars.CF_ACCESS_AUD?.trim()).not.toBe('')
    expect(devBypassOpen({ ENVIRONMENT: vars.ENVIRONMENT ?? '', CF_ACCESS_AUD: vars.CF_ACCESS_AUD ?? '' })).toBe(false)
  })

  test('holds no secret as a var', () => {
    expect(Object.keys(committed.vars ?? {})).not.toContain('INTERNAL_API_SECRET')
  })

  test('names no account and no Access team: they come from the environment and a Worker secret', () => {
    expect(committed.account_id).toBeUndefined()
    expect(Object.keys(committed.vars ?? {})).not.toContain('CF_ACCESS_TEAM_DOMAIN')
  })

  test("runs the Worker first for /api/* only, and binds the api's AdminApi entrypoint", () => {
    expect(committed.assets?.run_worker_first).toEqual(['/api/*'])
    expect(committed.services).toEqual([{ binding: 'API', service: 'pocketvcr-api', entrypoint: 'AdminApi' }])
  })
})
