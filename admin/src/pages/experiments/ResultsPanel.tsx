import { type AdminExperimentResults, ExperimentResultsState } from '@pocketvcr/shared'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { getExperimentResults } from '../../lib/api'
import { showInstant } from '../../lib/datetime'
import { resultsQuery } from '../../lib/queries'
import { showDay } from '../../lib/format'
import { noPurchases, type ResultRow, resultRows, showCount, showDollars, showRatio } from '../../lib/results'
import { Button } from '../../ui/Button'
import { Card } from '../../ui/Card'
import { Notice, Pending } from '../../ui/Notice'
import { Tag } from '../../ui/Tag'

const RevenueCatDashboard = 'https://app.revenuecat.com/'

/**
 * Where the split can be read by hand, whatever the api could read.
 */
function InRevenueCat({ attribute }: { attribute: string }) {
  return (
    <p className="text-sm">
      In RevenueCat the split is under Charts, Non-subscription purchases, segmented by the custom attribute{' '}
      <code>{attribute}</code>.{' '}
      <a className="underline" href={RevenueCatDashboard} target="_blank" rel="noreferrer">
        Open RevenueCat
      </a>
    </p>
  )
}

/**
 * Each state but `ok`: what it means and what to do, in the operator's words.
 */
const Failure: Record<
  Exclude<ExperimentResultsState, 'ok'>,
  { tone: 'warning' | 'error'; title: string; body: (results: AdminExperimentResults) => ReactNode }
> = {
  not_connected: {
    tone: 'warning',
    title: 'RevenueCat is not connected',
    body: () => (
      <p>
        The api has no RevenueCat key or project id, so it reads nothing. They are set as docs/admin.md says under
        "Setup steps": a key that can read charts, pushed as a Worker secret, and the project id in the api's
        wrangler.jsonc.
      </p>
    ),
  },
  no_segment: {
    tone: 'warning',
    title: 'RevenueCat has no split by this experiment yet',
    body: () => (
      <p>
        RevenueCat offers no segment for the attribute exp_&lt;key&gt;. That may be because no customer in production
        carries it yet (its charts count production purchases only), or because RevenueCat does not offer a custom
        attribute as a segment to the api at all, which no call has confirmed yet: step 3 of the results under "Setup
        steps" in docs/admin.md settles it.
      </p>
    ),
  },
  unmatched: {
    tone: 'warning',
    title: 'RevenueCat split the purchases under no arm',
    body: () => (
      <p>
        RevenueCat split the purchases by the attribute, but under values that are none of this experiment's variants,
        so the api cannot tell which arm is which. Compare the split in RevenueCat with the variants above.
      </p>
    ),
  },
  unauthorized: {
    tone: 'error',
    title: "RevenueCat refused the api's key",
    body: () => (
      <p>
        The key may have been revoked or lack the charts_metrics:charts:read permission, or the RevenueCat plan may not
        include the Charts API. Check the plan, or make a new key and push it, as docs/admin.md says under "Setup
        steps".
      </p>
    ),
  },
  rate_limited: {
    tone: 'warning',
    title: 'RevenueCat asked to wait',
    body: ({ retryAfterSeconds }) => (
      <p>
        Its charts allow 25 calls a minute for the whole project.{' '}
        {retryAfterSeconds === null ? 'Try again in a minute.' : `Try again in ${retryAfterSeconds} seconds.`}
      </p>
    ),
  },
  upstream: {
    tone: 'error',
    title: 'RevenueCat did not answer as expected',
    body: () => <p>It did not answer, or answered in a shape the api does not read. Try again later.</p>,
  },
}

/**
 * The results of a published experiment (docs/admin.md, "Results"): per arm, purchases with a bar,
 * revenue, new customers and purchases per new customer, over the window the api read, with when it
 * was read and a Refresh. Every state the api answers is drawn with what to do. The bars are an SVG
 * drawn with attributes and classes, since the content security policy refuses inline styles.
 */
export function ResultsPanel({ experimentKey }: { experimentKey: string }) {
  const client = useQueryClient()
  const query = useQuery(resultsQuery(experimentKey))
  const refresh = useMutation({
    mutationFn: () => getExperimentResults(experimentKey, true),
    onSuccess: (data) => client.setQueryData(resultsQuery(experimentKey).queryKey, data),
  })
  const attribute = `exp_${experimentKey}`
  const results = query.data

  return (
    <Card title="Results">
      <div className="flex flex-col gap-4">
        <p className="max-w-[720px] text-sm text-muted">
          Purchases split by the arm the app reported to RevenueCat as {attribute}. Production purchases only: a sandbox
          purchase never shows. RevenueCat's numbers lag by hours, and its latest days may be incomplete. No test of
          significance is computed: a difference between small numbers means nothing.
        </p>
        {query.isPending && <Pending>Reading the results from RevenueCat…</Pending>}
        {query.isError && (
          <Notice
            tone="error"
            title="The results could not be read"
            action={<Button onClick={() => void query.refetch()}>Try again</Button>}
          >
            <p>{query.error.message}</p>
          </Notice>
        )}
        {results !== undefined && (
          <>
            {results.state === ExperimentResultsState.Ok ? (
              <Results results={results} />
            ) : waitedOut(results) ? null : (
              <Notice tone={Failure[results.state].tone} title={Failure[results.state].title}>
                {Failure[results.state].body(results)}
              </Notice>
            )}
            <Fetched results={results} />
          </>
        )}
        {(results !== undefined || query.isError) && (
          <div className="flex flex-wrap items-center gap-3">
            <Button variant="outline" small disabled={refresh.isPending} onClick={() => refresh.mutate()}>
              {refresh.isPending ? 'Refreshing…' : 'Refresh'}
            </Button>
            {refresh.isError && <p className="text-sm text-danger">{refresh.error.message}</p>}
          </div>
        )}
        <InRevenueCat attribute={attribute} />
      </div>
    </Card>
  )
}

/**
 * A refresh refused with nothing kept: the api's own minute, answered with no call to RevenueCat.
 */
const waitedOut = (results: AdminExperimentResults) => results.refreshLimited && !results.cached

function Fetched({ results }: { results: AdminExperimentResults }) {
  const ok = results.state === ExperimentResultsState.Ok
  return (
    <div role="status" className="flex flex-col gap-1 text-sm">
      <p>
        {showDay(results.window.from)} to {showDay(results.window.to)}, UTC.{' '}
        {ok &&
          results.refreshFailed === null &&
          `Read from RevenueCat ${showInstant(results.fetchedAt)}${results.cached ? ', a copy the api kept' : ''}.`}
        {ok &&
          results.refreshFailed !== null &&
          `Showing the copy read ${showInstant(results.fetchedAt)}; the refresh after it was ${
            results.refreshFailed.state === 'rate_limited' || results.refreshFailed.state === 'unauthorized'
              ? 'refused'
              : 'not read'
          }: ${Failure[results.refreshFailed.state].title} (${showInstant(results.refreshFailed.fetchedAt)}).`}
        {!ok &&
          results.cached &&
          `The api holds this answer for a short while before asking RevenueCat again (asked ${showInstant(results.fetchedAt)}).`}
      </p>
      {results.refreshLimited && (
        <p className="text-muted">
          {results.cached
            ? 'Refreshed less than a minute ago, so this is the copy the api kept.'
            : 'Refreshed less than a minute ago, and the api has nothing kept to show. Try again in a minute.'}
        </p>
      )}
    </div>
  )
}

function Results({ results }: { results: AdminExperimentResults }) {
  if (noPurchases(results)) {
    return (
      <Notice title="No purchases yet">
        <p>RevenueCat counts no purchase in any arm over these days.</p>
      </Notice>
    )
  }
  const rows = resultRows(results)
  return (
    <div className="flex flex-col gap-2">
      {results.incompleteFrom !== null && (
        <p className="flex items-center gap-2 text-sm">
          <Tag>Incomplete</Tag>
          RevenueCat marks the days from {showDay(results.incompleteFrom)} as not complete yet.
        </p>
      )}
      <table className="w-full border-collapse text-left text-sm">
        <caption className="sr-only">Purchases per arm</caption>
        <thead>
          <tr className="border-b-3 border-ink">
            <th scope="col" className="py-2 pr-3">
              Arm
            </th>
            <th scope="col" className="py-2 pr-3">
              Purchases
            </th>
            <th scope="col" className="w-1/4 py-2 pr-3">
              <span className="sr-only">Purchases as a bar</span>
            </th>
            <th scope="col" className="py-2 pr-3">
              Revenue (USD, gross)
            </th>
            <th scope="col" className="py-2 pr-3">
              New customers
            </th>
            <th scope="col" className="py-2">
              Purchases per new customer
            </th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <Row key={row.variant ?? '(no arm)'} row={row} />
          ))}
        </tbody>
      </table>
      {results.other !== null && (
        <p className="text-sm text-muted">
          In no arm counts customers with no value for this experiment (the app had not reported an arm for them), a
          value that is no arm (an arm since renamed), and what RevenueCat put in its own Other.
        </p>
      )}
    </div>
  )
}

function Row({ row }: { row: ResultRow }) {
  const name = row.variant ?? 'In no arm'
  return (
    <tr className="border-b border-muted">
      <th scope="row" className="py-2 pr-3 font-display font-normal break-all">
        {name}
      </th>
      <td className="py-2 pr-3">{showCount(row.purchases)}</td>
      <td className="py-2 pr-3">
        <svg viewBox="0 0 100 4" preserveAspectRatio="none" aria-hidden="true" className="h-4 w-full">
          <rect width="100" height="4" className="fill-paper" />
          <rect width={row.bar} height="4" className={row.variant === null ? 'fill-muted' : 'fill-teal'} />
        </svg>
      </td>
      <td className="py-2 pr-3">{showDollars(row.revenue)}</td>
      <td className="py-2 pr-3">{showCount(row.customers)}</td>
      <td className="py-2">{showRatio(row.perCustomer)}</td>
    </tr>
  )
}
