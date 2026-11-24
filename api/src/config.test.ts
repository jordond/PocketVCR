// wrangler.jsonc as committed, read in Node by vite.config.ts and handed in, parsed, as TEST_WRANGLER.
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'

type Committed = { workers_dev?: boolean; preview_urls?: boolean; vars?: Record<string, string> }

const bindings = env as unknown as { TEST_WRANGLER: string }
const committed = JSON.parse(bindings.TEST_WRANGLER) as Committed

describe('wrangler.jsonc', () => {
  test('has no workers.dev address and no preview URLs', () => {
    expect(committed.workers_dev).toBe(false)
    expect(committed.preview_urls).toBe(false)
  })

  test('holds no internal secret as a var: it is a Worker secret', () => {
    expect(Object.keys(committed.vars ?? {})).not.toContain('INTERNAL_API_SECRET')
  })

  test('holds no RevenueCat key as a var, and a blank project id until the owner fills it', () => {
    expect(Object.keys(committed.vars ?? {})).not.toContain('REVENUECAT_API_KEY')
    expect(typeof committed.vars?.REVENUECAT_PROJECT_ID).toBe('string')
  })
})

describe('the tests’ bindings', () => {
  test('hold no RevenueCat key or project, whatever api/.dev.vars holds: a test that needs one sets a fake', () => {
    expect(env.REVENUECAT_API_KEY).toBe('')
    expect(env.REVENUECAT_PROJECT_ID).toBe('')
  })
})
