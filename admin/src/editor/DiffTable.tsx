import type { Change } from '../lib/draft'
import { isObject } from '../lib/json'

function Value({ value }: { value: unknown }) {
  if (value === undefined) return <span className="text-muted italic">Not set</span>
  if (isObject(value) || (Array.isArray(value) && value.some((item) => typeof item === 'object'))) {
    return <pre className="text-sm leading-5 whitespace-pre-wrap break-all">{JSON.stringify(value, null, 2)}</pre>
  }
  return <code className="text-sm break-all">{typeof value === 'string' ? value : JSON.stringify(value)}</code>
}

/**
 * Whether one path equals the other or contains it: `store.promos[a]` contains
 * `store.promos[a].tag`.
 */
const overlaps = (a: string, b: string): boolean => {
  const within = (outer: string, inner: string) =>
    inner === outer || inner.startsWith(`${outer}.`) || inner.startsWith(`${outer}[`)
  return within(a, b) || within(b, a)
}

/**
 * Shows a diff as a table: each change's path, the value before and the value after. `marked`
 * lists paths to flag with the words of `markLabel`, for example where a newer version and the
 * draft changed the same thing. A row is flagged when its path equals a marked path, contains
 * one or sits inside one.
 */
export function DiffTable({
  changes,
  caption,
  marked = [],
  markLabel = '',
}: {
  changes: Change[]
  caption: string
  marked?: string[]
  markLabel?: string
}) {
  if (changes.length === 0) return <p className="text-muted">No differences.</p>
  return (
    <div className="max-h-[50vh] overflow-auto rounded-xs border-2 border-ink">
      <table className="w-full border-collapse text-left">
        <caption className="sr-only">{caption}</caption>
        <thead className="sticky top-0 bg-paper">
          <tr>
            <th scope="col" className="border-b-2 border-ink px-3 py-2 text-sm font-bold">
              Where
            </th>
            <th scope="col" className="border-b-2 border-ink px-3 py-2 text-sm font-bold">
              Before
            </th>
            <th scope="col" className="border-b-2 border-ink px-3 py-2 text-sm font-bold">
              After
            </th>
          </tr>
        </thead>
        <tbody>
          {changes.map((change) => (
            <tr key={change.path} className="align-top odd:bg-white even:bg-paper/50">
              <th scope="row" className="px-3 py-2 text-sm font-bold break-all">
                <code>{change.path}</code>
                {marked.some((path) => overlaps(path, change.path)) && (
                  <span className="mt-1 block text-danger">
                    <span aria-hidden="true">✖ </span>
                    {markLabel}
                  </span>
                )}
              </th>
              <td className="px-3 py-2 text-muted">
                <Value value={change.before} />
              </td>
              <td className="px-3 py-2">
                <Value value={change.after} />
                {change.note !== undefined && <p className="mt-1 text-sm font-bold">{change.note}</p>}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
