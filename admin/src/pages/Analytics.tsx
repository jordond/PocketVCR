import {
  type AdminAnalyticsMetric,
  type AnalyticsMetricId,
  AnalyticsMetricIds,
  AnalyticsMetrics,
  type AnalyticsPage,
  AnalyticsPages,
  type AnalyticsPlatform,
  AnalyticsPlatforms,
  type AnalyticsRange,
  AnalyticsRanges,
} from '@pocketvcr/shared'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { getAnalyticsMetric } from '../lib/api'
import { showInstant } from '../lib/datetime'
import { analyticsQuery } from '../lib/queries'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Notice, Pending } from '../ui/Notice'
import { ScreenTitle } from '../ui/ScreenTitle'
import { Tabs } from '../ui/Tabs'
import { Breakdown, Cohort, Funnel, Table, Tiles, Timeseries } from './analytics/MetricBody'
import { MetricWords, PageWords, PlatformWords, RangeWords } from './analytics/words'

type Search = { page: AnalyticsPage; range: AnalyticsRange; platform: AnalyticsPlatform }

/** The metrics of each page, in the order the registry lists them. */
const metricsOf = (page: AnalyticsPage): AnalyticsMetricId[] =>
  AnalyticsMetricIds.filter((id) => AnalyticsMetrics[id].page === page)

/** The kinds that are wide: they take the whole row, and the rest sit two to a row. */
const Wide = new Set(['tiles', 'timeseries', 'cohort', 'table'])

/**
 * `/analytics`: the usage counts the app sends (docs/admin.md, "Analytics"), a page a tab, each card
 * one metric the api computes and caches. Devices are analytics IDs: random, one an install, and
 * gone when its switch goes off.
 */
export function Analytics({
  page,
  range,
  platform,
  onChange,
}: Search & { onChange: (change: Partial<Search>) => void }) {
  const client = useQueryClient()
  const refresh = () =>
    void Promise.all(
      metricsOf(page).map(async (id) => {
        const fresh = await getAnalyticsMetric(id, range, platform, true)
        client.setQueryData(analyticsQuery(id, range, platform).queryKey, fresh)
      }),
    ).catch(() => client.invalidateQueries({ queryKey: ['analytics'] }))
  return (
    <div className="flex max-w-[1100px] flex-col gap-6">
      <ScreenTitle>Analytics</ScreenTitle>
      <p className="max-w-[70ch] text-muted">
        Counts of what is used, from the installs whose Usage counts switch is on. A device is a random ID of its own,
        never the Support ID. Days are UTC, and today is part of a day.
      </p>
      <div className="flex flex-wrap items-end gap-6">
        <Choice
          label="Over"
          value={range}
          options={AnalyticsRanges}
          words={RangeWords}
          onChange={(next) => onChange({ range: next })}
        />
        <Choice
          label="Platform"
          value={platform}
          options={AnalyticsPlatforms}
          words={PlatformWords}
          onChange={(next) => onChange({ platform: next })}
        />
        <Button variant="outline" onClick={refresh}>
          Count again
        </Button>
      </div>
      <Tabs
        label="Pages"
        tabs={AnalyticsPages.map((each) => ({ value: each, label: PageWords[each] }))}
        value={page}
        onChange={(next) => onChange({ page: next })}
      >
        <div className="grid gap-6 md:grid-cols-2">
          {metricsOf(page).map((id) => (
            <MetricCard key={id} id={id} range={range} platform={platform} />
          ))}
        </div>
        {page === 'overview' && (
          <p className="mt-6 max-w-[70ch] text-sm text-muted">
            A past day’s number can fall after the fact: switching Usage counts off erases that install’s counts, and
            counts older than 25 months are deleted. A card is counted again at most every quarter of an hour.
          </p>
        )}
      </Tabs>
    </div>
  )
}

function Choice<T extends string>({
  label,
  value,
  options,
  words,
  onChange,
}: {
  label: string
  value: T
  options: readonly T[]
  words: Record<T, string>
  onChange: (value: T) => void
}) {
  return (
    <fieldset className="flex flex-col gap-1">
      <legend className="text-sm font-bold">{label}</legend>
      <div className="flex flex-wrap gap-2">
        {options.map((option) => (
          <button
            key={option}
            type="button"
            aria-pressed={option === value}
            onClick={() => onChange(option)}
            className="rounded-full border-3 border-ink bg-white px-3 py-1 text-sm font-bold aria-pressed:bg-yellow aria-pressed:shadow-sm"
          >
            {words[option]}
          </button>
        ))}
      </div>
    </fieldset>
  )
}

function MetricCard({
  id,
  range,
  platform,
}: {
  id: AnalyticsMetricId
  range: AnalyticsRange
  platform: AnalyticsPlatform
}) {
  const metric = useQuery(analyticsQuery(id, range, platform))
  const { title, note } = MetricWords[id]
  return (
    <Card title={title} className={Wide.has(AnalyticsMetrics[id].kind) ? 'md:col-span-2' : ''}>
      <div className="flex flex-col gap-3">
        {note !== undefined && <p className="text-sm text-muted">{note}</p>}
        {metric.isPending ? (
          <Pending>Counting…</Pending>
        ) : metric.isError ? (
          <Notice
            tone="error"
            title="This could not be counted"
            action={<Button onClick={() => void metric.refetch()}>Try again</Button>}
          >
            <p>{metric.error.message}</p>
          </Notice>
        ) : (
          <Body body={metric.data} />
        )}
      </div>
    </Card>
  )
}

function Body({ body }: { body: AdminAnalyticsMetric }) {
  // Only a counted metric says when it was counted: the two RevenueCat could not give do not.
  if (!('generatedAt' in body)) {
    return body.kind === 'not_connected' ? (
      <Notice title="RevenueCat is not connected">
        <p>The api has no REVENUECAT_API_KEY, so it reads no charts. The counts on this page do not need it.</p>
      </Notice>
    ) : (
      <Notice tone="warning" title="RevenueCat did not answer">
        <p>{body.reason ?? 'The charts could not be read.'}</p>
      </Notice>
    )
  }
  return (
    <>
      {body.kind === 'tiles' && <Tiles body={body} />}
      {body.kind === 'timeseries' && <Timeseries body={body} />}
      {body.kind === 'breakdown' && <Breakdown body={body} />}
      {body.kind === 'funnel' && <Funnel body={body} />}
      {body.kind === 'cohort' && <Cohort body={body} />}
      {body.kind === 'table' && <Table body={body} />}
      <p className="text-xs text-muted">
        Counted <time dateTime={new Date(body.generatedAt).toISOString()}>{showInstant(body.generatedAt)}</time>
        {body.cached ? ', from the cache' : ''}
      </p>
    </>
  )
}
