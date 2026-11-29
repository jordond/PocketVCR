import type { AdminExperimentResults } from '@pocketvcr/shared'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { FakeApi, renderEditor } from '../../test/fake-api'
import { Experiments } from '../Experiments'
import { ResultsPanel } from './ResultsPanel'

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const flyer = {
  key: 'flyer',
  arms: [
    { variant: 'control', percent: { min: 0, max: 50 } },
    { variant: 'test', percent: { min: 50, max: 100 } },
  ],
}

const answer = (fields: Partial<AdminExperimentResults> = {}) => ({
  state: 'ok',
  window: { from: '2026-11-02', to: '2026-11-22' },
  arms: [
    { variant: 'control', purchases: 5, revenue: 14.95, customers: 90 },
    { variant: 'test', purchases: 10, revenue: 29.9, customers: 100 },
  ],
  other: { purchases: 2, revenue: 5.98, customers: 0 },
  incompleteFrom: null,
  fetchedAt: Date.UTC(2026, 10, 22, 12),
  cached: false,
  refreshLimited: false,
  retryAfterSeconds: null,
  ...fields,
})

/**
 * Renders the panel alone over a fetch that answers `respond` for each call, and
 * records the URLs requested.
 */
function renderPanel(respond: (url: string) => Response | Promise<Response>) {
  const asked: string[] = []
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL) => {
      const url = input instanceof Request ? input.url : input.toString()
      asked.push(url)
      return respond(url)
    }),
  )
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <ResultsPanel experimentKey="flyer" />
    </QueryClientProvider>,
  )
  return asked
}

const panel = async () => (await screen.findByRole('heading', { name: 'Results' })).closest('section') as HTMLElement

describe('the results panel', () => {
  test('says it is reading while the api has not answered', async () => {
    renderPanel(() => new Promise<Response>(() => undefined))

    expect(await screen.findByText('Reading the results from RevenueCat...')).toBeTruthy()
  })

  test('draws each arm, then what fell in no arm, with revenue, new customers and purchases per new customer', async () => {
    const asked = renderPanel(() => Response.json(answer({ incompleteFrom: '2026-11-21', cached: true })))

    const table = await screen.findByRole('table', { name: 'Purchases per arm' })
    const rows = within(table)
      .getAllByRole('row')
      .slice(1)
      .map((row) => [...row.querySelectorAll('th, td')].map((cell) => cell.textContent))
    expect(rows).toEqual([
      ['control', '5', '', '$14.95', '90', '0.056'],
      ['test', '10', '', '$29.90', '100', '0.1'],
      ['In no arm', '2', '', '$5.98', '0', '—'],
    ])
    expect(asked).toEqual(['/api/experiments/flyer/results'])
    const text = (await panel()).textContent
    expect(text).toContain('RevenueCat marks the days from 21 Nov 2026 as not complete yet')
    expect(text).toContain('2 Nov 2026 to 22 Nov 2026, UTC')
    expect(text).toContain('a copy the api kept')
    expect(text).toContain('Counts production purchases only')
    expect(text).toContain('No significance test is computed')
  })

  test('draws the bars to scale, from the row with the most purchases', async () => {
    renderPanel(() => Response.json(answer()))

    const table = await screen.findByRole('table', { name: 'Purchases per arm' })
    const widths = [...table.querySelectorAll('svg rect:last-child')].map((rect) => rect.getAttribute('width'))
    expect(widths).toEqual(['50', '100', '20'])
    expect(table.querySelector('[style]')).toBeNull()
  })

  test('says "Not split" for a chart RevenueCat would not split by the attribute', async () => {
    renderPanel(() =>
      Response.json(
        answer({ arms: [{ variant: 'control', purchases: 1, revenue: null, customers: null }], other: null }),
      ),
    )

    const table = await screen.findByRole('table', { name: 'Purchases per arm' })
    expect(within(table).getAllByText('Not split')).toHaveLength(2)
  })

  test('says when nothing has been bought yet', async () => {
    renderPanel(() =>
      Response.json(
        answer({
          arms: [
            { variant: 'control', purchases: 0, revenue: 0, customers: 3 },
            { variant: 'test', purchases: 0, revenue: 0, customers: 4 },
          ],
          other: null,
        }),
      ),
    )

    expect(await screen.findByText('No purchases yet')).toBeTruthy()
    expect(screen.queryByRole('table')).toBeNull()
  })

  test.each([
    ['not_connected', 'RevenueCat is not connected', 'Worker secret'],
    ['no_segment', 'RevenueCat has no split by this experiment yet', 'exp_<key>'],
    ['unmatched', 'RevenueCat split the purchases under no arm', 'variants'],
    ['unauthorized', "RevenueCat refused the api's key", 'charts_metrics:charts:read'],
    ['rate_limited', 'RevenueCat asked to wait', 'Try again in 40 seconds'],
    ['upstream', 'RevenueCat did not answer as expected', 'Try again later'],
  ] as const)('draws %s with what to do, and where to read it by hand', async (state, title, todo) => {
    renderPanel(() =>
      Response.json(answer({ state, arms: [], other: null, retryAfterSeconds: state === 'rate_limited' ? 40 : null })),
    )

    const notice = (await screen.findByText(title)).closest('[role]') as HTMLElement
    expect(notice.textContent).toContain(todo)
    expect(screen.queryByRole('table')).toBeNull()
    const text = (await panel()).textContent
    expect(text).toContain('segmented by the custom attribute exp_flyer')
    expect(screen.getByRole('link', { name: 'Open RevenueCat' }).getAttribute('href')).toBe(
      'https://app.revenuecat.com/',
    )
  })

  test('says no split only may be for want of production customers, as nothing has confirmed it', async () => {
    renderPanel(() => Response.json(answer({ state: 'no_segment', arms: [], other: null })))

    const notice = (await screen.findByText('RevenueCat has no split by this experiment yet')).closest('[role]')
    expect(notice?.textContent).toContain('may')
    expect(notice?.textContent).not.toContain('only once customers')
  })

  test('names the plan as a cause of a refused key', async () => {
    renderPanel(() => Response.json(answer({ state: 'unauthorized', arms: [], other: null })))

    const notice = (await screen.findByText("RevenueCat refused the api's key")).closest('[role]')
    expect(notice?.textContent).toContain('plan')
  })

  test('says a failure shown is one the api is holding, and when it was read', async () => {
    renderPanel(() => Response.json(answer({ state: 'upstream', arms: [], other: null, cached: true })))

    expect(await screen.findByText(/The api holds this answer for a short while/)).toBeTruthy()
  })

  test('keeps the numbers kept when a refresh failed, and says when they are from and how the refresh went', async () => {
    renderPanel(() =>
      Response.json(
        answer({
          cached: true,
          refreshFailed: { state: 'rate_limited', fetchedAt: Date.UTC(2026, 10, 22, 13), retryAfterSeconds: 40 },
        }),
      ),
    )

    expect(await screen.findByRole('table', { name: 'Purchases per arm' })).toBeTruthy()
    const text = (await panel()).textContent
    expect(text).toContain('Showing the copy read')
    expect(text).toContain('the refresh after it was refused: RevenueCat asked to wait')
  })

  test('says "In no arm" counts customers with no value for this experiment', async () => {
    renderPanel(() => Response.json(answer()))

    await screen.findByRole('table', { name: 'Purchases per arm' })
    expect((await panel()).textContent).toContain('customers with no value for this experiment')
  })

  test('says when the api could not be asked', async () => {
    renderPanel(() => Response.json({ error: { code: 'INTERNAL', message: 'Internal error' } }, { status: 500 }))

    expect(await screen.findByText('The results could not be read')).toBeTruthy()
    expect(screen.getByText('Internal error')).toBeTruthy()
  })

  test('reads the results again on Try again after the api could not be asked', async () => {
    let down = true
    const asked = renderPanel(() =>
      down
        ? Response.json({ error: { code: 'INTERNAL', message: 'Internal error' } }, { status: 500 })
        : Response.json(answer()),
    )

    await screen.findByText('The results could not be read')
    down = false
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }))

    expect(await screen.findByRole('table', { name: 'Purchases per arm' })).toBeTruthy()
    expect(asked).toEqual(['/api/experiments/flyer/results', '/api/experiments/flyer/results'])
  })

  test('refreshes on Refresh, and says when a refresh came too soon after the last', async () => {
    const asked = renderPanel((url) =>
      Response.json(url.endsWith('?refresh=1') ? answer({ cached: true, refreshLimited: true }) : answer()),
    )

    fireEvent.click(await screen.findByRole('button', { name: 'Refresh' }))

    expect(await screen.findByText('Refreshed less than a minute ago, so this is the copy the api kept.')).toBeTruthy()
    expect(asked).toEqual(['/api/experiments/flyer/results', '/api/experiments/flyer/results?refresh=1'])
  })

  test('says a refresh too soon with nothing kept is the api waiting, not RevenueCat, and not a kept copy', async () => {
    renderPanel((url) =>
      Response.json(
        url.endsWith('?refresh=1')
          ? answer({ state: 'rate_limited', arms: [], other: null, retryAfterSeconds: 60, refreshLimited: true })
          : answer(),
      ),
    )

    fireEvent.click(await screen.findByRole('button', { name: 'Refresh' }))

    expect(
      await screen.findByText(/Refreshed less than a minute ago, and the api has nothing kept to show/),
    ).toBeTruthy()
    expect(screen.queryByText('RevenueCat asked to wait')).toBeNull()
    expect(screen.queryByText(/the copy the api kept/)).toBeNull()
  })
})

describe('the experiments screen', () => {
  test('shows the results of an experiment ever published, through the proxy, and of no other', async () => {
    const api = new FakeApi({ experiments: [flyer] })
    renderEditor(api, <Experiments />)

    expect(await screen.findByText('RevenueCat is not connected')).toBeTruthy()
    expect(api.calls.map(({ call }) => call)).toContain('GET /api/experiments/flyer/results')

    fireEvent.click(screen.getByRole('button', { name: 'New experiment' }))
    expect(await screen.findByRole('heading', { name: 'new-test' })).toBeTruthy()
    expect(screen.queryByRole('heading', { name: 'Results' })).toBeNull()
    expect(api.calls.filter(({ call }) => call.endsWith('/results'))).toHaveLength(1)
  })
})
