import { readdirSync, readFileSync } from 'node:fs'
import { describe, expect, test } from 'vite-plus/test'
import { FixturesDirectory, GeneratedFixtures } from './contract'
import { Audiences, parseRemoteConfig, Placements, PromoTags, RemoteConfig } from './remote-config'
import { parseTarget } from './store-target'

// Checks the served document's contract with the app. The app's RemoteConfigContractTest reads the
// same files and asserts the same outcomes.
const directory = new URL(`../../../${FixturesDirectory}/`, import.meta.url)
const read = (name: string): string => readFileSync(new URL(name, directory), 'utf8')

/**
 * Lists every document fixture: every file that is neither generated nor an expected outcome.
 */
const fixtures = readdirSync(directory)
  .filter((name) => name.endsWith('.json') && !name.endsWith('.expected.json') && name !== 'schema.json')
  .sort()

/**
 * Returns what the app reads from a document: each placement's switch and the promos it can name.
 * Null when the app cannot read the document.
 */
function outcome(config: RemoteConfig | null) {
  if (config === null) return null
  return {
    document: config,
    placements: Object.fromEntries(Placements.map((key) => [key, config.store.placements[key]?.enabled ?? true])),
    promos: config.store.promos
      .filter(
        (promo) => parseTarget(promo.target) !== null && (Audiences as readonly string[]).includes(promo.audience),
      )
      .map((promo) => ({
        id: promo.id,
        target: promo.target,
        tag: (PromoTags as readonly string[]).includes(promo.tag) ? promo.tag : 'none',
        audience: promo.audience,
      })),
  }
}

describe('the generated fixtures', () => {
  test.each(Object.entries(GeneratedFixtures))(
    '%s is what the schema writes: run `kit config fixtures`',
    (name, render) => {
      expect(read(name)).toBe(render())
    },
  )
})

describe('every fixture', () => {
  test('there is one beside each kind of awkward document', () => {
    expect(fixtures).toEqual(
      expect.arrayContaining([
        'awkward-instant.json',
        'default.json',
        'empty.json',
        'full.json',
        'later-schema.json',
        'malformed.json',
        'not-an-object.json',
        'nulls.json',
        'unknown-audience.json',
        'unknown-keys.json',
        'unknown-placement.json',
        'unknown-tag.json',
        'unknown-target.json',
        'wrong-type.json',
      ]),
    )
  })

  test.each(fixtures)('%s reads as its expected outcome', (name) => {
    const config = parseRemoteConfig(JSON.parse(read(name)))
    const expected: unknown = JSON.parse(read(name.replace(/\.json$/, '.expected.json')))

    // Round-trips through JSON, as the app writes it back, so an absent field
    // equals an undefined one.
    expect(JSON.parse(JSON.stringify(outcome(config)))).toEqual(expected)
  })

  test.each(fixtures.filter((name) => name !== 'not-an-object.json'))('%s parses without falling back', (name) => {
    expect(RemoteConfig.safeParse(JSON.parse(read(name))).success).toBe(true)
  })

  test('not-an-object.json cannot be read', () => {
    expect(parseRemoteConfig(JSON.parse(read('not-an-object.json')))).toBeNull()
  })
})
