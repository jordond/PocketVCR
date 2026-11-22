// wrangler.jsonc as committed, read in Node by vite.config.ts and handed in as TEST_WRANGLER.
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'

type Committed = { workers_dev?: boolean; preview_urls?: boolean; vars?: Record<string, string> }

const committed = JSON.parse((env as unknown as { TEST_WRANGLER: string }).TEST_WRANGLER) as Committed

describe('wrangler.jsonc', () => {
  test('has no workers.dev address and no preview URLs', () => {
    expect(committed.workers_dev).toBe(false)
    expect(committed.preview_urls).toBe(false)
  })

  test('holds no internal secret as a var: it is a Worker secret', () => {
    expect(Object.keys(committed.vars ?? {})).not.toContain('INTERNAL_API_SECRET')
  })
})
