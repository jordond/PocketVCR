import { describe, expect, test } from 'vitest'
import { copyId, entityList, freeId, moveItem, SlugPattern } from './draft-list'

describe('a free id', () => {
  test('is the base when it is free, else the first numbered one that is', () => {
    expect(freeId('new-promo', [])).toBe('new-promo')
    expect(freeId('new-promo', ['new-promo'])).toBe('new-promo-2')
    expect(freeId('new-promo', ['new-promo', 'new-promo-2', 'new-promo-4'])).toBe('new-promo-3')
  })

  test('for a copy is named from the original, never a copy of a copy', () => {
    expect(copyId('guests', [])).toBe('guests-copy')
    expect(copyId('guests', ['guests-copy'])).toBe('guests-copy-2')
    expect(copyId('guests-copy', ['guests-copy'])).toBe('guests-copy-2')
    expect(copyId('guests-copy-2', ['guests-copy'])).toBe('guests-copy-2')
  })
})

describe('a move', () => {
  test('takes the item out and puts it in at the new place', () => {
    expect(moveItem(['a', 'b', 'c'], 2, 0)).toEqual(['c', 'a', 'b'])
  })

  test('out of range, or to where it is, gives back the same list', () => {
    const list = ['a', 'b']
    expect(moveItem(list, 1, 1)).toBe(list)
    expect(moveItem(list, -1, 0)).toBe(list)
    expect(moveItem(list, 0, 2)).toBe(list)
  })
})

describe('a slug', () => {
  test('is lower-case words of letters and digits joined by single hyphens', () => {
    expect(['horror-launch', 'a', 'pack-2'].every((id) => SlugPattern.test(id))).toBe(true)
    expect(['Horror', 'horror--launch', '-a', 'a-', 'a_b', ''].some((id) => SlugPattern.test(id))).toBe(false)
  })
})

describe('a draft list', () => {
  const things = entityList({
    idField: 'key',
    read: (document) => document.things,
    write: (document, things) => ({ ...document, things }),
  })

  test('keeps every entry in its place, and reads only those with a string id', () => {
    const document = { things: [{ key: 'a' }, 'loose', { key: 2 }, { key: 'b', extra: true }] }
    expect(things.raw(document)).toHaveLength(4)
    expect(things.of(document)).toEqual([{ key: 'a' }, { key: 'b', extra: true }])
    expect(things.as(document.things[1])).toBeNull()
    expect(things.as(document.things[2])).toBeNull()
    expect(things.is(document.things[0])).toBe(true)
  })

  test('reads as empty when the list is missing or is not a list', () => {
    expect(things.raw({})).toEqual([])
    expect(things.of({ things: { key: 'a' } })).toEqual([])
  })

  test('writes the list back, every other key as it was', () => {
    expect(things.with({ name: 'x', things: [] }, [{ key: 'a' }])).toEqual({ name: 'x', things: [{ key: 'a' }] })
  })
})
