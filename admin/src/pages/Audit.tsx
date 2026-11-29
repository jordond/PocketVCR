import type { AdminAuditEntry } from '@pocketvcr/shared'
import { useInfiniteQuery } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { showInstant, versionName } from '../lib/format'
import { isObject } from '../lib/json'
import { AuditPagesQuery } from '../lib/queries'
import { Card } from '../ui/Card'
import { NextPage, QueryState } from '../ui/QueryState'
import { ScreenTitle } from '../ui/ScreenTitle'

const EventWords: Record<string, string> = {
  'config.publish': 'Published',
  'config.rollback': 'Rolled back',
}

/**
 * Describes a row's `data` in words: the version written and its note.
 */
function describe(entry: AdminAuditEntry): string {
  const data = entry.data
  if (!isObject(data)) return typeof data === 'string' ? data : JSON.stringify(data)
  const version = typeof data.version === 'number' ? versionName(data.version) : 'a version'
  const note = typeof data.note === 'string' && data.note !== '' ? `: ${data.note}` : ''
  return `${version}${note}`
}

/**
 * `/audit`: shows the audit log, newest first, a page at a time.
 */
export function Audit() {
  return (
    <div className="flex max-w-[960px] flex-col gap-8">
      <ScreenTitle>Audit</ScreenTitle>
      <p className="text-muted">
        Lists every publish and rollback, from the dashboard and from kit config, with who made it.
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
          <AuditRows />
        </table>
      </Card>
    </div>
  )
}

const WholeRow = ({ children }: { children: ReactNode }) => (
  <tr>
    <td colSpan={4} className="px-3 py-3">
      {children}
    </td>
  </tr>
)

function AuditRows() {
  const audit = useInfiniteQuery(AuditPagesQuery)
  return (
    <tbody>
      <QueryState
        queries={[audit]}
        pending="Reading the audit log..."
        failure="The audit log could not be read"
        frame={(content) => <WholeRow>{content}</WholeRow>}
      >
        {() => {
          const entries = audit.data?.pages.flatMap((page) => page.entries) ?? []
          if (entries.length === 0) {
            return (
              <WholeRow>
                <p className="text-muted">Nothing yet. Each publish and rollback adds a row.</p>
              </WholeRow>
            )
          }
          return (
            <>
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
              {(audit.hasNextPage || audit.isFetchNextPageError) && (
                <WholeRow>
                  <NextPage
                    query={audit}
                    pending="Reading the audit log..."
                    failure="The audit log could not be read"
                    more="Older entries"
                  />
                </WholeRow>
              )}
            </>
          )
        }}
      </QueryState>
    </tbody>
  )
}
