import { ConditionPlatforms, Placements, type Resolution } from '@pocketvcr/shared'
import { useEffect, useId, useState } from 'react'
import { DateField } from '../../editor/DateField'
import { useDraft } from '../../editor/DraftProvider'
import { PlacementMetadata } from '../../lib/config-metadata'
import { platformName } from '../../lib/criteria'
import { localZone } from '../../lib/datetime'
import { experimentsOf } from '../../lib/experiment-draft'
import type { JsonObject } from '../../lib/json'
import { shown, type Viewer } from '../../lib/preview'
import { BlankInputs, ReasonWords, SimulatorAnchor, type SimulatorInputs, simulate } from '../../lib/simulator'
import { Button } from '../../ui/Button'
import { Card } from '../../ui/Card'
import { Field, FieldSet } from '../../ui/Field'
import { Choice, Select, TextInput } from '../../ui/inputs'
import { Tag } from '../../ui/Tag'
import { ShownText, SwitchState } from '../overview/LiveNow'
import { SpreadPanel } from './SpreadPanel'

type Source = 'draft' | 'published'

/**
 * The result in one line, the panel's live region, so a change of a fact reads out what it changed
 * and not the whole result.
 */
export function summaryOf(result: Resolution): string {
  const matched = result.matched.length === 0 ? 'No condition matched.' : `Matched ${result.matched.join(', ')}.`
  const arms = result.experiments.map(({ key, variant }) => `${key}: ${variant ?? 'no arm'}`)
  return arms.length === 0 ? matched : `${matched} ${arms.join('; ')}.`
}

/**
 * The simulator (docs/admin.md, "The simulator"): what one install is served, worked out here in the
 * browser by `resolveRemoteConfig`, the function the Worker and `kit config simulate` run, over the
 * draft or the published version. Nothing is fetched and nothing is written.
 */
export function Simulator() {
  const { draft, base } = useDraft()
  const [source, setSource] = useState<Source>('draft')
  const [inputs, setInputs] = useState<SimulatorInputs>(BlankInputs)
  const [now, setNow] = useState(() => Date.now())
  const [atNow, setAtNow] = useState(true)
  const name = useId()
  const document: JsonObject = source === 'draft' ? draft : (base?.config ?? {})
  // While "Now" is chosen, each change of a fact resolves at the time of the change, and the clock moves
  // on its own every half minute, so a window that opens while the panel is open is seen.
  const set = (field: keyof SimulatorInputs, value: string) => {
    setInputs((last) => ({ ...last, [field]: value }))
    setNow(Date.now())
  }
  useEffect(() => {
    if (!atNow) return
    const clock = setInterval(() => setNow(Date.now()), 30_000)
    return () => clearInterval(clock)
  }, [atNow])
  const effective = atNow ? { ...inputs, at: '' } : inputs
  const result = simulate(document, effective, now)
  const served = result.config as unknown as JsonObject
  const viewer: Viewer = inputs.member === 'true' ? 'member' : 'guest'
  const at = atNow || inputs.at === '' ? now : Date.parse(inputs.at)
  const keys = experimentsOf(document).map(({ key }) => key)
  const zone = localZone()

  return (
    <section id={SimulatorAnchor} aria-labelledby={`${name}-title`} className="scroll-mt-6">
      <Card>
        <div className="flex flex-col gap-6">
          <div className="flex flex-col gap-1">
            <h2 id={`${name}-title`} className="font-display text-xl leading-6">
              Simulator
            </h2>
            <p className="text-sm text-muted">
              What one install is served, worked out here by the same function the api runs for each request. Nothing is
              fetched and nothing is published.
            </p>
          </div>

          <FieldSet legend="Which config">
            <div className="flex flex-wrap gap-6">
              <Choice
                name={`${name}-source`}
                label="The draft"
                description="As edited here, published or not."
                checked={source === 'draft'}
                onChange={() => setSource('draft')}
              />
              <Choice
                name={`${name}-source`}
                label="The published version"
                description={base?.version == null ? 'Nothing is published yet.' : `v${base.version}, as stored.`}
                checked={source === 'published'}
                onChange={() => setSource('published')}
              />
            </div>
          </FieldSet>

          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            <Field label="Platform">
              {(ids) => (
                <Select ids={ids} value={inputs.platform} onChange={(event) => set('platform', event.target.value)}>
                  <option value="">Not sent</option>
                  {ConditionPlatforms.map((platform) => (
                    <option key={platform} value={platform}>
                      {platformName(platform)}
                    </option>
                  ))}
                </Select>
              )}
            </Field>
            <Field label="App version" hint="As 1.2.0. Empty: not sent.">
              {(ids) => (
                <TextInput
                  ids={ids}
                  value={inputs.version}
                  spellCheck={false}
                  onChange={(event) => set('version', event.target.value)}
                />
              )}
            </Field>
            <Field label="Build" hint="A whole number. Empty: not sent, as an older app sends none.">
              {(ids) => (
                <TextInput
                  ids={ids}
                  inputMode="numeric"
                  value={inputs.build}
                  onChange={(event) => set('build', event.target.value)}
                />
              )}
            </Field>
            <Field label="Membership">
              {(ids) => (
                <Select ids={ids} value={inputs.member} onChange={(event) => set('member', event.target.value)}>
                  <option value="">Not sent</option>
                  <option value="false">A guest</option>
                  <option value="true">A member</option>
                </Select>
              )}
            </Field>
            <Field label="Language" hint="As en-CA. Empty: not sent.">
              {(ids) => (
                <TextInput
                  ids={ids}
                  value={inputs.locale}
                  spellCheck={false}
                  onChange={(event) => set('locale', event.target.value)}
                />
              )}
            </Field>
            <Field label="Install id" hint="Empty: not sent, which puts the install in no experiment.">
              {(ids) => (
                <div className="flex gap-2">
                  <TextInput
                    ids={ids}
                    value={inputs.install}
                    spellCheck={false}
                    onChange={(event) => set('install', event.target.value)}
                  />
                  <Button variant="outline" small onClick={() => set('install', crypto.randomUUID())}>
                    Random
                  </Button>
                </div>
              )}
            </Field>
          </div>

          <FieldSet legend="When">
            <div className="flex flex-wrap items-start gap-6">
              <Choice
                name={`${name}-time`}
                label="Now"
                checked={atNow}
                onChange={() => {
                  setAtNow(true)
                  setNow(Date.now())
                }}
              />
              <Choice name={`${name}-time`} label="At a time" checked={!atNow} onChange={() => setAtNow(false)} />
            </div>
            {!atNow && (
              <div className="max-w-[360px]">
                <DateField
                  label="The time"
                  hint={`In ${zone}. Empty: now.`}
                  value={inputs.at === '' ? undefined : inputs.at}
                  zone={zone}
                  error={undefined}
                  onChange={(value) => set('at', value ?? '')}
                />
              </div>
            )}
          </FieldSet>

          <p role="status" className="font-bold">
            {summaryOf(result)}
          </p>
          <div className="flex flex-col gap-6">
            <section className="flex flex-col gap-2">
              <h3 className="font-bold">Conditions that matched</h3>
              {result.matched.length === 0 ? (
                <p className="text-sm">
                  None matched: no override applies, and no promo shown only to some conditions is sent.
                </p>
              ) : (
                <ul className="flex flex-wrap gap-2">
                  {result.matched.map((id) => (
                    <li key={id}>
                      <Tag tone="teal">{id}</Tag>
                    </li>
                  ))}
                </ul>
              )}
              {result.overrides.length > 0 && (
                <ul className="flex flex-col gap-1 text-sm">
                  {result.overrides.map(({ path, conditionId }) => (
                    <li key={path}>
                      <code>{path}</code> set by {conditionId}
                    </li>
                  ))}
                </ul>
              )}
              {result.droppedPromos.length > 0 && (
                <p className="text-sm">
                  Promos not sent, since none of their conditions matched: {result.droppedPromos.join(', ')}.
                </p>
              )}
              {result.skipped.length > 0 && (
                <p className="text-sm">
                  Not applied, not a leaf this release knows or the wrong type: {result.skipped.join(', ')}.
                </p>
              )}
            </section>

            <section className="flex flex-col gap-2">
              <h3 className="font-bold">Experiments</h3>
              {result.experiments.length === 0 ? (
                <p className="text-sm text-muted">There are no experiments.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full border-collapse text-left text-sm">
                    <caption className="sr-only">Each experiment's bucket and arm for this install</caption>
                    <thead>
                      <tr>
                        {['Experiment', 'Bucket', 'Arm'].map((heading) => (
                          <th key={heading} scope="col" className="border-b-3 border-ink px-3 py-2 font-bold">
                            {heading}
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {result.experiments.map((outcome, row) => (
                        <tr key={`${outcome.key}-${row}`} className="odd:bg-white even:bg-paper">
                          <th scope="row" className="px-3 py-2 font-bold">
                            {outcome.key}
                          </th>
                          <td className="px-3 py-2">{outcome.bucket ?? 'None'}</td>
                          <td className="px-3 py-2">
                            {outcome.variant === null ? (
                              <span className="text-muted">None: {ReasonWords[outcome.reason]}</span>
                            ) : (
                              <Tag>{outcome.variant}</Tag>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            <section className="flex flex-col gap-2">
              <h3 className="font-bold">What each placement shows</h3>
              <p className="text-sm text-muted">
                As the overview reads it, for {viewer === 'member' ? 'a member' : 'a guest'} who owns nothing but, for a
                member, the card.
              </p>
              <div className="overflow-x-auto">
                <table className="w-full border-collapse text-left text-sm">
                  <caption className="sr-only">What each placement shows this install</caption>
                  <thead>
                    <tr>
                      {['Placement', 'Switch', 'Shows'].map((heading) => (
                        <th key={heading} scope="col" className="border-b-3 border-ink px-3 py-2 font-bold">
                          {heading}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {Placements.map((placement) => (
                      <tr key={placement} className="align-top odd:bg-white even:bg-paper">
                        <th scope="row" className="px-3 py-2 font-bold">
                          {PlacementMetadata[placement].title}
                        </th>
                        <td className="px-3 py-2">
                          <SwitchState config={served} placement={placement} />
                        </td>
                        <td className="px-3 py-2">
                          <ShownText shown={shown(served, placement, { viewer, now: at })} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>

            <details>
              <summary className="cursor-pointer font-bold">The served config, as JSON</summary>
              <pre
                tabIndex={0}
                aria-label="The served config, as JSON"
                className="mt-2 max-h-[50vh] overflow-auto rounded-xs border-2 border-ink bg-paper p-4 text-sm leading-5"
              >
                {JSON.stringify(result.config, null, 2)}
              </pre>
            </details>
          </div>

          <SpreadPanel document={document} keys={keys} inputs={effective} now={now} />
        </div>
      </Card>
    </section>
  )
}
