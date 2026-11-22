import { Placements, type Placement } from '@pocketvcr/shared'
import { Link } from '@tanstack/react-router'
import { useState } from 'react'
import { PlacementMetadata } from '../../lib/config-metadata'
import { showInstant } from '../../lib/datetime'
import type { JsonObject } from '../../lib/json'
import { placementEntry } from '../../lib/placement-draft'
import { placementEnabled, type Shown, shown, type Viewer } from '../../lib/preview'
import { promosOf, promoStatus } from '../../lib/promo-draft'
import { SimulatorAnchor } from '../../lib/simulator'
import { hasTargeting, lineText, placementTargeting, type TargetingLine, type TargetingName } from '../../lib/targeting'
import { describeTarget, targetName } from '../../lib/targets'
import { Card } from '../../ui/Card'
import { Tag } from '../../ui/Tag'

export function ShownText({ shown: what }: { shown: Shown }) {
  switch (what.kind) {
    case 'promo':
      return (
        <span>
          <strong>{what.promo.id}</strong>: {targetName(what.target)}
          {OwnedByGuess.has(what.target.type) && (
            <span className="block text-muted">Unless the customer already owns it, then the next promo.</span>
          )}
        </span>
      )
    case 'built-in':
      return <span>Its own: {targetName(what.target)}</span>
    case 'nothing':
      return <span className="text-muted">Nothing: {what.reason}</span>
  }
}

/**
 * Targets whose showing depends on what the customer owns beyond the card, which the dashboard cannot
 * know: a pack, a bundle, Own the Store and a kind's page. The card is taken as a member's only thing.
 */
const OwnedByGuess: ReadonlySet<string> = new Set(['pack', 'bundle', 'own_the_store', 'category'])

const Viewers: { viewer: Viewer; label: string }[] = [
  { viewer: 'guest', label: 'A guest' },
  { viewer: 'member', label: 'A member' },
]

/**
 * What is live in [config], the published document, now: each placement's switch and what it shows
 * a guest and a member (the first promo that passes, dates applied, as the preview reads the app's
 * checks), read from the base document, with what of its targeting can change that; then the promos
 * running and those scheduled, and the conditions, overrides and experiments the document holds.
 */
export function LiveNow({ config, servedAs }: { config: JsonObject; servedAs: string }) {
  const [now] = useState(() => Date.now())
  const promos = promosOf(config)
  const running = promos.filter((promo) => promoStatus(promo, now) === 'live')
  const scheduled = promos.filter((promo) => promoStatus(promo, now) === 'scheduled')
  const targeted = hasTargeting(config)
  return (
    <>
      <Card title="Live now">
        <p className="mb-4 text-sm text-muted">
          What each placement shows now from {servedAs}, the document the app is served, to a customer who owns nothing
          but, for a member, the card. The dashboard cannot know the rest, which the app checks on the device: a
          customer who put a promo away, or who owns what it is about, is shown the next one, and a pack the store does
          not stock is passed over.
        </p>
        {targeted && (
          <p className="mb-4 text-sm text-muted">
            This is the base document, before any condition or experiment: what an install that matches no condition and
            is in no experiment is served, with each promo counted whatever its conditions. The last column names what
            can change it for some installs.
          </p>
        )}
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-left">
            <caption className="sr-only">What each placement shows now</caption>
            <thead>
              <tr>
                {['Placement', 'Switch', ...Viewers.map((each) => each.label), ...(targeted ? ['Can change'] : [])].map(
                  (heading) => (
                    <th key={heading} scope="col" className="border-b-3 border-ink px-3 py-2 text-sm font-bold">
                      {heading}
                    </th>
                  ),
                )}
              </tr>
            </thead>
            <tbody>
              {Placements.map((placement) => (
                <tr key={placement} className="align-top odd:bg-white even:bg-paper">
                  <th scope="row" className="px-3 py-2 text-sm font-bold">
                    {PlacementMetadata[placement].title}
                  </th>
                  <td className="px-3 py-2 text-sm">
                    <SwitchState config={config} placement={placement} />
                  </td>
                  {Viewers.map(({ viewer }) => (
                    <td key={viewer} className="px-3 py-2 text-sm">
                      <ShownText shown={shown(config, placement, { viewer, now })} />
                    </td>
                  ))}
                  {targeted && (
                    <td className="px-3 py-2 text-sm">
                      <TargetingText lines={placementTargeting(config, placement)} />
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
      <Card title="Promos">
        <div className="grid gap-6 md:grid-cols-2">
          <PromoList
            title="Running"
            empty="None running now."
            promos={running}
            detail={(promo) => (typeof promo.to === 'string' ? `until ${showInstant(promo.to)}` : 'no end')}
          />
          <PromoList
            title="Scheduled"
            empty="None scheduled."
            promos={scheduled}
            detail={(promo) => (typeof promo.from === 'string' ? `from ${showInstant(promo.from)}` : '')}
          />
        </div>
      </Card>
      {targeted && (
        <Card title="Targeting">
          <p className="mb-3 text-sm text-muted">
            The conditions, overrides and experiments of the stored document, which the api resolves for each install
            before it is sent. Edit them on{' '}
            <Link to="/conditions" className="underline">
              Conditions
            </Link>
            ,{' '}
            <Link to="/placements" className="underline">
              Placements
            </Link>{' '}
            and{' '}
            <Link to="/experiments" className="underline">
              Experiments
            </Link>
            , and see what one install is served in{' '}
            <Link to="/experiments" hash={SimulatorAnchor} className="underline">
              the simulator
            </Link>
            .
          </p>
          <pre
            tabIndex={0}
            aria-label="The targeting, as JSON"
            className="max-h-[40vh] overflow-auto rounded-xs border-2 border-ink bg-paper p-4 text-sm leading-5"
          >
            {JSON.stringify(
              { conditions: config.conditions, overrides: config.overrides, experiments: config.experiments },
              null,
              2,
            )}
          </pre>
        </Card>
      )}
    </>
  )
}

function TargetingText({ lines }: { lines: TargetingLine[] }) {
  if (lines.length === 0) return <span className="text-muted">Nothing</span>
  return (
    <ul className="flex flex-col gap-1">
      {lines.map((line) => (
        <li key={lineText(line)}>
          {line.text}{' '}
          {line.names.map((name, at) => (
            <span key={name.kind === 'experiment' ? name.key : name.id}>
              {at > 0 && ', '}
              <NameLink name={name} />
            </span>
          ))}
        </li>
      ))}
    </ul>
  )
}

/** A condition, an experiment or a promo the overview names, as a link to where it is edited. */
function NameLink({ name }: { name: TargetingName }) {
  switch (name.kind) {
    case 'condition':
      return (
        <Link to="/conditions" search={{ id: name.id }} className="underline">
          {name.id}
        </Link>
      )
    case 'experiment':
      return (
        <Link to="/experiments" search={{ key: name.key }} className="underline">
          {name.key}
        </Link>
      )
    case 'promo':
      return (
        <Link to="/promos" search={{ id: name.id }} className="underline">
          {name.id}
        </Link>
      )
  }
}

export function SwitchState({ config, placement }: { config: JsonObject; placement: Placement }) {
  const on = placementEnabled(config, placement)
  return (
    <span className="flex flex-wrap items-center gap-2">
      <Tag tone={on ? 'teal' : 'white'}>{on ? 'On' : 'Off'}</Tag>
      {placementEntry(config, placement) === undefined && <span className="text-muted">app's default</span>}
    </span>
  )
}

function PromoList({
  title,
  empty,
  promos,
  detail,
}: {
  title: string
  empty: string
  promos: (JsonObject & { id: string })[]
  detail: (promo: JsonObject) => string
}) {
  return (
    <div className="flex flex-col gap-2">
      <h3 className="font-bold">{title}</h3>
      {promos.length === 0 ? (
        <p className="text-sm text-muted">{empty}</p>
      ) : (
        <ul className="flex flex-col gap-1.5">
          {promos.map((promo) => (
            <li key={promo.id} className="text-sm">
              <strong>{promo.id}</strong>:{' '}
              {typeof promo.target === 'string' ? describeTarget(promo.target) : 'no target'}
              {detail(promo) === '' ? '' : `, ${detail(promo)}`}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
