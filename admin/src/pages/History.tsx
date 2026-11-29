import type { AdminConfigVersion, AdminConfigVersionDocument } from '@pocketvcr/shared'
import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { type ReactNode, useState } from 'react'
import { useDraft } from '../editor/DraftProvider'
import { DiffTable } from '../editor/DiffTable'
import { ReviewDialog } from '../editor/ReviewDialog'
import { ApiError, ApiErrorCode } from '../lib/api'
import { diffDocuments } from '../lib/draft'
import type { JsonObject } from '../lib/json'
import { showInstant, versionName } from '../lib/format'
import { HistoryPagesQuery, versionQuery } from '../lib/queries'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Notice } from '../ui/Notice'
import { NextPage, QueryState } from '../ui/QueryState'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'

/**
 * `/history`: lists every version, newest first, a page at a time. Selecting one shows what it
 * changed against the version before. "Roll back to this" publishes it again through the same
 * review as a publish, made against the newest version.
 */
export function History() {
  const [selected, setSelected] = useState<number | null>(null)
  const [done, setDone] = useState<string | null>(null)
  return (
    <div className="flex flex-col gap-8">
      <ScreenTitle>History</ScreenTitle>
      {done !== null && <Notice title="Rolled back">{done}</Notice>}
      <div className="grid gap-6 lg:grid-cols-[340px_1fr]">
        <nav aria-label="Versions" className="flex flex-col gap-3">
          <VersionList selected={selected} onSelect={setSelected} />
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
 * Lists the versions, newest first, for as many pages as were asked for, then the
 * link to the next page.
 */
function VersionList({ selected, onSelect }: { selected: number | null; onSelect: (version: number) => void }) {
  const history = useInfiniteQuery(HistoryPagesQuery)
  return (
    <QueryState queries={[history]} pending="Reading the history..." failure="The history could not be read">
      {() => {
        const versions = history.data?.pages.flatMap((page) => page.versions) ?? []
        if (versions.length === 0) {
          return (
            <Card title="Nothing published yet">
              <p className="text-muted">Each publish and rollback is a version here, with who made it and why.</p>
            </Card>
          )
        }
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
            <NextPage
              query={history}
              pending="Reading the history..."
              failure="The history could not be read"
              more="Older versions"
            />
          </>
        )
      }}
    </QueryState>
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
  const current = useQuery(versionQuery(version))
  const previous = useQuery({ ...versionQuery(version - 1), enabled: version > 1 })
  // The version before this one may be gone from the history. Then the diff is against nothing.
  const previousGone = previous.error instanceof ApiError && previous.error.code === ApiErrorCode.NotFound
  // Kept here, not in the card. When the reload after a refused rollback fails, it replaces the
  // card, and the reason for the refusal stays on screen beside the failure.
  const [refused, setRefused] = useState<string | null>(null)
  const refusal = refused !== null && (
    <Notice tone="error" title="Not rolled back">
      <p>{refused}</p>
    </Notice>
  )
  return (
    <QueryState
      queries={version > 1 && !previousGone ? [current, previous] : [current]}
      pending={`Reading v${version}...`}
      failure={`v${version} could not be read`}
      frame={(content) => (
        <div className="flex flex-col gap-4">
          {refusal}
          {content}
        </div>
      )}
    >
      {() =>
        current.data !== undefined && (
          <VersionCard
            version={version}
            current={current.data}
            before={previous.data?.config ?? {}}
            refusal={refusal}
            onRefused={setRefused}
            onRolledBack={onRolledBack}
          />
        )
      }
    </QueryState>
  )
}

function VersionCard({
  version,
  current,
  before,
  refusal,
  onRefused,
  onRolledBack,
}: {
  version: number
  current: AdminConfigVersionDocument
  before: JsonObject
  refusal: ReactNode
  onRefused: (reason: string) => void
  onRolledBack: (message: string) => void
}) {
  const editor = useDraft()
  const [reviewing, setReviewing] = useState(false)
  const newest = editor.base
  const isNewest = newest?.version === version
  const rollbackChanges = newest === null ? [] : diffDocuments(newest.config, current.config)

  return (
    <Card title={`v${version}`}>
      <div className="flex flex-col gap-4">
        <p className="text-sm">
          {current.actor ?? 'Not recorded'}, {showInstant(current.publishedAt)}. {current.note ?? 'No note.'}
        </p>
        <h3 className="font-bold">What it changed against {versionName(version > 1 ? version - 1 : null)}</h3>
        <DiffTable changes={diffDocuments(before, current.config)} caption={`What v${version} changed`} />
        {refusal}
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
        pendingAction="Rolling back..."
        onConfirm={async (note) => {
          const result = await editor.rollback(version, note)
          setReviewing(false)
          if (result.ok) onRolledBack(`v${version} is published again as v${result.published.version}.`)
          else onRefused(result.conflict ? `${result.message} The history has been read again.` : result.message)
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
