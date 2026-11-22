import { createContext, type ReactNode, useContext, useState } from 'react'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Pending } from '../ui/Notice'
import { Tabs } from '../ui/Tabs'
import { useDraft } from './DraftProvider'
import { JsonDraft } from './JsonDraft'

type View = 'form' | 'json'

/** The way from a form to the JSON tab, for what the form cannot edit. */
const EditorViewContext = createContext<{ showJson: () => void }>({ showJson: () => {} })

export const useEditorView = () => useContext(EditorViewContext)

/**
 * An editing screen: its forms, or the draft as JSON, once the stored document is read. While it is
 * read, or when the read failed, it says so, with a way to try again.
 */
export function EditorScreen({ formLabel, children }: { formLabel: string; children: ReactNode }) {
  const { loading, loadError, reload, base, jsonEdit } = useDraft()
  const [view, setView] = useState<View>('form')
  if (loading || (base === null && loadError === null)) return <Pending>Reading the stored config…</Pending>
  if (base === null) {
    return (
      <Card title="The config could not be read">
        <div role="alert" className="flex flex-col items-start gap-4">
          <p className="text-danger">{loadError?.message}</p>
          <Button onClick={reload}>Try again</Button>
        </div>
      </Card>
    )
  }
  return (
    <EditorViewContext.Provider value={{ showJson: () => setView('json') }}>
      <Tabs
        label="How to edit"
        value={view}
        onChange={setView}
        tabs={[
          { value: 'form', label: formLabel },
          { value: 'json', label: jsonEdit === null ? 'JSON' : 'JSON, not applied' },
        ]}
      >
        {view === 'form' ? children : <JsonDraft />}
      </Tabs>
    </EditorViewContext.Provider>
  )
}
