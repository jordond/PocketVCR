import { ExperimentKeysEverMax, ExperimentsMax, PromoPatchFields } from '@pocketvcr/shared'
import { useId } from 'react'
import { AudiencePicker, type ConditionChoice } from '../../editor/AudiencePicker'
import type { Problem } from '../../lib/draft'
import { experimentSlots, placeProblems } from '../../lib/form-problems'
import { type DraftExperiment, isRetiredKey } from '../../lib/experiment-draft'
import { Notice } from '../../ui/Notice'
import { ErrorText, Field } from '../../ui/Field'
import { Switch, TextInput } from '../../ui/inputs'
import { ArmsEditor } from './ArmsEditor'

const strings = (value: unknown): string[] =>
  Array.isArray(value) ? value.filter((each): each is string => typeof each === 'string') : []

/**
 * One experiment's fields: its key (fixed once published), the budget of keys, whether it is on, its
 * audience, its arms, and the publish check's warnings that name it.
 */
export function ExperimentForm({
  experiment,
  index,
  published,
  everKeys,
  publishedKeys,
  draftKeys,
  conditions,
  promoIds,
  problems,
  warnings,
  onChange,
}: {
  experiment: DraftExperiment
  index: number
  /** Whether an experiment with this key is in the published document. */
  published: boolean
  /** Every key ever published, from `GET /api/config`. */
  everKeys: string[]
  /** The keys of the published document. */
  publishedKeys: string[]
  /** The keys of the draft's experiments. */
  draftKeys: string[]
  conditions: ConditionChoice[]
  promoIds: string[]
  problems: Problem[]
  warnings: Problem[]
  onChange: (experiment: DraftExperiment) => void
}) {
  const path = `experiments.${index}`
  const enabledHint = useId()
  const used = new Set([...everKeys, ...draftKeys]).size
  const retired = isRetiredKey(experiment.key, everKeys, publishedKeys)
  const enabled = experiment.enabled !== false
  // Each problem at the field that shows it; what no field shows is listed with its path below.
  const placed = placeProblems(problems, path, experimentSlots(index, experiment, PromoPatchFields))
  const own = placed.at(path)
  const others = placed.rest

  return (
    <div className="flex flex-col gap-6">
      {warnings.map((warning) => (
        <Notice key={warning.path + warning.message} tone="warning" title="Two experiments may meet">
          <p>{warning.message}</p>
          <p className="text-sm">The publish check warns of this and does not stop a publish.</p>
        </Notice>
      ))}
      {own !== undefined && <ErrorText>{own}</ErrorText>}

      {published ? (
        <Field
          label="Key"
          hint={`Published, so fixed: the app reports the arm as the RevenueCat attribute exp_${experiment.key}, set and never cleared. A new test is a new experiment.`}
          error={placed.at(`${path}.key`)}
        >
          {(ids) => <TextInput ids={ids} value={experiment.key} readOnly className="max-w-[320px]" />}
        </Field>
      ) : (
        <Field
          label="Key"
          hint="Lower-case words joined by _ or -, at most 36 characters, as flyer_after_tap. The app reports the arm as the RevenueCat attribute exp_<key>, set and never cleared, so the key is fixed once published."
          error={placed.at(`${path}.key`)}
        >
          {(ids) => (
            <TextInput
              ids={ids}
              value={experiment.key}
              spellCheck={false}
              maxLength={60}
              onChange={(event) => onChange({ ...experiment, key: event.target.value })}
            />
          )}
        </Field>
      )}
      {retired && (
        <Notice tone="warning" title="A key published before">
          <p>
            {experiment.key} was published in an earlier version. Its attribute is still on the customers who were in
            it, so use it only to run that same test again. A different test needs a new key.
          </p>
        </Notice>
      )}
      <p className="text-sm">
        <strong>
          {used} of {ExperimentKeysEverMax} experiment keys
        </strong>{' '}
        used, counting every key ever published and those of this draft.{' '}
        <strong>
          {draftKeys.length} of {ExperimentsMax} experiments
        </strong>{' '}
        in this draft. Each key can stay on a customer as a RevenueCat attribute for good.
      </p>

      <div className="flex flex-col gap-2">
        <span className="text-sm leading-[18px] font-bold">Running</span>
        <Switch
          label="Running"
          describedBy={enabledHint}
          checked={enabled}
          onChange={(on) => onChange({ ...experiment, enabled: on })}
        />
        <p id={enabledHint} className="text-sm text-muted">
          Off: no install is put in an arm and nothing is assigned; the experiment and its arms are kept, and an
          attribute already set stays where it is.
        </p>
        {placed.at(`${path}.enabled`) !== undefined && <ErrorText>{placed.at(`${path}.enabled`)}</ErrorText>}
      </div>

      <AudiencePicker
        legend="Audience"
        name={`experiment-${index}-audience`}
        everyone="Every install that sends an install id."
        some="Only installs that match one of the conditions picked. Others are in no arm and are served the config as it is."
        picked={experiment.conditionIds === undefined ? undefined : strings(experiment.conditionIds)}
        conditions={conditions}
        error={placed.at(`${path}.conditionIds`)}
        onChange={(ids) => onChange({ ...experiment, conditionIds: ids })}
      />

      <section className="flex flex-col gap-3">
        <h3 className="font-display text-base leading-[18px]">Arms</h3>
        <p className="text-sm text-muted">
          Each install with an id has a bucket of this experiment, 0 to 99, the same on every request. An arm takes a
          range of buckets and says what it changes. Ranges ascend and do not overlap.
        </p>
        <ArmsEditor
          experiment={experiment}
          path={path}
          published={published}
          promoIds={promoIds}
          problems={problems}
          errorOf={placed.at}
          onChange={(arms) => onChange({ ...experiment, arms })}
        />
      </section>

      {others.map((problem) => (
        <ErrorText key={problem.path + problem.message}>
          {problem.path === path ? 'This experiment' : problem.path.slice(path.length + 1)}: {problem.message}. Fix it
          in the JSON tab.
        </ErrorText>
      ))}
    </div>
  )
}
