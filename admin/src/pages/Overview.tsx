import type { AdminStoredConfig } from '@pocketvcr/shared'
import { useQuery } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { StoredConfigQuery, versionQuery } from '../lib/queries'
import { SimulatorAnchor } from '../lib/simulator'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tag } from '../ui/Tag'
import { LiveNow } from './overview/LiveNow'

/**
 * `/`: the stored store display config as published. What each placement shows a guest and a member
 * now, the promos running and scheduled, then the version, when it was published, by whom and why,
 * and the document as JSON. Loading, nothing published and a failed read each have their own state.
 */
export function Overview() {
  const stored = useQuery(StoredConfigQuery)
  return (
    <div className="flex max-w-[960px] flex-col gap-8">
      <ScreenTitle>Store display</ScreenTitle>
      {stored.isPending ? (
        <p role="status" className="text-muted">
          Reading the stored config…
        </p>
      ) : stored.isError ? (
        <Card title="The config could not be read">
          <div role="alert" className="flex flex-col items-start gap-4">
            <p className="text-danger">{stored.error.message}</p>
            <Button onClick={() => void stored.refetch()}>Try again</Button>
          </div>
        </Card>
      ) : stored.data.version === null ? (
        <Card title="Nothing published yet">
          <p className="text-muted">
            The api serves the app's default until a version is published. Set the placements or make a promo, then
            review and publish from the bar at the foot of the page.
          </p>
        </Card>
      ) : (
        <Published stored={stored.data} />
      )}
    </div>
  )
}

function Published({ stored }: { stored: AdminStoredConfig }) {
  return (
    <>
      <Served stored={stored} />
      <ServedLiveNow stored={stored} />
      <p className="text-sm">
        What one install is served, conditions and experiments applied:{' '}
        <Link to="/conditions" hash={SimulatorAnchor} className="underline">
          the simulator
        </Link>
        .
      </p>
      <Card title="Newest version">
        <dl className="grid grid-cols-[max-content_1fr] gap-x-6 gap-y-2">
          <dt className="font-bold">Version</dt>
          <dd>
            <Tag>v{stored.version}</Tag>
          </dd>
          <dt className="font-bold">Published</dt>
          <dd>{stored.publishedAt === null ? 'Not recorded' : <PublishedAt at={stored.publishedAt} />}</dd>
          <dt className="font-bold">By</dt>
          <dd>{stored.actor ?? 'Not recorded'}</dd>
          <dt className="font-bold">Note</dt>
          <dd>{stored.note ?? 'None'}</dd>
          <dt className="font-bold">Experiment keys</dt>
          <dd>
            {stored.experimentKeys.keys.length} of {stored.experimentKeys.cap} experiment keys used
            <span className="block text-sm text-muted">
              Every key ever published, in any version. Each can stay on a customer as a RevenueCat attribute for good,
              so a retired key is reused only for the same test.
            </span>
          </dd>
        </dl>
      </Card>
      <Card title="The stored document">
        <pre
          aria-label="The stored document, as JSON"
          tabIndex={0}
          className="max-h-[60vh] overflow-auto rounded-xs border-2 border-ink bg-paper p-4 text-sm leading-5"
        >
          {JSON.stringify(stored.config, null, 2)}
        </pre>
      </Card>
    </>
  )
}

/**
 * Whether the app is served the newest version. KV, which serves, can be a version behind D1 when
 * its write failed after the row was appended; then this says so in words, not only in colour.
 */
function Served({ stored }: { stored: AdminStoredConfig }) {
  const { served, version } = stored
  if (served !== null && served.version === version) {
    return (
      <p role="status" className="flex items-center gap-3">
        <Tag tone="white">Live</Tag>
        The app is served v{version}, the newest version.
      </p>
    )
  }
  const serving = served === null ? 'the default document' : `v${served.version}`
  return (
    <div role="alert" className="rounded-xs border-3 border-ink bg-yellow p-4 shadow-sm">
      <p className="font-display text-base leading-[18px]">Not served yet</p>
      <p className="mt-1">
        v{version} is the newest version; the app is still served {serving}. Publishing again, or a rollback to v
        {version}, brings the served copy level.
      </p>
    </div>
  )
}

/**
 * "Live now" for the document the app is served: the newest version when KV holds it, the version KV
 * holds when it is behind, read for the purpose, or the app's default when KV holds none.
 */
function ServedLiveNow({ stored }: { stored: AdminStoredConfig }) {
  const servedVersion = stored.served?.version ?? null
  const behind = servedVersion !== null && servedVersion !== stored.version
  const older = useQuery({ ...versionQuery(servedVersion ?? 0), enabled: behind })
  if (servedVersion === null) return <LiveNow config={{}} servedAs="the app's default" />
  if (!behind) return <LiveNow config={stored.config} servedAs={`v${servedVersion}`} />
  if (older.isPending)
    return (
      <p role="status" className="text-muted">
        Reading v{servedVersion}, the version the app is served…
      </p>
    )
  if (older.isError) {
    return (
      <Card title="Live now">
        <div role="alert" className="flex flex-col items-start gap-4">
          <p className="text-danger">
            v{servedVersion} could not be read: {older.error.message}
          </p>
          <Button onClick={() => void older.refetch()}>Try again</Button>
        </div>
      </Card>
    )
  }
  return <LiveNow config={older.data.config} servedAs={`v${servedVersion}`} />
}

function PublishedAt({ at }: { at: number }) {
  const date = new Date(at)
  return <time dateTime={date.toISOString()}>{date.toLocaleString()}</time>
}
