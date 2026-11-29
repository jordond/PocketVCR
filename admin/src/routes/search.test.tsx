import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createMemoryHistory, createRouter, RouterProvider } from '@tanstack/react-router'
import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { routeTree } from '../routeTree.gen'
import { FakeApi, promo } from '../test/fake-api'

afterEach(() => {
  cleanup()
  sessionStorage.clear()
  vi.unstubAllGlobals()
})

const api = () =>
  new FakeApi({
    store: { promos: [promo('first'), promo('second')] },
    conditions: [
      { id: 'first', label: 'First', criteria: {} },
      { id: 'second', label: 'Second', criteria: {} },
    ],
    experiments: [
      { key: 'first', arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] },
      { key: 'second', arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] },
    ],
  })

/**
 * Opens the whole dashboard at `path`, through its own route tree and search
 * validation, over the fake api.
 */
function open(path: string) {
  const fake = api()
  vi.stubGlobal('fetch', fake.fetch)
  const router = createRouter({ routeTree, history: createMemoryHistory({ initialEntries: [path] }) })
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
}

describe.each([
  ['/promos', 'id'],
  ['/conditions', 'id'],
  ['/experiments', 'key'],
])('the search of %s', (route, param) => {
  test(`opens the entry ?${param}= names`, async () => {
    open(`${route}?${param}=second`)
    expect(await screen.findByRole('heading', { level: 2, name: 'second' })).toBeTruthy()
  })

  test.each([`?${param}=gone`, `?${param}=12`, `?${param}=%5B1%5D`, ''])(
    'falls back to the first entry, with no error page, for %s',
    async (search) => {
      open(`${route}${search}`)
      expect(await screen.findByRole('heading', { level: 2, name: 'first' })).toBeTruthy()
      expect(screen.queryByRole('heading', { level: 2, name: 'second' })).toBeNull()
    },
  )
})
