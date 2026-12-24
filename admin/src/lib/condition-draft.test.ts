import { describe, expect, test } from 'vitest'
import {
  conditionIdProblem,
  conditionUsage,
  deleteCondition,
  duplicateCondition,
  isUsed,
  newCondition,
  renameCondition,
  usageLines,
} from './condition-draft'
import { describeCriteria } from './criteria'
import { draftProblems } from './draft'
import { moveItem } from './draft-list'

const guests = { id: 'guests', label: 'Guests', criteria: { member: false } }
const ios = { id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } }
const half = { id: 'half', label: 'Half', criteria: { percent: { min: 0, max: 50 } } }

const promo = (id: string, fields: Record<string, unknown> = {}) => ({
  id,
  target: 'card',
  placements: ['shelf_flyer'],
  ...fields,
})

const document = {
  store: { promos: [promo('a', { conditionIds: ['guests'] }), promo('b')] },
  conditions: [ios, guests, half],
  overrides: { 'store.placements.shelf_flyer.enabled': { ios: false, guests: true } },
  experiments: [
    { key: 'flyer', conditionIds: ['guests', 'half'], arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] },
  ],
}

describe('a new condition', () => {
  test('takes a free id and no criteria, and passes the check', () => {
    const made = newCondition(['new-condition'])

    expect(made).toEqual({ id: 'new-condition-2', label: 'New condition', criteria: {} })
    expect(draftProblems({ conditions: [made] })).toEqual([])
  })

  test('a duplicate goes under a free id with its criteria copied', () => {
    expect(duplicateCondition(guests, ['guests', 'guests-copy'])).toEqual({
      id: 'guests-copy-2',
      label: 'Guests (copy)',
      criteria: { member: false },
    })
  })
})

describe('an id', () => {
  test('is a slug, used once, and not a key the merge skips', () => {
    expect(conditionIdProblem('ios-1-2', [])).toBeNull()
    expect(conditionIdProblem('', [])).toBe('A condition needs an id.')
    expect(conditionIdProblem('iOS', [])).toContain('lower-case')
    expect(conditionIdProblem('guests', ['guests'])).toContain('Each id is used once')
  })
})

describe('where a condition is used', () => {
  test('names the promos, the override leaves and the experiments that name it', () => {
    const usage = conditionUsage(document, 'guests')

    expect(usage).toEqual({
      promos: [{ index: 0, id: 'a' }],
      overrides: ['store.placements.shelf_flyer.enabled'],
      experiments: [{ index: 0, key: 'flyer' }],
    })
    expect(usageLines(usage)).toEqual([
      'Promos: a',
      'Overrides: store.placements.shelf_flyer.enabled',
      'Experiments: flyer',
    ])
    expect(isUsed(conditionUsage(document, 'nobody'))).toBe(false)
  })
})

describe('reordering', () => {
  test('moves a condition, which changes which override wins', () => {
    expect(moveItem(document.conditions, 1, 0).map((each) => each.id)).toEqual(['guests', 'ios', 'half'])
  })
})

describe('deleting', () => {
  test('is refused while the condition is used, and removes it when not', () => {
    expect(deleteCondition(document, 1)).toBeNull()
    const unused = { ...document, conditions: [...document.conditions, { id: 'spare', label: 'Spare', criteria: {} }] }

    expect(deleteCondition(unused, 3)?.conditions).toEqual(document.conditions)
  })
})

describe('a new id', () => {
  test('rewrites every reference in the draft, and the draft still passes', () => {
    const renamed = renameCondition(document, 1, 'not-members', false)

    expect(renamed.conditions).toEqual([ios, { ...guests, id: 'not-members' }, half])
    expect(renamed.overrides).toEqual({ 'store.placements.shelf_flyer.enabled': { ios: false, 'not-members': true } })
    expect((renamed.store as { promos: unknown[] }).promos[0]).toEqual(promo('a', { conditionIds: ['not-members'] }))
    expect((renamed.experiments as { conditionIds: string[] }[])[0]?.conditionIds).toEqual(['not-members', 'half'])
    expect(draftProblems(renamed)).toEqual([])
  })

  test('of one of two conditions sharing an id renames that entry only, and leaves the references', () => {
    const twice = { ...document, conditions: [ios, guests, { ...guests, label: 'Again' }] }
    const renamed = renameCondition(twice, 2, 'again', false)

    expect(renamed.conditions).toEqual([ios, guests, { ...guests, id: 'again', label: 'Again' }])
    expect(renamed.overrides).toEqual(document.overrides)
    expect(renamed.store).toEqual(document.store)
    expect(renamed.experiments).toEqual(document.experiments)
  })

  test('of a published percent condition with no seed keeps its buckets by seeding with the old id', () => {
    const renamed = renameCondition(document, 2, 'first-half', true)

    expect((renamed.conditions as unknown[])[2]).toEqual({
      id: 'first-half',
      label: 'Half',
      criteria: { percent: { min: 0, max: 50, seed: 'half' } },
    })
    expect((renameCondition(document, 2, 'first-half', false).conditions as unknown[])[2]).toEqual({
      ...half,
      id: 'first-half',
    })
  })
})

describe('the criteria in words', () => {
  test('say each criterion, and nothing for an empty one', () => {
    expect(describeCriteria({})).toEqual([])
    expect(
      describeCriteria({
        platforms: ['ios'],
        minVersion: '1.2',
        minBuild: 40,
        maxBuild: 60,
        member: false,
        locales: ['en', 'fr-CA'],
        percent: { min: 0, max: 10 },
        installs: ['a', 'b'],
      }),
    ).toEqual([
      'On iOS.',
      'App version 1.2 or later.',
      'Build 40 to 60, both included.',
      'Guests only.',
      'Language en or fr-CA, or a regional form of one.',
      "Installs in buckets 0 to 9 of 100 (10%), by the condition's id.",
      'One of 2 test devices.',
    ])
  })

  test('say that an empty slice of buckets matches no install', () => {
    const empty = ['No installs: the slice of buckets is empty.']

    expect(describeCriteria({ percent: { min: 0, max: 0 } })).toEqual(empty)
    expect(describeCriteria({ percent: { min: 50, max: 50 } })).toEqual(empty)
  })

  test('name the one bucket of a slice that holds one', () => {
    expect(describeCriteria({ percent: { min: 5, max: 6 } })).toEqual([
      "Installs in bucket 5 of 100 (1%), by the condition's id.",
    ])
  })
})
