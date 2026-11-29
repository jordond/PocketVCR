import type { AdminAnalyticsMetric, AnalyticsMetricId } from '@pocketvcr/shared'
import { AnalyticsMetrics } from '@pocketvcr/shared'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { Analytics } from './Analytics'
import { describeChange, formatValue, keyLabel } from './analytics/words'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const stamp = { generatedAt: Date.UTC(2026, 10, 25, 12), cached: false, window: { start: 0, end: 1 } }

/**
 * Returns the api's answer for `id`: a body of its kind, small enough to read in a test.
 */
function answerFor(id: AnalyticsMetricId): AdminAnalyticsMetric {
  const kind = AnalyticsMetrics[id].kind
  if (id === 'revenue.totals') return { kind: 'not_connected', metricId: id }
  if (kind === 'tiles') {
    return {
      kind,
      metricId: id,
      ...stamp,
      tiles: [
        { key: 'active_devices', unit: 'count', value: 1200, previous: 1000 },
        { key: 'stickiness', unit: 'percent', value: 0.25, previous: null },
      ],
    }
  }
  if (kind === 'timeseries') {
    return {
      kind,
      metricId: id,
      ...stamp,
      buckets: ['2026-11-24', '2026-11-25'],
      series: [{ key: 'active_devices', unit: 'count', values: [3, 5] }],
    }
  }
  if (kind === 'breakdown') {
    return {
      kind,
      metricId: id,
      ...stamp,
      series: [{ key: 'devices', unit: 'count' }],
      rows: [
        { key: 'android', values: { devices: 7 } },
        { key: 'ios', values: { devices: 2 } },
      ],
    }
  }
  if (kind === 'funnel') {
    return {
      kind,
      metricId: id,
      ...stamp,
      steps: [
        { key: 'new_devices', count: 10 },
        { key: 'tape_created', count: 5 },
        { key: 'copy_made', count: 1 },
      ],
    }
  }
  if (kind === 'cohort') {
    return { kind, metricId: id, ...stamp, cohorts: [{ start: '2026-11-16', size: 4, returned: [4, 2, null] }] }
  }
  return {
    kind,
    metricId: id,
    ...stamp,
    columns: [
      { key: 'gate', unit: 'text' },
      { key: 'shown', unit: 'count' },
    ],
    rows: [{ gate: 'quality', shown: 12 }],
  }
}

function stubApi() {
  const calls: string[] = []
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL) => {
      const url = new URL(input instanceof Request ? input.url : String(input), 'http://localhost')
      calls.push(`${url.pathname}${url.search}`)
      const id = url.pathname.replace('/api/analytics/', '') as AnalyticsMetricId
      return Response.json(answerFor(id))
    }),
  )
  return calls
}

function show_(search: Partial<Parameters<typeof Analytics>[0]> = {}) {
  const onChange = vi.fn()
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <Analytics page="overview" range="30d" platform="all" onChange={onChange} {...search} />
    </QueryClientProvider>,
  )
  return onChange
}

const card = async (title: string) =>
  (await screen.findByRole('heading', { name: title })).closest('section') as HTMLElement

describe('the analytics', () => {
  test('asks for each metric of the page that is up, over the range and platform chosen', async () => {
    const calls = stubApi()
    show_({ range: '7d', platform: 'ios' })

    await screen.findByRole('heading', { name: 'Platforms' })

    expect(calls.sort()).toEqual(
      ['overview.activation', 'overview.activeDevices', 'overview.platforms', 'overview.tiles'].map(
        (id) => `/api/analytics/${id}?range=7d&platform=ios`,
      ),
    )
  })

  test('draws tiles with how they compare, a funnel with its shares and a chart with its numbers', async () => {
    stubApi()
    show_()

    const tiles = await card('In this window')
    expect(await within(tiles).findByText('1,200')).toBeTruthy()
    expect(within(tiles).getByText('Up 20% on the window before')).toBeTruthy()
    expect(within(tiles).getByText('25%')).toBeTruthy()

    const funnel = await card('New devices, to a copy')
    const made = (await within(funnel).findByRole('rowheader', { name: 'Copy made' })).closest('tr') as HTMLElement
    expect(
      within(made)
        .getAllByRole('cell')
        .map((cell) => cell.textContent),
    ).toEqual(['1', '10%', '20%'])

    const chart = await card('Active devices a day')
    expect(await within(chart).findByRole('img', { name: /a bar a day from 2026-11-24 to 2026-11-25/ })).toBeTruthy()
    expect(within(chart).getByRole('rowheader', { name: '2026-11-25' })).toBeTruthy()
  })

  test('a tab, a range and a platform each ask the page to change', async () => {
    stubApi()
    const onChange = show_()

    fireEvent.click(screen.getByRole('tab', { name: 'Funnels' }))
    fireEvent.click(screen.getByRole('button', { name: '90 days' }))
    fireEvent.click(screen.getByRole('button', { name: 'Android' }))

    expect(onChange.mock.calls).toEqual([[{ page: 'funnels' }], [{ range: '90d' }], [{ platform: 'android' }]])
    expect(screen.getByRole('button', { name: '30 days' }).getAttribute('aria-pressed')).toBe('true')
  })

  test('says RevenueCat is not connected where its tiles would be, and draws the rest', async () => {
    stubApi()
    show_({ page: 'revenue' })

    expect(await screen.findByText('RevenueCat is not connected')).toBeTruthy()
    expect(await within(await card('What was bought')).findByRole('rowheader', { name: 'android' })).toBeTruthy()
  })

  test('"Count again" asks the api to compute the page\'s metrics again', async () => {
    const calls = stubApi()
    show_({ page: 'retention' })
    await screen.findByRole('heading', { name: 'Came back' })

    fireEvent.click(screen.getByRole('button', { name: 'Count again' }))

    await vi.waitFor(() =>
      expect(calls.filter((call) => call.includes('refresh=true')).sort()).toEqual([
        '/api/analytics/retention.days?range=30d&platform=all&refresh=true',
        '/api/analytics/retention.weekly?range=30d&platform=all&refresh=true',
      ]),
    )
  })

  test('says so when a metric cannot be counted, and offers to try again', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json({ error: { code: 'INTERNAL', message: 'Internal error' } }, { status: 500 })),
    )
    show_({ page: 'retention' })

    await vi.waitFor(() => expect(screen.getAllByText('This could not be counted').length).toBe(2))
    expect(screen.getAllByRole('button', { name: 'Try again' }).length).toBe(2)
  })

  test('"Count again" is held while it counts, and says so when a count fails, keeping the cards', async () => {
    let answer: (response: Response) => void = () => undefined
    stubApi()
    show_({ page: 'retention' })
    await screen.findAllByText(/^Counted/)
    vi.stubGlobal(
      'fetch',
      vi.fn(() => new Promise<Response>((resolve) => (answer = resolve))),
    )

    fireEvent.click(screen.getByRole('button', { name: 'Count again' }))
    const counting = await screen.findByRole('button', { name: 'Counting again...' })
    expect((counting as HTMLButtonElement).disabled).toBe(true)
    answer(Response.json({ error: { code: 'INTERNAL', message: 'Internal error' } }, { status: 500 }))

    expect(await screen.findByText('Internal error')).toBeTruthy()
    expect((screen.getByRole('button', { name: 'Count again' }) as HTMLButtonElement).disabled).toBe(false)
    expect(screen.queryByText('This could not be counted')).toBeNull()
    expect(screen.queryByText('Counting...')).toBeNull()
  })

  test('says a failed "Count again" at once, and forgets it once another window is picked', async () => {
    stubApi()
    const onChange = show_({ page: 'retention' })
    await screen.findAllByText(/^Counted/)
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json({ error: { code: 'INTERNAL', message: 'Internal error' } }, { status: 500 })),
    )

    fireEvent.click(screen.getByRole('button', { name: 'Count again' }))
    expect((await screen.findByRole('alert')).textContent).toBe('Internal error')
    fireEvent.click(screen.getByRole('button', { name: '7 days' }))

    expect(onChange).toHaveBeenCalledWith({ range: '7d' })
    await vi.waitFor(() => expect(screen.queryByText('Internal error')).toBeNull())
  })
})

describe('the words', () => {
  test('a key is read as words', () => {
    expect(keyLabel('copy_made')).toBe('Copy made')
  })

  test('a value is shown in its unit, and a share of nothing as a dash', () => {
    expect(formatValue(0.256, 'percent')).toBe('25.6%')
    expect(formatValue(12.5, 'usd')).toBe('$12.50')
    expect(formatValue(2.345, 'ratio')).toBe('2.3')
    expect(formatValue(null, 'percent')).toBe('—')
  })

  test('a change is said against the window before', () => {
    expect(describeChange(120, 100, 'count')).toBe('Up 20%')
    expect(describeChange(80, 100, 'count')).toBe('Down 20%')
    expect(describeChange(5, 0, 'count')).toBe('Up from none')
    expect(describeChange(0.3, 0.25, 'percent')).toBe('Up 5 points')
    expect(describeChange(1, null, 'count')).toBeNull()
  })
})
