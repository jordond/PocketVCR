import { useState } from 'react'
import { isObject, sameJson } from '../lib/json'
import { Button } from '../ui/Button'
import { Field } from '../ui/Field'
import { TextArea } from '../ui/inputs'
import { Notice } from '../ui/Notice'
import { useDraft } from './DraftProvider'

const show = (value: unknown): string => JSON.stringify(value, null, 2)

/**
 * The whole draft as JSON, editable: the way to anything the forms do not reach. The text is applied
 * to the draft only when it reads as a JSON object, and is then checked as every edit is. Text not yet
 * applied is held above the tabs, so it survives a switch of tab or screen; when the draft changes
 * underneath it (a form, Discard, a publish), it is kept and a warning says that applying it would
 * replace those changes.
 */
export function JsonDraft() {
  const { draft, replace, jsonEdit, setJsonEdit } = useDraft()
  const [error, setError] = useState<string | null>(null)
  const text = jsonEdit?.text ?? show(draft)
  const stale = jsonEdit !== null && !sameJson(jsonEdit.from, draft)

  const apply = () => {
    let parsed: unknown
    try {
      parsed = JSON.parse(text)
    } catch (cause) {
      setError(`This is not JSON: ${cause instanceof Error ? cause.message : String(cause)}`)
      return
    }
    if (!isObject(parsed)) {
      setError('The document is a JSON object, between { and }.')
      return
    }
    setError(null)
    replace(parsed)
    setJsonEdit(null)
  }
  const startAgain = () => {
    setError(null)
    setJsonEdit(null)
  }

  return (
    <div className="flex flex-col gap-3">
      {stale && (
        <Notice
          tone="warning"
          title="The draft changed under these edits"
          action={
            <Button variant="outline" small onClick={startAgain}>
              Start again from the draft
            </Button>
          }
        >
          <p>
            Since you began editing this text the draft was changed elsewhere. Applying the text replaces the whole
            draft with it, and those changes with it.
          </p>
        </Notice>
      )}
      <Field
        label="The draft, as JSON"
        hint="The whole stored document. Apply puts it in the draft, where it is checked as any edit is; nothing is published until you review it."
        error={error}
      >
        {(ids) => (
          <TextArea
            ids={ids}
            value={text}
            spellCheck={false}
            rows={24}
            onChange={(event) => setJsonEdit({ text: event.target.value, from: jsonEdit?.from ?? draft })}
          />
        )}
      </Field>
      <div className="flex flex-wrap gap-3">
        <Button onClick={apply} disabled={jsonEdit === null}>
          Apply to the draft
        </Button>
        <Button variant="outline" disabled={jsonEdit === null} onClick={startAgain}>
          Undo these edits
        </Button>
      </div>
    </div>
  )
}
