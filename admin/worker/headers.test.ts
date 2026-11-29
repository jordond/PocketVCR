// Tests public/_headers as committed, which vite.config.ts reads in Node and hands in as
// TEST_HEADERS. The SPA's files are served with those headers and without the Worker. The Worker's
// own answers get theirs from `secureHeaders`. The page and its api run under one policy only
// while the two sets agree.
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { makeApp } from './index'
import { cfAccess } from './middleware/cf-access'
import { testKeys, token } from './test/access'
import { bindings } from './test/bindings'

const app = makeApp(cfAccess(testKeys))
const Origin = 'https://admin.pocketvcr.com'

// Headers that describe the body, not the page's security. They are set per answer,
// never in `_headers`.
const PerAnswer = ['content-type', 'content-length']

/**
 * Returns the headers `_headers` gives every file, by lower-case name. The file holds a single `/*`
 * rule. A second rule would be missed here, so it fails instead.
 */
function committedHeaders(): Record<string, string> {
  const text = (env as unknown as { TEST_HEADERS: string }).TEST_HEADERS
  const lines = text.split('\n').filter((line) => line.trim() !== '' && !line.startsWith('#'))
  expect(lines.filter((line) => !/^\s/.test(line))).toEqual(['/*'])
  const headers: Record<string, string> = {}
  for (const line of lines.slice(1)) {
    const at = line.indexOf(':')
    headers[line.slice(0, at).trim().toLowerCase()] = line.slice(at + 1).trim()
  }
  return headers
}

function securityHeaders(response: Response): Record<string, string> {
  const headers: Record<string, string> = {}
  response.headers.forEach((value, name) => {
    if (!PerAnswer.includes(name)) headers[name] = value
  })
  return headers
}

describe('the security headers', () => {
  test("of the Worker's answers are those public/_headers gives the SPA's files", async () => {
    const committed = committedHeaders()
    const answers = [
      await app.request(`${Origin}/api/me`, { headers: { 'Cf-Access-Jwt-Assertion': await token() } }, bindings()),
      await app.request(`${Origin}/api/me`, {}, bindings()),
      await app.request(`${Origin}/promos`, {}, bindings()),
    ]

    for (const response of answers) expect(securityHeaders(response)).toEqual(committed)
  })

  test('refuse every frame and keep the browser on HTTPS', () => {
    const committed = committedHeaders()

    expect(committed['x-frame-options']).toBe('DENY')
    expect(committed['content-security-policy']).toContain("frame-ancestors 'none'")
    expect(committed['strict-transport-security']).toMatch(/^max-age=\d+; includeSubDomains$/)
  })
})
