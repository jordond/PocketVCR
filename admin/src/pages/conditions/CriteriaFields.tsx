import { ConditionPlatforms, InstallsMax } from '@pocketvcr/shared'
import { DateField } from '../../editor/DateField'
import { ListField } from '../../editor/ListField'
import { platformName, withCriterion } from '../../lib/criteria'
import { localZone } from '../../lib/datetime'
import { isObject, type JsonObject } from '../../lib/json'
import { BucketBar } from '../../ui/BucketBar'
import { ErrorText, Field, FieldSet } from '../../ui/Field'
import { Check, Choice, TextInput } from '../../ui/inputs'

const strings = (value: unknown): string[] =>
  Array.isArray(value) ? value.filter((each): each is string => typeof each === 'string') : []

const textOf = (value: unknown): string => (typeof value === 'string' ? value : '')
const numberText = (value: unknown): string => (typeof value === 'number' ? String(value) : '')

/** A whole number typed, or undefined for an empty field; what is not a number is kept as typed text. */
const typedNumber = (text: string): number | string | undefined => {
  if (text.trim() === '') return undefined
  const value = Number(text)
  return Number.isFinite(value) ? value : text
}

const Missing = 'An install that does not send it fails this.'

/**
 * A condition's criteria, each optional and each with what it asks in the operator's words. Every
 * criterion is ANDed with the others; one whose fact an install does not send fails, so the condition
 * never widens to everyone for want of a fact. Each problem the publish check finds shows at its field.
 */
export function CriteriaFields({
  criteria,
  path,
  conditionId,
  errorOf,
  onChange,
}: {
  criteria: JsonObject
  /** The criteria's path in the document, `conditions.<index>.criteria`. */
  path: string
  conditionId: string
  /** The problem the form placed at a path (`placeProblems`), for the field there to show. */
  errorOf: (path: string) => string | undefined
  onChange: (criteria: JsonObject) => void
}) {
  const error = (key: string) => errorOf(`${path}.${key}`)
  const set = (key: string, value: unknown) => onChange(withCriterion(criteria, key, value))
  const platforms = strings(criteria.platforms)
  const onePlatform = platforms.length === 1
  const percent = isObject(criteria.percent) ? criteria.percent : undefined
  const zone = localZone()
  const buildSet = criteria.minBuild !== undefined || criteria.maxBuild !== undefined

  return (
    <div className="flex flex-col gap-6">
      <FieldSet
        legend="Platforms"
        hint={`Only installs on the platforms ticked. None ticked: any platform. ${Missing}`}
        error={error('platforms')}
      >
        {ConditionPlatforms.map((platform) => (
          <Check
            key={platform}
            label={platformName(platform)}
            checked={platforms.includes(platform)}
            onChange={(event) => {
              const next = event.target.checked
                ? ConditionPlatforms.filter((each) => each === platform || platforms.includes(each))
                : platforms.filter((each) => each !== platform)
              set('platforms', next.length === 0 ? undefined : next)
            }}
          />
        ))}
      </FieldSet>

      <div className="grid gap-4 sm:grid-cols-2">
        <Field
          label="From version"
          hint={`The app's version, as 1.2 or 1.10.3, compared number by number: 1.10 is after 1.9. Included. ${Missing}`}
          error={error('minVersion')}
        >
          {(ids) => (
            <TextInput
              ids={ids}
              value={textOf(criteria.minVersion)}
              spellCheck={false}
              onChange={(event) => set('minVersion', event.target.value.trim() === '' ? undefined : event.target.value)}
            />
          )}
        </Field>
        <Field label="Up to version" hint="Included. Empty: no upper bound." error={error('maxVersion')}>
          {(ids) => (
            <TextInput
              ids={ids}
              value={textOf(criteria.maxVersion)}
              spellCheck={false}
              onChange={(event) => set('maxVersion', event.target.value.trim() === '' ? undefined : event.target.value)}
            />
          )}
        </Field>
      </div>

      <div className="flex flex-col gap-2">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field
            label="From build"
            hint={`A whole number, included. ${Missing} Older apps send no build.`}
            error={error('minBuild')}
          >
            {(ids) => (
              <TextInput
                ids={ids}
                inputMode="numeric"
                disabled={!onePlatform && criteria.minBuild === undefined}
                value={numberText(criteria.minBuild)}
                onChange={(event) => set('minBuild', typedNumber(event.target.value))}
              />
            )}
          </Field>
          <Field label="Up to build" hint="Included. Empty: no upper bound." error={error('maxBuild')}>
            {(ids) => (
              <TextInput
                ids={ids}
                inputMode="numeric"
                disabled={!onePlatform && criteria.maxBuild === undefined}
                value={numberText(criteria.maxBuild)}
                onChange={(event) => set('maxBuild', typedNumber(event.target.value))}
              />
            )}
          </Field>
        </div>
        {!onePlatform && (
          <p className="text-sm text-muted">
            {buildSet
              ? 'A build bound names exactly one platform: tick one, or clear the build.'
              : 'Tick exactly one platform to bound the build: Android and iOS number their builds apart.'}
          </p>
        )}
      </div>

      <FieldSet legend="Membership" hint={Missing} error={error('member')}>
        {(
          [
            ['any', undefined, 'Anyone', 'Members and guests: membership is not asked.'],
            ['yes', true, 'Members', 'Only installs that say they hold the membership card.'],
            ['no', false, 'Guests', 'Only installs that say they do not.'],
          ] as const
        ).map(([key, value, label, description]) => (
          <Choice
            key={key}
            name={`${path}-member`}
            label={label}
            description={description}
            checked={criteria.member === value}
            onChange={() => set('member', value)}
          />
        ))}
      </FieldSet>

      <ListField
        label="Languages"
        hint={`One language tag a line, as en or fr-CA. en takes en-CA too. Empty: any language. ${Missing}`}
        error={error('locales')}
        value={strings(criteria.locales)}
        onChange={(value) => set('locales', value)}
      />

      <div className="flex flex-col gap-3">
        <Check
          label="Only a slice of installs"
          description={`Installs whose bucket, 0 to 99, is in the range. An install keeps its bucket on every request. ${Missing}`}
          checked={percent !== undefined}
          onChange={(event) => set('percent', event.target.checked ? { min: 0, max: 50 } : undefined)}
        />
        {percent !== undefined && (
          <div className="flex flex-col gap-4 rounded-xs border-2 border-ink p-4">
            <div className="grid gap-4 sm:grid-cols-3">
              <Field label="From bucket" hint="Included." error={error('percent.min')}>
                {(ids) => (
                  <TextInput
                    ids={ids}
                    inputMode="numeric"
                    value={numberText(percent.min)}
                    onChange={(event) => set('percent', withCriterion(percent, 'min', typedNumber(event.target.value)))}
                  />
                )}
              </Field>
              <Field label="Below bucket" hint="Not included: 50 is buckets 0 to 49." error={error('percent.max')}>
                {(ids) => (
                  <TextInput
                    ids={ids}
                    inputMode="numeric"
                    value={numberText(percent.max)}
                    onChange={(event) => set('percent', withCriterion(percent, 'max', typedNumber(event.target.value)))}
                  />
                )}
              </Field>
              <Field
                label="Seed"
                hint={`What installs are bucketed by. Empty: the id, ${conditionId || 'once it has one'}.`}
                error={error('percent.seed')}
              >
                {(ids) => (
                  <TextInput
                    ids={ids}
                    spellCheck={false}
                    value={textOf(percent.seed)}
                    onChange={(event) =>
                      set(
                        'percent',
                        withCriterion(percent, 'seed', event.target.value === '' ? undefined : event.target.value),
                      )
                    }
                  />
                )}
              </Field>
            </div>
            {error('percent') !== undefined && <ErrorText>{error('percent')}</ErrorText>}
            <PercentBar percent={percent} />
          </div>
        )}
      </div>

      <div className="grid gap-4 2xl:grid-cols-2">
        <DateField
          label="From"
          hint={`Matches from this time on, in ${zone}. Empty: from any time.`}
          value={criteria.from}
          zone={zone}
          error={error('from')}
          onChange={(value) => set('from', value)}
        />
        <DateField
          label="To"
          hint={`No longer matches from this time, in ${zone}. Empty: no end.`}
          value={criteria.to}
          zone={zone}
          error={error('to')}
          onChange={(value) => set('to', value)}
        />
      </div>

      <ListField
        label="Our own phones"
        hint={`Install ids, one a line, at most ${InstallsMax}: for our own test devices, typed in by hand. These are the only install ids the server keeps. ${Missing}`}
        error={error('installs')}
        value={strings(criteria.installs)}
        onChange={(value) => set('installs', value)}
      />
    </div>
  )
}

function PercentBar({ percent }: { percent: JsonObject }) {
  const min = typeof percent.min === 'number' ? Math.max(0, Math.min(100, percent.min)) : 0
  const max = typeof percent.max === 'number' ? Math.max(0, Math.min(100, percent.max)) : 100
  if (max <= min) return <p className="text-sm text-muted">The range holds no bucket: the condition matches no one.</p>
  const segments = [
    ...(min > 0 ? [{ min: 0, max: min, name: null }] : []),
    { min, max, name: 'In the slice', tone: 0 },
    ...(max < 100 ? [{ min: max, max: 100, name: null }] : []),
  ]
  return <BucketBar label="The slice of the 100 buckets" segments={segments} gapName="Not in the slice" />
}
