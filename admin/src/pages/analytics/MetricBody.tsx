import type {
  AnalyticsBreakdownBody,
  AnalyticsCohortBody,
  AnalyticsFunnelBody,
  AnalyticsTableBody,
  AnalyticsTilesBody,
  AnalyticsTimeseriesBody,
} from '@pocketvcr/shared'
import { NoValue } from '../../lib/format'
import { describeChange, formatValue, keyLabel } from './words'

const Empty = () => <p className="text-muted">Nothing was counted in this window.</p>

const cell = 'border-b border-ink/20 px-2 py-1 text-sm'
const head = 'border-b-3 border-ink px-2 py-1 text-left text-sm font-bold'

/**
 * Numbers, each over what it was in the window before.
 */
export function Tiles({ body }: { body: AnalyticsTilesBody }) {
  return (
    <dl className="grid grid-cols-[repeat(auto-fill,minmax(150px,1fr))] gap-4">
      {body.tiles.map((tile) => {
        const compared = describeChange(tile.value, tile.previous, tile.unit)
        return (
          <div key={tile.key} className="flex flex-col gap-1">
            <dt className="text-sm text-muted">{keyLabel(tile.key)}</dt>
            <dd className="font-display text-2xl leading-7">{formatValue(tile.value, tile.unit)}</dd>
            {compared !== null && <dd className="text-sm text-muted">{compared} on the window before</dd>}
          </div>
        )
      })}
    </dl>
  )
}

/**
 * The series' colours, in order, each with a pattern of its own in the legend's words.
 */
const SeriesColours = ['fill-teal', 'fill-magenta', 'fill-ink']
const LegendColours = ['bg-teal', 'bg-magenta', 'bg-ink']

const ChartHeight = 120

/**
 * A bar a day for each series, drawn for the eye, with the same numbers in a table for a screen
 * reader and for anyone who opens it.
 */
export function Timeseries({ body }: { body: AnalyticsTimeseriesBody }) {
  const most = Math.max(1, ...body.series.flatMap((series) => series.values))
  const days = body.buckets.length
  if (days === 0 || body.series.every((series) => series.values.every((value) => value === 0))) return <Empty />
  const slot = 100 / days
  const bar = (slot * 0.8) / body.series.length
  return (
    <div className="flex flex-col gap-2">
      <ul className="flex flex-wrap gap-4 text-sm">
        {body.series.map((series, index) => (
          <li key={series.key} className="flex items-center gap-2">
            <span aria-hidden="true" className={`inline-block h-3 w-3 border border-ink ${LegendColours[index % 3]}`} />
            {keyLabel(series.key)}: most {formatValue(Math.max(...series.values), series.unit)} a day
          </li>
        ))}
      </ul>
      <svg
        role="img"
        aria-label={`${body.series.map((series) => keyLabel(series.key)).join(' and ')}, a bar a day from ${body.buckets[0]} to ${body.buckets.at(-1)}`}
        viewBox={`0 0 100 ${ChartHeight}`}
        preserveAspectRatio="none"
        className="h-40 w-full border-b-3 border-ink"
      >
        {body.series.map((series, s) =>
          series.values.map((value, day) => {
            const height = (value / most) * (ChartHeight - 4)
            return (
              <rect
                key={`${series.key}-${body.buckets[day]}`}
                className={SeriesColours[s % 3]}
                x={day * slot + slot * 0.1 + s * bar}
                y={ChartHeight - height}
                width={bar}
                height={height}
              >
                <title>{`${body.buckets[day]}: ${formatValue(value, series.unit)} ${keyLabel(series.key).toLowerCase()}`}</title>
              </rect>
            )
          }),
        )}
      </svg>
      <div className="flex justify-between text-sm text-muted">
        <span>{body.buckets[0]}</span>
        <span>{body.buckets.at(-1)}</span>
      </div>
      <details>
        <summary className="cursor-pointer text-sm font-bold">The numbers</summary>
        <table className="mt-2 w-full border-collapse">
          <thead>
            <tr>
              <th scope="col" className={head}>
                Day
              </th>
              {body.series.map((series) => (
                <th key={series.key} scope="col" className={`${head} text-right`}>
                  {keyLabel(series.key)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {body.buckets.map((bucket, day) => (
              <tr key={bucket}>
                <th scope="row" className={`${cell} text-left font-medium`}>
                  {bucket}
                </th>
                {body.series.map((series) => (
                  <td key={series.key} className={`${cell} text-right`}>
                    {formatValue(series.values[day] ?? 0, series.unit)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </div>
  )
}

/**
 * Rows by a key, each with a bar of its first series against the largest.
 */
export function Breakdown({ body }: { body: AnalyticsBreakdownBody }) {
  const first = body.series[0]
  if (first === undefined || body.rows.length === 0) return <Empty />
  const most = Math.max(1, ...body.rows.map((row) => row.values[first.key] ?? 0))
  return (
    <table className="w-full border-collapse">
      <thead>
        <tr>
          <th scope="col" className={head}>
            <span className="sr-only">What</span>
          </th>
          {body.series.map((series) => (
            <th key={series.key} scope="col" className={`${head} text-right`}>
              {keyLabel(series.key)}
            </th>
          ))}
          <th scope="col" className={`${head} w-2/5`}>
            <span className="sr-only">Against the largest</span>
          </th>
        </tr>
      </thead>
      <tbody>
        {body.rows.map((row) => (
          <tr key={row.key}>
            <th scope="row" className={`${cell} text-left font-medium break-all`}>
              {row.key}
            </th>
            {body.series.map((series) => (
              <td key={series.key} className={`${cell} text-right`}>
                {formatValue(row.values[series.key] ?? 0, series.unit)}
              </td>
            ))}
            <td className={cell} aria-hidden="true">
              <div className="h-3 bg-teal" style={{ width: `${((row.values[first.key] ?? 0) / most) * 100}%` }} />
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

const share = (part: number, whole: number): string => (whole > 0 ? formatValue(part / whole, 'percent') : NoValue)

/**
 * Steps in order: how many devices reached each, of the first step and of the one before.
 */
export function Funnel({ body }: { body: AnalyticsFunnelBody }) {
  const first = body.steps[0]?.count ?? 0
  if (first === 0) return <Empty />
  return (
    <table className="w-full border-collapse">
      <thead>
        <tr>
          {['Step', 'Devices', 'Of the first', 'Of the one before'].map((heading, index) => (
            <th key={heading} scope="col" className={`${head} ${index === 0 ? '' : 'text-right'}`}>
              {heading}
            </th>
          ))}
          <th scope="col" className={`${head} w-1/3`}>
            <span className="sr-only">Against the first</span>
          </th>
        </tr>
      </thead>
      <tbody>
        {body.steps.map((step, index) => (
          <tr key={step.key}>
            <th scope="row" className={`${cell} text-left font-medium`}>
              {keyLabel(step.key)}
            </th>
            <td className={`${cell} text-right`}>{formatValue(step.count, 'count')}</td>
            <td className={`${cell} text-right`}>{share(step.count, first)}</td>
            <td className={`${cell} text-right`}>
              {index === 0 ? NoValue : share(step.count, body.steps[index - 1]?.count ?? 0)}
            </td>
            <td className={cell} aria-hidden="true">
              <div className="h-3 bg-magenta" style={{ width: `${Math.min(1, step.count / first) * 100}%` }} />
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

/**
 * The cell's ground, deeper the more of the cohort came back. The share is written in it too.
 */
const heat = (fraction: number): string =>
  fraction >= 0.5 ? 'bg-teal text-white' : fraction >= 0.25 ? 'bg-teal-light' : fraction > 0 ? 'bg-yellow' : ''

/**
 * A row a week of first open, a column a week after it, each the share of the cohort that was active.
 */
export function Cohort({ body }: { body: AnalyticsCohortBody }) {
  if (body.cohorts.every((cohort) => cohort.size === 0)) return <Empty />
  const weeks = Math.max(0, ...body.cohorts.map((cohort) => cohort.returned.length))
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-collapse">
        <thead>
          <tr>
            <th scope="col" className={head}>
              Week of
            </th>
            <th scope="col" className={`${head} text-right`}>
              New devices
            </th>
            {Array.from({ length: weeks }, (_, week) => (
              <th key={week} scope="col" className={`${head} text-right`}>
                {week === 0 ? 'That week' : `+${week}`}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {body.cohorts.map((cohort) => (
            <tr key={cohort.start}>
              <th scope="row" className={`${cell} text-left font-medium whitespace-nowrap`}>
                {cohort.start}
              </th>
              <td className={`${cell} text-right`}>{formatValue(cohort.size, 'count')}</td>
              {cohort.returned.map((returned, week) => (
                <td
                  key={week}
                  className={`${cell} text-right ${returned === null || cohort.size === 0 ? '' : heat(returned / cohort.size)}`}
                >
                  {returned === null ? '' : share(returned, cohort.size)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export function Table({ body }: { body: AnalyticsTableBody }) {
  if (body.rows.length === 0) return <Empty />
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-collapse">
        <thead>
          <tr>
            {body.columns.map((column) => (
              <th key={column.key} scope="col" className={`${head} ${column.unit === 'text' ? '' : 'text-right'}`}>
                {keyLabel(column.key)}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {body.rows.map((row, index) => (
            <tr key={index}>
              {body.columns.map((column) => {
                const value = row[column.key] ?? null
                return (
                  <td key={column.key} className={`${cell} ${column.unit === 'text' ? 'break-all' : 'text-right'}`}>
                    {typeof value === 'number' ? formatValue(value, column.unit) : (value ?? NoValue)}
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
