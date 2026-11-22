import { type ReactNode, useState } from 'react'
import type { Change, Problem } from '../lib/draft'
import { Button } from '../ui/Button'
import { Dialog } from '../ui/Dialog'
import { ErrorText, Field } from '../ui/Field'
import { TextInput } from '../ui/inputs'
import { DiffTable } from './DiffTable'
import { ProblemList } from './ProblemList'

/** The longest note a version keeps (`AdminPublishBody`). */
const NoteMax = 500

/**
 * The one gate of every write: the diff, a note kept with the version, and the action. Publish uses
 * it for the draft, and the history for a rollback, with its own title and action.
 */
export function ReviewDialog({
  open,
  onClose,
  title,
  description,
  changes,
  problems = [],
  error,
  pending,
  action,
  pendingAction,
  onConfirm,
  children,
}: {
  open: boolean
  onClose: () => void
  title: string
  description: ReactNode
  changes: Change[]
  problems?: Problem[]
  error: string | null
  pending: boolean
  action: string
  pendingAction: string
  onConfirm: (note: string) => void
  children?: ReactNode
}) {
  const [note, setNote] = useState('')
  const close = () => {
    if (pending) return
    setNote('')
    onClose()
  }
  return (
    <Dialog
      open={open}
      onClose={close}
      wide
      title={title}
      description={description}
      footer={
        <>
          <Button variant="outline" onClick={close} disabled={pending}>
            Cancel
          </Button>
          <Button onClick={() => onConfirm(note)} disabled={pending || problems.length > 0}>
            {pending ? pendingAction : action}
          </Button>
        </>
      }
    >
      <DiffTable changes={changes} caption="What changes" />
      {children}
      <ProblemList problems={problems} />
      <Field label="Note" hint="Why, in a line. Kept with the version in the history.">
        {(ids) => (
          <TextInput ids={ids} value={note} maxLength={NoteMax} onChange={(event) => setNote(event.target.value)} />
        )}
      </Field>
      {pending && (
        <p role="status" className="text-muted">
          {pendingAction}
        </p>
      )}
      {error !== null && problems.length === 0 && (
        <div role="alert">
          <ErrorText>{error}</ErrorText>
        </div>
      )}
    </Dialog>
  )
}
