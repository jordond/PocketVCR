// Guards the global `fetch` for every test (src/test/setup.ts). A call to RevenueCat that no test
// stubbed is refused before it leaves, and recorded, so the test fails after it ends even when the
// code under test turned the refusal into an answer. A stub (`vi.stubGlobal('fetch', ...)`)
// replaces the guard for its test, and `vi.unstubAllGlobals()` puts the guard back.

const blocked: string[] = []

/**
 * Returns the URL `fetch` was called with, whichever form it came in.
 */
export const urlOf = (input: RequestInfo | URL): URL =>
  new URL(input instanceof Request ? input.url : input instanceof URL ? input.href : input)

const isRevenueCat = (url: URL): boolean =>
  url.hostname === 'revenuecat.com' || url.hostname.endsWith('.revenuecat.com')

/**
 * Wraps the global `fetch` once.
 */
export function installOutboundGuard(): void {
  const real = globalThis.fetch
  if ((real as { guarded?: true }).guarded === true) return
  const guarded = (input: RequestInfo | URL, init?: RequestInit): Promise<Response> => {
    const url = urlOf(input)
    if (isRevenueCat(url)) {
      blocked.push(url.href)
      return Promise.reject(new Error(`a test tried to reach RevenueCat (${url.href}): stub fetch`))
    }
    return real(input, init)
  }
  globalThis.fetch = Object.assign(guarded, { guarded: true as const }) as typeof fetch
}

/**
 * Returns the calls refused since the last take, and empties the list.
 */
export function takeBlockedCalls(): string[] {
  return blocked.splice(0, blocked.length)
}
