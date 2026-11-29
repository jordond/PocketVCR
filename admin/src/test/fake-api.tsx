import { type AdminProblem, checkForPublish, mergeConfig } from '@pocketvcr/shared'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createMemoryHistory, createRootRoute, createRouter, RouterProvider } from '@tanstack/react-router'
import { render } from '@testing-library/react'
import type { ReactNode } from 'react'
import { vi } from 'vitest'
import { ConflictDialog } from '../editor/ConflictDialog'
import { DraftBar } from '../editor/DraftBar'
import { DraftProvider } from '../editor/DraftProvider'
import { readSavedDraft, writeSavedDraft } from '../lib/draft-session'
import type { JsonObject } from '../lib/json'

/**
 * The draft the screen under test has kept for a reload, as it would come back: what an edit wrote.
 */
export const savedDraft = (): JsonObject | undefined => readSavedDraft()?.draft

/**
 * Keeps `draft` as the unpublished draft made from version 1 of `api`, as a reload of the tab finds
 * it, so a screen opens on a draft the forms alone could not have made. `draft` is laid over the
 * published document.
 */
export function seedSavedDraft(api: FakeApi, draft: JsonObject): JsonObject {
  const base = api.rows[0]?.config ?? {}
  const merged = { ...base, ...draft }
  writeSavedDraft({ baseVersion: 1, base, draft: merged })
  return merged
}

type Row = { version: number; config: Record<string, unknown>; actor: string; note: string | null; publishedAt: number }

/**
 * The dashboard's `/api/*` as the api answers it, over versions held in memory, for the screens' tests
 * with `fetch` stubbed: the stored document, the history, a version, a publish merged and checked with
 * the shared merge and check, refused with a 409 when its `baseVersion` is stale, and a rollback.
 */
export class FakeApi {
  rows: Row[] = []
  /**
   * Every call, as `METHOD /path` and its JSON body.
   */
  calls: { call: string; body: unknown }[] = []
  /**
   * What `GET /api/experiments/:key/results` answers for a key ever published: by default what the api
   * answers with no RevenueCat key, `not_connected`. `refresh` is whether `?refresh=1` was asked.
   */
  results: (key: string, refresh: boolean) => Response = () =>
    Response.json({
      state: 'not_connected',
      window: { from: '2026-11-20', to: '2026-11-22' },
      arms: [],
      other: null,
      incompleteFrom: null,
      fetchedAt: Date.UTC(2026, 10, 22, 12),
      cached: false,
    })

  constructor(...documents: Record<string, unknown>[]) {
    for (const document of documents) this.append(document, 'ops@pocketvcr.com', null)
  }

  /**
   * Publishes `document` as another operator would, behind the dashboard's back.
   */
  append(document: Record<string, unknown>, actor = 'someone@pocketvcr.com', note: string | null = 'elsewhere') {
    const checked = checkForPublish(document)
    if (!checked.ok) throw new Error(checked.message)
    const version = this.rows.length + 1
    this.rows.push({ version, config: checked.config, actor, note, publishedAt: Date.UTC(2026, 10, 20, version) })
    return version
  }

  /**
   * The distinct experiment keys of every version, as `GET /api/config` gives them in `experimentKeys`.
   */
  experimentKeys(): string[] {
    const keys = this.rows.flatMap((row) =>
      Array.isArray(row.config.experiments)
        ? row.config.experiments.flatMap((each: unknown) =>
            typeof each === 'object' && each !== null && 'key' in each && typeof each.key === 'string'
              ? [each.key]
              : [],
          )
        : [],
    )
    return [...new Set(keys)].sort()
  }

  get newest(): Row | undefined {
    return this.rows.at(-1)
  }

  readonly fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(input instanceof Request ? input.url : input.toString(), 'http://localhost')
    const method = init?.method ?? 'GET'
    const body: unknown = typeof init?.body === 'string' ? JSON.parse(init.body) : undefined
    this.calls.push({ call: `${method} ${url.pathname}`, body })
    return this.answer(method, url, body as Record<string, unknown> | undefined)
  })

  private answer(method: string, url: URL, body: Record<string, unknown> | undefined): Response {
    const path = url.pathname
    const newest = this.newest
    if (method === 'GET' && path === '/api/config') {
      return Response.json({
        config: newest?.config ?? {},
        version: newest?.version ?? null,
        publishedAt: newest?.publishedAt ?? null,
        actor: newest?.actor ?? null,
        note: newest?.note ?? null,
        served: newest === undefined ? null : { version: newest.version, publishedAt: newest.publishedAt },
        experimentKeys: { keys: this.experimentKeys(), cap: 40 },
      })
    }
    if (method === 'GET' && path === '/api/config/history') {
      const before = Number(url.searchParams.get('before') ?? Infinity)
      const versions = [...this.rows]
        .reverse()
        .filter((row) => row.version < before)
        .slice(0, Number(url.searchParams.get('limit') ?? 20))
        .map(({ version, publishedAt, actor, note }) => ({ version, publishedAt, actor, note }))
      return Response.json({ versions })
    }
    const at = /^\/api\/config\/versions\/(\d+)$/.exec(path)
    if (method === 'GET' && at !== null) {
      const row = this.rows.find((each) => each.version === Number(at[1]))
      if (row === undefined) return error(404, 'NOT_FOUND', `There is no config version ${at[1]}`)
      return Response.json(row)
    }
    const results = /^\/api\/experiments\/([^/]+)\/results$/.exec(path)
    if (method === 'GET' && results !== null) {
      const key = decodeURIComponent(results[1] ?? '')
      if (!this.experimentKeys().includes(key))
        return error(404, 'NOT_FOUND', `No experiment ${key} was ever published`)
      return this.results(key, url.searchParams.get('refresh') === '1')
    }
    if (method === 'PUT' && path === '/api/config') {
      const stale = this.stale(body?.baseVersion)
      if (stale !== null) return stale
      const checked = checkForPublish(mergeConfig(newest?.config ?? {}, body?.config))
      if (!checked.ok) return error(400, 'BAD_REQUEST', checked.message, checked.problems)
      return this.written(checked.config, typeof body?.note === 'string' ? body.note : null)
    }
    if (method === 'POST' && path === '/api/config/rollback') {
      const stale = this.stale(body?.baseVersion)
      if (stale !== null) return stale
      const row = this.rows.find((each) => each.version === body?.version)
      if (row === undefined) return error(404, 'NOT_FOUND', 'There is no such version')
      return this.written(row.config, typeof body?.note === 'string' ? body.note : `rollback to v${row.version}`)
    }
    return error(404, 'NOT_FOUND', 'Not found')
  }

  private stale(base: unknown): Response | null {
    const newest = this.newest?.version ?? 0
    if (base === undefined || base === null || base === newest) return null
    return error(
      409,
      'CONFLICT',
      `This was made against v${JSON.stringify(base)}, but v${newest} is the newest now; nothing was written. Reload and try again.`,
    )
  }

  private written(config: Record<string, unknown>, note: string | null): Response {
    const version = this.append(config, 'dev@pocketvcr.local', note)
    const row = this.rows[version - 1]
    return Response.json({ version, publishedAt: row?.publishedAt, config })
  }
}

const error = (status: number, code: string, message: string, problems?: AdminProblem[]) =>
  Response.json({ error: problems === undefined ? { code, message } : { code, message, problems } }, { status })

/**
 * `screen` in a router of its own, at every path, so a link it draws has a router to go through. A
 * link followed changes the router's location and leaves `screen` in place.
 */
export function inRouter(screen: ReactNode) {
  const root = createRootRoute({ component: () => screen })
  const router = createRouter({ routeTree: root, history: createMemoryHistory({ initialEntries: ['/'] }) })
  return <RouterProvider router={router} />
}

/**
 * `screen` under the one draft, its bar and its conflict dialog, over `api` in place of `fetch`.
 */
export function renderEditor(api: FakeApi, screen: ReactNode) {
  vi.stubGlobal('fetch', api.fetch)
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <DraftProvider>
        {inRouter(
          <>
            {screen}
            <DraftBar />
            <ConflictDialog />
          </>,
        )}
      </DraftProvider>
    </QueryClientProvider>,
  )
}

/**
 * A promo as the publish check writes it.
 */
export const promo = (id: string, fields: Record<string, unknown> = {}) => ({
  id,
  target: 'pack:HorrorSleeves',
  placements: ['shelf_flyer'],
  tag: 'none',
  audience: 'anyone',
  dismissible: true,
  keepAfterTap: false,
  ...fields,
})
