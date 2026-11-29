import {
  closestCenter,
  DndContext,
  type DragEndEvent,
  KeyboardSensor,
  PointerSensor,
  type UniqueIdentifier,
  useSensor,
  useSensors,
} from '@dnd-kit/core'
import {
  SortableContext,
  sortableKeyboardCoordinates,
  useSortable,
  verticalListSortingStrategy,
} from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import type { ReactNode } from 'react'

export type RailItem = {
  /**
   * The entry's id (or key), or null for an entry the form cannot read.
   */
  id: string | null
  /**
   * How a move names it: an id or a key.
   */
  name: string
  title: ReactNode
  detail?: ReactNode
  tags?: ReactNode
}

/**
 * Each row's key for the drag, unique in the rail: its id, or its place while it has no readable id
 * or shares its id with another entry (one being typed, or two the JSON tab left so).
 */
export function railKeys(ids: readonly (string | null)[]): string[] {
  return ids.map((id, at) => (id === null || ids.indexOf(id) !== ids.lastIndexOf(id) ? `#${at}` : `id:${id}`))
}

const position = (index: number, total: number) => `position ${index + 1} of ${total}`

export const reorderInstructions = (noun: string): string =>
  `To move ${/^[aeiou]/.test(noun) ? 'an' : 'a'} ${noun}, focus its handle and press Space. Move it with the up and down arrows, then press Space to drop it there, or Escape to leave it where it was.`

/**
 * A list whose order matters, as the promos rail is drawn (docs/admin.md, "The look and the policy"):
 * a row moves by dragging its handle, or from the keyboard, Space on the handle, the arrows, Space
 * again, and each move is read out. `@dnd-kit/core` moves a row through its `style` property and adds
 * no `<style>` element, which the content security policy would refuse.
 */
export function SortableRail({
  label,
  noun,
  items,
  selected,
  onSelect,
  onMove,
}: {
  /**
   * The list's accessible name, which says what its order means.
   */
  label: string
  noun: string
  items: RailItem[]
  selected: number
  onSelect: (index: number) => void
  onMove: (from: number, to: number) => void
}) {
  const keys = railKeys(items.map((item) => item.id))
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 4 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  )
  const indexOf = (key: UniqueIdentifier | undefined) => (key === undefined ? -1 : keys.indexOf(String(key)))
  const nameOf = (key: UniqueIdentifier) => items[indexOf(key)]?.name ?? noun
  const total = items.length

  const onDragEnd = ({ active, over }: DragEndEvent) => {
    const from = indexOf(active.id)
    const to = indexOf(over?.id)
    if (from >= 0 && to >= 0 && from !== to) onMove(from, to)
  }

  return (
    <DndContext
      sensors={sensors}
      collisionDetection={closestCenter}
      onDragEnd={onDragEnd}
      accessibility={{
        screenReaderInstructions: { draggable: reorderInstructions(noun) },
        announcements: {
          onDragStart: ({ active }) => `Picked up ${nameOf(active.id)}, ${position(indexOf(active.id), total)}.`,
          onDragOver: ({ active, over }) =>
            over === null ? undefined : `${nameOf(active.id)} is over ${position(indexOf(over.id), total)}.`,
          onDragEnd: ({ active, over }) =>
            over === null
              ? `${nameOf(active.id)} dropped where it was.`
              : `${nameOf(active.id)} dropped at ${position(indexOf(over.id), total)}.`,
          onDragCancel: ({ active }) =>
            `Move cancelled. ${nameOf(active.id)} is back at ${position(indexOf(active.id), total)}.`,
        },
      }}
    >
      <SortableContext items={keys} strategy={verticalListSortingStrategy}>
        <ol aria-label={label} className="flex flex-col gap-2">
          {items.map((item, index) => (
            <Row
              key={keys[index]}
              sortKey={keys[index] ?? `#${index}`}
              item={item}
              index={index}
              total={total}
              selected={index === selected}
              onSelect={() => onSelect(index)}
            />
          ))}
        </ol>
      </SortableContext>
    </DndContext>
  )
}

function Row({
  sortKey,
  item,
  index,
  total,
  selected,
  onSelect,
}: {
  sortKey: string
  item: RailItem
  index: number
  total: number
  selected: boolean
  onSelect: () => void
}) {
  const { attributes, listeners, setNodeRef, setActivatorNodeRef, transform, transition, isDragging } = useSortable({
    id: sortKey,
  })
  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Translate.toString(transform), transition }}
      className={`flex items-stretch gap-1 rounded-xs border-3 border-ink bg-white ${selected ? 'shadow-sm' : ''} ${isDragging ? 'relative z-10 shadow-md' : ''}`}
    >
      <button
        ref={setActivatorNodeRef}
        type="button"
        {...attributes}
        {...listeners}
        aria-label={`Move ${item.name}, ${position(index, total)}`}
        className="flex w-8 shrink-0 cursor-grab touch-none items-center justify-center border-r-2 border-ink text-muted active:cursor-grabbing"
      >
        <span aria-hidden="true" className="font-display text-lg leading-none">
          ⠿
        </span>
      </button>
      <button
        type="button"
        aria-current={selected ? 'true' : undefined}
        onClick={onSelect}
        className="flex min-w-0 flex-1 flex-col items-start gap-1 px-3 py-2 text-left aria-[current=true]:bg-yellow"
      >
        <span className="flex w-full items-center gap-2">
          <span className="font-display text-[13px] leading-4 text-muted">{index + 1}</span>
          <span className="min-w-0 truncate font-bold">{item.title}</span>
        </span>
        {item.detail !== undefined && <span className="w-full truncate text-sm text-muted">{item.detail}</span>}
        {item.tags !== undefined && <span className="flex flex-wrap gap-2">{item.tags}</span>}
      </button>
    </li>
  )
}
