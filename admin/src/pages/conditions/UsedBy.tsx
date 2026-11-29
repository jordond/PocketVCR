import { Link } from '@tanstack/react-router'
import { type ConditionUsage, isUsed } from '../../lib/condition-draft'
import { placementOfPath } from '../../lib/override-draft'

/**
 * Returns the link's hash for the placement that owns the leaf `path`, or none.
 */
const anchorOf = (path: string): { hash?: string } => {
  const anchor = placementOfPath(path)
  return anchor === null ? {} : { hash: anchor }
}

/**
 * Lists where a condition is named in the draft: the promos shown only where it matches, the
 * leaves it overrides, and the experiments with it in their audience. Each links to the
 * screen that edits it.
 */
export function UsedBy({ usage }: { usage: ConditionUsage }) {
  if (!isUsed(usage)) {
    return <p className="text-sm text-muted">Nothing names it yet: no promo, override or experiment.</p>
  }
  return (
    <dl className="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-2 text-sm">
      {usage.promos.length > 0 && (
        <>
          <dt className="font-bold">Promos</dt>
          <dd>
            <ul className="flex flex-wrap gap-x-3 gap-y-1">
              {usage.promos.map(({ id, index }) => (
                <li key={`${index}-${id}`}>
                  <Link to="/promos" search={{ id }} className="underline">
                    {id}
                  </Link>
                </li>
              ))}
            </ul>
          </dd>
        </>
      )}
      {usage.overrides.length > 0 && (
        <>
          <dt className="font-bold">Overrides</dt>
          <dd>
            <ul className="flex flex-col gap-1">
              {usage.overrides.map((path) => (
                <li key={path}>
                  <Link to="/placements" {...anchorOf(path)} className="underline">
                    <code>{path}</code>
                  </Link>
                </li>
              ))}
            </ul>
          </dd>
        </>
      )}
      {usage.experiments.length > 0 && (
        <>
          <dt className="font-bold">Experiments</dt>
          <dd>
            <ul className="flex flex-wrap gap-x-3 gap-y-1">
              {usage.experiments.map(({ key, index }) => (
                <li key={`${index}-${key}`}>
                  <Link to="/experiments" search={{ key }} className="underline">
                    {key}
                  </Link>
                </li>
              ))}
            </ul>
          </dd>
        </>
      )}
    </dl>
  )
}
