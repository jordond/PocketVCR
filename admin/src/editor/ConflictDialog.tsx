import { useState } from 'react'
import { diffDocuments, keptKey } from '../lib/draft'
import { Button } from '../ui/Button'
import { Dialog } from '../ui/Dialog'
import { Check } from '../ui/inputs'
import { DiffTable } from './DiffTable'
import { useDraft } from './DraftProvider'

/** What an item deleted underneath is, by the list it was in. */
const DeletedKind: Record<string, string> = {
  'store.promos': 'a promo',
  conditions: 'a condition',
  experiments: 'an experiment',
}

const versionName = (version: number | null): string => (version === null ? 'nothing published' : `v${version}`)

/**
 * Someone published since the draft was made: say so, show what changed underneath, mark where it
 * and the draft changed the same thing, name each promo, condition or experiment the draft edited that was deleted underneath
 * with a way to keep it, show both orders when both reordered, and let the operator keep their
 * changes over the newer version or discard them. It stays open until one is chosen.
 */
export function ConflictDialog() {
  const { conflict, keepMine, takeTheirs } = useDraft()
  const [keep, setKeep] = useState<string[]>([])
  const underneath = conflict === null ? [] : diffDocuments(conflict.from.config, conflict.theirs.config)
  const rebased = conflict?.rebased
  const clashes = rebased?.clashes ?? []
  const deleted = rebased?.deletedUnderneath ?? []
  const orders = rebased?.orders ?? []
  // Clashes other than the deleted promos, which are settled by their own ticks.
  const overlaps = clashes.length - deleted.length
  const settle = (choose: () => void) => {
    choose()
    setKeep([])
  }
  return (
    <Dialog
      open={conflict !== null}
      onClose={() => {}}
      wide
      title="Someone published since"
      description={
        conflict === null ? undefined : (
          <p>
            Your changes were made over {versionName(conflict.from.version)}, and {versionName(conflict.theirs.version)}{' '}
            has been published since. Nothing of yours was published. This is what changed underneath:
          </p>
        )
      }
      footer={
        <>
          <Button variant="outline" onClick={() => settle(takeTheirs)}>
            Discard my changes
          </Button>
          <Button onClick={() => settle(() => keepMine(keep))}>Reload and keep my changes</Button>
        </>
      }
    >
      <DiffTable
        changes={underneath}
        caption="What changed in the newer version"
        marked={clashes}
        markLabel="You changed this too"
      />
      {deleted.length > 0 && (
        <fieldset className="flex flex-col gap-2 rounded-xs border-3 border-danger p-4">
          <legend className="px-1 font-bold">Edited by you, deleted underneath</legend>
          <p className="text-sm">
            The newer version deleted {deleted.length === 1 ? 'something' : 'things'} you changed. Left unticked, it
            stays deleted; ticked, your edited copy is put back.
          </p>
          {deleted.map(({ path, id }) => {
            const key = keptKey(path, id)
            return (
              <Check
                key={key}
                label={`Keep ${id} (${DeletedKind[path] ?? path}) as I edited it`}
                checked={keep.includes(key)}
                onChange={(event) =>
                  setKeep(event.target.checked ? [...keep, key] : keep.filter((each) => each !== key))
                }
              />
            )
          })}
        </fieldset>
      )}
      {orders.map((order) => (
        <div key={order.path} className="flex flex-col gap-2 rounded-xs border-3 border-danger p-4">
          <p className="font-bold">You both reordered {order.path}. Yours is kept.</p>
          <dl className="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-1 text-sm">
            <dt className="font-bold">Yours</dt>
            <dd>{order.mine.join(', ')}</dd>
            <dt className="font-bold">{conflict === null ? 'Theirs' : versionName(conflict.theirs.version)}</dt>
            <dd>{order.theirs.join(', ')}</dd>
          </dl>
        </div>
      ))}
      <p>
        <strong>Reload and keep my changes</strong> takes{' '}
        {conflict === null ? 'the newer version' : versionName(conflict.theirs.version)} and applies each of your
        changes over it where it still applies.{' '}
        {clashes.length === 0
          ? 'None of your changes touches what changed underneath.'
          : overlaps === 0
            ? ''
            : overlaps === 1
              ? 'Where you both changed the same thing, marked above, yours is kept.'
              : `Where you both changed the same thing, ${overlaps} places marked above, yours is kept.`}{' '}
        You review it all before anything is published.
      </p>
    </Dialog>
  )
}
