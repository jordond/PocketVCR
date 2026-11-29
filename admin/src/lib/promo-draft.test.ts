import { checkForPublish } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import { duplicatePromo, idProblem, idProblems, newPromo, promosOf, promoStatus, withPromos } from './promo-draft'
import { moveItem } from './draft-list'

const at = (text: string) => Date.parse(text)

describe('a new promo', () => {
  test('takes the first free id and every field as the publish check writes it', () => {
    expect(newPromo([])).toEqual({
      id: 'new-promo',
      target: 'store',
      placements: [],
      tag: 'none',
      audience: 'anyone',
      dismissible: true,
      keepAfterTap: false,
    })
    expect(newPromo(['new-promo', 'new-promo-2']).id).toBe('new-promo-3')
  })

  test('cannot be published until it names a placement, and then reads back the same', () => {
    const promo = newPromo([])
    expect(checkForPublish({ store: { promos: [promo] } }).ok).toBe(false)

    const placed = { ...promo, placements: ['shelf_flyer'] }
    const checked = checkForPublish({ store: { promos: [placed] } })
    expect(checked.ok && checked.config.store.promos).toEqual([placed])
  })
})

describe('a duplicate', () => {
  test('is a copy under a free id made from the original, which is left as it was', () => {
    const original = { id: 'horror-launch', target: 'pack:HorrorSleeves', placements: ['shelf_flyer'] }

    const copy = duplicatePromo(original, ['horror-launch', 'horror-launch-copy'])

    expect(copy).toEqual({ ...original, id: 'horror-launch-copy-2' })
    expect(copy.placements).not.toBe(original.placements)
    expect(duplicatePromo(copy, ['horror-launch-copy-2']).id).toBe('horror-launch-copy')
  })
})

describe('the order', () => {
  test('moves one promo, the rest keeping theirs', () => {
    expect(moveItem(['a', 'b', 'c', 'd'], 0, 2)).toEqual(['b', 'c', 'a', 'd'])
    expect(moveItem(['a', 'b', 'c', 'd'], 3, 0)).toEqual(['d', 'a', 'b', 'c'])
    expect(moveItem(['a', 'b'], 0, 5)).toEqual(['a', 'b'])
  })

  test('is written back to the document with the rest of the store as it was', () => {
    const document = { schema: 1, store: { featured: ['card'], promos: [{ id: 'a' }, { id: 'b' }] } }

    const moved = withPromos(document, moveItem(promosOf(document), 1, 0))

    expect(moved).toEqual({ schema: 1, store: { featured: ['card'], promos: [{ id: 'b' }, { id: 'a' }] } })
  })

  test('deleting one leaves the others', () => {
    const document = { store: { promos: [{ id: 'a' }, { id: 'b' }] } }

    expect(
      withPromos(
        document,
        promosOf(document).filter((promo) => promo.id !== 'a'),
      ),
    ).toEqual({
      store: { promos: [{ id: 'b' }] },
    })
  })
})

describe('an id', () => {
  test('is required, a slug, and used once', () => {
    expect(idProblem('horror-launch', ['own-after-copy'])).toBeNull()
    expect(idProblem('', [])).toBe('A promo needs an id.')
    for (const id of ['Horror', 'horror launch', 'horror--launch', '-horror', 'horror_launch']) {
      expect(idProblem(id, [])).toContain('lower-case letters')
    }
    expect(idProblem('a', ['a'])).toContain('Another promo has the id a')
  })

  test('of a promo not yet published must be a slug; one published keeps whatever it has', () => {
    const draft = { store: { promos: [{ id: 'Old_One' }, { id: 'New One' }, { id: 'fine' }] } }

    expect(idProblems(draft, [{ id: 'Old_One' }])).toEqual([
      { path: 'store.promos.1.id', message: 'Use lower-case letters and digits, with single hyphens between words.' },
    ])
  })
})

describe('the status chip', () => {
  const now = at('2026-12-05T00:00:00Z')
  const promo = (fields: Record<string, unknown>) => ({
    id: 'p',
    target: 'card',
    placements: ['shelf_flyer'],
    ...fields,
  })

  test.each([
    ['live with no dates', {}, 'live'],
    ['live inside its dates', { from: '2026-12-01T00:00:00Z', to: '2026-12-15T00:00:00Z' }, 'live'],
    ['scheduled before its from', { from: '2026-12-10T00:00:00Z' }, 'scheduled'],
    ['ended at its to, which is not in the window', { to: '2026-12-05T00:00:00Z' }, 'ended'],
    ['off the catalog for a target this release does not know', { target: 'pack:Laserdisc' }, 'off-catalog'],
    ['on no placement', { placements: [] }, 'nowhere'],
  ])('is %s', (_, fields, status) => {
    expect(promoStatus(promo(fields), now)).toBe(status)
  })
})
