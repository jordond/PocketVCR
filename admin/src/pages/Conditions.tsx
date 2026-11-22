import { useState } from 'react'
import { useLatched } from '../editor/useLatched'
import { useDraft } from '../editor/DraftProvider'
import { EditorScreen, useEditorView } from '../editor/EditorScreen'
import { problemsAt } from '../editor/ProblemList'
import type { Problem } from '../lib/draft'
import { ErrorText } from '../ui/Field'
import { reorderInstructions, SortableRail } from '../editor/SortableRail'
import {
  asCondition,
  conditionsOf,
  conditionUsage,
  deleteCondition,
  duplicateCondition,
  isUsed,
  newCondition,
  rawConditions,
  renameCondition,
  usageLines,
  withConditions,
} from '../lib/condition-draft'
import { criteriaOf, describeCriteria } from '../lib/criteria'
import type { JsonObject } from '../lib/json'
import { moveItem } from '../lib/promo-draft'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Dialog } from '../ui/Dialog'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'
import { ConditionForm } from './conditions/ConditionForm'
import { UsedBy } from './conditions/UsedBy'
import { Simulator } from './simulator/Simulator'

/**
 * `/conditions`: a rail of the conditions in list order, which is the overrides' priority (for each
 * leaf, the first condition that matches wins), beside one condition's form, where it is used, and the
 * simulator. New, duplicate, delete (refused while it is used), and reorder by dragging or from the
 * keyboard.
 */
export function Conditions({ selectId }: { selectId?: string | undefined }) {
  return (
    <div className="flex flex-col gap-8">
      <ScreenTitle>Conditions</ScreenTitle>
      <p className="max-w-[720px] text-muted">
        Who a part of the config is for. The api judges each condition for each install, from what the app says about
        itself, before it sends the config. A promo, an override or an experiment names the conditions it is for.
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
  const items = rawConditions(draft)
  const conditions = items.map(asCondition)
  const published = base === null ? [] : conditionsOf(base.config).map(({ id }) => id)
  const [selected, setSelected] = useState(() =>
    Math.max(
      0,
      conditions.findIndex((each) => each !== null && each.id === selectId),
    ),
  )
  const [deleting, setDeleting] = useState(false)
  const index = Math.min(selected, items.length - 1)
  const condition = conditions[index] ?? null
  const ids = conditions.flatMap((each) => (each === null ? [] : [each.id]))
  const usage = condition === null ? null : conditionUsage(draft, condition.id)
  // Whether the selected entry is published or named, decided when it is selected (its place, the
  // list's length, the version), not from the id being typed, which may pass through a published one.
  const latched = useLatched(`${generation}:${index}:${items.length}:${base?.version ?? 'none'}`, () => ({
    published: condition !== null && published.includes(condition.id),
    used: usage !== null && isUsed(usage),
  }))

  const setList = (next: (items: unknown[]) => unknown[]) =>
    edit((document) => withConditions(document, next(rawConditions(document))))

  const add = () => {
    setList((list) => [...list, newCondition(ids)])
    setSelected(items.length)
  }

  if (items.length === 0) {
    return (
      <Card title="No conditions yet">
        <div className="flex max-w-[640px] flex-col items-start gap-4">
          <p>
            A condition is a group of installs: iOS from version 1.2, guests, French speakers, a slice of installs, the
            holidays, our own phones. A promo can be shown only to some conditions, a placement can be switched for
            them, and an experiment can be run on them.
          </p>
          <Button onClick={add}>New condition</Button>
        </div>
      </Card>
    )
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[300px_1fr]">
      {problems
        .filter((problem) => problem.path === 'conditions')
        .map((problem) => (
          <div key={problem.message} className="lg:col-span-2">
            <ErrorText>{problem.message}</ErrorText>
          </div>
        ))}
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
            const count = problemsAt(problems, `conditions.${at}`).length
            const criteria = each === null ? [] : describeCriteria(criteriaOf(each))
            return {
              key: each === null || ids.indexOf(each.id) !== ids.lastIndexOf(each.id) ? `#${at}` : `id:${each.id}`,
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
                  {count > 0 && <Tag tone="danger">{count === 1 ? '1 problem' : `${count} problems`}</Tag>}
                </>
              ),
            }
          })}
          selected={index}
          onSelect={setSelected}
          onMove={(from, to) => {
            setList((list) => moveItem(list, from, to))
            if (from === index) setSelected(to)
            else if (from < index && to >= index) setSelected(index - 1)
            else if (from > index && to <= index) setSelected(index + 1)
          }}
        />
        <Button variant="outline" onClick={add}>
          New condition
        </Button>
      </div>

      {condition === null ? (
        <UnreadableCondition
          problems={problemsAt(problems, `conditions.${index}`)}
          onDelete={() => setDeleting(true)}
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
                <Button
                  variant="outline"
                  small
                  onClick={() => {
                    setList((list) => [
                      ...list.slice(0, index + 1),
                      duplicateCondition(condition, ids),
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
              <ConditionForm
                key={`${index}:${items.length}:${base?.version ?? 'none'}`}
                condition={condition}
                index={index}
                published={latched.published}
                used={latched.used}
                otherIds={conditions.flatMap((each, at) => (each === null || at === index ? [] : [each.id]))}
                problems={problems}
                onChange={(next) => setList((list) => list.map((each, at) => (at === index ? next : each)))}
                onRename={(to) => edit((document) => renameCondition(document, index, to, latched.published))}
              />
            </div>
          </Card>
          <Card title="Used by">{usage !== null && <UsedBy usage={usage} />}</Card>
        </div>
      )}

      <DeleteDialog
        open={deleting}
        name={nameOf(condition, index)}
        refusal={usage !== null && isUsed(usage) ? usageLines(usage) : null}
        published={latched.published}
        onClose={() => setDeleting(false)}
        onDelete={() => {
          edit((document) => deleteCondition(document, index) ?? document)
          setSelected(Math.max(0, index - 1))
          setDeleting(false)
        }}
      />
    </div>
  )
}

/**
 * Asks before a delete, or refuses one while the condition is used, naming where: a name left
 * dangling fails the publish check, and each user of it is the operator's to change first.
 */
function DeleteDialog({
  open,
  name,
  refusal,
  published,
  onClose,
  onDelete,
}: {
  open: boolean
  name: string
  refusal: string[] | null
  published: boolean
  onClose: () => void
  onDelete: () => void
}) {
  if (refusal !== null) {
    return (
      <Dialog
        open={open}
        onClose={onClose}
        title={`${name} is still used`}
        description="A condition is deleted only once nothing names it. Take it off each of these first, then delete it."
        footer={<Button onClick={onClose}>Close</Button>}
      >
        <ul className="flex list-disc flex-col gap-1 pl-5">
          {refusal.map((line) => (
            <li key={line}>{line}</li>
          ))}
        </ul>
      </Dialog>
    )
  }
  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={`Delete ${name}?`}
      description={
        published
          ? 'It goes from the draft now, and from the api when the draft is published. Discard brings it back until then.'
          : 'It has not been published, so it goes for good. Discard brings back the whole draft as it was published.'
      }
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Keep it
          </Button>
          <Button variant="danger" onClick={onDelete}>
            Delete
          </Button>
        </>
      }
    />
  )
}

function UnreadableCondition({ problems, onDelete }: { problems: Problem[]; onDelete: () => void }) {
  const { showJson } = useEditorView()
  return (
    <Card>
      <div className="flex flex-col items-start gap-4">
        <h2 className="font-display text-xl leading-6">An entry the form cannot edit</h2>
        <p>A condition is an object with an id. This entry is not one, so only the JSON tab can change it.</p>
        {problems.map((problem) => (
          <ErrorText key={problem.path + problem.message}>{problem.message}</ErrorText>
        ))}
        <div className="flex gap-3">
          <Button variant="outline" onClick={showJson}>
            Edit it in the JSON tab
          </Button>
          <Button variant="danger" small onClick={onDelete}>
            Delete
          </Button>
        </div>
      </div>
    </Card>
  )
}
