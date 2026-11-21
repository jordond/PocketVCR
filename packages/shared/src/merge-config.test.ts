import { describe, expect, test } from 'vite-plus/test'
import { mergeConfig } from './merge-config'

describe('mergeConfig', () => {
  test('a key the partial leaves out keeps its stored value, at every level', () => {
    const stored = {
      schema: 1,
      store: { placements: { shelf_flyer: { enabled: true, style: 'x' } }, featured: ['card'] },
    }

    const merged = mergeConfig(stored, { store: { placements: { shelf_flyer: { enabled: false } } } })

    expect(merged).toEqual({
      schema: 1,
      store: { placements: { shelf_flyer: { enabled: false, style: 'x' } }, featured: ['card'] },
    })
  })

  test('a placement the stored document lacks is added beside the others', () => {
    const stored = { store: { placements: { shelf_flyer: { enabled: false } } } }

    expect(mergeConfig(stored, { store: { placements: { copy_ready: { enabled: false } } } })).toEqual({
      store: { placements: { shelf_flyer: { enabled: false }, copy_ready: { enabled: false } } },
    })
  })

  test('an array replaces the stored one whole, an empty one clearing it', () => {
    const stored = { store: { promos: [{ id: 'a' }, { id: 'b' }], featured: ['card', 'store'] } }

    expect(mergeConfig(stored, { store: { promos: [{ id: 'c' }], featured: [] } })).toEqual({
      store: { promos: [{ id: 'c' }], featured: [] },
    })
  })

  test('a scalar replaces, and so does an object over a scalar or a scalar over an object', () => {
    expect(mergeConfig({ schema: 1, store: { a: 1 } }, { schema: 2, store: 'none' })).toEqual({
      schema: 2,
      store: 'none',
    })
    expect(mergeConfig({ store: 'none' }, { store: { a: 1 } })).toEqual({ store: { a: 1 } })
  })

  test('null is a value: it replaces what is stored and does not remove the key', () => {
    const merged = mergeConfig(
      { store: { placements: { shelf_flyer: { enabled: false } } } },
      {
        store: { placements: { shelf_flyer: null } },
      },
    )

    expect(merged).toEqual({ store: { placements: { shelf_flyer: null } } })
  })

  test('a partial that is not an object replaces the whole document', () => {
    expect(mergeConfig({ schema: 1 }, [1])).toEqual([1])
    expect(mergeConfig({ schema: 1 }, null)).toBeNull()
  })

  test('over nothing stored, the partial is the document', () => {
    expect(mergeConfig(undefined, { schema: 1 })).toEqual({ schema: 1 })
    expect(mergeConfig({}, { schema: 1 })).toEqual({ schema: 1 })
  })

  test('changes neither input', () => {
    const stored = { store: { placements: { shelf_flyer: { enabled: true } } } }
    const partial = { store: { placements: { shelf_flyer: { enabled: false } } } }

    mergeConfig(stored, partial)

    expect(stored.store.placements.shelf_flyer.enabled).toBe(true)
    expect(partial.store.placements.shelf_flyer.enabled).toBe(false)
  })

  test('reads only the own keys of the stored document', () => {
    expect(mergeConfig({}, { toString: { a: 1 }, hasOwnProperty: 2 })).toEqual({
      toString: { a: 1 },
      hasOwnProperty: 2,
    })
  })

  test('never writes through a prototype key', () => {
    const partial = JSON.parse('{"__proto__":{"polluted":true},"store":{"constructor":{"x":1}}}') as unknown

    const merged = mergeConfig({ store: {} }, partial) as Record<string, unknown>

    expect(({} as Record<string, unknown>).polluted).toBeUndefined()
    expect(Object.keys(merged)).toEqual(['store'])
    expect(Object.hasOwn(merged.store as object, 'constructor')).toBe(false)
  })
})
