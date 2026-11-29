// Tests wrangler.jsonc as committed. vite.config.ts reads it in Node and hands it in,
// parsed, as TEST_WRANGLER.
import { describe, expect, test } from 'vitest'
import { testEnv } from './test/env'

type Committed = { account_id?: string; workers_dev?: boolean; preview_urls?: boolean; vars?: Record<string, string> }

const committed = JSON.parse(testEnv.TEST_WRANGLER) as Committed

describe('wrangler.jsonc', () => {
  test('has no workers.dev address and no preview URLs', () => {
    expect(committed.workers_dev).toBe(false)
    expect(committed.preview_urls).toBe(false)
  })

  test('names no account: wrangler takes it from CLOUDFLARE_ACCOUNT_ID', () => {
    expect(committed.account_id).toBeUndefined()
  })

  test('holds no internal secret as a var: it is a Worker secret', () => {
    expect(Object.keys(committed.vars ?? {})).not.toContain('INTERNAL_API_SECRET')
  })

  test('holds no RevenueCat key as a var, and a project id as text, blank until a deploy fills it in', () => {
    expect(Object.keys(committed.vars ?? {})).not.toContain('REVENUECAT_API_KEY')
    expect(typeof committed.vars?.REVENUECAT_PROJECT_ID).toBe('string')
  })
})

describe("the tests' bindings", () => {
  test('hold no RevenueCat key or project, whatever api/.dev.vars holds: a test that needs one sets a fake', () => {
    expect(testEnv.REVENUECAT_API_KEY).toBe('')
    expect(testEnv.REVENUECAT_PROJECT_ID).toBe('')
  })
})
