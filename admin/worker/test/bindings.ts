// Bindings for a test request: the production vars with the test team, and a fake api and assets.
import { env } from 'cloudflare:workers'
import { Audience, Team } from './access'

/** A request the fake api received, read before the response is made. */
export type Received = { url: string; method: string; headers: Headers; body: string }

/** An `API` binding that records each request and answers [answer]. */
export function fakeApi(answer: (request: Request) => Response = () => Response.json({ ok: true })) {
  const received: Received[] = []
  const api = {
    fetch: async (input: RequestInfo | URL, init?: RequestInit): Promise<Response> => {
      const request = new Request(input, init)
      received.push({
        url: request.url,
        method: request.method,
        headers: request.headers,
        body: request.body === null ? '' : await request.text(),
      })
      return answer(request)
    },
  }
  return { api: api as unknown as Fetcher, received }
}

/** An `ASSETS` binding that answers every path with the SPA's page. */
export const fakeAssets = {
  fetch: async () =>
    new Response('<!doctype html><title>PocketVCR admin</title>', { headers: { 'content-type': 'text/html' } }),
} as unknown as Fetcher

/** The Worker's bindings as deployed, with the test team and audience, over [over]. */
export function bindings(over: Partial<Cloudflare.Env> = {}): Cloudflare.Env {
  return {
    ...env,
    CF_ACCESS_TEAM_DOMAIN: Team,
    CF_ACCESS_AUD: Audience,
    ENVIRONMENT: 'production',
    API: fakeApi().api,
    ASSETS: fakeAssets,
    ...over,
  }
}
