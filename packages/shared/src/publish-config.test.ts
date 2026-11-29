import { readdirSync, readFileSync } from 'node:fs'
import { describe, expect, test } from 'vite-plus/test'
import { FixturesDirectory } from './contract'
import { checkForPublish } from './publish-config'
import { DefaultRemoteConfig, RemoteConfig } from './remote-config'

const promo = (fields: Record<string, unknown> = {}) => ({
  id: 'p',
  target: 'card',
  placements: ['shelf_flyer'],
  ...fields,
})

/**
 * Returns what a passing check gives for `served`, a document in the served shape: no
 * targeting, no warning.
 */
const published = (served: RemoteConfig) => ({
  ok: true,
  config: { ...served, conditions: [], overrides: {} },
  warnings: [],
})

/**
 * Returns the refusal message for `document`. Fails the test when the document passes.
 */
function refusal(document: unknown): string {
  const result = checkForPublish(document)
  if (result.ok) throw new Error(`published ${JSON.stringify(result.config)}`)
  return result.message
}

describe('checkForPublish passes', () => {
  test('an empty document, as the default with every field filled', () => {
    expect(checkForPublish({})).toEqual(published(DefaultRemoteConfig))
  })

  test('a full document, in the served shape', () => {
    const document = {
      schema: 1,
      store: {
        placements: { shelf_button: { enabled: true, style: 'foot' }, store_top: { enabled: false } },
        promos: [
          promo({
            id: 'a',
            target: 'pack:HorrorSleeves',
            tag: 'new',
            from: '2026-12-01T00:00:00Z',
            to: '2026-12-15T00:00:00Z',
          }),
          promo({ id: 'b', target: 'bundle:sleeves', audience: 'guest', dismissible: false }),
        ],
        featured: ['pack:Camcorder', 'own_the_store'],
      },
      experiments: [],
    }

    const result = checkForPublish(document)

    expect(result).toEqual(published(RemoteConfig.parse(document)))
  })

  test('a promo shown only on the store top', () => {
    expect(checkForPublish({ store: { promos: [promo({ placements: ['store_top'] })] } }).ok).toBe(true)
  })

  test('an absent, null or empty experiments list, as an empty one', () => {
    for (const experiments of [undefined, null, []]) {
      expect(checkForPublish({ experiments })).toEqual(published(DefaultRemoteConfig))
    }
  })

  test('nulls, as the defaults, and a null placement as no entry', () => {
    const result = checkForPublish({
      schema: null,
      store: { placements: { shelf_flyer: null, copy_ready: { enabled: null } }, promos: [promo({ tag: null })] },
      experiments: null,
    })

    expect(result).toEqual(
      published(RemoteConfig.parse({ store: { placements: { copy_ready: {} }, promos: [promo()] } })),
    )
  })
})

describe('checkForPublish names each problem at its path', () => {
  test('one problem a field, with the keys and list indexes down to it', () => {
    const result = checkForPublish({
      store: { promos: [promo(), promo({ id: 'q', target: 'pack:Laserdisc', tag: 'hot' })] },
    })
    if (result.ok) throw new Error('published')

    expect(result.problems).toEqual([
      { path: ['store', 'promos', 1, 'target'], message: 'pack:Laserdisc is not a store target this release knows' },
      { path: ['store', 'promos', 1, 'tag'], message: expect.stringContaining('hot is not a tag') },
    ])
  })
})

describe('checkForPublish refuses', () => {
  test.each([
    ['an unknown top-level key', { rollout: { percent: 10 } }, 'rollout'],
    ['an unknown store key', { store: { banner: {} } }, 'banner'],
    ['an unknown promo key', { store: { promos: [promo({ headline: 'Hi' })] } }, 'headline'],
    ['an unknown placement field', { store: { placements: { shelf_flyer: { colour: 'red' } } } }, 'colour'],
    [
      'an unknown placement',
      { store: { placements: { shelf_sign: { enabled: true } } } },
      'shelf_sign is not a placement',
    ],
    [
      'an unknown promo placement',
      { store: { promos: [promo({ placements: ['shelf_sign'] })] } },
      'shelf_sign is not a placement',
    ],
    ['an unknown tag', { store: { promos: [promo({ tag: 'hot' })] } }, 'hot is not a tag'],
    ['an unknown audience', { store: { promos: [promo({ audience: 'staff' })] } }, 'staff is not an audience'],
    [
      'an unknown promo target',
      { store: { promos: [promo({ target: 'pack:Laserdisc' })] } },
      'pack:Laserdisc is not a store target',
    ],
    [
      'a pack that comes with the app',
      { store: { promos: [promo({ target: 'pack:Rental' })] } },
      'pack:Rental is not a store target',
    ],
    ['an unknown featured target', { store: { featured: ['kind:discs'] } }, 'kind:discs is not a store target'],
    [
      'a style a placement does not know',
      { store: { placements: { shelf_button: { style: 'poster' } } } },
      'poster is not a style of shelf_button',
    ],
    [
      'a style on a placement with none',
      { store: { placements: { shelf_flyer: { style: 'poster' } } } },
      'shelf_flyer has no styles',
    ],
    ['a promo with no id', { store: { promos: [{ target: 'card' }] } }, 'promos[0].id'],
    [
      'a promo id used twice',
      { store: { promos: [promo(), promo({ target: 'store' })] } },
      'p is the id of an earlier promo',
    ],
    [
      'a window that ends before it starts',
      { store: { promos: [promo({ from: '2026-12-15T00:00:00Z', to: '2026-12-01T00:00:00Z' })] } },
      'is not after from',
    ],
    [
      'an empty window',
      { store: { promos: [promo({ from: '2026-12-01T00:00:00Z', to: '2026-12-01T00:00:00Z' })] } },
      'is not after from',
    ],
    ['an instant that is not one', { store: { promos: [promo({ from: 'tomorrow' })] } }, 'ISO-8601'],
    ['month 13', { store: { promos: [promo({ from: '2026-13-01T00:00:00Z' })] } }, 'not an instant that exists'],
    ['hour 24', { store: { promos: [promo({ to: '2026-12-01T24:00:00Z' })] } }, 'not an instant that exists'],
    ['30 February', { store: { promos: [promo({ from: '2026-02-30T00:00:00Z' })] } }, 'not an instant that exists'],
    ['second 60', { store: { promos: [promo({ from: '2026-12-01T00:00:60Z' })] } }, 'not an instant that exists'],
    [
      'a 10-digit fraction',
      { store: { promos: [promo({ from: '2026-12-01T00:00:00.1234567891Z' })] } },
      'not an instant that exists',
    ],
    [
      'an offset past 18:00',
      { store: { promos: [promo({ from: '2026-12-01T00:00:00+19:00' })] } },
      'not an instant that exists',
    ],
    ['a field of the wrong type', { store: { placements: { shelf_flyer: { enabled: 'no' } } } }, 'enabled'],
    ['a later schema', { schema: 2 }, 'schema 1 only'],
    [
      'a promo that leaves out its placements',
      { store: { promos: [{ id: 'p', target: 'card' }] } },
      'names the placements it shows on',
    ],
    [
      'a promo with null placements',
      { store: { promos: [promo({ placements: null })] } },
      'names the placements it shows on',
    ],
    ['a promo with no placements', { store: { promos: [promo({ placements: [] })] } }, 'at least one placement'],
    [
      'an experiment assignment, which the server writes',
      { experiments: [{ key: 'flyer_after_tap', variant: 'keep' }] },
      'this is an assignment, { key, variant }, which the server writes for each install',
    ],
    ['a document that is not an object', [1], 'object'],
  ])('%s', (_, document, expected) => {
    expect(refusal(document)).toContain(expected)
  })

  test.each(['constructor', 'toString', 'hasOwnProperty', '__proto__'])(
    'a placement key the prototype has, %s, as an unknown placement',
    (key) => {
      const document = JSON.parse(`{"store":{"placements":{"${key}":{"style":"x"}}}}`) as unknown

      expect(refusal(document)).toContain(`${key} is not a placement`)
    },
  )

  test('naming every problem at once, each with its path', () => {
    const message = refusal({ store: { promos: [promo({ tag: 'hot', audience: 'staff' })], featured: ['nope'] } })

    expect(message).toContain('store.promos[0].tag')
    expect(message).toContain('store.promos[0].audience')
    expect(message).toContain('store.featured[0]')
  })
})

// Checks which contract fixtures an operator could publish as they stand. The api's contract test
// publishes these and checks each is served as its expected document.
describe('the contract fixtures', () => {
  const directory = new URL(`../../../${FixturesDirectory}/`, import.meta.url)
  const fixtures = readdirSync(directory)
    .filter((name) => name.endsWith('.json') && !name.endsWith('.expected.json') && name !== 'schema.json')
    .sort()

  // full.json assigns an experiment, which only the server writes, and nulls.json has a promo with null
  // placements: both refused.
  test('the valid ones are the default and the empty', () => {
    const valid = fixtures.filter(
      (name) => checkForPublish(JSON.parse(readFileSync(new URL(name, directory), 'utf8'))).ok,
    )

    expect(valid).toEqual(['default.json', 'empty.json'])
  })
})
