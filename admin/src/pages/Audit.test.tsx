import type { AdminAuditEntry } from '@pocketvcr/shared'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { Audit } from './Audit'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const entry = (id: number, fields: Partial<AdminAuditEntry> = {}): AdminAuditEntry => ({
  id,
  at: Date.UTC(2026, 10, 20, 12, id),
  actor: 'ops@pocketvcr.com',
  eventType: 'config.publish',
  subjectId: 'config',
  data: { version: id, note: `change ${id}` },
  ...fields,
})

/**
 * `/api/audit` over `rows`, newest first as the api pages it: `limit` rows older than `before`.
 * `fail` answers a call with a 500 when it says so.
 */
function stubAudit(rows: AdminAuditEntry[], fail: (url: URL) => boolean = () => false) {
  const asked: string[] = []
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL) => {
      const url = new URL(input instanceof Request ? input.url : String(input), 'http://localhost')
      asked.push(url.search)
      if (fail(url))
        return Response.json({ error: { code: 'INTERNAL', message: 'The log did not answer.' } }, { status: 500 })
      const before = Number(url.searchParams.get('before') ?? Infinity)
      const limit = Number(url.searchParams.get('limit'))
      const entries = [...rows]
        .sort((a, b) => b.id - a.id)
        .filter((row) => row.id < before)
        .slice(0, limit)
      return Response.json({ entries })
    }),
  )
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <Audit />
    </QueryClientProvider>,
  )
  return asked
}

const rows = () => within(screen.getByRole('table')).getAllByRole('row').slice(1)
const ids = () => rows().map((row) => within(row).queryAllByRole('cell')[3]?.textContent)

describe('the audit log', () => {
  test('lists each publish and rollback, newest first, with who, what and the version and note', async () => {
    stubAudit([
      entry(1),
      entry(2, { eventType: 'config.rollback', actor: 'dev@pocketvcr.local', data: { version: 2 } }),
    ])

    expect(await screen.findByRole('cell', { name: 'dev@pocketvcr.local' })).toBeTruthy()
    expect(rows().map((row) => [...row.querySelectorAll('td')].slice(1).map((cell) => cell.textContent))).toEqual([
      ['dev@pocketvcr.local', 'Rolled back', 'v2'],
      ['ops@pocketvcr.com', 'Published', 'v1: change 1'],
    ])
  })

  test('says when there is nothing yet', async () => {
    stubAudit([])

    expect(await screen.findByText('Nothing yet. Each publish and rollback adds a row.')).toBeTruthy()
  })

  test('pages on from the oldest row shown', async () => {
    const asked = stubAudit(Array.from({ length: 25 }, (_, at) => entry(at + 1)))

    await screen.findByRole('cell', { name: 'v25: change 25' })
    expect(rows()).toHaveLength(21)
    fireEvent.click(screen.getByRole('button', { name: 'Older entries' }))

    await screen.findByRole('cell', { name: 'v1: change 1' })
    expect(ids()).toEqual(Array.from({ length: 25 }, (_, at) => `v${25 - at}: change ${25 - at}`))
    expect(screen.queryByRole('button', { name: 'Older entries' })).toBeNull()
    expect(asked).toEqual(['?limit=20', '?limit=20&before=6'])
  })

  test('says so when a read fails, and reads again on Try again', async () => {
    let down = true
    stubAudit([entry(1)], () => down)

    const failed = await screen.findByRole('alert')
    expect(failed.textContent).toContain('The audit log could not be read')
    expect(failed.textContent).toContain('The log did not answer.')
    down = false
    fireEvent.click(within(failed).getByRole('button', { name: 'Try again' }))

    expect(await screen.findByRole('cell', { name: 'v1: change 1' })).toBeTruthy()
  })

  test('keeps the rows read when the next page fails, and reads that page again on Try again', async () => {
    let down = true
    stubAudit(
      Array.from({ length: 21 }, (_, at) => entry(at + 1)),
      (url) => down && url.searchParams.has('before'),
    )

    await screen.findByRole('cell', { name: 'v21: change 21' })
    fireEvent.click(screen.getByRole('button', { name: 'Older entries' }))
    const failed = await screen.findByRole('alert')
    expect(screen.getByRole('cell', { name: 'v2: change 2' })).toBeTruthy()
    down = false
    fireEvent.click(within(failed).getByRole('button', { name: 'Try again' }))

    expect(await screen.findByRole('cell', { name: 'v1: change 1' })).toBeTruthy()
  })
})
