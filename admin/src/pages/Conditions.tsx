import { DeleteEntryDialog } from '../editor/DeleteEntryDialog'
import { useDraft } from '../editor/DraftProvider'
import { EditorScreen } from '../editor/EditorScreen'
import { ListProblems } from '../editor/ListProblems'
import { problemsAt } from '../editor/ProblemList'
import { reorderInstructions, SortableRail } from '../editor/SortableRail'
import { UnreadableEntry } from '../editor/UnreadableEntry'
import { useLatched } from '../editor/useLatched'
import { useListEditor } from '../editor/useListEditor'
import {
  conditionList,
  conditionsOf,
  conditionUsage,
  deleteCondition,
  duplicateCondition,
  isUsed,
  newCondition,
  renameCondition,
  usageLines,
} from '../lib/condition-draft'
import { criteriaOf, describeCriteria } from '../lib/criteria'
import type { JsonObject } from '../lib/json'
import { count } from '../lib/format'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Dialog } from '../ui/Dialog'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'
import { ConditionForm } from './conditions/ConditionForm'
import { UsedBy } from './conditions/UsedBy'
import { Simulator } from './simulator/Simulator'

/**
 * `/conditions`: shows a rail of the conditions in list order beside one condition's form, where it
 * is used, and the simulator. List order sets the overrides' priority (for each leaf, the first
 * condition that matches wins). Supports new, duplicate, delete (refused while the condition is
 * used), and reorder by dragging or from the keyboard.
 */
export function Conditions({ selectId }: { selectId?: string | undefined }) {
  return (
    <div className="flex flex-col gap-8">
      <ScreenTitle>Conditions</ScreenTitle>
      <p className="max-w-[720px] text-muted">
        Conditions decide which installs get a part of the config. The api checks each condition for each install, using
        what the app reports about itself, before it sends the config. A promo, an override or an experiment names the
        conditions it applies to.
      </p>
      <EditorScreen formLabel="Conditions">
        <div className="flex flex-col gap-8">
          <ConditionEditor selectId={selectId} />
          <Simulator />
        </div>
      </EditorScreen>
    </div>
  )
}

const nameOf = (condition: JsonObject | null, index: number): string =>
  condition === null
    ? `entry ${index + 1}`
    : typeof condition.id === 'string' && condition.id !== ''
      ? condition.id
      : 'the condition with no id'

function ConditionEditor({ selectId }: { selectId: string | undefined }) {
  const { draft, base, generation, edit, problems } = useDraft()
  const list = useListEditor(conditionList, selectId)
  const { items, entries: conditions, ids, index, entry: condition } = list
  const published = base === null ? [] : conditionsOf(base.config).map(({ id }) => id)
  const usage = condition === null ? null : conditionUsage(draft, condition.id)
  // Whether the selected entry is published or named. Decided when it is selected (its
  // place, the list's length, the version), not from the id being typed, which may pass
  // through a published one.
  const latched = useLatched(`${generation}:${index}:${items.length}:${base?.version ?? 'none'}`, () => ({
    published: condition !== null && published.includes(condition.id),
    used: usage !== null && isUsed(usage),
  }))
  const add = () => list.add(newCondition(ids))

  if (items.length === 0) {
    return (
      <Card title="No conditions yet">
        <div className="flex max-w-[640px] flex-col items-start gap-4">
          <p>
            A condition is a group of installs: iOS from version 1.2, guests, French speakers, a slice of installs, the
            holidays, test devices. A promo can be shown only to some conditions, a placement can be switched for them,
            and an experiment can be run on them.
          </p>
          <Button onClick={add}>New condition</Button>
        </div>
      </Card>
    )
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[300px_1fr]">
      <ListProblems problems={problems} path="conditions" />
      <div className="flex flex-col gap-3">
        <p className="text-sm">
          <strong>First match wins.</strong> Where two conditions override the same thing, an install that matches both
          gets the value of the one higher in this list. Drag a condition to change the order.
        </p>
        <p className="text-sm text-muted">{reorderInstructions('condition')}</p>
        <SortableRail
          label="Conditions, first match first"
          noun="condition"
          items={conditions.map((each, at) => {
            const problemCount = problemsAt(problems, `conditions.${at}`).length
            const criteria = each === null ? [] : describeCriteria(criteriaOf(each))
            return {
              id: each?.id ?? null,
              name: nameOf(each, at),
              title: each === null ? 'Not a condition' : each.id === '' ? 'No id yet' : each.id,
              detail:
                each === null
                  ? 'An entry the form cannot edit'
                  : typeof each.label === 'string' && each.label !== ''
                    ? each.label
                    : undefined,
              tags: (
                <>
                  {each !== null && criteria.length === 0 && <Tag tone="white">Everyone</Tag>}
                  {problemCount > 0 && <Tag tone="danger">{count(problemCount, 'problem')}</Tag>}
                </>
              ),
            }
          })}
          selected={index}
          onSelect={list.select}
          onMove={list.move}
        />
        <Button variant="outline" onClick={add}>
          New condition
        </Button>
      </div>

      {condition === null ? (
        <UnreadableEntry
          rule="A condition is an object with an id."
          entry={items[index]}
          problems={problemsAt(problems, `conditions.${index}`)}
          onDelete={list.askDelete}
        />
      ) : (
        <div className="flex min-w-0 flex-col gap-6">
          <Card>
            <div className="flex flex-col gap-6">
              <div className="flex flex-wrap items-center gap-3">
                <h2 className="mr-auto font-display text-xl leading-6 break-all">
                  {condition.id === '' ? 'No id yet' : condition.id}
                </h2>
                <Tag tone="white">
                  Priority {index + 1} of {items.length}
                </Tag>
                <Button variant="outline" small onClick={() => list.duplicate(duplicateCondition(condition, ids))}>
                  Duplicate
                </Button>
                <Button variant="danger" small onClick={list.askDelete}>
                  Delete
                </Button>
              </div>
              <ConditionForm
                key={`${index}:${items.length}:${base?.version ?? 'none'}`}
                condition={condition}
                index={index}
                published={latched.published}
                used={latched.used}
                otherIds={list.otherIds}
                problems={problems}
                onChange={list.replace}
                onRename={(to) => edit((document) => renameCondition(document, index, to, latched.published))}
              />
            </div>
          </Card>
          <Card title="Used by">{usage !== null && <UsedBy usage={usage} />}</Card>
        </div>
      )}

      {usage !== null && isUsed(usage) ? (
        <UsedDialog open={list.deleting} name={nameOf(condition, index)} uses={usageLines(usage)} onClose={list.keep} />
      ) : (
        <DeleteEntryDialog
          open={list.deleting}
          name={nameOf(condition, index)}
          published={latched.published}
          publishedNote="It goes from the draft now, and from the api when the draft is published. Discard brings it back until then."
          onClose={list.keep}
          onDelete={() => list.remove((document) => deleteCondition(document, index) ?? document)}
        />
      )}
    </div>
  )
}

/**
 * Refuses a delete while the condition is used, and names where. A dangling name fails the publish
 * check, so the operator must change each user of it first.
 */
function UsedDialog({
  open,
  name,
  uses,
  onClose,
}: {
  open: boolean
  name: string
  uses: string[]
  onClose: () => void
}) {
  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={`${name} is still used`}
      description="A condition is deleted only once nothing names it. Take it off each of these first, then delete it."
      footer={<Button onClick={onClose}>Close</Button>}
    >
      <ul className="flex list-disc flex-col gap-1 pl-5">
        {uses.map((line) => (
          <li key={line}>{line}</li>
        ))}
      </ul>
    </Dialog>
  )
}
