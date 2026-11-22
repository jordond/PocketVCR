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
import { describeTarget } from '../../lib/targets'
import { type DraftPromo, PromoStatusLabel, type PromoStatus, promoStatus } from '../../lib/promo-draft'
import { Tag, type TagTone } from '../../ui/Tag'

const StatusTone: Record<PromoStatus, TagTone> = {
  live: 'teal',
  scheduled: 'yellow',
  ended: 'white',
  'off-catalog': 'danger',
  nowhere: 'danger',
}

/** A rail row's key for the drag: its id, or its id and place while two promos share an id mid-edit. */
export function railKeys(promos: (DraftPromo | null)[]): string[] {
  const counts = new Map<string, number>()
  for (const promo of promos) if (promo !== null) counts.set(promo.id, (counts.get(promo.id) ?? 0) + 1)
  return promos.map((promo, index) =>
    promo === null ? `#entry-${index}` : (counts.get(promo.id) ?? 0) > 1 ? `${promo.id}#${index}` : promo.id,
  )
}

const nameOfPromo = (promo: DraftPromo | null): string =>
  promo === null ? 'the entry that is not a promo' : promo.id === '' ? 'the promo with no id' : promo.id

const position = (index: number, total: number) => `position ${index + 1} of ${total}`

export const ReorderInstructions =
  'To move a promo, focus its handle and press Space. Move it with the up and down arrows, then press Space to drop it there, or Escape to leave it where it was.'

/**
 * The promos in priority order, each with its status and its problems. A promo moves by dragging its
 * handle, or from the keyboard: Space on the handle, the arrows, Space again. Each move is read out.
 */
export function PromoRail({
  promos,
  selected,
  now,
  problemCounts,
  onSelect,
  onMove,
}: {
  /** The promos list as it is, null where an entry is not a promo the form can read. */
  promos: (DraftPromo | null)[]
  selected: number
  now: number
  problemCounts: number[]
  onSelect: (index: number) => void
  onMove: (from: number, to: number) => void
}) {
  const keys = railKeys(promos)
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 4 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  )
  const nameOf = (key: UniqueIdentifier) => nameOfPromo(promos[keys.indexOf(String(key))] ?? null)
  const indexOf = (key: UniqueIdentifier | undefined) => (key === undefined ? -1 : keys.indexOf(String(key)))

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
        screenReaderInstructions: { draggable: ReorderInstructions },
        announcements: {
          onDragStart: ({ active }) =>
            `Picked up ${nameOf(active.id)}, ${position(indexOf(active.id), promos.length)}.`,
          onDragOver: ({ active, over }) =>
            over === null ? undefined : `${nameOf(active.id)} is over ${position(indexOf(over.id), promos.length)}.`,
          onDragEnd: ({ active, over }) =>
            over === null
              ? `${nameOf(active.id)} dropped where it was.`
              : `${nameOf(active.id)} dropped at ${position(indexOf(over.id), promos.length)}.`,
          onDragCancel: ({ active }) =>
            `Move cancelled. ${nameOf(active.id)} is back at ${position(indexOf(active.id), promos.length)}.`,
        },
      }}
    >
      <SortableContext items={keys} strategy={verticalListSortingStrategy}>
        <ol aria-label="Promos, first match first" className="flex flex-col gap-2">
          {promos.map((promo, index) => (
            <RailRow
              key={keys[index]}
              sortKey={keys[index] ?? String(index)}
              promo={promo}
              index={index}
              total={promos.length}
              selected={index === selected}
              status={promo === null ? null : promoStatus(promo, now)}
              problems={problemCounts[index] ?? 0}
              onSelect={() => onSelect(index)}
            />
          ))}
        </ol>
      </SortableContext>
    </DndContext>
  )
}

function RailRow({
  sortKey,
  promo,
  index,
  total,
  selected,
  status,
  problems,
  onSelect,
}: {
  sortKey: string
  promo: DraftPromo | null
  index: number
  total: number
  selected: boolean
  status: PromoStatus | null
  problems: number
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
        aria-label={`Move ${nameOfPromo(promo)}, ${position(index, total)}`}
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
          <span className="min-w-0 truncate font-bold">
            {promo === null ? 'Not a promo' : promo.id === '' ? 'No id yet' : promo.id}
          </span>
        </span>
        <span className="w-full truncate text-sm text-muted">
          {promo === null
            ? 'An entry the form cannot edit'
            : typeof promo.target === 'string'
              ? describeTarget(promo.target)
              : 'No target'}
        </span>
        <span className="flex flex-wrap gap-2">
          {status !== null && <Tag tone={StatusTone[status]}>{PromoStatusLabel[status]}</Tag>}
          {problems > 0 && <Tag tone="danger">{problems === 1 ? '1 problem' : `${problems} problems`}</Tag>}
        </span>
      </button>
    </li>
  )
}
