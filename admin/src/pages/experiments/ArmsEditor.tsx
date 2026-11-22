import { useState } from 'react'
import { problemsAt } from '../../editor/ProblemList'
import type { Problem } from '../../lib/draft'
import {
  applyPreset,
  isControl,
  newArm,
  Presets,
  rangeOf,
  rawArms,
  segmentsOf,
  setBound,
  splitEvenly,
  unassigned,
  variantOf,
} from '../../lib/experiment-draft'
import { isObject, type JsonObject } from '../../lib/json'
import { Button } from '../../ui/Button'
import { BucketBar } from '../../ui/BucketBar'
import { ErrorText, Field } from '../../ui/Field'
import { TextInput } from '../../ui/inputs'
import { Tag } from '../../ui/Tag'
import { ArmChanges } from './ArmChanges'

/**
 * An experiment's arms: the bucket bar, the presets, and each arm's variant, range and what it
 * changes. A range is edited as numbers too, so the bar is never the only way: an edit keeps every
 * range valid (`setBound`). Once the experiment is published, changing a range or a variant moves
 * installs between arms, and the form says so beside those fields.
 */
export function ArmsEditor({
  experiment,
  path,
  published,
  promoIds,
  problems,
  errorOf,
  onChange,
}: {
  experiment: JsonObject
  /** The experiment's path in the document, `experiments.<i>`. */
  path: string
  /** Whether the experiment is in the published document. */
  published: boolean
  promoIds: string[]
  problems: Problem[]
  /** The problem the form placed at a path (`placeProblems`), for the field there to show. */
  errorOf: (path: string) => string | undefined
  onChange: (arms: unknown[]) => void
}) {
  const arms = rawArms(experiment)
  const free = unassigned(arms)
  const segments = segmentsOf(arms).map((segment) => ({
    min: segment.min,
    max: segment.max,
    name: segment.arm === null ? null : variantOf(arms[segment.arm]) || `Arm ${segment.arm + 1}`,
    tone: segment.arm ?? 0,
  }))
  const moves = published
    ? 'Published: a change here moves installs between arms. An install moved is reported to RevenueCat under its new arm, in place of the old.'
    : undefined
  const armsOwn = errorOf(`${path}.arms`)

  return (
    <div className="flex flex-col gap-5">
      <BucketBar label="The 100 buckets of this experiment" segments={segments} />
      <p className="text-sm">
        {free === 0
          ? 'Every bucket is in an arm.'
          : `${free} of the 100 buckets are in no arm: an install there is in no experiment and is served the config as it is.`}
      </p>
      <div className="flex flex-wrap items-center gap-2">
        <span className="text-sm font-bold">Split</span>
        {Presets.map((preset) => {
          const next = applyPreset(arms, preset)
          return (
            <Button
              key={preset.label}
              variant="outline"
              small
              disabled={next === null}
              title={next === null ? `For ${preset.widths.length} arms; there are more.` : undefined}
              onClick={() => next !== null && onChange(next)}
            >
              {preset.label}
            </Button>
          )
        })}
        <Button variant="outline" small disabled={arms.length === 0} onClick={() => onChange(splitEvenly(arms))}>
          Split evenly
        </Button>
      </div>
      {moves !== undefined && <p className="text-sm font-bold">{moves}</p>}
      {armsOwn !== undefined && <ErrorText>{armsOwn}</ErrorText>}

      <ol className="flex flex-col gap-4" aria-label="Arms">
        {arms.map((arm, index) => (
          <li key={index}>
            <ArmCard
              arm={arm}
              index={index}
              path={`${path}.arms.${index}`}
              moves={moves}
              promoIds={promoIds}
              problems={problems}
              errorOf={errorOf}
              onChange={(next) => onChange(arms.map((each, at) => (at === index ? next : each)))}
              onBound={(bound, value) => onChange(setBound(arms, index, bound, value))}
              onRemove={() => onChange(arms.filter((_, at) => at !== index))}
            />
          </li>
        ))}
      </ol>
      <AddArm arms={arms} onChange={onChange} />
    </div>
  )
}

/** "Add an arm", which takes the buckets after the last arm, or says why there are none to take. */
function AddArm({ arms, onChange }: { arms: unknown[]; onChange: (arms: unknown[]) => void }) {
  const next = newArm(arms)
  return (
    <div className="flex flex-wrap items-center gap-3">
      <Button variant="outline" disabled={next === null} onClick={() => next !== null && onChange([...arms, next])}>
        Add an arm
      </Button>
      {next === null && (
        <span className="text-sm text-muted">
          The last arm reaches bucket 99: lower its upper bound to free buckets for another.
        </span>
      )}
    </div>
  )
}

function ArmCard({
  arm,
  index,
  path,
  moves,
  promoIds,
  problems,
  errorOf,
  onChange,
  onBound,
  onRemove,
}: {
  arm: unknown
  index: number
  path: string
  moves: string | undefined
  promoIds: string[]
  problems: Problem[]
  errorOf: (path: string) => string | undefined
  onChange: (arm: JsonObject) => void
  onBound: (bound: 'min' | 'max', value: number) => void
  onRemove: () => void
}) {
  const object = isObject(arm) ? arm : {}
  const variant = variantOf(arm)
  const range = rangeOf(arm)
  const problemCount = problemsAt(problems, path).length
  return (
    <section
      aria-label={`Arm ${index + 1}: ${variant || 'no variant yet'}`}
      className="flex flex-col gap-4 rounded-xs border-3 border-ink bg-white p-4"
    >
      <div className="flex flex-wrap items-center gap-3">
        <h3 className="mr-auto font-display text-base leading-[18px]">
          Arm {index + 1}: {variant || 'no variant yet'}
        </h3>
        {isControl(arm) && <Tag tone="white">Control: changes nothing</Tag>}
        {problemCount > 0 && <Tag tone="danger">{problemCount === 1 ? '1 problem' : `${problemCount} problems`}</Tag>}
        <Button variant="danger" small onClick={onRemove}>
          Remove arm
        </Button>
      </div>
      <div className="grid gap-4 md:grid-cols-3">
        <Field
          label="Variant"
          hint={moves ?? 'Lower-case words joined by _ or -, at most 40 characters. What the app reports.'}
          error={errorOf(`${path}.variant`)}
        >
          {(ids) => (
            <TextInput
              ids={ids}
              value={variant}
              spellCheck={false}
              onChange={(event) => onChange({ ...object, variant: event.target.value })}
            />
          )}
        </Field>
        <BoundField
          label="From bucket"
          hint={moves ?? 'Included.'}
          value={range.min}
          error={errorOf(`${path}.percent.min`)}
          onChange={(value) => onBound('min', value)}
        />
        <BoundField
          label="Below bucket"
          hint={moves ?? 'Not included: 50 is buckets up to 49.'}
          value={range.max}
          error={errorOf(`${path}.percent.max`)}
          onChange={(value) => onBound('max', value)}
        />
      </div>
      {[errorOf(path), errorOf(`${path}.percent`)].map(
        (message) => message !== undefined && <ErrorText key={message}>{message}</ErrorText>,
      )}
      <ArmChanges arm={object} path={path} promoIds={promoIds} errorOf={errorOf} onChange={onChange} />
    </section>
  )
}

/**
 * A bound typed as a number. What is typed stays in the field and is written only when the field is
 * left or Enter is pressed, so a bound typed digit by digit (7, then 70) never moves a neighbour on
 * the way; the bound written is the one [setBound] keeps valid. Escape puts back the bound as it is.
 */
function BoundField({
  label,
  hint,
  value,
  error,
  onChange,
}: {
  label: string
  hint: string
  value: number
  error: string | undefined
  onChange: (value: number) => void
}) {
  const [typed, setTyped] = useState<string | null>(null)
  const pending = typed !== null && typed !== String(value)
  const commit = () => {
    if (typed === null) return
    const number = Number(typed)
    if (typed.trim() !== '' && Number.isFinite(number)) onChange(number)
    setTyped(null)
  }
  return (
    <Field
      label={label}
      hint={pending ? `${hint} Written when you leave the field or press Enter.` : hint}
      error={error}
    >
      {(ids) => (
        <TextInput
          ids={ids}
          type="number"
          min={0}
          max={100}
          step={1}
          value={typed ?? String(value)}
          onChange={(event) => setTyped(event.target.value)}
          onBlur={commit}
          onKeyDown={(event) => {
            if (event.key === 'Enter') commit()
            if (event.key === 'Escape') setTyped(null)
          }}
        />
      )}
    </Field>
  )
}
