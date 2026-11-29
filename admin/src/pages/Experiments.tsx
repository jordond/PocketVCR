import { useMemo } from 'react'
import { DeleteEntryDialog } from '../editor/DeleteEntryDialog'
import { useDraft } from '../editor/DraftProvider'
import { EditorScreen } from '../editor/EditorScreen'
import { ListProblems } from '../editor/ListProblems'
import { problemsAt } from '../editor/ProblemList'
import { reorderInstructions, SortableRail } from '../editor/SortableRail'
import { UnreadableEntry } from '../editor/UnreadableEntry'
import { useLatched } from '../editor/useLatched'
import { useListEditor } from '../editor/useListEditor'
import { conditionChoices } from '../lib/condition-draft'
import { draftWarnings } from '../lib/draft'
import {
  duplicateExperiment,
  experimentList,
  experimentsOf,
  newExperiment,
  rawArms,
  takenKeys,
  warningsFor,
} from '../lib/experiment-draft'
import { promosOf } from '../lib/promo-draft'
import { count } from '../lib/format'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'
import { ExperimentForm } from './experiments/ExperimentForm'
import { ResultsPanel } from './experiments/ResultsPanel'
import { Simulator } from './simulator/Simulator'

/**
 * `/experiments`: shows a rail of the experiments in list order beside one experiment's form:
 * key, running, audience, arms. For an install in two experiments that change the same thing, the
 * later one wins. Supports new, duplicate, delete, and reorder by dragging or from the keyboard.
 * The simulator is below.
 */
export function Experiments({ selectKey }: { selectKey?: string | undefined }) {
  return (
    <div className="flex flex-col gap-8">
      <ScreenTitle>Experiments</ScreenTitle>
      <p className="max-w-[720px] text-muted">
        A test of two or more versions of the store display. The api puts each install in one arm by its install id,
        always the same one, and the app reports the arm to RevenueCat as exp_&lt;key&gt;, so purchases split by arm
        there.
      </p>
      <EditorScreen formLabel="Experiments">
        <div className="flex flex-col gap-8">
          <ExperimentEditor selectKey={selectKey} />
          <Simulator />
        </div>
      </EditorScreen>
    </div>
  )
}

function ExperimentEditor({ selectKey }: { selectKey: string | undefined }) {
  const { draft, base, stored, generation, problems } = useDraft()
  const list = useListEditor(experimentList, selectKey)
  const { items, entries: experiments, ids: keys, index, entry: experiment } = list
  const publishedKeys = base === null ? [] : experimentsOf(base.config).map(({ key }) => key)
  const warnings = useMemo(() => draftWarnings(draft), [draft])
  // Whether the selected entry is published, decided when it is selected, not from the key being typed.
  const published = useLatched(`${generation}:${index}:${items.length}:${base?.version ?? 'none'}`, () => {
    const entry = experiments[index]
    return entry !== null && entry !== undefined && publishedKeys.includes(entry.key)
  })
  const everKeys = stored?.experimentKeys.keys ?? []
  // Key whose results show: one ever published. Decided when the entry is selected, so a key that
  // passes through a published one while being typed asks RevenueCat for nothing.
  const resultsKey = useLatched(
    `${generation}:${index}:${items.length}:${base?.version ?? 'none'}:${everKeys.length}`,
    () => {
      const entry = experiments[index]
      return entry !== null && entry !== undefined && everKeys.includes(entry.key) ? entry.key : null
    },
  )
  const add = () => list.add(newExperiment(takenKeys(keys, everKeys)))

  if (items.length === 0) {
    return (
      <Card title="No experiments yet">
        <div className="flex max-w-[640px] flex-col items-start gap-4">
          <p>
            An experiment splits installs into arms by their install id and changes the store display for some of them:
            a placement switched or styled, a promo's tag, audience, placements, dates or put-away rules. An arm that
            changes nothing is the control.
          </p>
          <Button onClick={add}>New experiment</Button>
        </div>
      </Card>
    )
  }

  const name = (at: number) => {
    const each = experiments[at]
    return each === null || each === undefined
      ? `entry ${at + 1}`
      : each.key === ''
        ? 'the experiment with no key'
        : each.key
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[300px_1fr]">
      <ListProblems problems={problems} path="experiments" />
      <div className="flex flex-col gap-3">
        <p className="text-sm">
          <strong>Later wins.</strong> For an install in two experiments that change the same thing, the one lower in
          this list wins. Drag an experiment to change the order.
        </p>
        <p className="text-sm text-muted">{reorderInstructions('experiment')}</p>
        <SortableRail
          label="Experiments, in the order they apply"
          noun="experiment"
          items={experiments.map((each, at) => {
            const problemCount = problemsAt(problems, `experiments.${at}`).length
            const warned = each === null ? 0 : warningsFor(warnings, at, each.key).length
            return {
              id: each?.key ?? null,
              name: name(at),
              title: each === null ? 'Not an experiment' : each.key === '' ? 'No key yet' : each.key,
              detail: each === null ? 'An entry the form cannot edit' : `${rawArms(each).length} arms`,
              tags: (
                <>
                  {each !== null && (
                    <Tag tone={each.enabled === false ? 'white' : 'teal'}>
                      {each.enabled === false ? 'Off' : 'Running'}
                    </Tag>
                  )}
                  {problemCount > 0 && <Tag tone="danger">{count(problemCount, 'problem')}</Tag>}
                  {warned > 0 && <Tag>{count(warned, 'warning')}</Tag>}
                </>
              ),
            }
          })}
          selected={index}
          onSelect={list.select}
          onMove={list.move}
        />
        <Button variant="outline" onClick={add}>
          New experiment
        </Button>
      </div>

      {experiment === null ? (
        <UnreadableEntry
          rule="An experiment is an object with a key."
          entry={items[index]}
          problems={problemsAt(problems, `experiments.${index}`)}
          onDelete={list.askDelete}
        />
      ) : (
        <div className="flex flex-col gap-6">
          <Card>
            <div className="flex flex-col gap-6">
              <div className="flex flex-wrap items-center gap-3">
                <h2 className="mr-auto font-display text-xl leading-6 break-all">
                  {experiment.key === '' ? 'No key yet' : experiment.key}
                </h2>
                <Tag tone="white">
                  {index + 1} of {items.length}
                </Tag>
                <Button
                  variant="outline"
                  small
                  onClick={() => list.duplicate(duplicateExperiment(experiment, takenKeys(keys, everKeys)))}
                >
                  Duplicate
                </Button>
                <Button variant="danger" small onClick={list.askDelete}>
                  Delete
                </Button>
              </div>
              <ExperimentForm
                experiment={experiment}
                index={index}
                published={published}
                everKeys={everKeys}
                publishedKeys={publishedKeys}
                draftKeys={keys}
                conditions={conditionChoices(draft)}
                promoIds={promosOf(draft).map(({ id }) => id)}
                problems={problems}
                warnings={warningsFor(warnings, index, experiment.key)}
                onChange={list.replace}
              />
            </div>
          </Card>
          {resultsKey !== null && <ResultsPanel key={resultsKey} experimentKey={resultsKey} />}
        </div>
      )}

      <DeleteEntryDialog
        open={list.deleting}
        name={name(index)}
        published={experiment !== null && published}
        publishedNote="No install is put in it once the draft is published. An attribute already set stays on its customers, and its key still counts as one ever published. To pause it and keep it, switch it off instead."
        onClose={list.keep}
        onDelete={() => list.remove()}
      />
    </div>
  )
}
