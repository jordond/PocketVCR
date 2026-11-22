// wrangler.jsonc as committed, read in Node by vite.config.ts and handed in as TEST_WRANGLER (parsed)
// and TEST_WRANGLER_TEXT (as written, comments and all).
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'

type Committed = { workers_dev?: boolean; preview_urls?: boolean; vars?: Record<string, string> }

const bindings = env as unknown as { TEST_WRANGLER: string; TEST_WRANGLER_TEXT: string }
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

  test('keeps the rate limit comment beside the rate limit, with the vars above it', () => {
    const text = bindings.TEST_WRANGLER_TEXT
    const comment = text.indexOf('// Per caller IP')
    expect(comment).toBeGreaterThan(-1)
    expect(text.indexOf('"vars"')).toBeLessThan(comment)
    expect(text.slice(comment, text.indexOf('"ratelimits"'))).not.toContain('"vars"')
  })
})

describe('the tests’ bindings', () => {
  test('hold no RevenueCat key or project, whatever api/.dev.vars holds: a test that needs one sets a fake', () => {
    expect(env.REVENUECAT_API_KEY).toBe('')
    expect(env.REVENUECAT_PROJECT_ID).toBe('')
  })
})
