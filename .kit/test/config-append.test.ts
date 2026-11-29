// `kit config` appends a version through `wrangler d1 execute`, which takes no bound values, so it
// writes the api's two statements again with the values spelled into them. This holds the two
// together: the api's repository, run against a D1 that records what it is handed, with its values
// put in as SQLite literals, must give exactly the text kit sends.
import { describe, expect, mock, test } from 'bun:test'
import path from 'node:path'
import { Stores } from '../commands/config'
import * as shared from '../../packages/shared/src/index'

const root = path.join(import.meta.dir, '..', '..')

// The api's modules import the shared package by name, which only api/'s install resolves, and kit's
// tests run with packages/shared installed alone.
void mock.module('@pocketvcr/shared', () => shared)

type Bound = string | number | null
type Statement = { sql: string; params: Bound[] }

/**
 * A D1 that records each statement it is handed, bound values and all, and answers `version`.
 */
function recordingD1(statements: Statement[], version: number) {
  return {
    prepare: (sql: string) => ({
      bind: (...params: Bound[]) => {
        const statement = { sql, params }
        statements.push(statement)
        return statement
      },
    }),
    batch: (batch: Statement[]) =>
      Promise.resolve(batch.map((_, index) => ({ results: index === batch.length - 1 ? [{ version }] : [] }))),
  }
}

/**
 * `statement` with each `?` replaced by its value as a SQLite literal, as kit writes them.
 */
function spelledOut({ sql, params }: Statement): string {
  const values = [...params]
  return sql.replace(/\?/g, () => {
    const value = values.shift()
    if (value === undefined) throw new Error(`more placeholders than values in ${sql}`)
    if (value === null) return 'NULL'
    return typeof value === 'number' ? String(value) : `'${value.replace(/'/g, "''")}'`
  })
}

type HistoryRepo = {
  appendIfNewest(
    data: unknown,
    author: { actor: string | null; note: string | null; createdAt: number },
    at: { eventType: string; base: number },
  ): Promise<number | null>
}

async function apiRepo(db: unknown): Promise<HistoryRepo> {
  const module = path.join(root, 'api/src/features/config/remote-config.history.repo.ts')
  const { D1RemoteConfigHistoryRepo } = (await import(module)) as {
    D1RemoteConfigHistoryRepo: new (db: unknown) => HistoryRepo
  }
  return new D1RemoteConfigHistoryRepo(db)
}

describe('appending a version', () => {
  test.each([
    ['a note', 'flyer off for the launch'],
    ['a note with a quote in it', "the shelf's flyer, off"],
    ['no note', null],
  ])('with %s, kit sends the api’s statements with their values spelled out', async (_, note) => {
    const document = { schema: 1, store: { featured: ["o'clock"] } }
    const author = { actor: 'cli:kit', note, createdAt: 1_700_000_000_000 }
    const at = { eventType: shared.AdminAuditEvent.ConfigPublish, base: 4 }

    const statements: Statement[] = []
    const appended = await (await apiRepo(recordingD1(statements, 5))).appendIfNewest(document, author, at)

    const stores = new Stores(path.join(root, 'api'), shared, false)
    const sent: string[] = []
    stores.query = <T>(sql: string): Promise<T[]> => {
      sent.push(sql)
      return Promise.resolve([{ version: 5 }] as T[])
    }
    const written = await stores.appendIfNewest(document, author, at)

    expect([appended, written]).toEqual([5, 5])
    expect(sent).toEqual([statements.map(spelledOut).join('; ')])
  })
})
