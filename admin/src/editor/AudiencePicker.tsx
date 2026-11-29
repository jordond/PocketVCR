import { Link } from '@tanstack/react-router'
import { FieldSet } from '../ui/Field'
import { Check, Choice } from '../ui/inputs'

export type ConditionChoice = { id: string; label: string }

/**
 * Picks an audience: everyone, or the installs that match any of the picked conditions. Used for a
 * promo's "Shown to" and an experiment's audience. `picked` is undefined for everyone. An empty
 * list, while the operator is still picking, also means everyone, and the picker says so. A picked
 * id that is not a condition of the draft stays ticked and is named, so the operator can fix the
 * publish check's problem here.
 */
export function AudiencePicker({
  legend,
  name,
  everyone,
  some,
  picked,
  conditions,
  error,
  onChange,
}: {
  legend: string
  name: string
  everyone: string
  some: string
  picked: string[] | undefined
  conditions: ConditionChoice[]
  error: string | undefined
  onChange: (picked: string[] | undefined) => void
}) {
  const known = new Set(conditions.map(({ id }) => id))
  const unknown = (picked ?? []).filter((id) => !known.has(id))
  const toggle = (id: string, on: boolean) => {
    const now = picked ?? []
    const order = [...conditions.map((each) => each.id), ...unknown]
    onChange(on ? order.filter((each) => each === id || now.includes(each)) : now.filter((each) => each !== id))
  }
  return (
    <FieldSet legend={legend} error={error}>
      <Choice
        name={name}
        label="Everyone"
        description={everyone}
        checked={picked === undefined}
        onChange={() => onChange(undefined)}
      />
      <Choice
        name={name}
        label="Some conditions"
        description={some}
        checked={picked !== undefined}
        onChange={() => onChange(picked ?? [])}
      />
      {picked !== undefined && (
        <div className="ml-8 flex flex-col gap-2 border-l-3 border-ink pl-4">
          {conditions.length === 0 ? (
            <p className="text-sm">
              There are no conditions yet.{' '}
              <Link to="/conditions" className="underline">
                Make one on Conditions
              </Link>
              , then pick it here.
            </p>
          ) : (
            <p className="text-sm text-muted">Any one that matches is enough.</p>
          )}
          {conditions.map((condition) => (
            <Check
              key={condition.id}
              label={condition.label === '' ? condition.id : condition.label}
              description={condition.id}
              checked={picked.includes(condition.id)}
              onChange={(event) => toggle(condition.id, event.target.checked)}
            />
          ))}
          {unknown.map((id) => (
            <Check
              key={`unknown-${id}`}
              label={id}
              description="Not a condition of this draft: untick it, or make it on Conditions."
              checked
              onChange={() => toggle(id, false)}
            />
          ))}
          {picked.length === 0 && conditions.length > 0 && (
            <p className="text-sm font-bold">None picked yet: with none, it is for everyone.</p>
          )}
          {conditions.length > 0 && (
            <p className="text-sm">
              <Link to="/conditions" className="underline">
                Edit the conditions
              </Link>
            </p>
          )}
        </div>
      )}
    </FieldSet>
  )
}
