import { useMemo, useState } from 'react'
import { useDraft } from '../editor/DraftProvider'
import { useLatched } from '../editor/useLatched'
import { EditorScreen, useEditorView } from '../editor/EditorScreen'
import { problemsAt } from '../editor/ProblemList'
import type { Problem } from '../lib/draft'
import { ErrorText } from '../ui/Field'
import { reorderInstructions, SortableRail } from '../editor/SortableRail'
import { conditionChoices } from '../lib/condition-draft'
import { draftWarnings } from '../lib/draft'
import {
  asExperiment,
  duplicateExperiment,
  experimentsOf,
  newExperiment,
  rawArms,
  rawExperiments,
  takenKeys,
  warningsFor,
  withExperiments,
} from '../lib/experiment-draft'
import { moveItem, promosOf } from '../lib/promo-draft'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Dialog } from '../ui/Dialog'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'
import { ExperimentForm } from './experiments/ExperimentForm'
import { ResultsPanel } from './experiments/ResultsPanel'
import { Simulator } from './simulator/Simulator'

/**
 * `/experiments`: a rail of the experiments in list order (for an install in two that change the same
 * thing, the later wins) beside one experiment's form: key, running, audience, arms. New, duplicate,
 * delete, and reorder by dragging or from the keyboard. The simulator is below.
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
  const { draft, base, stored, generation, edit, problems } = useDraft()
  const items = rawExperiments(draft)
  const experiments = items.map(asExperiment)
  const publishedKeys = base === null ? [] : experimentsOf(base.config).map(({ key }) => key)
  const [selected, setSelected] = useState(() =>
    Math.max(
      0,
      experiments.findIndex((each) => each !== null && each.key === selectKey),
    ),
  )
  const [deleting, setDeleting] = useState(false)
  const warnings = useMemo(() => draftWarnings(draft), [draft])
  const index = Math.min(selected, items.length - 1)
  // Whether the selected entry is published, decided when it is selected, not from the key being typed.
  const published = useLatched(`${generation}:${index}:${items.length}:${base?.version ?? 'none'}`, () => {
    const entry = experiments[index]
    return entry !== null && entry !== undefined && publishedKeys.includes(entry.key)
  })
  const experiment = experiments[index] ?? null
  const keys = experiments.flatMap((each) => (each === null ? [] : [each.key]))
  const everKeys = stored?.experimentKeys.keys ?? []
  // The key whose results show: one ever published, decided when the entry is selected, so a key typed
  // through a published one on the way to another asks RevenueCat for nothing.
  const resultsKey = useLatched(
    `${generation}:${index}:${items.length}:${base?.version ?? 'none'}:${everKeys.length}`,
    () => {
      const entry = experiments[index]
      return entry !== null && entry !== undefined && everKeys.includes(entry.key) ? entry.key : null
    },
  )

  const setList = (next: (items: unknown[]) => unknown[]) =>
    edit((document) => withExperiments(document, next(rawExperiments(document))))

  const add = () => {
    setList((list) => [...list, newExperiment(takenKeys(keys, everKeys))])
    setSelected(items.length)
  }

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
      {problems
        .filter((problem) => problem.path === 'experiments')
        .map((problem) => (
          <div key={problem.message} className="lg:col-span-2">
            <ErrorText>{problem.message}</ErrorText>
          </div>
        ))}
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
            const count = problemsAt(problems, `experiments.${at}`).length
            const warned = each === null ? 0 : warningsFor(warnings, at, each.key).length
            return {
              key:
                each === null || keys.indexOf(each.key) !== keys.lastIndexOf(each.key) ? `#${at}` : `key:${each.key}`,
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
                  {count > 0 && <Tag tone="danger">{count === 1 ? '1 problem' : `${count} problems`}</Tag>}
                  {warned > 0 && <Tag>{warned === 1 ? '1 warning' : `${warned} warnings`}</Tag>}
                </>
              ),
            }
          })}
          selected={index}
          onSelect={setSelected}
          onMove={(from, to) => {
            setList((list) => moveItem(list, from, to))
            if (from === index) setSelected(to)
            else if (from < index && to >= index) setSelected(index - 1)
            else if (from > index && to <= index) setSelected(index + 1)
          }}
        />
        <Button variant="outline" onClick={add}>
          New experiment
        </Button>
      </div>

      {experiment === null ? (
        <UnreadableExperiment
          problems={problemsAt(problems, `experiments.${index}`)}
          onDelete={() => setDeleting(true)}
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
                  onClick={() => {
                    setList((list) => [
                      ...list.slice(0, index + 1),
                      duplicateExperiment(experiment, takenKeys(keys, everKeys)),
                      ...list.slice(index + 1),
                    ])
                    setSelected(index + 1)
                  }}
                >
                  Duplicate
                </Button>
                <Button variant="danger" small onClick={() => setDeleting(true)}>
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
                onChange={(next) => setList((list) => list.map((each, at) => (at === index ? next : each)))}
              />
            </div>
          </Card>
          {resultsKey !== null && <ResultsPanel key={resultsKey} experimentKey={resultsKey} />}
        </div>
      )}

      <Dialog
        open={deleting}
        onClose={() => setDeleting(false)}
        title={`Delete ${name(index)}?`}
        description={
          experiment !== null && published
            ? 'No install is put in it once the draft is published; an attribute already set stays on its customers, and its key still counts as one ever published. To pause it and keep it, switch it off instead.'
            : 'It has not been published, so it goes for good. Discard brings back the whole draft as it was published.'
        }
        footer={
          <>
            <Button variant="outline" onClick={() => setDeleting(false)}>
              Keep it
            </Button>
            <Button
              variant="danger"
              onClick={() => {
                setList((list) => list.filter((_, at) => at !== index))
                setSelected(Math.max(0, index - 1))
                setDeleting(false)
              }}
            >
              Delete
            </Button>
          </>
        }
      />
    </div>
  )
}

function UnreadableExperiment({ problems, onDelete }: { problems: Problem[]; onDelete: () => void }) {
  const { showJson } = useEditorView()
  return (
    <Card>
      <div className="flex flex-col items-start gap-4">
        <h2 className="font-display text-xl leading-6">An entry the form cannot edit</h2>
        <p>An experiment is an object with a key. This entry is not one, so only the JSON tab can change it.</p>
        {problems.map((problem) => (
          <ErrorText key={problem.path + problem.message}>{problem.message}</ErrorText>
        ))}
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
