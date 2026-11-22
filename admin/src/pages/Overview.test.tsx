import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { Overview } from './Overview'

/** The page with a fresh query cache, over a fetch that answers [response]. */
function renderWith(response: () => Promise<Response>) {
  vi.stubGlobal('fetch', vi.fn(response))
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <Overview />
    </QueryClientProvider>,
  )
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('the overview', () => {
  test('says it is reading while the read is in flight', () => {
    renderWith(() => new Promise(() => {}))

    expect(screen.getByRole('status').textContent).toBe('Reading the stored config…')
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
    expect(screen.getByLabelText('The stored document, as JSON').textContent).toContain('"featured"')
    expect(screen.getByText((_, element) => element?.tagName === 'TIME').getAttribute('datetime')).toBe(
      '2026-11-21T12:00:00.000Z',
    )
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
