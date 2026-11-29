import { Placements as PlacementKeys, type Placement } from '@pocketvcr/shared'
import { useId } from 'react'
import { EditorScreen } from '../editor/EditorScreen'
import { useDraft } from '../editor/DraftProvider'
import { errorAt, problemsAt } from '../editor/ProblemList'
import { PlacementMetadata } from '../lib/config-metadata'
import { Leaves, overridesAt, placementAnchor } from '../lib/override-draft'
import { placementEntry, withPlacement } from '../lib/placement-draft'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { ErrorText, Field } from '../ui/Field'
import { Select, Switch } from '../ui/inputs'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'
import { LeafOverrides } from './placements/LeafOverrides'

/**
 * `/placements`: edits each placement's switch and style, from the metadata registry
 * (`lib/config-metadata.ts`). A placement with no entry keeps the app's default. "Use the app's
 * default" removes the entry. Each placement lists its overrides below: a value of the switch or
 * the style for some conditions, in the conditions' order.
 */
export function Placements() {
  return (
    <div className="flex max-w-[960px] flex-col gap-8">
      <ScreenTitle>Placements</ScreenTitle>
      <p className="max-w-[640px] text-muted">
        Placements are the spots where the app shows the store. A placement that is off shows nothing, with or without a
        promo. A placement left to the app behaves as the app does without a config.
      </p>
      <EditorScreen formLabel="Placements">
        <div className="flex flex-col gap-6">
          <OverridesElsewhere />
          {PlacementKeys.map((key) => (
            <PlacementRow key={key} placement={key} />
          ))}
        </div>
      </EditorScreen>
    </div>
  )
}

/**
 * Lists the override problems that no placement's row shows: an override of a path that is not a
 * leaf this release knows, or a leaf's entry that is not an object of values. Shows them with their
 * paths, to fix in the JSON tab.
 */
function OverridesElsewhere() {
  const { draft, problems } = useDraft()
  const shown = new Set(
    Leaves.flatMap((leaf) =>
      overridesAt(draft, leaf.path).map(({ conditionId }) => `overrides.${leaf.path}.${conditionId}`),
    ),
  )
  const rest = problemsAt(problems, 'overrides').filter((problem) => !shown.has(problem.path))
  if (rest.length === 0) return null
  return (
    <Card title="Overrides no placement here shows">
      <div className="flex flex-col gap-2">
        {rest.map((problem) => (
          <ErrorText key={problem.path + problem.message}>
            {problem.path}: {problem.message}. Fix it in the JSON tab.
          </ErrorText>
        ))}
      </div>
    </Card>
  )
}

function PlacementRow({ placement }: { placement: Placement }) {
  const { draft, base, edit, problems } = useDraft()
  const meta = PlacementMetadata[placement]
  const descriptionId = useId()
  const entry = placementEntry(draft, placement)
  const published = base === null ? undefined : placementEntry(base.config, placement)
  const path = `store.placements.${placement}`
  const set = (next: Record<string, unknown> | undefined) =>
    edit((document) => withPlacement(document, placement, next))
  const enabled = entry?.enabled !== false
  const style = typeof entry?.style === 'string' ? entry.style : ''
  const others = problemsAt(problems, path).filter((problem) => problem.path !== `${path}.style`)

  return (
    <div id={placementAnchor(placement)} className="scroll-mt-6">
      <Card>
        <div className="flex flex-col gap-4">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="flex max-w-[560px] flex-col gap-1">
              <h2 className="font-display text-base leading-[18px]">{meta.title}</h2>
              <code className="text-sm text-muted">{placement}</code>
              <p id={descriptionId} className="mt-1">
                {meta.description}
              </p>
            </div>
            {entry === undefined ? <Tag tone="white">App's default</Tag> : <Tag>Set here</Tag>}
          </div>
          <div className="flex flex-wrap items-center gap-6">
            <Switch
              label={`${meta.title}: shown`}
              describedBy={descriptionId}
              checked={enabled}
              onChange={(on) => set({ ...entry, enabled: on })}
            />
            {meta.styles.length > 0 && (
              <div className="min-w-[280px]">
                <Field label="Style" error={errorAt(problems, `${path}.style`)}>
                  {(ids) => (
                    <Select
                      ids={ids}
                      value={style}
                      onChange={(event) => {
                        const { style: _old, ...rest } = entry ?? { enabled: true }
                        set(event.target.value === '' ? rest : { ...rest, style: event.target.value })
                      }}
                    >
                      <option value="">The app's default</option>
                      {meta.styles.map((option) => (
                        <option key={option.value} value={option.value}>
                          {option.label}
                        </option>
                      ))}
                      {style !== '' && !meta.styles.some((option) => option.value === style) && (
                        <option value={style}>{style} (not a style this release builds)</option>
                      )}
                    </Select>
                  )}
                </Field>
              </div>
            )}
          </div>
          {entry === undefined ? (
            <p className="text-sm text-muted">Without an entry the app does its own: {meta.appDefault}</p>
          ) : (
            <div className="flex flex-wrap items-center gap-3">
              <Button variant="outline" small onClick={() => set(undefined)}>
                Use the app's default
              </Button>
              <span className="text-sm text-muted">The app's default: {meta.appDefault}</span>
            </div>
          )}
          {published !== undefined && entry === undefined && (
            <p className="text-sm">The published entry is removed by this draft.</p>
          )}
          {others.map((problem) => (
            <ErrorText key={problem.path + problem.message}>{problem.message}</ErrorText>
          ))}
          {Leaves.filter((leaf) => leaf.placement === placement).map((leaf) => (
            <div key={leaf.path} className="border-t-2 border-ink pt-4">
              <LeafOverrides leaf={leaf} title={leaf.field === 'enabled' ? 'Shown' : 'Style'} />
            </div>
          ))}
        </div>
      </Card>
    </div>
  )
}
