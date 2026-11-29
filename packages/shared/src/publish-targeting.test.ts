import { describe, expect, test } from 'vite-plus/test'
import { mergeConfig } from './merge-config'
import { checkForPublish } from './publish-config'

const promo = (id: string, fields: Record<string, unknown> = {}) => ({
  id,
  target: 'card',
  placements: ['shelf_flyer'],
  ...fields,
})

const guests = { id: 'guests', label: 'Guests', criteria: { member: false } }
const members = { id: 'members', label: 'Members', criteria: { member: true } }
const ios = { id: 'ios-1-2', label: 'iOS 1.2 and up', criteria: { platforms: ['ios'], minVersion: '1.2' } }

const arms = (left: Record<string, unknown> = {}, right: Record<string, unknown> = {}) => [
  { variant: 'put_away', percent: { min: 0, max: 50 }, ...left },
  { variant: 'keep', percent: { min: 50, max: 100 }, ...right },
]

/**
 * A full example: a condition, an override, an experiment with an audience, a promo patch.
 */
const example = {
  store: { promos: [promo('horror-launch', { conditionIds: ['guests'] })] },
  conditions: [ios, guests],
  overrides: { 'store.placements.shelf_flyer.enabled': { 'ios-1-2': false } },
  experiments: [
    {
      key: 'flyer_after_tap',
      conditionIds: ['guests'],
      arms: arms(
        {},
        {
          overrides: { 'store.placements.shelf_button.style': 'foot' },
          promos: { 'horror-launch': { keepAfterTap: true } },
        },
      ),
    },
  ],
}

function stored(document: unknown) {
  const result = checkForPublish(document)
  if (!result.ok) throw new Error(result.message)
  return result
}

/**
 * Returns the problems of `document`. Fails the test when the document passes.
 */
function problems(document: unknown) {
  const result = checkForPublish(document)
  if (result.ok) throw new Error(`published ${JSON.stringify(result.config)}`)
  return result.problems.map(({ path, message }) => ({ path: path.join('.'), message }))
}

describe('checkForPublish passes the stored sections', () => {
  test('the full example, kept as written', () => {
    const { config, warnings } = stored(example)

    expect(config.conditions).toEqual(example.conditions)
    expect(config.overrides).toEqual(example.overrides)
    expect(config.experiments).toEqual(example.experiments)
    expect(config.store.promos[0]?.conditionIds).toEqual(['guests'])
    expect(warnings).toEqual([])
  })

  test('a null override, or a null condition of one, as no override; and an empty list of conditionIds as none', () => {
    const merged = mergeConfig(example, {
      overrides: {
        'store.placements.shelf_flyer.enabled': { 'ios-1-2': null },
        'store.placements.copy_ready.enabled': null,
      },
      store: { promos: [promo('horror-launch', { conditionIds: [] })] },
    })

    const { config } = stored(merged)
    expect(config.overrides).toEqual({})
    expect(config.store.promos[0]?.conditionIds).toBeUndefined()
  })

  test('null sections, as empty ones', () => {
    const { config } = stored(
      mergeConfig(example, { conditions: null, overrides: null, experiments: null, store: { promos: [promo('a')] } }),
    )

    expect(config.conditions).toEqual([])
    expect(config.overrides).toEqual({})
    expect(config.experiments).toEqual([])
  })

  test('arms that leave gaps between them', () => {
    expect(
      stored({ experiments: [{ key: 'gap', arms: [{ variant: 'a', percent: { min: 10, max: 20 } }] }] }).config
        .experiments,
    ).toHaveLength(1)
  })
})

describe('checkForPublish warns, and still passes', () => {
  const flyerOff = (key: string, conditionIds?: string[]) => ({
    key,
    ...(conditionIds === undefined ? {} : { conditionIds }),
    arms: [
      { variant: 'off', percent: { min: 0, max: 100 }, overrides: { 'store.placements.shelf_flyer.enabled': false } },
    ],
  })

  test('when two enabled experiments that may share installs change the same leaf', () => {
    const { warnings } = stored({ experiments: [flyerOff('first'), flyerOff('second')] })

    expect(warnings).toEqual([
      {
        path: ['experiments', 1],
        message:
          'second and first may share installs and both change store.placements.shelf_flyer.enabled: for an install in both, second, the later in the list, wins',
      },
    ])
  })

  test('not when their audiences cannot meet, or one is disabled', () => {
    expect(
      stored({
        conditions: [guests, members],
        experiments: [flyerOff('first', ['guests']), flyerOff('second', ['members'])],
      }).warnings,
    ).toEqual([])
    expect(stored({ experiments: [{ ...flyerOff('first'), enabled: false }, flyerOff('second')] }).warnings).toEqual([])
  })
})

describe('checkForPublish refuses, naming the path', () => {
  const experiment = (fields: Record<string, unknown>) => ({ experiments: [{ key: 'k', arms: arms(), ...fields }] })
  const condition = (criteria: Record<string, unknown>) => ({ conditions: [{ id: 'c', label: 'C', criteria }] })

  test.each<[string, unknown, string, string]>([
    ['a condition id that is not a slug', { conditions: [{ ...guests, id: 'Guests' }] }, 'conditions.0.id', 'slug'],
    ['a condition with no label', { conditions: [{ id: 'c', criteria: {} }] }, 'conditions.0.label', ''],
    ['two conditions with one id', { conditions: [guests, guests] }, 'conditions.1.id', 'ids are unique'],
    ['a criterion this release does not know', condition({ signedIn: true }), 'conditions.0.criteria', 'signedIn'],
    [
      'a build bound on two platforms',
      condition({ platforms: ['ios', 'android'], minBuild: 3 }),
      'conditions.0.criteria.minBuild',
      'exactly one platform',
    ],
    [
      'a build bound on no platform',
      condition({ maxBuild: 3 }),
      'conditions.0.criteria.maxBuild',
      'exactly one platform',
    ],
    [
      'a version range that descends',
      condition({ minVersion: '1.10', maxVersion: '1.9' }),
      'conditions.0.criteria.maxVersion',
      'below minVersion',
    ],
    [
      'a build range that descends',
      condition({ platforms: ['ios'], minBuild: 9, maxBuild: 3 }),
      'conditions.0.criteria.maxBuild',
      'below minBuild',
    ],
    [
      'a percent range that descends',
      condition({ percent: { min: 60, max: 40 } }),
      'conditions.0.criteria.percent',
      'above percent.max',
    ],
    ['a percent bound past 100', condition({ percent: { min: 0, max: 101 } }), 'conditions.0.criteria.percent.max', ''],
    [
      'a window that ends before it starts',
      condition({ from: '2026-12-02T00:00:00Z', to: '2026-12-01T00:00:00Z' }),
      'conditions.0.criteria.to',
      'not after from',
    ],
    [
      'an instant that does not exist',
      condition({ from: '2026-02-30T00:00:00Z' }),
      'conditions.0.criteria.from',
      'exists',
    ],
    [
      'a version that is not dotted numbers',
      condition({ minVersion: '1.2-beta' }),
      'conditions.0.criteria.minVersion',
      'a version',
    ],
    [
      'a platform this release does not name',
      condition({ platforms: ['web'] }),
      'conditions.0.criteria.platforms.0',
      'not a platform',
    ],
    [
      'a promo naming a condition that is not there',
      { store: { promos: [promo('a', { conditionIds: ['nobody'] })] } },
      'store.promos.0.conditionIds.0',
      'not the id of a condition',
    ],
    [
      'an override naming a condition that is not there',
      { overrides: { 'store.placements.shelf_flyer.enabled': { nobody: false } } },
      'overrides.store.placements.shelf_flyer.enabled.nobody',
      'not the id of a condition',
    ],
    [
      'an override of a path that is not a leaf',
      { conditions: [guests], overrides: { 'store.promos': { guests: [] } } },
      'overrides.store.promos.guests',
      'not a leaf',
    ],
    [
      'an override of a placement this release does not name',
      { conditions: [guests], overrides: { 'store.placements.banner.enabled': { guests: false } } },
      'overrides.store.placements.banner.enabled.guests',
      'not a leaf',
    ],
    [
      'an override value of the wrong type',
      { conditions: [guests], overrides: { 'store.placements.shelf_flyer.enabled': { guests: 'no' } } },
      'overrides.store.placements.shelf_flyer.enabled.guests',
      'true or false',
    ],
    [
      'an override style its placement does not know',
      { conditions: [guests], overrides: { 'store.placements.shelf_button.style': { guests: 'ribbon' } } },
      'overrides.store.placements.shelf_button.style.guests',
      'not a style of shelf_button',
    ],
    [
      'an experiment audience naming a condition that is not there',
      experiment({ conditionIds: ['nobody'] }),
      'experiments.0.conditionIds.0',
      'not the id of a condition',
    ],
    [
      'an experiment key that is not a slug',
      experiment({ key: 'Flyer Test' }),
      'experiments.0.key',
      'lower-case words',
    ],
    [
      'an experiment key too long for its RevenueCat attribute',
      experiment({ key: 'k'.repeat(37) }),
      'experiments.0.key',
      'at most 36',
    ],
    [
      'two experiments with one key',
      {
        experiments: [
          { key: 'k', arms: arms() },
          { key: 'k', arms: arms() },
        ],
      },
      'experiments.1.key',
      'keys are unique',
    ],
    ['an experiment with no arms', experiment({ arms: [] }), 'experiments.0.arms', 'at least one arm'],
    [
      'two arms with one variant',
      experiment({
        arms: [
          { variant: 'a', percent: { min: 0, max: 50 } },
          { variant: 'a', percent: { min: 50, max: 100 } },
        ],
      }),
      'experiments.0.arms.1.variant',
      'variants are unique',
    ],
    [
      'an arm that holds no bucket',
      experiment({ arms: [{ variant: 'a', percent: { min: 50, max: 50 } }] }),
      'experiments.0.arms.0.percent.max',
      'at least one bucket',
    ],
    [
      'arms that overlap',
      experiment({
        arms: [
          { variant: 'a', percent: { min: 0, max: 60 } },
          { variant: 'b', percent: { min: 50, max: 100 } },
        ],
      }),
      'experiments.0.arms.1.percent.min',
      'do not overlap',
    ],
    [
      'arms that descend',
      experiment({
        arms: [
          { variant: 'a', percent: { min: 50, max: 100 } },
          { variant: 'b', percent: { min: 0, max: 50 } },
        ],
      }),
      'experiments.0.arms.1.percent.min',
      'arms ascend',
    ],
    [
      'an arm past 100',
      experiment({ arms: [{ variant: 'a', percent: { min: 0, max: 120 } }] }),
      'experiments.0.arms.0.percent.max',
      '',
    ],
    [
      'an arm override of a path that is not a leaf',
      experiment({ arms: arms({ overrides: { 'store.featured': [] } }) }),
      'experiments.0.arms.0.overrides.store.featured',
      'not a leaf',
    ],
    [
      'an arm override value of the wrong type',
      experiment({ arms: arms({ overrides: { 'store.placements.copy_ready.style': 'foot' } }) }),
      'experiments.0.arms.0.overrides.store.placements.copy_ready.style',
      'has no styles',
    ],
    [
      'an arm patching a promo that is not there',
      experiment({ arms: arms({ promos: { nope: { tag: 'new' } } }) }),
      'experiments.0.arms.0.promos.nope',
      'not the id of a promo',
    ],
    [
      'an arm changing a promo target',
      { store: { promos: [promo('a')] }, ...experiment({ arms: arms({ promos: { a: { target: 'store' } } }) }) },
      'experiments.0.arms.0.promos.a.target',
      "cannot change a promo's target",
    ],
    [
      'an arm patch with a tag this release does not name',
      { store: { promos: [promo('a')] }, ...experiment({ arms: arms({ promos: { a: { tag: 'hot' } } }) }) },
      'experiments.0.arms.0.promos.a.tag',
      'not a tag',
    ],
    [
      'an arm patch that leaves the promo on no placement',
      { store: { promos: [promo('a')] }, ...experiment({ arms: arms({ promos: { a: { placements: [] } } }) }) },
      'experiments.0.arms.0.promos.a.placements',
      'at least one placement',
    ],
    [
      'an arm patch that ends the window before it starts',
      {
        store: { promos: [promo('a', { from: '2026-12-02T00:00:00Z' })] },
        ...experiment({ arms: arms({ promos: { a: { to: '2026-12-01T00:00:00Z' } } }) }),
      },
      'experiments.0.arms.0.promos.a.to',
      'as this arm patches it',
    ],
    ['an unknown key on an experiment', experiment({ label: 'x' }), 'experiments.0', 'label'],
  ])('%s', (_, document, path, message) => {
    const found = problems(document)

    expect(found.map((problem) => problem.path)).toContain(path)
    expect(found.find((problem) => problem.path === path)?.message).toContain(message)
  })
})

describe('checkForPublish, on experiments that share installs', () => {
  const window = (key: string, patch: Record<string, unknown>, conditionIds?: string[]) => ({
    key,
    ...(conditionIds === undefined ? {} : { conditionIds }),
    arms: [{ variant: 'on', percent: { min: 0, max: 100 }, promos: { a: patch } }],
  })

  test('refuses two arms whose patches of one promo, together, end its window before it starts', () => {
    const found = problems({
      store: { promos: [promo('a', { from: '2026-12-01T00:00:00Z', to: '2026-12-31T00:00:00Z' })] },
      experiments: [window('late', { from: '2026-12-20T00:00:00Z' }), window('early', { to: '2026-12-10T00:00:00Z' })],
    })

    expect(found).toContainEqual({
      path: 'experiments.1.arms.0.promos.a.to',
      message: expect.stringContaining(
        'late and early patch the same promo and their audiences are not known to be separate',
      ),
    })
  })

  test('passes the same patches when the audiences cannot meet', () => {
    expect(
      stored({
        conditions: [guests, members],
        store: { promos: [promo('a', { from: '2026-12-01T00:00:00Z', to: '2026-12-31T00:00:00Z' })] },
        experiments: [
          window('late', { from: '2026-12-20T00:00:00Z' }, ['guests']),
          window('early', { to: '2026-12-10T00:00:00Z' }, ['members']),
        ],
      }).ok,
    ).toBe(true)
  })

  test('warns when an arm sets a leaf a condition override sets, naming both', () => {
    const { warnings } = stored({
      conditions: [guests],
      overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
      experiments: [
        {
          key: 'flyer',
          arms: [
            {
              variant: 'on',
              percent: { min: 0, max: 100 },
              overrides: { 'store.placements.shelf_flyer.enabled': true },
            },
          ],
        },
      ],
    })

    expect(warnings).toEqual([
      {
        path: ['experiments', 0, 'arms', 0, 'overrides', 'store.placements.shelf_flyer.enabled'],
        message: expect.stringMatching(/flyer's arm on sets .* the override for guests sets too/),
      },
    ])
  })
})

describe('checkForPublish refuses an id a merge could not reach again', () => {
  test.each(['constructor', 'prototype'])(
    '%s, as a condition id, a promo id, an experiment key and a variant',
    (id) => {
      const found = problems({
        conditions: [{ id, label: 'x', criteria: {} }],
        store: { promos: [promo(id)] },
        experiments: [{ key: id, arms: [{ variant: id, percent: { min: 0, max: 100 } }] }],
      }).map(({ path }) => path)

      expect(found).toEqual(
        expect.arrayContaining([
          'conditions.0.id',
          'store.promos.0.id',
          'experiments.0.key',
          'experiments.0.arms.0.variant',
        ]),
      )
    },
  )

  test('__proto__, as a promo id', () => {
    expect(problems({ store: { promos: [promo('__proto__')] } }).map(({ path }) => path)).toContain('store.promos.0.id')
  })
})

describe('checkForPublish caps what reaches RevenueCat and the stored install ids', () => {
  test('at most 20 experiments, a variant of at most 40 characters, 20 install ids', () => {
    const experiment = (key: string) => ({ key, arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] })

    expect(problems({ experiments: Array.from({ length: 21 }, (_, at) => experiment(`e${at}`)) })).toContainEqual({
      path: 'experiments',
      message: expect.stringContaining('at most 20 experiments'),
    })
    expect(stored({ experiments: Array.from({ length: 20 }, (_, at) => experiment(`e${at}`)) }).ok).toBe(true)
    expect(
      problems({ experiments: [{ key: 'k', arms: [{ variant: 'v'.repeat(41), percent: { min: 0, max: 100 } }] }] }),
    ).toContainEqual({ path: 'experiments.0.arms.0.variant', message: expect.stringContaining('at most 40') })
    expect(
      problems({
        conditions: [
          { id: 'mine', label: 'Mine', criteria: { installs: Array.from({ length: 21 }, (_, at) => `i${at}`) } },
        ],
      }),
    ).toContainEqual({
      path: 'conditions.0.criteria.installs',
      message: 'installs names at most 20 install ids: it is for test devices typed in by hand',
    })
  })
})

describe('checkForPublish caps the experiment keys ever published', () => {
  const experiment = (key: string) => ({ key, arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] })
  const ever = (count: number) => Array.from({ length: count }, (_, at) => `old${at}`)

  test('passes a document that brings the distinct total to the cap', () => {
    expect(checkForPublish({ experiments: [experiment('new')] }, { experimentKeysEverPublished: ever(39) }).ok).toBe(
      true,
    )
  })

  test('refuses the key that takes it past, naming the cap, the count so far and the key', () => {
    const result = checkForPublish(
      { experiments: [experiment('old0'), experiment('fresh'), experiment('extra')] },
      { experimentKeysEverPublished: ever(39) },
    )

    expect(result).toMatchObject({
      ok: false,
      problems: [
        {
          path: ['experiments', 2, 'key'],
          message: expect.stringMatching(
            /^extra would be experiment key 41 ever published, past the cap of 40 \(39 so far\)/,
          ),
        },
      ],
    })
  })

  test('lets a document reuse keys already in the history, at the cap', () => {
    expect(
      checkForPublish(
        { experiments: [experiment('old0'), experiment('old39')] },
        { experimentKeysEverPublished: ever(40) },
      ).ok,
    ).toBe(true)
  })

  test('counts nothing when no history is given', () => {
    expect(checkForPublish({ experiments: [experiment('a')] }).ok).toBe(true)
  })
})
