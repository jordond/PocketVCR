import { checkForPublish, mergeConfig } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import {
  diffDocuments,
  draftProblems,
  draftWarnings,
  problemsFromMessage,
  publishBody,
  rebase,
  reviewChanges,
  storedForm,
} from './draft'

const promo = (id: string, fields: Record<string, unknown> = {}) => ({
  id,
  target: 'card',
  placements: ['shelf_flyer'],
  tag: 'none',
  audience: 'anyone',
  dismissible: true,
  keepAfterTap: false,
  ...fields,
})

/** A document as the publish check writes it: every section there. */
const doc = (store: Record<string, unknown>, targeting: Record<string, unknown> = {}) => ({
  schema: 1,
  store: { placements: {}, promos: [], featured: [], ...store },
  conditions: [],
  overrides: {},
  experiments: [],
  ...targeting,
})

const guests = { id: 'guests', label: 'Guests', criteria: { member: false } }
const ios = { id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } }
const arm = (variant: string, min: number, max: number, fields: Record<string, unknown> = {}) => ({
  variant,
  percent: { min, max },
  ...fields,
})
const flyerTest = {
  key: 'flyer_after_tap',
  conditionIds: ['guests'],
  arms: [arm('put_away', 0, 50), arm('keep', 50, 100, { promos: { a: { keepAfterTap: true } } })],
}

describe('the diff', () => {
  test('names each changed leaf by its path, and nothing when the documents are the same', () => {
    const before = doc({ placements: { shelf_flyer: { enabled: true } } })
    const after = doc({ placements: { shelf_flyer: { enabled: false } } })

    expect(diffDocuments(before, before)).toEqual([])
    expect(diffDocuments(before, after)).toEqual([
      { path: 'store.placements.shelf_flyer.enabled', before: true, after: false },
    ])
  })

  test('matches promos by id: a changed field, an added and a removed promo, and the whole order when it moved', () => {
    const before = doc({ promos: [promo('a'), promo('b'), promo('c')] })
    const after = doc({ promos: [promo('c'), promo('a', { tag: 'new' }), promo('d')] })

    expect(diffDocuments(before, after)).toEqual([
      { path: 'store.promos[a].tag', before: 'none', after: 'new' },
      { path: 'store.promos[b]', before: promo('b'), after: undefined },
      { path: 'store.promos[d]', before: undefined, after: promo('d'), note: 'Position 3 of 3.' },
      { path: 'store.promos (order)', before: ['a', 'b', 'c'], after: ['c', 'a', 'd'] },
    ])
  })

  test('shows where an added promo stands and which it now beats, and the order when it went anywhere but last', () => {
    const before = doc({ promos: [promo('a'), promo('b', { placements: ['copy_ready'] }), promo('c')] })
    const after = doc({ promos: [promo('n'), ...before.store.promos] })

    expect(diffDocuments(before, after)).toEqual([
      {
        path: 'store.promos[n]',
        before: undefined,
        after: promo('n'),
        note: 'Position 1 of 4. Shown before a, c where they share a placement.',
      },
      { path: 'store.promos (order)', before: ['a', 'b', 'c'], after: ['n', 'a', 'b', 'c'] },
    ])
    expect(diffDocuments(before, doc({ promos: [...before.store.promos, promo('z')] }))).toEqual([
      { path: 'store.promos[z]', before: undefined, after: promo('z'), note: 'Position 4 of 4.' },
    ])
  })

  test('over nothing published, names each new placement and promo on a line of its own', () => {
    expect(
      diffDocuments({}, { store: { placements: { shelf_flyer: { enabled: false } }, promos: [promo('a')] } }),
    ).toEqual([
      { path: 'store.placements.shelf_flyer', before: undefined, after: { enabled: false } },
      { path: 'store.promos[a]', before: undefined, after: promo('a'), note: 'Position 1 of 1.' },
    ])
  })

  test('takes a key with an undefined value as absent', () => {
    expect(
      diffDocuments({ store: { featured: ['card'] } }, { store: { featured: ['card'], promos: undefined } }),
    ).toEqual([])
  })
})

describe('what a publish sends', () => {
  test('only the keys that changed, at any depth, lists whole', () => {
    const base = doc({ promos: [promo('a'), promo('b')], featured: ['card'] })
    const draft = doc({ promos: [promo('a', { tag: 'pick' }), promo('b')], featured: ['card'] })

    expect(publishBody(base, draft)).toEqual({ store: { promos: [promo('a', { tag: 'pick' }), promo('b')] } })
  })

  test('a key removed inside a placement as null, and a removed placement as null, never left out', () => {
    const base = doc({
      placements: { shelf_flyer: { enabled: false }, shelf_button: { enabled: true, style: 'foot' } },
    })
    const draft = doc({ placements: { shelf_button: { enabled: true } } })

    expect(publishBody(base, draft)).toEqual({
      store: { placements: { shelf_flyer: null, shelf_button: { style: null } } },
    })
  })

  test('nothing when the draft is the base, and a removed top-level key as null', () => {
    expect(publishBody(doc({}), doc({}))).toEqual({})
    expect(publishBody({ schema: 1, experiments: [] }, { schema: 1 })).toEqual({ experiments: null })
    expect(publishBody(doc({}), { schema: 1, store: doc({}).store })).toEqual({
      conditions: null,
      overrides: null,
      experiments: null,
    })
  })
})

describe('a publish, merged by the api over the base, stores the draft and nothing else', () => {
  const full = doc({
    placements: {
      shelf_button: { enabled: false, style: 'foot' },
      shelf_flyer: { enabled: false },
      copy_ready: { enabled: true },
    },
    promos: [promo('a', { from: '2026-12-01T00:00:00Z', to: '2026-12-15T00:00:00Z' }), promo('b'), promo('c')],
    featured: ['card', 'store'],
  })
  const store = full.store
  const { copy_ready: _copy, ...withoutCopy } = store.placements as Record<string, unknown>
  const { placements: _placements, ...withoutPlacements } = store
  const { store: _store, ...withoutStore } = full
  const placed = (placements: Record<string, unknown>) => ({ ...full, store: { ...store, placements } })
  const cases: [string, Record<string, unknown>, Record<string, unknown>][] = [
    ['a key removed inside a placement', full, placed({ ...store.placements, shelf_flyer: {} })],
    ["a style set back to the app's default", full, placed({ ...store.placements, shelf_button: { enabled: false } })],
    ['a placement removed', full, placed(withoutCopy)],
    ['every placement removed', full, { ...full, store: withoutPlacements }],
    ['the promos emptied', full, { ...full, store: { ...store, promos: [] } }],
    ['the promos reordered', full, { ...full, store: { ...store, promos: [promo('c'), store.promos[0], promo('b')] } }],
    ["a promo's dates removed", full, { ...full, store: { ...store, promos: [promo('a'), promo('b'), promo('c')] } }],
    ['the featured list emptied', full, { ...full, store: { ...store, featured: [] } }],
    ['the store removed', full, withoutStore],
    ['schema and experiments removed', full, { store }],
    ['everything removed', full, {}],
    [
      'a promo added first and a placement added',
      doc({}),
      doc({ placements: { store_top: { enabled: false } }, promos: [promo('n')] }),
    ],
    ['a first publish over nothing', {}, { store: { promos: [promo('n')], placements: { shelf_flyer: {} } } }],
    ...targetingCases(),
  ]

  test.each(cases)('%s', (_, base, draft) => {
    const stored = checkForPublish(mergeConfig(base, publishBody(base, draft)))
    if (!stored.ok) throw new Error(stored.message)

    expect(stored.config).toEqual(storedForm(draft))
    expect(reviewChanges(base, draft)).toEqual(diffDocuments(storedForm(base), stored.config))
  })

  test('a null for each key a draft can remove is accepted and reads as its default', () => {
    const removed = {
      schema: null,
      conditions: null,
      overrides: null,
      experiments: null,
      store: {
        featured: null,
        promos: null,
        placements: { shelf_button: { enabled: null, style: null }, shelf_flyer: null },
      },
    }

    expect(checkForPublish(mergeConfig(full, removed))).toEqual({
      ok: true,
      config: doc({ placements: { shelf_button: { enabled: true }, copy_ready: { enabled: true } } }),
      warnings: [],
    })
    expect(checkForPublish(mergeConfig(full, { store: null }))).toEqual({ ok: true, config: doc({}), warnings: [] })
  })

  test('the review shows a cleared field as the default it is stored as', () => {
    const base = doc({ placements: { shelf_flyer: { enabled: false } } })
    const draft = doc({ placements: { shelf_flyer: {} } })

    expect(reviewChanges(base, draft)).toEqual([
      { path: 'store.placements.shelf_flyer.enabled', before: false, after: true },
    ])
  })
})

describe('carrying a draft over a newer version', () => {
  const base = doc({ promos: [promo('a'), promo('b')], featured: ['card'] })
  const none = { deletedUnderneath: [], orders: [] }

  test('keeps both sides where they changed different things', () => {
    const mine = doc({ promos: [promo('a', { tag: 'new' }), promo('b')], featured: ['card'] })
    const theirs = doc({ promos: [promo('a'), promo('b', { audience: 'guest' })], featured: ['store'] })

    expect(rebase(base, mine, theirs)).toEqual({
      document: doc({ promos: [promo('a', { tag: 'new' }), promo('b', { audience: 'guest' })], featured: ['store'] }),
      clashes: [],
      ...none,
    })
  })

  test('keeps a promo either side added, in its place, and the order the draft gave', () => {
    const mine = doc({ promos: [promo('b'), promo('a'), promo('m')], featured: ['card'] })
    const theirs = doc({ promos: [promo('t'), promo('a'), promo('b')], featured: ['card'] })

    expect(rebase(base, mine, theirs).document).toEqual(
      doc({ promos: [promo('t'), promo('b'), promo('a'), promo('m')], featured: ['card'] }),
    )
  })

  test('drops a promo the draft deleted, and one the newer version deleted that the draft left alone', () => {
    const mine = doc({ promos: [promo('a')], featured: ['card'] })
    const theirs = doc({ promos: [promo('b')], featured: ['card'] })

    expect(rebase(base, mine, theirs)).toEqual({
      document: doc({ promos: [], featured: ['card'] }),
      clashes: [],
      ...none,
    })
  })

  test('names a promo the draft edited and the newer version deleted, and puts it back when kept', () => {
    const mine = doc({ promos: [promo('a', { tag: 'new' }), promo('b')], featured: ['card'] })
    const theirs = doc({ promos: [promo('b')], featured: ['card'] })

    expect(rebase(base, mine, theirs)).toEqual({
      document: doc({ promos: [promo('b')], featured: ['card'] }),
      clashes: ['store.promos[a]'],
      deletedUnderneath: [{ path: 'store.promos', id: 'a' }],
      orders: [],
    })
    expect(rebase(base, mine, theirs, ['a']).document).toEqual(
      doc({ promos: [promo('a', { tag: 'new' }), promo('b')], featured: ['card'] }),
    )
  })

  test('names an order both reordered differently, with both orders, and keeps the draft’s', () => {
    const three = doc({ promos: [promo('a'), promo('b'), promo('c')] })
    const mine = doc({ promos: [promo('c'), promo('a'), promo('b')] })
    const theirs = doc({ promos: [promo('b'), promo('a'), promo('c')] })

    expect(rebase(three, mine, theirs)).toEqual({
      document: mine,
      clashes: ['store.promos (order)'],
      deletedUnderneath: [],
      orders: [{ path: 'store.promos', mine: ['c', 'a', 'b'], theirs: ['b', 'a', 'c'] }],
    })
  })

  test('keeps the draft where both changed the same thing, and names the place', () => {
    const mine = doc({ promos: [promo('a', { tag: 'new' }), promo('b')], featured: ['own_the_store'] })
    const theirs = doc({ promos: [promo('a', { tag: 'back' }), promo('b')], featured: ['store'] })

    expect(rebase(base, mine, theirs)).toEqual({
      document: mine,
      clashes: ['store.promos[a].tag', 'store.featured'],
      ...none,
    })
  })
})

describe('the problems of a draft', () => {
  test('are the publish check’s, at the paths a form names its fields by', () => {
    expect(draftProblems(doc({ promos: [promo('a')] }))).toEqual([])
    expect(draftProblems(doc({ promos: [promo('a', { placements: [], target: 'pack:Laserdisc' })] }))).toEqual([
      { path: 'store.promos.0.target', message: 'pack:Laserdisc is not a store target this release knows' },
      { path: 'store.promos.0.placements', message: 'a promo names at least one placement' },
    ])
  })

  test('are read back out of the message of a 400 the same way', () => {
    const document = doc({ promos: [promo('a'), promo('a', { target: 'kind:discs' })], placements: { 'odd key': {} } })
    const checked = checkForPublish(document)
    if (checked.ok) throw new Error('published')

    expect(problemsFromMessage(checked.message)).toEqual(draftProblems(document))
  })

  test('keep a message with no path as a problem of the document', () => {
    expect(problemsFromMessage('Note is too long')).toEqual([{ path: '', message: 'Note is too long' }])
  })
})

/**
 * The cases of the merge mirror for the stored-only sections: `conditions` and `experiments` are lists,
 * sent whole; `overrides` is an object, merged key by key, so a removed override goes as `null`, which
 * the publish check reads as no override.
 */
function targetingCases(): [string, Record<string, unknown>, Record<string, unknown>][] {
  const overrides = {
    'store.placements.shelf_flyer.enabled': { ios: false, guests: true },
    'store.placements.shelf_button.style': { guests: 'foot' },
  }
  const targeted = {
    ...doc({ promos: [promo('a', { conditionIds: ['guests'] }), promo('b')] }),
    conditions: [ios, guests],
    overrides,
    experiments: [flyerTest],
  }
  const { conditions: _conditions, ...withoutConditions } = targeted
  const { overrides: _overrides, ...withoutOverrides } = targeted
  const { experiments: _experiments, ...withoutExperiments } = targeted
  const plain = { ...targeted.store, promos: [promo('a'), promo('b')] }
  const untargeted = { ...targeted, store: plain }
  return [
    ['conditions, overrides and an experiment added', doc({ promos: [promo('a'), promo('b')] }), targeted],
    [
      'one override of a leaf removed',
      targeted,
      { ...targeted, overrides: { ...overrides, 'store.placements.shelf_flyer.enabled': { ios: false } } },
    ],
    [
      'every override of a leaf removed',
      targeted,
      {
        ...targeted,
        overrides: { 'store.placements.shelf_flyer.enabled': overrides['store.placements.shelf_flyer.enabled'] },
      },
    ],
    ['the overrides emptied', targeted, { ...targeted, overrides: {} }],
    ['the overrides removed', targeted, withoutOverrides],
    [
      'an override value changed',
      targeted,
      { ...targeted, overrides: { ...overrides, 'store.placements.shelf_flyer.enabled': { ios: true, guests: true } } },
    ],
    ['the experiments emptied', targeted, { ...targeted, experiments: [] }],
    ['the experiments removed', targeted, withoutExperiments],
    [
      'an arm changed',
      targeted,
      { ...targeted, experiments: [{ ...flyerTest, arms: [arm('put_away', 0, 30), arm('keep', 30, 100)] }] },
    ],
    ['an experiment switched off', targeted, { ...targeted, experiments: [{ ...flyerTest, enabled: false }] }],
    [
      'the conditions and what names them removed',
      targeted,
      { ...withoutConditions, overrides: {}, experiments: [], store: plain },
    ],
    [
      'a promo no longer conditioned',
      targeted,
      { ...targeted, store: { ...targeted.store, promos: [promo('a'), promo('b')] } },
    ],
    ['the conditions reordered', targeted, { ...targeted, conditions: [guests, ios] }],
    ['every stored-only section removed', targeted, { schema: 1, store: plain }],
    ['every stored-only section emptied', targeted, { ...untargeted, conditions: [], overrides: {}, experiments: [] }],
  ]
}

describe('the problems of a draft, with the history', () => {
  test('hold the draft to the cap on experiment keys ever published', () => {
    const experiment = (key: string) => ({ key, arms: [arm('a', 0, 100)] })
    const ever = Array.from({ length: 40 }, (_, at) => `old${at}`)

    expect(draftProblems(doc({}, { experiments: [experiment('old1')] }), ever)).toEqual([])
    expect(draftProblems(doc({}, { experiments: [experiment('fresh')] }), ever)).toEqual([
      { path: 'experiments.0.key', message: expect.stringContaining('past the cap of 40 (40 so far)') },
    ])
  })
})

describe('the warnings of a draft', () => {
  test('are the publish check’s: two experiments that may share installs and change the same leaf', () => {
    const off = (key: string) => ({
      key,
      arms: [arm('off', 0, 100, { overrides: { 'store.placements.shelf_flyer.enabled': false } })],
    })

    expect(draftWarnings(doc({}, { experiments: [off('first'), off('second')] }))).toEqual([
      { path: 'experiments.1', message: expect.stringContaining('the later in the list, wins') },
    ])
    expect(draftWarnings(doc({}, { experiments: [off('first')] }))).toEqual([])
  })
})
