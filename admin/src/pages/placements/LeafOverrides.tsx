import { Link } from '@tanstack/react-router'
import { useState } from 'react'
import { useDraft } from '../../editor/DraftProvider'
import { problemsAt } from '../../editor/ProblemList'
import { conditionChoices } from '../../lib/condition-draft'
import { firstValue, type Leaf, overridesAt, withOverride } from '../../lib/override-draft'
import { Button } from '../../ui/Button'
import { ErrorText, Field } from '../../ui/Field'
import { Select } from '../../ui/inputs'
import { LeafValue } from '../experiments/ArmChanges'

/**
 * Edits the condition overrides of one leaf. Lists, for each condition that names the leaf, the
 * value used while that condition matches, in the conditions' order, which is the order they
 * are tried in (the first that matches wins). Adds an override for a condition that has none
 * yet, and removes one.
 */
export function LeafOverrides({ leaf, title }: { leaf: Leaf; title: string }) {
  const { draft, edit, problems } = useDraft()
  const conditions = conditionChoices(draft)
  const overrides = overridesAt(draft, leaf.path)
  const named = new Set(overrides.map(({ conditionId }) => conditionId))
  const free = conditions.filter(({ id }) => !named.has(id))
  const [adding, setAdding] = useState('')
  const pick = free.some(({ id }) => id === adding) ? adding : (free[0]?.id ?? '')
  const labelOf = (id: string) => conditions.find((each) => each.id === id)?.label || id
  const set = (conditionId: string, value: unknown) =>
    edit((document) => withOverride(document, leaf.path, conditionId, value))

  return (
    <div className="flex flex-col gap-3">
      <h3 className="text-sm font-bold">{title} for some conditions</h3>
      {overrides.length === 0 ? (
        <p className="text-sm text-muted">None: every install gets the value above.</p>
      ) : (
        <>
          <p className="text-sm text-muted">Tried in the conditions' order, and the first that matches wins.</p>
          <ol className="flex flex-col gap-2">
            {overrides.map(({ conditionId, value }) => {
              const known = conditions.some(({ id }) => id === conditionId)
              const errors = problemsAt(problems, `overrides.${leaf.path}.${conditionId}`)
              return (
                <li key={conditionId} className="flex flex-wrap items-end gap-3 rounded-xs border-2 border-ink p-3">
                  <p className="min-w-[200px] flex-1 self-center">
                    <Link to="/conditions" search={{ id: conditionId }} className="font-bold underline">
                      {labelOf(conditionId)}
                    </Link>{' '}
                    <code className="text-sm text-muted">{conditionId}</code>
                    {!known && <span className="block text-sm">Not a condition of this draft.</span>}
                  </p>
                  <div className="min-w-[200px]">
                    <LeafValue
                      leaf={leaf}
                      value={value}
                      label={`${title} for ${labelOf(conditionId)}`}
                      error={errors[0]?.message}
                      onChange={(next) => set(conditionId, next)}
                    />
                  </div>
                  <Button variant="outline" small onClick={() => set(conditionId, undefined)}>
                    Remove
                  </Button>
                  {errors.slice(1).map((problem) => (
                    <div key={problem.message} className="w-full">
                      <ErrorText>{problem.message}</ErrorText>
                    </div>
                  ))}
                </li>
              )
            })}
          </ol>
        </>
      )}
      {conditions.length === 0 ? (
        <p className="text-sm">
          To set it for some installs,{' '}
          <Link to="/conditions" className="underline">
            make a condition
          </Link>{' '}
          first.
        </p>
      ) : (
        free.length > 0 && (
          <div className="flex flex-wrap items-end gap-3">
            <div className="min-w-[220px]">
              <Field label={`Condition for ${title.toLowerCase()}`}>
                {(ids) => (
                  <Select ids={ids} value={pick} onChange={(event) => setAdding(event.target.value)}>
                    {free.map(({ id, label }) => (
                      <option key={id} value={id}>
                        {label || id}
                      </option>
                    ))}
                  </Select>
                )}
              </Field>
            </div>
            <Button variant="outline" small disabled={pick === ''} onClick={() => set(pick, firstValue(leaf))}>
              Add an override
            </Button>
          </div>
        )
      )}
    </div>
  )
}
