import { describe, expect, test } from 'vitest'
import { PromoFormKeys } from './promo-draft'
import { hasTargeting, lineText, placementTargeting } from './targeting'

const promo = (id: string, fields: Record<string, unknown> = {}) => ({
  id,
  target: 'card',
  placements: ['shelf_flyer'],
  ...fields,
})

describe('what can change a placement', () => {
  const document = {
    store: { promos: [promo('a', { conditionIds: ['guests'] }), promo('b', { placements: ['copy_ready'] })] },
    conditions: [{ id: 'guests', label: 'Guests', criteria: { member: false } }],
    overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
    experiments: [
      {
        key: 'flyer_after_tap',
        arms: [{ variant: 'keep', percent: { min: 0, max: 100 }, promos: { a: { keepAfterTap: true } } }],
      },
      {
        key: 'button',
        enabled: false,
        arms: [
          {
            variant: 'foot',
            percent: { min: 0, max: 100 },
            overrides: { 'store.placements.shelf_button.style': 'foot' },
          },
        ],
      },
    ],
  }

  test('names the overrides of its fields, the experiments that touch it and its promos with conditions', () => {
    expect(placementTargeting(document, 'shelf_flyer').map(lineText)).toEqual([
      'Its enabled is overridden for guests',
      'Experiment flyer_after_tap',
      'Promo a only for guests',
    ])
    expect(placementTargeting(document, 'shelf_flyer')[1]).toEqual({
      text: 'Experiment',
      names: [{ kind: 'experiment', key: 'flyer_after_tap' }],
    })
    expect(placementTargeting(document, 'shelf_button').map(lineText)).toEqual(['Experiment (off) button'])
    expect(placementTargeting(document, 'copy_ready')).toEqual([])
  })

  test('says whether a document holds any targeting', () => {
    expect(hasTargeting(document)).toBe(true)
    expect(hasTargeting({ store: {}, conditions: [], overrides: {}, experiments: [] })).toBe(false)
    expect(hasTargeting({})).toBe(false)
  })
})

describe('the keys of the promo form', () => {
  test('are by id, and by position for an entry with no id', () => {
    const keys = new PromoFormKeys()

    expect(keys.keyOf('a', 0, ['a'])).not.toBe(keys.keyOf('b', 0, ['b']))
    expect(keys.keyOf('a', 0, ['a'])).toBe(keys.keyOf('a', 3, ['x', 'y', 'z', 'a']))
    expect(keys.keyOf('', 0, ['', ''])).not.toBe(keys.keyOf('', 1, ['', '']))
  })

  test('stay with a promo while its id is typed, through an empty id', () => {
    const keys = new PromoFormKeys()
    const list = (id: string) => ['a', 'b', id]
    const key = keys.keyOf('new-promo', 2, list('new-promo'))

    keys.renamed('new-promo', '', 2, list('new-promo'))
    expect(keys.keyOf('', 2, list(''))).toBe(key)
    keys.renamed('', 'h', 2, list(''))
    keys.renamed('h', 'horror', 2, list('h'))
    expect(keys.keyOf('horror', 2, list('horror'))).toBe(key)
    expect(keys.keyOf('new-promo', 2, list('new-promo'))).not.toBe(key)
  })

  test('give a promo with the id of an earlier one a key of its own, by its position', () => {
    const keys = new PromoFormKeys()

    expect(keys.keyOf('a', 2, ['a', 'b', 'a'])).not.toBe(keys.keyOf('a', 0, ['a', 'b', 'a']))

    // Typing an id another promo has keeps the form, and the other promo keeps its own.
    const typed = keys.keyOf('c', 1, ['a', 'c'])
    keys.renamed('c', 'a', 1, ['a', 'c'])
    expect(keys.keyOf('a', 1, ['a', 'a'])).toBe(typed)
    expect(keys.keyOf('a', 0, ['a', 'a'])).not.toBe(typed)
  })
})
