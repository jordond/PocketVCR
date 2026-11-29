import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { NextPage, QueryState, type Readable } from './QueryState'

afterEach(cleanup)

const read = (fields: Partial<Readable> = {}): Readable => ({
  isPending: false,
  isError: false,
  error: null,
  refetch: vi.fn(),
  ...fields,
})

const failedRead = (message: string) => read({ isError: true, error: new Error(message) })

function show(queries: Readable[]) {
  render(
    <QueryState queries={queries} pending="Reading..." failure="It could not be read">
      {() => <p>The data</p>}
    </QueryState>,
  )
}

describe('the state of a read', () => {
  test('is pending while any read is', () => {
    show([read(), read({ isPending: true })])
    expect(screen.getByRole('status').textContent).toBe('Reading...')
    expect(screen.queryByText('The data')).toBeNull()
  })

  test('is the first failure, and Try again reads again only the reads that failed', () => {
    const fine = read()
    const first = failedRead('The first is down.')
    const second = failedRead('The second is down.')
    show([fine, first, second])

    const alert = screen.getByRole('alert')
    expect(alert.textContent).toContain('It could not be read')
    expect(alert.textContent).toContain('The first is down.')
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(fine.refetch).not.toHaveBeenCalled()
    expect(first.refetch).toHaveBeenCalledOnce()
    expect(second.refetch).toHaveBeenCalledOnce()
  })

  test('is the data once every read has it, even when only a next page failed', () => {
    show([read(), read({ isError: true, isFetchNextPageError: true, error: new Error('page 2') })])
    expect(screen.getByText('The data')).toBeTruthy()
    expect(screen.queryByRole('alert')).toBeNull()
  })

  test('is framed where the data would go', () => {
    render(
      <QueryState
        queries={[read({ isPending: true })]}
        pending="Reading..."
        failure="It could not be read"
        frame={(content) => <div data-frame="yes">{content}</div>}
      >
        {() => null}
      </QueryState>,
    )
    expect(screen.getByRole('status').parentElement?.dataset.frame).toBe('yes')
  })
})

describe('the foot of a paged list', () => {
  const paged = (fields: Partial<Parameters<typeof NextPage>[0]['query']> = {}) => ({
    hasNextPage: true,
    isFetchingNextPage: false,
    isFetchNextPageError: false,
    error: null,
    fetchNextPage: vi.fn(),
    ...fields,
  })
  const foot = (query: ReturnType<typeof paged>) =>
    render(<NextPage query={query} pending="Reading more..." failure="More could not be read" more="Older" />)

  test('offers the next page while there is one, and nothing after the last', () => {
    const query = paged()
    foot(query)
    fireEvent.click(screen.getByRole('button', { name: 'Older' }))
    expect(query.fetchNextPage).toHaveBeenCalledOnce()
    cleanup()
    foot(paged({ hasNextPage: false }))
    expect(screen.queryByRole('button')).toBeNull()
  })

  test('says it is reading the next page, and when that read failed, reads it again on Try again', () => {
    foot(paged({ isFetchingNextPage: true }))
    expect(screen.getByRole('status').textContent).toBe('Reading more...')
    cleanup()
    const query = paged({ isFetchNextPageError: true, error: new Error('Down.') })
    foot(query)
    expect(screen.getByRole('alert').textContent).toContain('Down.')
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(query.fetchNextPage).toHaveBeenCalledOnce()
  })
})
