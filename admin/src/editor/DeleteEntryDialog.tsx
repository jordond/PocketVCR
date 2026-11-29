import { Button } from '../ui/Button'
import { Dialog } from '../ui/Dialog'

/**
 * Asks before deleting the entry `name` from the draft. An entry never published is gone for good.
 * For a published entry, `publishedNote` says what the delete does once the draft is published.
 */
export function DeleteEntryDialog({
  open,
  name,
  published,
  publishedNote,
  onClose,
  onDelete,
}: {
  open: boolean
  name: string
  published: boolean
  publishedNote: string
  onClose: () => void
  onDelete: () => void
}) {
  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={`Delete ${name}?`}
      description={
        published
          ? publishedNote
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
