import { readdirSync, readFileSync } from 'node:fs'
import { describe, expect, test } from 'vite-plus/test'
import type { ConfigFacts } from './conditions'
import { StoredFixturesDirectory } from './contract'
import { checkForPublish } from './publish-config'
import { resolveRemoteConfig } from './resolve-config'
import { readStoredRemoteConfig } from './stored-config'

// The stored documents and what each request must be served of them (docs/api.md, "The contract").
// The api's contract test publishes the same files and asks its Worker for each case.
const directory = new URL(`../../../${StoredFixturesDirectory}/`, import.meta.url)
const read = (name: string): unknown => JSON.parse(readFileSync(new URL(name, directory), 'utf8'))

type Case = { facts: ConfigFacts; at: string; served: unknown; matched: string[]; arms: unknown[] }

const documents = readdirSync(directory)
  .filter((name) => name.endsWith('.json') && !name.endsWith('.cases.json'))
  .sort()

describe('the stored fixtures', () => {
  test('are there, each beside its cases', () => {
    expect(documents).toEqual(['served-shape.json', 'targeted.json'])
    for (const name of documents) expect(readdirSync(directory)).toContain(name.replace(/\.json$/, '.cases.json'))
  })

  test.each(documents)('%s passes the publish check', (name) => {
    expect(checkForPublish(read(name)).ok).toBe(true)
  })

  test.each(documents)('%s resolves each case as its cases say', (name) => {
    const stored = readStoredRemoteConfig(read(name))
    const cases = read(name.replace(/\.json$/, '.cases.json')) as Case[]

    expect(cases.length).toBeGreaterThan(0)
    for (const { facts, at, served, matched, arms } of cases) {
      const resolved = resolveRemoteConfig(stored, facts, Date.parse(at))
      // Through JSON, as the Worker sends it: an absent field and an undefined one are the same.
      expect(JSON.parse(JSON.stringify(resolved.config))).toEqual(served)
      expect(resolved.matched).toEqual(matched)
      expect(resolved.experiments).toEqual(arms)
    }
  })

  test.each(documents)('%s resolves as it does once published, defaults filled in', (name) => {
    const published = checkForPublish(read(name))
    if (!published.ok) throw new Error(published.message)
    const cases = read(name.replace(/\.json$/, '.cases.json')) as Case[]

    for (const { facts, at, served } of cases) {
      const resolved = resolveRemoteConfig(readStoredRemoteConfig(published.config), facts, Date.parse(at))
      expect(JSON.parse(JSON.stringify(resolved.config))).toEqual(served)
    }
  })
})
