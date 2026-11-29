import type { Problem } from '../lib/draft'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { ErrorText } from '../ui/Field'
import { useEditorView } from './EditorScreen'

/**
 * Shows a list entry the form cannot read, as the JSON tab left it. The entry keeps its place and
 * is shown as it is, with its problems and a link to the JSON tab to fix it. `rule` says what an
 * entry of the list must be, for example "A promo is an object with an id."
 */
export function UnreadableEntry({
  rule,
  entry,
  problems,
  onDelete,
}: {
  rule: string
  entry: unknown
  problems: Problem[]
  onDelete: () => void
}) {
  const { showJson } = useEditorView()
  return (
    <Card>
      <div className="flex flex-col items-start gap-4">
        <h2 className="font-display text-xl leading-6">An entry the form cannot edit</h2>
        <p>{rule} This entry is not one, so only the JSON tab can change it.</p>
        {problems.map((problem) => (
          <ErrorText key={problem.path + problem.message}>{problem.message}</ErrorText>
        ))}
        <pre
          tabIndex={0}
          aria-label="The entry, as JSON"
          className="w-full overflow-auto rounded-xs border-2 border-ink bg-paper p-4 text-sm leading-5"
        >
          {JSON.stringify(entry, null, 2)}
        </pre>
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
