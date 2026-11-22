import { useState } from 'react'
import { useDraft } from '../editor/DraftProvider'
import { EditorScreen } from '../editor/EditorScreen'
import { problemsAt } from '../editor/ProblemList'
import {
  asPromo,
  duplicatePromo,
  isPublished,
  moveItem,
  newPromo,
  PromoFormKeys,
  promosOf,
  rawPromos,
  withPromos,
} from '../lib/promo-draft'
import { conditionChoices } from '../lib/condition-draft'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Dialog } from '../ui/Dialog'
import { ScreenTitle } from '../ui/ScreenTitle'
import { PromoForm } from './promos/PromoForm'
import { PromoPreview } from './promos/PromoPreview'
import { PromoRail, ReorderInstructions } from './promos/PromoRail'
import { useEditorView } from '../editor/EditorScreen'
import { Tag } from '../ui/Tag'

/**
 * `/promos`: a rail of the promos in priority order beside one promo's form and its preview. New,
 * duplicate, delete, and reorder by dragging or from the keyboard: on each placement the first promo
 * the app can show wins, so the order is the priority.
 */
export function Promos({ selectId }: { selectId?: string | undefined }) {
  return (
    <div className="flex flex-col gap-8">
      <ScreenTitle>Promos</ScreenTitle>
      <EditorScreen formLabel="Promos">
        <PromoEditor selectId={selectId} />
      </EditorScreen>
    </div>
  )
}

function PromoEditor({ selectId }: { selectId: string | undefined }) {
  const { draft, base, edit, problems } = useDraft()
  const items = rawPromos(draft)
  const promos = items.map(asPromo)
  const published = base === null ? [] : promosOf(base.config)
  const [selected, setSelected] = useState(() =>
    Math.max(
      0,
      promos.findIndex((each) => each !== null && each.id === selectId),
    ),
  )
  const [deleting, setDeleting] = useState(false)
  const [now] = useState(() => Date.now())
  const [formKeys] = useState(() => new PromoFormKeys())
  const index = Math.min(selected, items.length - 1)
  const promo = promos[index] ?? null

  // Edits go to the list as it is, by its own index, so an entry the form cannot read stays in place.
  const setPromos = (next: (items: unknown[]) => unknown[]) =>
    edit((document) => withPromos(document, next(rawPromos(document))))
  const ids = promos.flatMap((each) => (each === null ? [] : [each.id]))
  const entryIds = promos.map((each) => each?.id ?? null)

  const add = () => {
    setPromos((list) => [...list, newPromo(ids)])
    setSelected(items.length)
  }

  if (items.length === 0) {
    return (
      <Card title="No promos yet">
        <div className="flex max-w-[640px] flex-col items-start gap-4">
          <p>
            A promo puts something the store sells in front of a guest or a member: on the shelf's flyer, as a tag on
            the store button, or as the offer when a copy is ready. Each names what it is about, where it shows, who for
            and when.
          </p>
          <Button onClick={add}>New promo</Button>
        </div>
      </Card>
    )
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[300px_1fr]">
      <div className="flex flex-col gap-3">
        <p className="text-sm">
          <strong>First match wins.</strong> On each placement the app shows the first promo in this list that it can
          show. Drag a promo to change the order.
        </p>
        <p className="text-sm text-muted">{ReorderInstructions}</p>
        <PromoRail
          promos={promos}
          selected={index}
          now={now}
          problemCounts={promos.map((_, at) => problemsAt(problems, `store.promos.${at}`).length)}
          onSelect={setSelected}
          onMove={(from, to) => {
            setPromos((list) => moveItem(list, from, to))
            if (from === index) setSelected(to)
            else if (from < index && to >= index) setSelected(index - 1)
            else if (from > index && to <= index) setSelected(index + 1)
          }}
        />
        <Button variant="outline" onClick={add}>
          New promo
        </Button>
      </div>
      {promo === null && index >= 0 && (
        <UnreadableEntry
          entry={items[index]}
          problems={problemsAt(problems, `store.promos.${index}`).length}
          onDelete={() => setDeleting(true)}
        />
      )}
      {promo !== null && (
        <Card>
          <div className="flex flex-col gap-6">
            <div className="flex flex-wrap items-center gap-3">
              <h2 className="mr-auto font-display text-xl leading-6 break-all">
                {promo.id === '' ? 'No id yet' : promo.id}
              </h2>
              <Button
                variant="outline"
                small
                onClick={() => {
                  setPromos((list) => [
                    ...list.slice(0, index + 1),
                    duplicatePromo(promo, ids),
                    ...list.slice(index + 1),
                  ])
                  setSelected(index + 1)
                }}
              >
                Duplicate
              </Button>
              <Button variant="danger" small onClick={() => setDeleting(true)}>
                Delete
              </Button>
            </div>
            <div className="grid gap-8 xl:grid-cols-[minmax(0,1fr)_280px]">
              <PromoForm
                key={formKeys.keyOf(promo.id, index, entryIds)}
                promo={promo}
                index={index}
                published={isPublished(promo.id, published)}
                otherIds={promos.flatMap((each, at) => (each === null || at === index ? [] : [each.id]))}
                problems={problems}
                conditions={conditionChoices(draft)}
                onChange={(next) => {
                  formKeys.renamed(promo.id, next.id, index, entryIds)
                  setPromos((list) => list.map((each, at) => (at === index ? next : each)))
                }}
              />
              <PromoPreview draft={draft} promo={promo} index={index} now={now} />
            </div>
          </div>
        </Card>
      )}
      <Dialog
        open={deleting}
        onClose={() => setDeleting(false)}
        title={`Delete ${promo === null ? 'this entry' : promo.id === '' ? 'this promo' : promo.id}?`}
        description={
          promo !== null && isPublished(promo.id, published)
            ? 'It goes from the draft now, and from the app when the draft is published. Discard brings it back until then.'
            : 'It has not been published, so it goes for good. Discard brings back the whole draft as it was published.'
        }
        footer={
          <>
            <Button variant="outline" onClick={() => setDeleting(false)}>
              Keep it
            </Button>
            <Button
              variant="danger"
              onClick={() => {
                setPromos((list) => list.filter((_, at) => at !== index))
                setSelected(Math.max(0, index - 1))
                setDeleting(false)
              }}
            >
              Delete
            </Button>
          </>
        }
      />
    </div>
  )
}

/**
 * An entry of the promos list the form cannot read (not an object with a string id), as the JSON tab
 * left it. It stays in its place; it is shown as it is, with the way to the JSON tab to mend it.
 */
function UnreadableEntry({ entry, problems, onDelete }: { entry: unknown; problems: number; onDelete: () => void }) {
  const { showJson } = useEditorView()
  return (
    <Card>
      <div className="flex flex-col gap-4">
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="mr-auto font-display text-xl leading-6">An entry the form cannot edit</h2>
          {problems > 0 && <Tag tone="danger">{problems === 1 ? '1 problem' : `${problems} problems`}</Tag>}
          <Button variant="danger" small onClick={onDelete}>
            Delete
          </Button>
        </div>
        <p>A promo is an object with an id. This entry is not one, so only the JSON tab can change it.</p>
        <pre
          tabIndex={0}
          aria-label="The entry, as JSON"
          className="overflow-auto rounded-xs border-2 border-ink bg-paper p-4 text-sm leading-5"
        >
          {JSON.stringify(entry, null, 2)}
        </pre>
        <div>
          <Button variant="outline" onClick={showJson}>
            Edit it in the JSON tab
          </Button>
        </div>
      </div>
    </Card>
  )
}
