import { type ReactNode, useState } from 'react'
import { sameJson } from '../lib/json'
import { Field } from '../ui/Field'
import { TextArea } from '../ui/inputs'

/**
 * The entries of `text`: one a line, or split at commas, trimmed, the blank ones dropped.
 */
export const listOfText = (text: string): string[] =>
  text
    .split(/[\n,]/)
    .map((each) => each.trim())
    .filter((each) => each !== '')

/**
 * A list of short texts typed one a line (or split at commas). What is typed stays as typed while it
 * reads as the list in the draft, so a new line being begun is not taken away. A change from elsewhere
 * shows the draft's list. An empty list is written as undefined: no criterion.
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
