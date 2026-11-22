import { Audiences, type Placement, PlacementStyles, Placements, PromoPatchFields, PromoTags } from '@pocketvcr/shared'
import { DateField } from '../../editor/DateField'
import { PlacementMetadata } from '../../lib/config-metadata'
import { localZone } from '../../lib/datetime'
import { armOverrides, armPromos, withArmMap } from '../../lib/experiment-draft'
import type { JsonObject } from '../../lib/json'
import { firstValue, type Leaf, Leaves } from '../../lib/override-draft'
import { Button } from '../../ui/Button'
import { ErrorText, Field, FieldSet } from '../../ui/Field'
import { Check, Select } from '../../ui/inputs'
import { TagWords } from '../promos/PromoForm'

/** A leaf as a list names it: its placement's title and the field. */
export const leafName = (leaf: Leaf): string =>
  `${PlacementMetadata[leaf.placement].title}: ${leaf.field === 'enabled' ? 'shown' : 'style'}`

const FieldNames: Record<string, string> = {
  tag: 'Tag',
  audience: 'Audience',
  placements: 'Placements',
  from: 'From',
  to: 'To',
  dismissible: 'Can be put away',
  keepAfterTap: 'Keep after a tap',
}

const AudienceNames: Record<string, string> = { anyone: 'Anyone', guest: 'Guests', member: 'Members' }

/** What a new patch of [field] starts at. */
const startOf = (field: string): unknown => {
  switch (field) {
    case 'tag':
      return 'new'
    case 'audience':
      return 'guest'
    case 'placements':
      return [Placements[0]]
    case 'dismissible':
      return false
    case 'keepAfterTap':
      return true
    default:
      return undefined
  }
}

/** A leaf's value as a select shows it, and back. */
const leafValue = (leaf: Leaf, value: unknown): string =>
  leaf.field === 'enabled'
    ? value === true
      ? 'on'
      : value === false
        ? 'off'
        : ''
    : typeof value === 'string'
      ? value
      : ''

/** One value of [leaf]: the switch on or off, or one of the placement's styles. */
export function LeafValue({
  leaf,
  value,
  label,
  error,
  onChange,
}: {
  leaf: Leaf
  value: unknown
  label: string
  error?: string | undefined
  onChange: (value: unknown) => void
}) {
  const shown = leafValue(leaf, value)
  return (
    <Field label={label} error={error}>
      {(ids) => (
        <Select
          ids={ids}
          value={shown}
          onChange={(event) =>
            onChange(leaf.field === 'enabled' ? event.target.value === 'on' : (event.target.value as unknown))
          }
        >
          {shown === '' && <option value="">Not a value this leaf takes</option>}
          {leaf.field === 'enabled' ? (
            <>
              <option value="on">On: shown</option>
              <option value="off">Off: not shown</option>
            </>
          ) : (
            PlacementMetadata[leaf.placement].styles.map((style) => (
              <option key={style.value} value={style.value}>
                {style.label}
              </option>
            ))
          )}
          {leaf.field === 'style' && shown !== '' && !PlacementStyles[leaf.placement].includes(shown) && (
            <option value={shown}>{shown} (not a style this release builds)</option>
          )}
        </Select>
      )}
    </Field>
  )
}

/**
 * What one arm changes: leaves it sets (a placement's switch or style) and promos it patches (any of
 * the fields an arm may change). An arm with neither is the control.
 */
export function ArmChanges({
  arm,
  path,
  promoIds,
  errorOf,
  onChange,
}: {
  arm: JsonObject
  /** The arm's path in the document, `experiments.<i>.arms.<j>`. */
  path: string
  /** The ids of the draft's promos, which a patch can name. */
  promoIds: string[]
  /** The problem the form placed at a path (`placeProblems`), for the field there to show. */
  errorOf: (path: string) => string | undefined
  onChange: (arm: JsonObject) => void
}) {
  const overrides = armOverrides(arm)
  const promos = armPromos(arm)
  const setOverrides = (next: JsonObject) => onChange(withArmMap(arm, 'overrides', next))
  const setPromos = (next: Record<string, JsonObject>) => onChange(withArmMap(arm, 'promos', next))
  const freeLeaf = Leaves.find((leaf) => !Object.hasOwn(overrides, leaf.path))
  const freePromo = promoIds.find((id) => !Object.hasOwn(promos, id))
  const zone = localZone()

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3">
        <h4 className="font-bold">Placements it sets</h4>
        {Object.keys(overrides).length === 0 && <p className="text-sm text-muted">None.</p>}
        {errorOf(`${path}.overrides`) !== undefined && <ErrorText>{errorOf(`${path}.overrides`)}</ErrorText>}
        {Object.entries(overrides).map(([leafPath, value]) => {
          const leaf = Leaves.find((each) => each.path === leafPath)
          const error = errorOf(`${path}.overrides.${leafPath}`)
          const rename = (to: string) =>
            setOverrides(
              Object.fromEntries(
                Object.entries(overrides).map(([key, each]) => {
                  const next = Leaves.find((candidate) => candidate.path === to)
                  return key === leafPath && next !== undefined ? [to, firstValue(next)] : [key, each]
                }),
              ),
            )
          return (
            <div key={leafPath} className="flex flex-wrap items-end gap-3 rounded-xs border-2 border-ink p-3">
              <div className="min-w-[240px] flex-1">
                <Field label="Placement">
                  {(ids) => (
                    <Select ids={ids} value={leafPath} onChange={(event) => rename(event.target.value)}>
                      {leaf === undefined && (
                        <option value={leafPath}>{leafPath} (not a leaf this release knows)</option>
                      )}
                      {Leaves.filter((each) => each.path === leafPath || !Object.hasOwn(overrides, each.path)).map(
                        (each) => (
                          <option key={each.path} value={each.path}>
                            {leafName(each)}
                          </option>
                        ),
                      )}
                    </Select>
                  )}
                </Field>
              </div>
              {leaf !== undefined && (
                <div className="min-w-[200px]">
                  <LeafValue
                    leaf={leaf}
                    value={value}
                    label="Value"
                    error={error}
                    onChange={(next) => setOverrides({ ...overrides, [leafPath]: next })}
                  />
                </div>
              )}
              <Button
                variant="outline"
                small
                onClick={() => {
                  const { [leafPath]: _gone, ...rest } = overrides
                  setOverrides(rest)
                }}
              >
                Remove
              </Button>
              {error !== undefined && leaf === undefined && (
                <div className="w-full">
                  <ErrorText>{error}</ErrorText>
                </div>
              )}
            </div>
          )
        })}
        {freeLeaf !== undefined && (
          <div>
            <Button
              variant="outline"
              small
              onClick={() => setOverrides({ ...overrides, [freeLeaf.path]: firstValue(freeLeaf) })}
            >
              Set a placement
            </Button>
          </div>
        )}
      </div>

      <div className="flex flex-col gap-3">
        <h4 className="font-bold">Promos it changes</h4>
        {Object.keys(promos).length === 0 && <p className="text-sm text-muted">None.</p>}
        {errorOf(`${path}.promos`) !== undefined && <ErrorText>{errorOf(`${path}.promos`)}</ErrorText>}
        {Object.entries(promos).map(([id, patch]) => {
          const at = `${path}.promos.${id}`
          const setPatch = (next: JsonObject) => setPromos({ ...promos, [id]: next })
          const freeField = PromoPatchFields.find((field) => !Object.hasOwn(patch, field))
          const own = errorOf(at)
          return (
            <div key={id} className="flex flex-col gap-3 rounded-xs border-2 border-ink p-3">
              <div className="flex flex-wrap items-end gap-3">
                <div className="min-w-[240px] flex-1">
                  <Field label="Promo">
                    {(ids) => (
                      <Select
                        ids={ids}
                        value={id}
                        onChange={(event) =>
                          setPromos(
                            Object.fromEntries(
                              Object.entries(promos).map(([key, each]) =>
                                key === id ? [event.target.value, each] : [key, each],
                              ),
                            ),
                          )
                        }
                      >
                        {!promoIds.includes(id) && <option value={id}>{id} (not a promo of this draft)</option>}
                        {promoIds
                          .filter((each) => each === id || !Object.hasOwn(promos, each))
                          .map((each) => (
                            <option key={each} value={each}>
                              {each}
                            </option>
                          ))}
                      </Select>
                    )}
                  </Field>
                </div>
                <Button
                  variant="outline"
                  small
                  onClick={() => {
                    const { [id]: _gone, ...rest } = promos
                    setPromos(rest)
                  }}
                >
                  Remove
                </Button>
              </div>
              {own !== undefined && <ErrorText>{own}</ErrorText>}
              {Object.entries(patch)
                .filter(([field]) => (PromoPatchFields as readonly string[]).includes(field))
                .map(([field, value]) => (
                  <PatchField
                    key={field}
                    field={field}
                    value={value}
                    zone={zone}
                    error={errorOf(`${at}.${field}`)}
                    onChange={(next) => setPatch({ ...patch, [field]: next })}
                    onRemove={() => {
                      const { [field]: _gone, ...rest } = patch
                      setPatch(rest)
                    }}
                  />
                ))}
              {freeField !== undefined && (
                <div className="flex flex-wrap items-end gap-3">
                  <div className="min-w-[200px]">
                    <Field label="Change another field">
                      {(ids) => (
                        <Select
                          ids={ids}
                          value=""
                          onChange={(event) => {
                            const field = event.target.value
                            if (field === '') return
                            const start = startOf(field)
                            setPatch({ ...patch, [field]: start ?? new Date().toISOString().replace(/\.\d{3}Z$/, 'Z') })
                          }}
                        >
                          <option value="">Pick a field</option>
                          {PromoPatchFields.filter((field) => !Object.hasOwn(patch, field)).map((field) => (
                            <option key={field} value={field}>
                              {FieldNames[field]}
                            </option>
                          ))}
                        </Select>
                      )}
                    </Field>
                  </div>
                </div>
              )}
            </div>
          )
        })}
        {freePromo !== undefined ? (
          <div>
            <Button variant="outline" small onClick={() => setPromos({ ...promos, [freePromo]: {} })}>
              Change a promo
            </Button>
          </div>
        ) : (
          promoIds.length === 0 && <p className="text-sm text-muted">The draft has no promos to change.</p>
        )}
      </div>
    </div>
  )
}

const strings = (value: unknown): string[] =>
  Array.isArray(value) ? value.filter((each): each is string => typeof each === 'string') : []

/** One field of a promo patch, edited as the promo form edits it, with a way to stop changing it. */
function PatchField({
  field,
  value,
  zone,
  error,
  onChange,
  onRemove,
}: {
  field: string
  value: unknown
  zone: string
  error: string | undefined
  onChange: (value: unknown) => void
  onRemove: () => void
}) {
  const remove = (
    <Button variant="outline" small onClick={onRemove}>
      Leave {FieldNames[field] ?? field} as the promo has it
    </Button>
  )
  if (field === 'placements') {
    const picked = strings(value)
    return (
      <div className="flex flex-col gap-2">
        <FieldSet legend="Placements" error={error}>
          {Placements.map((placement: Placement) => (
            <Check
              key={placement}
              label={PlacementMetadata[placement].title}
              checked={picked.includes(placement)}
              onChange={(event) =>
                onChange(
                  event.target.checked
                    ? Placements.filter((each) => each === placement || picked.includes(each))
                    : picked.filter((each) => each !== placement),
                )
              }
            />
          ))}
        </FieldSet>
        <div>{remove}</div>
      </div>
    )
  }
  if (field === 'from' || field === 'to') {
    return (
      <div className="flex flex-wrap items-end gap-3">
        <div className="min-w-[280px]">
          <DateField
            label={FieldNames[field] ?? field}
            hint={`In ${zone}.`}
            value={value}
            zone={zone}
            error={error}
            onChange={(next) => (next === undefined ? onRemove() : onChange(next))}
          />
        </div>
        {remove}
      </div>
    )
  }
  const options: [string, string][] =
    field === 'tag'
      ? PromoTags.map((tag) => [tag, TagWords[tag] ?? tag])
      : field === 'audience'
        ? Audiences.map((audience) => [audience, AudienceNames[audience] ?? audience])
        : [
            ['true', 'Yes'],
            ['false', 'No'],
          ]
  const boolean = field === 'dismissible' || field === 'keepAfterTap'
  const shown = boolean ? String(value === true) : typeof value === 'string' ? value : ''
  return (
    <div className="flex flex-wrap items-end gap-3">
      <div className="min-w-[200px]">
        <Field label={FieldNames[field] ?? field} error={error}>
          {(ids) => (
            <Select
              ids={ids}
              value={shown}
              onChange={(event) => onChange(boolean ? event.target.value === 'true' : event.target.value)}
            >
              {options.every(([option]) => option !== shown) && <option value={shown}>{shown || 'Not set'}</option>}
              {options.map(([option, label]) => (
                <option key={option} value={option}>
                  {label}
                </option>
              ))}
            </Select>
          )}
        </Field>
      </div>
      {remove}
    </div>
  )
}
