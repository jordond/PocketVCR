import type { AdminAuditEntry } from '@pocketvcr/shared'
import { useQuery } from '@tanstack/react-query'
import { type ReactNode, useState } from 'react'
import { showInstant } from '../lib/datetime'
import { isObject } from '../lib/json'
import { auditQuery, PageSize } from '../lib/queries'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Notice, Pending } from '../ui/Notice'
import { ScreenTitle } from '../ui/ScreenTitle'

/** The audit log's kinds of change, in words. */
const EventWords: Record<string, string> = {
  'config.publish': 'Published',
  'config.rollback': 'Rolled back',
}

/** What a row's `data` says, in words: the version written and its note. */
function describe(entry: AdminAuditEntry): string {
  const data = entry.data
  if (!isObject(data)) return typeof data === 'string' ? data : JSON.stringify(data)
  const version = typeof data.version === 'number' ? `v${data.version}` : 'a version'
  const note = typeof data.note === 'string' && data.note !== '' ? `: ${data.note}` : ''
  return `${version}${note}`
}

/** `/audit`: the audit log, newest first, a page at a time. */
export function Audit() {
  const [pages, setPages] = useState(1)
  return (
    <div className="flex max-w-[960px] flex-col gap-8">
      <ScreenTitle>Audit</ScreenTitle>
      <p className="text-muted">
        Every publish and rollback, from the dashboard and from kit config, with who made it.
      </p>
      <Card>
        <table className="w-full border-collapse text-left">
          <caption className="sr-only">The audit log, newest first</caption>
          <thead>
            <tr>
              {['When', 'Who', 'What', 'Version and note'].map((heading) => (
                <th key={heading} scope="col" className="border-b-3 border-ink px-3 py-2 text-sm font-bold">
                  {heading}
                </th>
              ))}
            </tr>
          </thead>
          <AuditPage before={undefined} page={1} pages={pages} onMore={() => setPages(pages + 1)} />
        </table>
      </Card>
    </div>
  )
}

/**
 * Page [page] of the audit log, and after it the next, up to [pages]. Each page starts below the
 * oldest row of the page before it as that page reads now, so no rows fall between pages.
 */
function AuditPage({
  before,
  page: depth,
  pages,
  onMore,
}: {
  before: number | undefined
  page: number
  pages: number
  onMore: () => void
}) {
  const page = useQuery(auditQuery(before))
  const row = (content: ReactNode) => (
    <tbody>
      <tr>
        <td colSpan={4} className="px-3 py-4">
          {content}
        </td>
      </tr>
    </tbody>
  )
  if (page.isPending) return row(<Pending>Reading the audit log…</Pending>)
  if (page.isError) {
    return row(
      <Notice
        tone="error"
        title="The audit log could not be read"
        action={<Button onClick={() => void page.refetch()}>Try again</Button>}
      >
        <p>{page.error.message}</p>
      </Notice>,
    )
  }
  const entries = page.data.entries
  if (entries.length === 0 && before === undefined) {
    return row(<p className="text-muted">Nothing yet. Each publish and rollback adds a row.</p>)
  }
  const oldest = entries.at(-1)?.id
  const more = entries.length === PageSize && oldest !== undefined && oldest > 1
  return (
    <>
      <tbody>
        {entries.map((entry) => (
          <tr key={entry.id} className="align-top odd:bg-white even:bg-paper">
            <td className="px-3 py-2 text-sm whitespace-nowrap">
              <time dateTime={new Date(entry.at).toISOString()}>{showInstant(entry.at)}</time>
            </td>
            <td className="px-3 py-2 text-sm font-bold break-all">{entry.actor}</td>
            <td className="px-3 py-2 text-sm">{EventWords[entry.eventType] ?? entry.eventType}</td>
            <td className="px-3 py-2 text-sm">{describe(entry)}</td>
          </tr>
        ))}
        {more && depth >= pages && (
          <tr>
            <td colSpan={4} className="px-3 py-3">
              <Button variant="outline" onClick={onMore}>
                Older entries
              </Button>
            </td>
          </tr>
        )}
      </tbody>
      {more && depth < pages && <AuditPage before={oldest} page={depth + 1} pages={pages} onMore={onMore} />}
    </>
  )
}
