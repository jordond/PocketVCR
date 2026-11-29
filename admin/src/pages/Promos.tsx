import { useState } from 'react'
import { DeleteEntryDialog } from '../editor/DeleteEntryDialog'
import { useDraft } from '../editor/DraftProvider'
import { EditorScreen } from '../editor/EditorScreen'
import { problemsAt } from '../editor/ProblemList'
import { reorderInstructions, SortableRail } from '../editor/SortableRail'
import { UnreadableEntry } from '../editor/UnreadableEntry'
import { useListEditor } from '../editor/useListEditor'
import { conditionChoices } from '../lib/condition-draft'
import { duplicatePromo, isPublished, newPromo, PromoFormKeys, promoList, promosOf } from '../lib/promo-draft'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { ScreenTitle } from '../ui/ScreenTitle'
import { PromoForm } from './promos/PromoForm'
import { PromoPreview } from './promos/PromoPreview'
import { promoRailItem } from './promos/PromoRail'

/**
 * `/promos`: shows a rail of the promos in priority order beside one promo's form and its preview.
 * Supports new, duplicate, delete, and reorder by dragging or from the keyboard. On each placement
 * the first promo the app can show wins, so the order is the priority.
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
  const { draft, base, problems } = useDraft()
  const list = useListEditor(promoList, selectId)
  const { items, entries: promos, ids, index, entry: promo } = list
  const published = base === null ? [] : promosOf(base.config)
  const [now] = useState(() => Date.now())
  const [formKeys] = useState(() => new PromoFormKeys())
  const entryIds = promos.map((each) => each?.id ?? null)
  const add = () => list.add(newPromo(ids))

  if (items.length === 0) {
    return (
      <Card title="No promos yet">
        <div className="flex max-w-[640px] flex-col items-start gap-4">
          <p>
            A promo puts something the store sells in front of a guest or a member: on the shelf's flyer, as a tag on
            the store button, or as the offer when a copy is ready. Each promo names its target, where it shows, who
            sees it and when.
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
        <p className="text-sm text-muted">{reorderInstructions('promo')}</p>
        <SortableRail
          label="Promos, first match first"
          noun="promo"
          items={promos.map((each, at) => promoRailItem(each, now, problemsAt(problems, `store.promos.${at}`).length))}
          selected={index}
          onSelect={list.select}
          onMove={list.move}
        />
        <Button variant="outline" onClick={add}>
          New promo
        </Button>
      </div>
      {promo === null ? (
        <UnreadableEntry
          rule="A promo is an object with an id."
          entry={items[index]}
          problems={problemsAt(problems, `store.promos.${index}`)}
          onDelete={list.askDelete}
        />
      ) : (
        <Card>
          <div className="flex flex-col gap-6">
            <div className="flex flex-wrap items-center gap-3">
              <h2 className="mr-auto font-display text-xl leading-6 break-all">
                {promo.id === '' ? 'No id yet' : promo.id}
              </h2>
              <Button variant="outline" small onClick={() => list.duplicate(duplicatePromo(promo, ids))}>
                Duplicate
              </Button>
              <Button variant="danger" small onClick={list.askDelete}>
                Delete
              </Button>
            </div>
            <div className="grid gap-8 xl:grid-cols-[minmax(0,1fr)_280px]">
              <PromoForm
                key={formKeys.keyOf(promo.id, index, entryIds)}
                promo={promo}
                index={index}
                published={isPublished(promo.id, published)}
                otherIds={list.otherIds}
                problems={problems}
                conditions={conditionChoices(draft)}
                onChange={(next) => {
                  formKeys.renamed(promo.id, next.id, index, entryIds)
                  list.replace(next)
                }}
              />
              <PromoPreview draft={draft} promo={promo} index={index} now={now} />
            </div>
          </div>
        </Card>
      )}
      <DeleteEntryDialog
        open={list.deleting}
        name={promo === null ? 'this entry' : promo.id === '' ? 'this promo' : promo.id}
        published={promo !== null && isPublished(promo.id, published)}
        publishedNote="It goes from the draft now, and from the app when the draft is published. Discard brings it back until then."
        onClose={list.keep}
        onDelete={() => list.remove()}
      />
    </div>
  )
}
