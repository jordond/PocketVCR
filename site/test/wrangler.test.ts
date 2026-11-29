// Checks wrangler.jsonc as committed: it names no Cloudflare account, as for the
// api and the dashboard.
import path from 'node:path'
import { describe, expect, test } from 'vite-plus/test'
import { experimental_readRawConfig } from 'wrangler'

const committed = experimental_readRawConfig({ config: path.join(import.meta.dirname, '../wrangler.jsonc') })
  .rawConfig as { account_id?: string; vars?: Record<string, string> }

describe('wrangler.jsonc', () => {
  test('names no account and no Access team: wrangler takes the account from CLOUDFLARE_ACCOUNT_ID', () => {
    expect(committed.account_id).toBeUndefined()
    expect(Object.keys(committed.vars ?? {})).not.toContain('CF_ACCESS_TEAM_DOMAIN')
  })
})
