import { useEffect, useId, useMemo, useState } from 'react'
import { draftWarnings } from '../lib/draft'
import { Notice } from '../ui/Notice'
import { Button } from '../ui/Button'
import { Dialog } from '../ui/Dialog'
import { useDraft } from './DraftProvider'
import { ProblemList } from './ProblemList'
import { ReviewDialog } from './ReviewDialog'

const changeCount = (count: number): string => (count === 1 ? '1 change' : `${count} changes`)

/**
 * Shows a bar at the foot of the page while the draft differs from the version it was read from. It
 * holds the change count, Discard and Review. Review is disabled while the publish check would
 * refuse the draft, with the problems listed. Review opens the dialog that publishes.
 */
export function DraftBar() {
  const editor = useDraft()
  const [reviewing, setReviewing] = useState(false)
  const [discarding, setDiscarding] = useState(false)
  const [published, setPublished] = useState<number | null>(null)
  const problemsId = useId()
  const { changes, problems, dirty, base, conflict } = editor
  const warnings = useMemo(() => (reviewing ? draftWarnings(editor.draft) : []), [reviewing, editor.draft])

  useEffect(() => {
    if (dirty) setPublished(null)
  }, [dirty])

  // A conflict answers the publish in its own dialog.
  useEffect(() => {
    if (conflict !== null) setReviewing(false)
  }, [conflict])

  if (!dirty) {
    return published === null ? null : (
      <div role="status" className="sticky bottom-0 border-t-3 border-ink bg-white px-6 py-3">
        <span className="font-bold">Published v{published}.</span> The app is sent it on its next fetch.
      </div>
    )
  }

  const blocked = problems.length > 0
  // An edit can store the same document, as when a field is cleared back to its default. Then there
  // is nothing to publish.
  const nothing = !blocked && changes.length === 0
  return (
    <div className="sticky bottom-0 z-10 flex flex-col gap-3 border-t-3 border-ink bg-yellow px-6 py-3">
      <div className="flex flex-wrap items-center gap-3">
        <p className="mr-auto">
          {nothing ? (
            <>Edited, but publishing would store the same document. </>
          ) : (
            <>
              <span className="font-display">{changeCount(changes.length)}</span> not published,{' '}
            </>
          )}
          made over {base?.version == null ? 'nothing published' : `v${base.version}`}.
        </p>
        <Button variant="outline" onClick={() => setDiscarding(true)}>
          Discard
        </Button>
        <Button
          onClick={() => setReviewing(true)}
          disabled={blocked || nothing}
          aria-describedby={blocked ? problemsId : undefined}
        >
          Review
        </Button>
      </div>
      {blocked && (
        <details>
          <summary className="cursor-pointer font-bold">
            Review waits on {problems.length === 1 ? '1 problem' : `${problems.length} problems`}. Show
          </summary>
          <div className="mt-2">
            <ProblemList problems={problems} id={problemsId} />
          </div>
        </details>
      )}
      <ReviewDialog
        open={reviewing}
        onClose={() => setReviewing(false)}
        title="Review and publish"
        description={`${changeCount(changes.length)} over ${base?.version == null ? 'nothing published' : `v${base.version}`}. Publishing makes a new version, which the app is sent on its next fetch.`}
        changes={changes}
        problems={problems}
        error={editor.publishError}
        pending={editor.publishing}
        action="Publish"
        pendingAction="Publishing..."
        onConfirm={async (note) => {
          const result = await editor.publish(note)
          if (result.ok) {
            setPublished(result.published.version)
            setReviewing(false)
          }
        }}
      >
        {warnings.length > 0 && (
          <Notice tone="warning" title="Worth a look before publishing">
            {warnings.map((warning) => (
              <p key={`${warning.path} ${warning.message}`} className="text-sm">
                {warning.message}
              </p>
            ))}
          </Notice>
        )}
      </ReviewDialog>
      <Dialog
        open={discarding}
        onClose={() => setDiscarding(false)}
        title="Discard every change?"
        description={`The ${changeCount(changes.length)} of the draft ${changes.length === 1 ? 'is' : 'are'} thrown away, on every screen. Nothing published changes.`}
        footer={
          <>
            <Button variant="outline" onClick={() => setDiscarding(false)}>
              Keep editing
            </Button>
            <Button
              variant="danger"
              onClick={() => {
                editor.discard()
                setDiscarding(false)
              }}
            >
              Discard
            </Button>
          </>
        }
      />
    </div>
  )
}
