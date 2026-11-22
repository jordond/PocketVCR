import { Audiences, Placements, PromoTags } from '@pocketvcr/shared'
import { useState } from 'react'
import { errorAt, problemsAt } from '../../editor/ProblemList'
import { AppStrings } from '../../lib/app-strings'
import { PlacementMetadata } from '../../lib/config-metadata'
import { fromLocalInput, localZone, toLocalInput, YearRange } from '../../lib/datetime'
import type { Problem } from '../../lib/draft'
import { type DraftPromo, idProblem } from '../../lib/promo-draft'
import { TargetGroups } from '../../lib/targets'
import { Button } from '../../ui/Button'
import { Dialog } from '../../ui/Dialog'
import { ErrorText, Field, FieldSet } from '../../ui/Field'
import { Check, Choice, Select, TextInput } from '../../ui/inputs'

/** The words for each tag, the app's own (`store_tag_*`). */
export const TagWords: Record<string, string> = {
  new: AppStrings.store_tag_new,
  pick: AppStrings.store_tag_pick,
  back: AppStrings.store_tag_back,
  none: 'No tag',
}

const AudienceWords: Record<string, { label: string; description: string }> = {
  anyone: { label: 'Anyone', description: 'Guests and members.' },
  guest: { label: 'Guests', description: 'Only those without the membership card.' },
  member: { label: 'Members', description: 'Only those with the membership card.' },
}

const listOf = (value: unknown): string[] =>
  Array.isArray(value) ? value.filter((each): each is string => typeof each === 'string') : []

/**
 * One promo's fields, each checked as the api checks it and described in the operator's words. The
 * id of a promo already published is fixed: changing it is a deliberate "new id", since a new id
 * shows the promo again to everyone who put it away.
 */
export function PromoForm({
  promo,
  index,
  published,
  otherIds,
  problems,
  onChange,
}: {
  promo: DraftPromo
  index: number
  /** Whether a promo with this id is in the published document. */
  published: boolean
  otherIds: string[]
  problems: Problem[]
  onChange: (promo: DraftPromo) => void
}) {
  const path = `store.promos.${index}`
  const error = (field: string) => errorAt(problems, `${path}.${field}`)
  const set = (field: string, value: unknown) => onChange({ ...promo, [field]: value })
  const placements = listOf(promo.placements)
  const conditionIds = listOf(promo.conditionIds)
  const zone = localZone()
  const target = typeof promo.target === 'string' ? promo.target : ''
  const known = TargetGroups.some((group) => group.options.some((option) => option.value === target))
  const unknownKeys = problemsAt(problems, path).filter(
    (problem) =>
      !/^store\.promos\.\d+\.(id|target|placements(\.\d+)?|tag|audience|from|to|dismissible|keepAfterTap)$/.test(
        problem.path,
      ),
  )

  return (
    <div className="flex flex-col gap-6">
      <IdField promo={promo} published={published} otherIds={otherIds} error={error('id')} onChange={onChange} />

      <Field
        label="Target"
        hint="What the promo is about, and what a tap on it opens. A pack that comes with the app is not offered."
        error={error('target')}
      >
        {(ids) => (
          <Select ids={ids} value={target} onChange={(event) => set('target', event.target.value)}>
            {!known && (
              <option value={target}>
                {target === '' ? 'Pick a target' : `${target} (not in this release's catalog)`}
              </option>
            )}
            {TargetGroups.map((group) => (
              <optgroup key={group.label} label={group.label}>
                {group.options.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </optgroup>
            ))}
          </Select>
        )}
      </Field>

      <FieldSet
        legend="Placements"
        hint="Where it shows. At least one. On each, the first promo in the list that the app can show wins."
        error={error('placements') ?? problemsAt(problems, `${path}.placements`)[0]?.message}
      >
        {Placements.map((key) => (
          <Check
            key={key}
            label={PlacementMetadata[key].title}
            checked={placements.includes(key)}
            onChange={(event) =>
              set(
                'placements',
                event.target.checked
                  ? Placements.filter((each) => each === key || placements.includes(each))
                  : placements.filter((each) => each !== key),
              )
            }
          />
        ))}
      </FieldSet>

      <FieldSet legend="Tag" hint="The short line printed over the name, in the app's own words." error={error('tag')}>
        {PromoTags.map((tag) => (
          <Choice
            key={tag}
            name={`promo-${index}-tag`}
            label={TagWords[tag]}
            checked={(promo.tag ?? 'none') === tag}
            onChange={() => set('tag', tag)}
          />
        ))}
      </FieldSet>

      <FieldSet
        legend="Audience"
        hint="Checked on the device too, since a guest can join while the config is kept."
        error={error('audience')}
      >
        {Audiences.map((audience) => (
          <Choice
            key={audience}
            name={`promo-${index}-audience`}
            label={AudienceWords[audience]?.label}
            description={AudienceWords[audience]?.description}
            checked={(promo.audience ?? 'anyone') === audience}
            onChange={() => set('audience', audience)}
          />
        ))}
      </FieldSet>

      {conditionIds.length > 0 && (
        <p className="text-sm">
          Shown only where one of its conditions matches: {conditionIds.join(', ')}. The api decides this for each
          install; the JSON tab edits it, and this form keeps it as it is.
        </p>
      )}

      <div className="grid gap-4 2xl:grid-cols-2">
        <DateField
          label="From"
          hint={`Shown from this time on, in ${zone}. Empty: from now.`}
          value={promo.from}
          zone={zone}
          error={error('from')}
          onChange={(value) => set('from', value)}
        />
        <DateField
          label="To"
          hint={`No longer shown from this time, in ${zone}. Empty: no end.`}
          value={promo.to}
          zone={zone}
          error={error('to')}
          onChange={(value) => set('to', value)}
        />
      </div>

      <div className="flex flex-col gap-3">
        <Check
          label="Can be put away"
          description="The flyer has a close button that puts the promo away for good on that device."
          checked={promo.dismissible !== false}
          onChange={(event) => set('dismissible', event.target.checked)}
        />
        <Check
          label="Keep after a tap"
          description="Off: a tap that opens the promo puts it away. On: it stays until what it is about is bought."
          checked={promo.keepAfterTap === true}
          onChange={(event) => set('keepAfterTap', event.target.checked)}
        />
      </div>

      {unknownKeys.map((problem) => (
        <ErrorText key={problem.path + problem.message}>
          {problem.path.slice(path.length + 1)}: {problem.message}. Fix it in the JSON view.
        </ErrorText>
      ))}
    </div>
  )
}

function DateField({
  label,
  hint,
  value,
  zone,
  error,
  onChange,
}: {
  label: string
  hint: string
  value: unknown
  zone: string
  error: string | undefined
  onChange: (value: string | undefined) => void
}) {
  const instant = typeof value === 'string' ? value : undefined
  // What was typed, and the stored value it was typed over. A date still being typed (its year not yet
  // in range) is kept here and not written to the draft; a change from elsewhere shows the stored one.
  const [typed, setTyped] = useState<{ text: string; over: string | undefined } | null>(null)
  const shown = typed !== null && typed.over === instant ? typed.text : toLocalInput(instant, zone)
  const pending =
    typed !== null && typed.over === instant && typed.text !== '' && fromLocalInput(typed.text, zone) === undefined
  return (
    <Field label={label} hint={hint} error={error}>
      {(ids) => (
        <>
          <TextInput
            ids={ids}
            type="datetime-local"
            value={shown}
            onChange={(event) => {
              const text = event.target.value
              const next = text === '' ? undefined : fromLocalInput(text, zone)
              if (text !== '' && next === undefined) {
                setTyped({ text, over: instant })
                return
              }
              setTyped({ text, over: next })
              onChange(next)
            }}
          />
          <span className="text-sm text-muted">
            {pending
              ? `Not a date yet: a year from ${YearRange.from} to ${YearRange.to}. Nothing is written until it is one.`
              : instant === undefined
                ? 'Not set'
                : `Stored as ${instant}`}
          </span>
        </>
      )}
    </Field>
  )
}

function IdField({
  promo,
  published,
  otherIds,
  error,
  onChange,
}: {
  promo: DraftPromo
  published: boolean
  otherIds: string[]
  error: string | undefined
  onChange: (promo: DraftPromo) => void
}) {
  const [renaming, setRenaming] = useState(false)
  const [next, setNext] = useState('')
  const nextProblem = idProblem(next, [...otherIds, promo.id])

  if (!published) {
    return (
      <Field
        label="Id"
        hint="Lower-case words joined by hyphens, as horror-launch. Fixed once published: the app remembers who put a promo away by its id."
        error={error}
      >
        {(ids) => (
          <TextInput
            ids={ids}
            value={promo.id}
            spellCheck={false}
            onChange={(event) => onChange({ ...promo, id: event.target.value })}
          />
        )}
      </Field>
    )
  }
  return (
    <>
      <Field label="Id" hint="Published, so fixed. Everyone who put this promo away keeps it away." error={error}>
        {(ids) => (
          <div className="flex flex-wrap items-center gap-3">
            <TextInput ids={ids} value={promo.id} readOnly className="max-w-[320px]" />
            <Button
              variant="outline"
              small
              onClick={() => {
                setNext(promo.id)
                setRenaming(true)
              }}
            >
              Give it a new id
            </Button>
          </div>
        )}
      </Field>
      <Dialog
        open={renaming}
        onClose={() => setRenaming(false)}
        title="Give the promo a new id"
        description="The app remembers who put a promo away by its id. Under a new id it is a new promo: it shows again to everyone, those who put the old one away among them."
        footer={
          <>
            <Button variant="outline" onClick={() => setRenaming(false)}>
              Keep {promo.id}
            </Button>
            <Button
              disabled={nextProblem !== null}
              onClick={() => {
                onChange({ ...promo, id: next })
                setRenaming(false)
              }}
            >
              Use the new id
            </Button>
          </>
        }
      >
        <Field
          label="New id"
          hint="Lower-case words joined by hyphens."
          error={next === promo.id ? undefined : nextProblem}
        >
          {(ids) => (
            <TextInput ids={ids} value={next} spellCheck={false} onChange={(event) => setNext(event.target.value)} />
          )}
        </Field>
      </Dialog>
    </>
  )
}
