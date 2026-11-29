import { type ReactNode, useState } from 'react'
import { sameJson } from '../lib/json'
import { Field } from '../ui/Field'
import { TextArea } from '../ui/inputs'

/**
 * Splits `text` into entries, one per line or at commas. Trims them and drops blank ones.
 */
export const listOfText = (text: string): string[] =>
  text
    .split(/[\n,]/)
    .map((each) => each.trim())
    .filter((each) => each !== '')

/**
 * Edits a list of short texts typed one per line (or split at commas). The typed text stays
 * as typed while it parses to the list in the draft, so a new line just begun is not removed.
 * A change from elsewhere shows the draft's list. An empty list is written as undefined,
 * meaning no criterion.
 */
export function ListField({
  label,
  hint,
  error,
  value,
  onChange,
  rows = 3,
}: {
  label: ReactNode
  hint?: ReactNode
  error?: string | undefined
  value: string[]
  onChange: (value: string[] | undefined) => void
  rows?: number
}) {
  const [typed, setTyped] = useState<string | null>(null)
  const shown = typed !== null && sameJson(listOfText(typed), value) ? typed : value.join('\n')
  return (
    <Field label={label} hint={hint} error={error}>
      {(ids) => (
        <TextArea
          ids={ids}
          rows={rows}
          spellCheck={false}
          value={shown}
          onChange={(event) => {
            setTyped(event.target.value)
            const list = listOfText(event.target.value)
            onChange(list.length === 0 ? undefined : list)
          }}
        />
      )}
    </Field>
  )
}
