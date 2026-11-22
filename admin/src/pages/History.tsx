import type { AdminConfigVersion } from '@pocketvcr/shared'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useDraft } from '../editor/DraftProvider'
import { DiffTable } from '../editor/DiffTable'
import { ReviewDialog } from '../editor/ReviewDialog'
import { ApiError, ApiErrorCode } from '../lib/api'
import { showInstant } from '../lib/datetime'
import { diffDocuments } from '../lib/draft'
import { historyQuery, PageSize, versionQuery } from '../lib/queries'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Notice, Pending } from '../ui/Notice'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'

/**
 * `/history`: every version, newest first, a page at a time. Selecting one shows what it changed
 * against the one before; "Roll back to this" publishes it again through the same review as a
 * publish, made against the newest version.
 */
export function History() {
  const [pages, setPages] = useState(1)
  const [selected, setSelected] = useState<number | null>(null)
  const [done, setDone] = useState<string | null>(null)
  return (
    <div className="flex flex-col gap-8">
      <ScreenTitle>History</ScreenTitle>
      {done !== null && <Notice title="Rolled back">{done}</Notice>}
      <div className="grid gap-6 lg:grid-cols-[340px_1fr]">
        <nav aria-label="Versions" className="flex flex-col gap-3">
          <HistoryPage
            before={undefined}
            page={1}
            pages={pages}
            selected={selected}
            onSelect={setSelected}
            onMore={() => setPages(pages + 1)}
          />
        </nav>
        {selected === null ? (
          <p className="text-muted">Pick a version to see what it changed.</p>
        ) : (
          <VersionDetail key={selected} version={selected} onRolledBack={setDone} />
        )}
      </div>
    </div>
  )
}

/**
 * Page [page] of the history, and after it the next, up to [pages]. Each page starts below the oldest
 * row of the page before it as that page reads now, so a publish that moves the first page along
 * leaves no gap between pages.
 */
function HistoryPage({
  before,
  page: depth,
  pages,
  selected,
  onSelect,
  onMore,
}: {
  before: number | undefined
  page: number
  pages: number
  selected: number | null
  onSelect: (version: number) => void
  onMore: () => void
}) {
  const page = useQuery(historyQuery(before))
  if (page.isPending) return <Pending>Reading the history…</Pending>
  if (page.isError) {
    return (
      <Notice
        tone="error"
        title="The history could not be read"
        action={<Button onClick={() => void page.refetch()}>Try again</Button>}
      >
        <p>{page.error.message}</p>
      </Notice>
    )
  }
  const versions = page.data.versions
  if (versions.length === 0 && before === undefined) {
    return (
      <Card title="Nothing published yet">
        <p className="text-muted">Each publish and rollback is a version here, with who made it and why.</p>
      </Card>
    )
  }
  const oldest = versions.at(-1)?.version
  return (
    <>
      <ol className="flex flex-col gap-2">
        {versions.map((version) => (
          <li key={version.version}>
            <VersionRow
              version={version}
              selected={selected === version.version}
              onSelect={() => onSelect(version.version)}
            />
          </li>
        ))}
      </ol>
      {versions.length === PageSize &&
        oldest !== undefined &&
        oldest > 1 &&
        (depth < pages ? (
          <HistoryPage
            before={oldest}
            page={depth + 1}
            pages={pages}
            selected={selected}
            onSelect={onSelect}
            onMore={onMore}
          />
        ) : (
          <Button variant="outline" onClick={onMore}>
            Older versions
          </Button>
        ))}
    </>
  )
}

function VersionRow({
  version,
  selected,
  onSelect,
}: {
  version: AdminConfigVersion
  selected: boolean
  onSelect: () => void
}) {
  return (
    <button
      type="button"
      aria-current={selected ? 'true' : undefined}
      onClick={onSelect}
      className="flex w-full flex-col items-start gap-1 rounded-xs border-3 border-ink bg-white px-3 py-2 text-left aria-[current=true]:bg-yellow aria-[current=true]:shadow-sm"
    >
      <span className="flex items-center gap-2">
        <Tag tone="white">v{version.version}</Tag>
        <time dateTime={new Date(version.publishedAt).toISOString()} className="text-sm">
          {showInstant(version.publishedAt)}
        </time>
      </span>
      <span className="text-sm font-bold">{version.actor ?? 'Not recorded'}</span>
      <span className="text-sm text-muted">{version.note ?? 'No note'}</span>
    </button>
  )
}

function VersionDetail({ version, onRolledBack }: { version: number; onRolledBack: (message: string) => void }) {
  const editor = useDraft()
  const current = useQuery(versionQuery(version))
  const previous = useQuery({ ...versionQuery(version - 1), enabled: version > 1 })
  const [reviewing, setReviewing] = useState(false)
  const [refused, setRefused] = useState<string | null>(null)

  if (current.isPending || (version > 1 && previous.isPending)) return <Pending>Reading v{version}…</Pending>
  const failed =
    current.error ??
    (previous.error instanceof ApiError && previous.error.code === ApiErrorCode.NotFound ? null : previous.error)
  if (failed != null) {
    return (
      <Notice
        tone="error"
        title={`v${version} could not be read`}
        action={<Button onClick={() => void current.refetch()}>Try again</Button>}
      >
        <p>{failed.message}</p>
      </Notice>
    )
  }
  if (current.data === undefined) return null
  const before = previous.data?.config ?? {}
  const newest = editor.base
  const isNewest = newest?.version === version
  const rollbackChanges = newest === null ? [] : diffDocuments(newest.config, current.data.config)

  return (
    <Card title={`v${version}`}>
      <div className="flex flex-col gap-4">
        <p className="text-sm">
          {current.data.actor ?? 'Not recorded'}, {showInstant(current.data.publishedAt)}.{' '}
          {current.data.note ?? 'No note.'}
        </p>
        <h3 className="font-bold">What it changed against {version > 1 ? `v${version - 1}` : 'nothing published'}</h3>
        <DiffTable changes={diffDocuments(before, current.data.config)} caption={`What v${version} changed`} />
        {refused !== null && (
          <Notice tone="error" title="Not rolled back">
            <p>{refused}</p>
          </Notice>
        )}
        {isNewest ? (
          <p className="text-muted">This is the newest version.</p>
        ) : (
          <div>
            <Button onClick={() => setReviewing(true)} disabled={newest === null}>
              Roll back to this
            </Button>
          </div>
        )}
      </div>
      <ReviewDialog
        open={reviewing}
        onClose={() => setReviewing(false)}
        title={`Roll back to v${version}`}
        description={`Publishes v${version}'s document again, whole, as a new version made over v${newest?.version ?? 0}. This is what changes from v${newest?.version ?? 0}:`}
        changes={rollbackChanges}
        error={null}
        pending={editor.rollingBack}
        action="Roll back"
        pendingAction="Rolling back…"
        onConfirm={async (note) => {
          const result = await editor.rollback(version, note)
          setReviewing(false)
          if (result.ok) onRolledBack(`v${version} is published again as v${result.published.version}.`)
          else setRefused(result.conflict ? `${result.message} The history has been read again.` : result.message)
        }}
      >
        {editor.dirty && (
          <Notice tone="warning" title="Your draft stays">
            <p>
              The draft's {editor.changes.length === 1 ? 'change stays' : `${editor.changes.length} changes stay`},
              unpublished, carried over the rolled-back version.
            </p>
          </Notice>
        )}
      </ReviewDialog>
    </Card>
  )
}
