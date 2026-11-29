import type { ReactNode } from 'react'
import { Button } from './Button'
import { Notice, Pending } from './Notice'

/**
 * Part of a React Query result that `QueryState` reads. An infinite query whose next page failed
 * still has its pages. The list shows that failure under them, not `QueryState`.
 */
export type Readable = {
  isPending: boolean
  isError: boolean
  error: Error | null
  refetch: () => unknown
  isFetchNextPageError?: boolean
}

const failed = (query: Readable): boolean => query.isError && query.isFetchNextPageError !== true

/**
 * Shows the state of the reads `queries` for a screen. Shows `pending` while any is being read.
 * When any failed, shows an error titled `failure` with its message and a Try again that re-runs
 * each failed read. Otherwise renders `children`, called once every read has its data. `frame`
 * places the pending line and the error where the children would go (a table row, say).
 */
export function QueryState({
  queries,
  pending,
  failure,
  frame = (content) => content,
  children,
}: {
  queries: readonly Readable[]
  pending: ReactNode
  failure: string
  frame?: (content: ReactNode) => ReactNode
  children: () => ReactNode
}) {
  if (queries.some((query) => query.isPending)) return frame(<Pending>{pending}</Pending>)
  const failures = queries.filter(failed)
  const first = failures[0]
  if (first !== undefined) {
    return frame(
      <Notice
        tone="error"
        title={failure}
        action={
          <Button
            onClick={() => {
              for (const query of failures) void query.refetch()
            }}
          >
            Try again
          </Button>
        }
      >
        <p>{first.error?.message}</p>
      </Notice>,
    )
  }
  return children()
}

export type Paged = {
  hasNextPage: boolean
  isFetchingNextPage: boolean
  isFetchNextPageError: boolean
  error: Error | null
  fetchNextPage: () => unknown
}

/**
 * Foot of a list read a page at a time. Shows `pending` while the next page is read, an
 * error titled `failure` with a Try again when that read failed, else the `more` button
 * while there is a next page.
 */
export function NextPage({
  query,
  pending,
  failure,
  more,
}: {
  query: Paged
  pending: ReactNode
  failure: string
  more: string
}) {
  if (query.isFetchingNextPage) return <Pending>{pending}</Pending>
  if (query.isFetchNextPageError) {
    return (
      <Notice
        tone="error"
        title={failure}
        action={<Button onClick={() => void query.fetchNextPage()}>Try again</Button>}
      >
        <p>{query.error?.message}</p>
      </Notice>
    )
  }
  if (!query.hasNextPage) return null
  return (
    <Button variant="outline" onClick={() => void query.fetchNextPage()}>
      {more}
    </Button>
  )
}
