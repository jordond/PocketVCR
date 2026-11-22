import { useState } from 'react'
import { conditionIdProblem, type DraftCondition } from '../../lib/condition-draft'
import { criteriaOf, describeCriteria } from '../../lib/criteria'
import type { Problem } from '../../lib/draft'
import { conditionSlots, placeProblems } from '../../lib/form-problems'
import { Button } from '../../ui/Button'
import { Dialog } from '../../ui/Dialog'
import { ErrorText, Field } from '../../ui/Field'
import { TextArea, TextInput } from '../../ui/inputs'
import { CriteriaFields } from './CriteriaFields'

const textOf = (value: unknown): string => (typeof value === 'string' ? value : '')

/**
 * One condition's fields: its id, label and description, a summary of its criteria in words, and the
 * criteria. The id is typed freely only while the condition is unpublished and nothing names it;
 * otherwise "Give it a new id" asks first and rewrites every reference in the draft (docs/admin.md,
 * "A condition's form").
 */
export function ConditionForm({
  condition,
  index,
  published,
  used,
  otherIds,
  problems,
  onChange,
  onRename,
}: {
  condition: DraftCondition
  index: number
  /** Whether a condition with this id is in the published document. */
  published: boolean
  /** Whether anything in the draft names it. */
  used: boolean
  otherIds: string[]
  problems: Problem[]
  onChange: (condition: DraftCondition) => void
  /** Gives it the id [to] and rewrites the references to it. */
  onRename: (to: string) => void
}) {
  const path = `conditions.${index}`
  const criteria = criteriaOf(condition)
  const summary = describeCriteria(criteria)
  // Each problem at the field that shows it; what no field shows is listed with its path below.
  const placed = placeProblems(problems, path, conditionSlots(index, condition))
  const criteriaOwn = placed.at(`${path}.criteria`)
  const others = placed.rest

  return (
    <div className="flex flex-col gap-6">
      <IdField
        condition={condition}
        fixed={published || used}
        published={published}
        otherIds={otherIds}
        error={placed.at(`${path}.id`)}
        onChange={onChange}
        onRename={onRename}
      />
      <Field label="Label" hint="What the dashboard calls it. Not sent to the app." error={placed.at(`${path}.label`)}>
        {(ids) => (
          <TextInput
            ids={ids}
            value={textOf(condition.label)}
            maxLength={80}
            onChange={(event) => onChange({ ...condition, label: event.target.value })}
          />
        )}
      </Field>
      <Field
        label="Description"
        hint="Why it exists, for whoever reads it later. Optional."
        error={placed.at(`${path}.description`)}
      >
        {(ids) => (
          <TextArea
            ids={ids}
            rows={2}
            value={textOf(condition.description)}
            maxLength={280}
            onChange={(event) =>
              onChange({ ...condition, description: event.target.value === '' ? undefined : event.target.value })
            }
          />
        )}
      </Field>

      <section aria-labelledby={`${path}-matches`} className="rounded-xs border-3 border-ink bg-paper p-4">
        <h3 id={`${path}-matches`} className="font-display text-base leading-[18px]">
          Who it matches
        </h3>
        {summary.length === 0 ? (
          <p className="mt-2">No criteria: it matches everyone.</p>
        ) : (
          <>
            <p className="mt-2 text-sm text-muted">
              An install matches when all of these hold. One whose fact the install does not send fails, so it never
              widens to everyone.
            </p>
            <ul className="mt-2 flex list-disc flex-col gap-1 pl-5">
              {summary.map((line) => (
                <li key={line}>{line}</li>
              ))}
            </ul>
          </>
        )}
      </section>

      {criteriaOwn !== undefined && <ErrorText>{criteriaOwn}</ErrorText>}
      <CriteriaFields
        criteria={criteria}
        path={`${path}.criteria`}
        conditionId={condition.id}
        errorOf={placed.at}
        onChange={(next) => onChange({ ...condition, criteria: next })}
      />
      {others.map((problem) => (
        <ErrorText key={problem.path + problem.message}>
          {problem.path === path ? 'This condition' : problem.path.slice(path.length + 1)}: {problem.message}. Fix it in
          the JSON tab.
        </ErrorText>
      ))}
    </div>
  )
}

function IdField({
  condition,
  fixed,
  published,
  otherIds,
  error,
  onChange,
  onRename,
}: {
  condition: DraftCondition
  fixed: boolean
  published: boolean
  otherIds: string[]
  error: string | undefined
  onChange: (condition: DraftCondition) => void
  onRename: (to: string) => void
}) {
  const [renaming, setRenaming] = useState(false)
  const [next, setNext] = useState('')
  const nextProblem = conditionIdProblem(next, [...otherIds, condition.id])

  if (!fixed) {
    return (
      <Field
        label="Id"
        hint="Lower-case words joined by hyphens, as ios-1-2. What promos, overrides and experiments name it by."
        error={error}
      >
        {(ids) => (
          <TextInput
            ids={ids}
            value={condition.id}
            spellCheck={false}
            onChange={(event) => onChange({ ...condition, id: event.target.value })}
          />
        )}
      </Field>
    )
  }
  return (
    <>
      <Field
        label="Id"
        hint={
          published
            ? 'Published, so fixed here: promos, overrides and experiments name it by it.'
            : 'Named by a promo, an override or an experiment, so fixed here.'
        }
        error={error}
      >
        {(ids) => (
          <div className="flex flex-wrap items-center gap-3">
            <TextInput ids={ids} value={condition.id} readOnly className="max-w-[320px]" />
            <Button
              variant="outline"
              small
              onClick={() => {
                setNext(condition.id)
                setRenaming(true)
              }}
            >
              Give it a new id
            </Button>
          </div>
        )}
      </Field>
      <Dialog
        open={renaming}
        onClose={() => setRenaming(false)}
        title="Give the condition a new id"
        description={
          published
            ? 'Every promo, override and experiment in the draft that names it is changed to the new id, and they publish together. A slice of installs that was bucketed by the old id keeps it as its seed, so no install moves.'
            : 'Every promo, override and experiment in the draft that names it is changed to the new id.'
        }
        footer={
          <>
            <Button variant="outline" onClick={() => setRenaming(false)}>
              Keep {condition.id}
            </Button>
            <Button
              disabled={nextProblem !== null}
              onClick={() => {
                onRename(next)
                setRenaming(false)
              }}
            >
              Use the new id
            </Button>
          </>
        }
      >
        <Field
          label="New id"
          hint="Lower-case words joined by hyphens."
          error={next === condition.id ? undefined : nextProblem}
        >
          {(ids) => (
            <TextInput ids={ids} value={next} spellCheck={false} onChange={(event) => setNext(event.target.value)} />
          )}
        </Field>
      </Dialog>
    </>
  )
}
