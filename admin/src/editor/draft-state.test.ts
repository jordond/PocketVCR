import type { AdminStoredConfig } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import { type DraftState, draftReducer, InitialDraftState, isDirty, savedOf } from './draft-state'

const stored = (version: number | null, featured: string[]): AdminStoredConfig => ({
  config: { store: { featured } },
  version,
  publishedAt: version === null ? null : 1,
  actor: null,
  note: null,
  served: null,
  experimentKeys: { keys: [], cap: 40 },
})

const loaded = (version: number | null, featured: string[], state: DraftState = InitialDraftState) =>
  draftReducer(state, { type: 'loaded', stored: stored(version, featured), saved: null })

const featuring = (featured: string[]) => (draft: Record<string, unknown>) => ({ ...draft, store: { featured } })

describe('the generation of the draft', () => {
  test('changes when the whole draft is replaced, and not on an edit', () => {
    const read = loaded(1, ['card'])
    const edited = draftReducer(read, { type: 'edit', edit: featuring(['store']) })
    const discarded = draftReducer(edited, { type: 'discard' })
    const replaced = draftReducer(discarded, { type: 'replace', draft: { store: { featured: ['card'] } } })

    expect(read.generation).toBe(1)
    expect(edited.generation).toBe(1)
    expect(discarded.generation).toBe(2)
    expect(replaced.generation).toBe(3)
  })
})

describe('the draft', () => {
  test('is seeded from the stored document, with nothing changed', () => {
    const state = loaded(3, ['card'])

    expect(state.base).toEqual({ config: { store: { featured: ['card'] } }, version: 3 })
    expect(state.draft).toEqual({ store: { featured: ['card'] } })
    expect(isDirty(state)).toBe(false)
    expect(savedOf(state)).toBeNull()
  })

  test('is edited, kept for a reload with its base, and discarded back to the base', () => {
    const edited = draftReducer(loaded(3, ['card']), { type: 'edit', edit: featuring(['store']) })

    expect(isDirty(edited)).toBe(true)
    expect(savedOf(edited)).toEqual({
      baseVersion: 3,
      base: { store: { featured: ['card'] } },
      draft: { store: { featured: ['store'] } },
    })
    expect(isDirty(draftReducer(edited, { type: 'discard' }))).toBe(false)
  })

  test('drops what an edit leaves undefined, as JSON would', () => {
    const edited = draftReducer(loaded(1, []), { type: 'edit', edit: (draft) => ({ ...draft, extra: undefined }) })

    expect(edited.draft).toEqual({ store: { featured: [] } })
  })

  test('comes back from a reload over the same version as it was left', () => {
    const state = draftReducer(InitialDraftState, {
      type: 'loaded',
      stored: stored(3, ['card']),
      saved: { baseVersion: 3, base: { store: { featured: ['card'] } }, draft: { store: { featured: ['store'] } } },
    })

    expect(state.draft).toEqual({ store: { featured: ['store'] } })
    expect(state.conflict).toBeNull()
  })

  test('kept for a reload over a version since replaced, is a conflict', () => {
    const state = draftReducer(InitialDraftState, {
      type: 'loaded',
      stored: stored(4, ['own_the_store']),
      saved: { baseVersion: 3, base: { store: { featured: ['card'] } }, draft: { store: { featured: ['store'] } } },
    })

    expect(state.conflict?.theirs.version).toBe(4)
    expect(state.conflict?.rebased.clashes).toEqual(['store.featured'])
  })

  test('with no changes, takes a newer version as it comes', () => {
    const state = loaded(4, ['store'], loaded(3, ['card']))

    expect(state.base?.version).toBe(4)
    expect(state.draft).toEqual({ store: { featured: ['store'] } })
    expect(state.conflict).toBeNull()
  })

  test('with changes, meets a newer version as a conflict, and cannot be edited until it is settled', () => {
    const edited = draftReducer(loaded(3, ['card']), {
      type: 'edit',
      edit: (draft) => ({ ...draft, schema: 1 }),
    })
    const conflicted = loaded(4, ['store'], edited)

    expect(conflicted.conflict).toMatchObject({ from: { version: 3 }, theirs: { version: 4 } })
    expect(conflicted.base?.version).toBe(3)
    expect(draftReducer(conflicted, { type: 'edit', edit: featuring([]) })).toBe(conflicted)
    expect(savedOf(conflicted)).toMatchObject({ baseVersion: 3, draft: { schema: 1 } })
  })

  test('keeps its changes over the newer version, or takes the newer version whole', () => {
    const edited = draftReducer(loaded(3, ['card']), { type: 'edit', edit: (draft) => ({ ...draft, schema: 1 }) })
    const conflicted = loaded(4, ['store'], edited)

    const kept = draftReducer(conflicted, { type: 'keep-mine' })
    expect(kept.base?.version).toBe(4)
    expect(kept.draft).toEqual({ schema: 1, store: { featured: ['store'] } })
    expect(kept.conflict).toBeNull()

    const taken = draftReducer(conflicted, { type: 'take-theirs' })
    expect(taken.draft).toEqual({ store: { featured: ['store'] } })
    expect(isDirty(taken)).toBe(false)
  })

  test('after its own publish is the version written, and the same version read again changes nothing', () => {
    const edited = draftReducer(loaded(3, ['card']), { type: 'edit', edit: featuring(['store']) })
    const published = draftReducer(edited, {
      type: 'published',
      base: { config: { store: { featured: ['store'] } }, version: 4 },
    })

    expect(isDirty(published)).toBe(false)
    expect(loaded(4, ['store'], published)).toBe(published)
  })

  test('after a rollback, keeps its changes carried over the version the rollback wrote', () => {
    const edited = draftReducer(loaded(3, ['card']), { type: 'edit', edit: (draft) => ({ ...draft, schema: 1 }) })
    const rolled = draftReducer(edited, {
      type: 'rolled-back',
      base: { config: { store: { featured: [] } }, version: 4 },
    })

    expect(rolled.base?.version).toBe(4)
    expect(rolled.draft).toEqual({ schema: 1, store: { featured: [] } })
  })

  test('after a rollback that changed what the draft changed, opens the conflict rather than choosing', () => {
    const edited = draftReducer(loaded(3, ['card']), { type: 'edit', edit: featuring(['store']) })
    const rolled = draftReducer(edited, {
      type: 'rolled-back',
      base: { config: { store: { featured: ['own_the_store'] } }, version: 4 },
    })

    expect(rolled.conflict).toMatchObject({ from: { version: 3 }, theirs: { version: 4 } })
    expect(rolled.conflict?.rebased.clashes).toEqual(['store.featured'])
    expect(rolled.base?.version).toBe(3)
  })

  test('keeps a promo deleted underneath only when asked', () => {
    const promo = { id: 'a', target: 'card', placements: ['shelf_flyer'] }
    const start = draftReducer(InitialDraftState, {
      type: 'loaded',
      stored: { ...stored(3, []), config: { store: { promos: [promo] } } },
      saved: null,
    })
    const edited = draftReducer(start, {
      type: 'edit',
      edit: () => ({ store: { promos: [{ ...promo, tag: 'new' }] } }),
    })
    const conflicted = draftReducer(edited, {
      type: 'loaded',
      stored: { ...stored(4, []), config: { store: { promos: [] } } },
      saved: null,
    })

    expect(draftReducer(conflicted, { type: 'keep-mine' }).draft).toEqual({ store: { promos: [] } })
    expect(draftReducer(conflicted, { type: 'keep-mine', keep: ['store.promos[a]'] }).draft).toEqual({
      store: { promos: [{ ...promo, tag: 'new' }] },
    })
  })
})
