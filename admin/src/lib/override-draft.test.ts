import { describe, expect, test } from 'vitest'
import { draftProblems } from './draft'
import { firstValue, Leaves, overridesAt, withOverride } from './override-draft'

const conditions = [
  { id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } },
  { id: 'guests', label: 'Guests', criteria: { member: false } },
]
const flyer = 'store.placements.shelf_flyer.enabled'

describe('the leaves', () => {
  test("are each placement's switch, and its style where it has styles, each a leaf the check takes", () => {
    expect(Leaves.map(({ path }) => path)).toContain(flyer)
    expect(Leaves.map(({ path }) => path)).toContain('store.placements.shelf_button.style')
    for (const leaf of Leaves) {
      expect(draftProblems({ conditions, overrides: { [leaf.path]: { ios: firstValue(leaf) } } })).toEqual([])
    }
  })
})

describe('the overrides of a leaf', () => {
  test("are listed in the conditions' order, whatever the order of the keys", () => {
    const document = { conditions, overrides: { [flyer]: { guests: true, ios: false } } }

    expect(overridesAt(document, flyer)).toEqual([
      { conditionId: 'ios', value: false },
      { conditionId: 'guests', value: true },
    ])
  })

  test('are added, changed and removed, and a leaf with none left goes', () => {
    const added = withOverride({ conditions }, flyer, 'ios', false)

    expect(added.overrides).toEqual({ [flyer]: { ios: false } })
    expect(withOverride(added, flyer, 'ios', true).overrides).toEqual({ [flyer]: { ios: true } })
    expect(withOverride(withOverride(added, flyer, 'guests', true), flyer, 'ios', undefined).overrides).toEqual({
      [flyer]: { guests: true },
    })
    expect(withOverride(added, flyer, 'ios', undefined).overrides).toEqual({})
  })
})
