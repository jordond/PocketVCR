import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { showInstant } from '../lib/datetime'
import { inRouter } from '../test/fake-api'
import { Overview } from './Overview'

/**
 * Renders the page with a fresh query cache, over a fetch that answers `response`.
 */
function renderWith(response: () => Promise<Response>) {
  vi.stubGlobal('fetch', vi.fn(response))
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(<QueryClientProvider client={client}>{inRouter(<Overview />)}</QueryClientProvider>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('live now', () => {
  test('resolves the version the app is served when KV is behind, not the newest', async () => {
    const promo = (id: string) => ({ id, target: 'pack:HorrorSleeves', placements: ['shelf_flyer'] })
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) =>
        (input instanceof URL ? input.href : input instanceof Request ? input.url : input) === '/api/config/versions/3'
          ? Response.json({
              version: 3,
              publishedAt: 1,
              actor: null,
              note: null,
              config: { store: { promos: [promo('served')] } },
            })
          : Response.json({
              config: { store: { promos: [promo('newest')] } },
              version: 4,
              publishedAt: 2,
              actor: null,
              note: null,
              served: { version: 3, publishedAt: 1 },
            }),
      ),
    )
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
    render(<QueryClientProvider client={client}>{inRouter(<Overview />)}</QueryClientProvider>)

    const live = (await screen.findByRole('heading', { name: 'Live now' })).closest('section')
    expect(live?.textContent).toContain('from v3, the document the app is served')
    expect(live?.textContent).toContain('served: Horror')
    expect(live?.textContent).not.toContain('newest:')
    expect(live?.textContent).toContain('Unless the customer already owns it')
  })
})

describe('live now, with targeting', () => {
  test('says it shows the base document and names what can change each placement', async () => {
    renderWith(async () =>
      Response.json({
        config: {
          store: { promos: [] },
          conditions: [{ id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } }],
          overrides: { 'store.placements.shelf_flyer.enabled': { ios: false } },
          experiments: [],
        },
        version: 2,
        publishedAt: 1,
        actor: null,
        note: null,
        served: { version: 2, publishedAt: 1 },
      }),
    )

    const live = (await screen.findByRole('heading', { name: 'Live now' })).closest('section')
    expect(live?.textContent).toContain('This is the base document, before any condition or experiment')
    expect(screen.getByRole('columnheader', { name: 'Can change' })).toBeTruthy()
    expect(screen.getByRole('row', { name: /Flyer on the shelf/ }).textContent).toContain(
      'Its enabled is overridden for ios',
    )
    expect(screen.getByRole('link', { name: 'ios' }).getAttribute('href')).toBe('/conditions?id=ios')
    expect(screen.getByLabelText('The targeting, as JSON').textContent).toContain('"ios"')
  })
})

describe('the overview', () => {
  test('says it is reading while the read is in flight', async () => {
    renderWith(() => new Promise(() => {}))

    expect((await screen.findByRole('status')).textContent).toBe('Reading the stored config...')
  })

  test('says nothing is published at version null', async () => {
    renderWith(async () =>
      Response.json({ config: {}, version: null, publishedAt: null, actor: null, note: null, served: null }),
    )

    expect(await screen.findByRole('heading', { name: 'Nothing published yet' })).toBeTruthy()
  })

  const published = (served: { version: number; publishedAt: number } | null) =>
    Response.json({
      config: { schema: 1, store: { featured: ['card'] } },
      version: 4,
      publishedAt: Date.UTC(2026, 10, 21, 12),
      actor: 'ops@pocketvcr.com',
      note: 'card first',
      served,
    })

  test('shows the version, who, why and the document, and that the app is served it', async () => {
    renderWith(async () => published({ version: 4, publishedAt: Date.UTC(2026, 10, 21, 12) }))

    expect(await screen.findByText('v4')).toBeTruthy()
    expect(screen.getByRole('heading', { name: 'Newest version' })).toBeTruthy()
    expect(screen.getByRole('status').textContent).toContain('The app is served v4, the newest version.')
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.getByText('ops@pocketvcr.com')).toBeTruthy()
    expect(screen.getByText('card first')).toBeTruthy()
    expect(screen.getByText(/^0 of 40 experiment keys used/)).toBeTruthy()
    expect(screen.getByLabelText('The stored document, as JSON').textContent).toContain('"featured"')
    const time = screen.getByText((_, element) => element?.tagName === 'TIME')
    expect(time.getAttribute('datetime')).toBe('2026-11-21T12:00:00.000Z')
    // Includes seconds, so two publishes a moment apart read differently in
    // whatever zone the test runs.
    const at = Date.UTC(2026, 10, 21, 12)
    expect(time.textContent).toBe(showInstant(at, { seconds: true }))
    expect(time.textContent).not.toBe(showInstant(at))
  })

  test('warns, in words, when the app is served an older version than the newest', async () => {
    renderWith(async () => published({ version: 3, publishedAt: Date.UTC(2026, 10, 20) }))

    const alert = await screen.findByRole('alert')
    expect(alert.textContent).toContain('Not served yet')
    expect(alert.textContent).toContain('v4 is the newest version; the app is still served v3.')
  })

  test('warns when nothing is served though a version is published', async () => {
    renderWith(async () => published(null))

    expect((await screen.findByRole('alert')).textContent).toContain('the app is still served the default document.')
  })

  test("shows a failed read's message and a way to try again", async () => {
    renderWith(async () =>
      Response.json({ error: { code: 'UNAUTHORIZED', message: 'No Cloudflare Access session' } }, { status: 401 }),
    )

    const alert = await screen.findByRole('alert')
    expect(alert.textContent).toContain('No Cloudflare Access session')
    expect(screen.getByRole('button', { name: 'Try again' })).toBeTruthy()
  })
})
