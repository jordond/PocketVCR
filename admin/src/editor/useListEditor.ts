import { useState } from 'react'
import type { EntityList } from '../lib/draft-list'
import { moveItem } from '../lib/draft-list'
import type { JsonObject } from '../lib/json'
import { useDraft } from './DraftProvider'

/**
 * Returns the new selection when the entry at `from` moves to `to` while the one at `selected` is
 * selected. The moved entry stays selected, and an entry the move steps over keeps its selection by
 * shifting one place with it.
 */
export function selectionAfterMove(selected: number, from: number, to: number): number {
  if (from === selected) return to
  if (from < selected && to >= selected) return selected - 1
  if (from > selected && to <= selected) return selected + 1
  return selected
}

/**
 * Holds the state of a list editor (the promos, conditions and experiments screens): the selected
 * entry, and the edits each screen makes to its list of the draft. Edits address the list as it is,
 * by its own index, so an entry the form cannot read stays in its place. Selects the entry whose id
 * is `selectId` first, else the first entry.
 */
export function useListEditor<T extends JsonObject>(list: EntityList<T>, selectId: string | undefined) {
  const { draft, edit } = useDraft()
  const items = list.raw(draft)
  const entries = items.map((item) => list.as(item))
  const [selected, setSelected] = useState(() =>
    Math.max(
      0,
      entries.findIndex((each) => each !== null && list.id(each) === selectId),
    ),
  )
  const [deleting, setDeleting] = useState(false)
  const index = Math.min(selected, items.length - 1)

  const setOf = (document: JsonObject, next: (current: unknown[]) => unknown[]) =>
    list.with(document, next(list.raw(document)))
  const setList = (next: (current: unknown[]) => unknown[]) => edit((document) => setOf(document, next))

  return {
    items,
    /**
     * Entries of the list by position, null where the form cannot read an entry.
     */
    entries,
    ids: entries.flatMap((each) => (each === null ? [] : [list.id(each)])),
    otherIds: entries.flatMap((each, at) => (each === null || at === index ? [] : [list.id(each)])),
    index,
    entry: entries[index] ?? null,
    select: setSelected,
    setList,
    add: (made: T) => {
      setList((current) => [...current, made])
      setSelected(items.length)
    },
    duplicate: (copy: T) => {
      setList((current) => [...current.slice(0, index + 1), copy, ...current.slice(index + 1)])
      setSelected(index + 1)
    },
    replace: (next: T) => setList((current) => current.map((each, at) => (at === index ? next : each))),
    move: (from: number, to: number) => {
      setList((current) => moveItem(current, from, to))
      setSelected(selectionAfterMove(index, from, to))
    },
    deleting,
    askDelete: () => setDeleting(true),
    keep: () => setDeleting(false),
    /**
     * Deletes the selected entry, or applies the edit `through` instead of a plain delete, and
     * selects the entry before it.
     */
    remove: (through?: (document: JsonObject) => JsonObject) => {
      edit(through ?? ((document) => setOf(document, (current) => current.filter((_, at) => at !== index))))
      setSelected(Math.max(0, index - 1))
      setDeleting(false)
    },
  }
}
