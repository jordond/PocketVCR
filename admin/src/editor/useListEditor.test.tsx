import { cleanup, fireEvent, screen } from '@testing-library/react'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { duplicatePromo, newPromo, promoList } from '../lib/promo-draft'
import { FakeApi, promo, renderEditor, savedDraft } from '../test/fake-api'
import { EditorScreen } from './EditorScreen'
import { railKeys } from './SortableRail'
import { selectionAfterMove, useListEditor } from './useListEditor'

afterEach(() => {
  cleanup()
  sessionStorage.clear()
  vi.unstubAllGlobals()
})

describe('the selection after a move', () => {
  test('follows the moved entry', () => {
    expect(selectionAfterMove(1, 1, 3)).toBe(3)
    expect(selectionAfterMove(3, 3, 0)).toBe(0)
  })

  test('shifts one place when the move steps over it, and stays put when it does not', () => {
    expect(selectionAfterMove(2, 0, 3)).toBe(1)
    expect(selectionAfterMove(2, 0, 2)).toBe(1)
    expect(selectionAfterMove(2, 3, 0)).toBe(3)
    expect(selectionAfterMove(2, 3, 2)).toBe(3)
    expect(selectionAfterMove(2, 0, 1)).toBe(2)
    expect(selectionAfterMove(2, 3, 4)).toBe(2)
  })
})

describe('the rail keys', () => {
  test('are the ids, or the place for an unreadable entry and for every entry of a shared id', () => {
    expect(railKeys(['a', null, 'b', 'a', ''])).toEqual(['#0', '#1', 'id:b', '#3', 'id:'])
  })
})

function Harness({ selectId }: { selectId?: string }) {
  const list = useListEditor(promoList, selectId)
  const { entry, ids, index } = list
  return (
    <>
      <h2>Selected: {entry === null ? `entry ${index + 1}` : entry.id}</h2>
      <button type="button" onClick={() => list.add(newPromo(ids))}>
        Add
      </button>
      <button type="button" onClick={() => entry !== null && list.duplicate(duplicatePromo(entry, ids))}>
        Duplicate
      </button>
      <button type="button" onClick={() => list.move(0, list.items.length - 1)}>
        First to last
      </button>
      <button type="button" onClick={() => list.select(1)}>
        Second
      </button>
      <button type="button" onClick={() => list.remove()}>
        Delete
      </button>
      {entry !== null && (
        <button type="button" onClick={() => list.replace({ ...entry, tag: 'pick' })}>
          Pick
        </button>
      )}
    </>
  )
}

const ids = () => (savedDraft()?.store as { promos: { id?: string }[] } | undefined)?.promos.map((each) => each.id)
const Selected = /^Selected: /
const shown = () => screen.getByRole('heading', { name: Selected }).textContent?.replace(Selected, '')
const shownOnceRead = async () =>
  (await screen.findByRole('heading', { name: Selected })).textContent?.replace(Selected, '')

function renderHarness(promos: Record<string, unknown>[], selectId?: string) {
  renderEditor(
    new FakeApi({ store: { promos } }),
    <EditorScreen formLabel="List">
      <Harness {...(selectId === undefined ? {} : { selectId })} />
    </EditorScreen>,
  )
}

describe('a list editor', () => {
  test('selects the entry named by the search, else the first', async () => {
    renderHarness([promo('a'), promo('b')], 'b')
    expect(await shownOnceRead()).toBe('b')
  })

  test('falls back to the first when the search names no entry', async () => {
    renderHarness([promo('a'), promo('b')], 'gone')
    expect(await shownOnceRead()).toBe('a')
  })

  test('adds at the end and selects the new entry', async () => {
    renderHarness([promo('a')])
    fireEvent.click(await screen.findByRole('button', { name: 'Add' }))
    expect(ids()).toEqual(['a', 'new-promo'])
    expect(shown()).toBe('new-promo')
  })

  test('puts a duplicate after the selected entry and selects it', async () => {
    renderHarness([promo('a'), promo('b')])
    fireEvent.click(await screen.findByRole('button', { name: 'Duplicate' }))
    expect(ids()).toEqual(['a', 'a-copy', 'b'])
    expect(shown()).toBe('a-copy')
  })

  test('keeps the selection on the same entry through a move', async () => {
    renderHarness([promo('a'), promo('b'), promo('c')])
    fireEvent.click(await screen.findByRole('button', { name: 'Second' }))
    fireEvent.click(screen.getByRole('button', { name: 'First to last' }))
    expect(ids()).toEqual(['b', 'c', 'a'])
    expect(shown()).toBe('b')
  })

  test('changes only the selected entry', async () => {
    renderHarness([promo('a'), promo('b')])
    fireEvent.click(await screen.findByRole('button', { name: 'Second' }))
    fireEvent.click(screen.getByRole('button', { name: 'Pick' }))
    const promos = (savedDraft()?.store as { promos: { tag: string }[] } | undefined)?.promos ?? []
    expect(promos.map(({ tag }) => tag)).toEqual(['none', 'pick'])
  })

  test('deletes the selected entry and selects the one before it', async () => {
    renderHarness([promo('a'), promo('b'), promo('c')])
    fireEvent.click(await screen.findByRole('button', { name: 'Second' }))
    fireEvent.click(screen.getByRole('button', { name: 'Delete' }))
    expect(ids()).toEqual(['a', 'c'])
    expect(shown()).toBe('a')
  })
})
