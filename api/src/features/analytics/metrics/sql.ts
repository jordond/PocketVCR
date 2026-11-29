import type { EventName } from '@pocketvcr/shared'
import { EventTable } from '../../events/events.repo'
import type { Span } from '../analytics.window'
import type { MetricContext } from './metric'

type Param = string | number

declare const madeHere: unique symbol

/**
 * Holds SQL text and the values it binds, in order. Only `sql`, `identifier`, `int` and
 * `join` make one, so any text that reaches SQLite unbound comes from the templates or from
 * what they let through.
 */
export type Clause = { readonly sql: string; readonly params: readonly Param[]; readonly [madeHere]: true }

const clause = (text: string, params: readonly Param[]): Clause => ({ sql: text, params }) as Clause

const isClause = (value: Param | Clause): value is Clause => typeof value === 'object'

/**
 * Builds SQL from a template. Binds every interpolated value as a parameter, except a `Clause`,
 * whose text is spliced in with its own parameters. A value therefore never becomes SQL text. Only
 * the template's own text does, plus what `identifier` and `int` let through.
 */
export function sql(strings: TemplateStringsArray, ...values: readonly (Param | Clause)[]): Clause {
  let text = strings[0] ?? ''
  const params: Param[] = []
  values.forEach((value, index) => {
    if (isClause(value)) {
      text += value.sql
      params.push(...value.params)
    } else {
      text += '?'
      params.push(value)
    }
    text += strings[index + 1] ?? ''
  })
  return clause(text, params)
}

export const nothing: Clause = sql``

export function join(clauses: readonly Clause[], separator: ', ' | ' AND '): Clause {
  return clause(
    clauses.map((each) => each.sql).join(separator),
    clauses.flatMap((each) => each.params),
  )
}

/**
 * Lists the names the metrics write into SQL as text, since SQLite binds values, not names: the
 * events table and the aliases of its self-joins. Anything else is refused.
 */
const Identifiers: readonly string[] = [EventTable, 'e', 'f']

export type Alias = 'e' | 'f'

export function identifier(name: string): Clause {
  if (!Identifiers.includes(name)) throw new Error(`not a name the metrics write into SQL: ${JSON.stringify(name)}`)
  return clause(name, [])
}

/**
 * Writes an integer constant as SQL text. It is not bound, so `ts / 86400000` stays an integer
 * division whatever type a bound number would reach SQLite as.
 */
export function int(value: number): Clause {
  if (!Number.isSafeInteger(value)) throw new Error(`not an integer: ${value}`)
  return clause(String(value), [])
}

export const eventTable = identifier(EventTable)

const qualified = (alias?: Alias): Clause => (alias === undefined ? nothing : sql`${identifier(alias)}.`)

/**
 * Selects the rows of `names` in `span` on the window's platform that also meet `where`, never a
 * debug build's. `alias` qualifies the columns in a join.
 */
export function within(
  { window }: MetricContext,
  span: Span,
  names: readonly EventName[] = [],
  where: Clause = nothing,
  alias?: Alias,
): Clause {
  const q = qualified(alias)
  const parts = [sql`${q}debug = 0`, sql`${q}ts >= ${span.start}`, sql`${q}ts < ${span.end}`]
  if (names.length > 0)
    parts.unshift(
      sql`${q}name IN (${join(
        names.map((name) => sql`${name}`),
        ', ',
      )})`,
    )
  if (window.platform !== 'all') parts.push(sql`${q}platform = ${window.platform}`)
  if (where !== nothing) parts.push(where)
  return join(parts, ' AND ')
}

/**
 * Reads the property `key` from a row's `props`. The JSON path is bound.
 */
export const prop = (key: string, alias?: Alias): Clause => sql`json_extract(${qualified(alias)}props, ${`$.${key}`})`

export const propIs = (key: string, value: string, alias?: Alias): Clause => sql`${prop(key, alias)} = ${value}`

/**
 * Selects the devices whose first open fell in `span`: an `app_opened` on day zero.
 */
export const newDevices = (context: MetricContext, span: Span): Clause =>
  sql`SELECT DISTINCT install FROM ${eventTable} WHERE ${within(context, span, ['app_opened'], propIs('days', '0'))}`

export async function all<T>({ db }: MetricContext, query: Clause): Promise<T[]> {
  return (
    await db
      .prepare(query.sql)
      .bind(...query.params)
      .all<T>()
  ).results
}

export async function one({ db }: MetricContext, query: Clause): Promise<number> {
  const row = await db
    .prepare(query.sql)
    .bind(...query.params)
    .first<{ n: number | null }>()
  return row?.n ?? 0
}

export const devices = (
  context: MetricContext,
  span: Span,
  names: readonly EventName[] = [],
  where: Clause = nothing,
): Promise<number> =>
  one(context, sql`SELECT COUNT(DISTINCT install) AS n FROM ${eventTable} WHERE ${within(context, span, names, where)}`)

export const events = (
  context: MetricContext,
  span: Span,
  names: readonly EventName[],
  where: Clause = nothing,
): Promise<number> =>
  one(context, sql`SELECT COUNT(*) AS n FROM ${eventTable} WHERE ${within(context, span, names, where)}`)

export const share = (part: number, whole: number): number | null => (whole > 0 ? part / whole : null)
