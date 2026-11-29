import { useState } from 'react'
import { fromLocalInput, toLocalInput, YearRange } from '../lib/datetime'
import { Field } from '../ui/Field'
import { TextInput } from '../ui/inputs'

/**
 * A date and time in the operator's zone, stored in UTC with whole seconds (`lib/datetime.ts`). A date
 * whose year is not yet from 2000 to 2100, as one typed field by field passes through, stays in the
 * field and is not written until it is one. The promo form's From and To, and a condition's.
 */
export function DateField({
  label,
  hint,
  value,
  zone,
  error,
  onChange,
}: {
  label: string
  hint: string
  value: unknown
  zone: string
  error: string | undefined
  onChange: (value: string | undefined) => void
}) {
  const instant = typeof value === 'string' ? value : undefined
  // What was typed, and the stored value it was typed over. A date still being typed (its year not yet
  // in range) is kept here and not written to the draft. A change from elsewhere shows the stored one.
  const [typed, setTyped] = useState<{ text: string; over: string | undefined } | null>(null)
  const shown = typed !== null && typed.over === instant ? typed.text : toLocalInput(instant, zone)
  const pending =
    typed !== null && typed.over === instant && typed.text !== '' && fromLocalInput(typed.text, zone) === undefined
  return (
    <Field label={label} hint={hint} error={error}>
      {(ids) => (
        <>
          <TextInput
            ids={ids}
            type="datetime-local"
            value={shown}
            onChange={(event) => {
              const text = event.target.value
              const next = text === '' ? undefined : fromLocalInput(text, zone)
              if (text !== '' && next === undefined) {
                setTyped({ text, over: instant })
                return
              }
              setTyped({ text, over: next })
              onChange(next)
            }}
          />
          <span className="text-sm text-muted">
            {pending
              ? `Not a date yet: a year from ${YearRange.from} to ${YearRange.to}. Nothing is written until it is one.`
              : instant === undefined
                ? 'Not set'
                : `Stored as ${instant}`}
          </span>
        </>
      )}
    </Field>
  )
}
