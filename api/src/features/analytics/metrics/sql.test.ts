import { describe, expect, test } from 'vitest'
import { EventTable } from '../../events/events.repo'
import { type Clause, identifier, int, join, prop, propIs, sql } from './sql'

describe('the metrics’ SQL', () => {
  test('binds every value put into a template, and splices a clause in with its own values', () => {
    const clause = sql`SELECT COUNT(*) FROM ${identifier(EventTable)} WHERE ${propIs('outcome', 'done')} AND ts < ${5}`

    expect(clause).toEqual({
      sql: `SELECT COUNT(*) FROM ${EventTable} WHERE json_extract(props, ?) = ? AND ts < ?`,
      params: ['$.outcome', 'done', 5],
    })
  })

  test('keeps a request’s text out of the SQL, even where it looks like SQL', () => {
    const key = "x') OR 1 = 1 --"

    expect(prop(key, 'f')).toEqual({ sql: 'json_extract(f.props, ?)', params: [`$.${key}`] })
  })

  test.each(['events', 'event; DROP TABLE event', 'g', '', 'sqlite_master'])(
    'refuses %j as a name, which only the allow-list may supply',
    (name) => {
      expect(() => identifier(name)).toThrow('not a name the metrics write into SQL')
    },
  )

  test('lets the table and the join aliases through as names', () => {
    expect([EventTable, 'e', 'f'].map((name) => identifier(name).sql)).toEqual([EventTable, 'e', 'f'])
  })

  test('joins clauses with their values in order', () => {
    expect(join([sql`a = ${1}`, sql`b = ${'two'}`], ' AND ')).toEqual({ sql: 'a = ? AND b = ?', params: [1, 'two'] })
  })

  test('takes as a clause only what the template made', () => {
    // @ts-expect-error text the template did not make is not a clause
    const forged: Clause = { sql: '1 = 1', params: [] }
    // @ts-expect-error a separator other than the two the metrics use
    const either = join([sql`a`, sql`b`], ' OR ')

    expect([forged.sql, either.sql]).toEqual(['1 = 1', 'a OR b'])
  })

  test.each([1.5, Number.NaN, Number.POSITIVE_INFINITY, 2 ** 60])('refuses %d as an integer constant', (value) => {
    expect(() => int(value)).toThrow('not an integer')
  })
})
