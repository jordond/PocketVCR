import {
  type CSSProperties,
  type KeyboardEvent,
  type PointerEvent,
  type ReactNode,
  useEffect,
  useId,
  useRef,
  useState,
} from 'react'

export type RailItem = {
  /**
   * Id (or key) of the entry, or null for an entry the form cannot read.
   */
  id: string | null
  /**
   * Name a move announces: an id or a key.
   */
  name: string
  title: ReactNode
  detail?: ReactNode
  tags?: ReactNode
}

/**
 * Returns each row's key for the drag, unique in the rail. Uses the row's id, or its position
 * while it has no readable id or shares its id with another entry (one being typed, or two the
 * JSON tab left that way).
 */
export function railKeys(ids: readonly (string | null)[]): string[] {
  return ids.map((id, at) => (id === null || ids.indexOf(id) !== ids.lastIndexOf(id) ? `#${at}` : `id:${id}`))
}

const position = (index: number, total: number) => `position ${index + 1} of ${total}`

export const reorderInstructions = (noun: string): string =>
  `To move ${/^[aeiou]/.test(noun) ? 'an' : 'a'} ${noun}, focus its handle and press Space. Move it with the up and down arrows, then press Space to drop it there, or Escape to leave it where it was.`

/**
 * Distance in pixels the pointer travels on a handle before the row follows it.
 */
const DragThreshold = 4

type Box = { top: number; height: number }

type Drag = {
  from: number
  /**
   * Position the row lands on when dropped now.
   */
  over: number
  /**
   * Distance the pointer has carried the row, or null for a move from the keyboard.
   */
  dy: number | null
  /**
   * Where each row sat when the move began.
   */
  boxes: Box[]
  name: string
}

/**
 * Returns how far the row at `index` sits from its place while `drag` is in progress: the moved row
 * follows the pointer (or sits on the position it is over), and the rows it passed make room.
 */
function offsetOf(drag: Drag, index: number): number {
  const { from, over, boxes } = drag
  const moved = boxes[from]
  const target = boxes[over]
  if (moved === undefined || target === undefined) return 0
  if (index === from) {
    if (drag.dy !== null) return drag.dy
    return over > from ? target.top + target.height - (moved.top + moved.height) : target.top - moved.top
  }
  const first = boxes[0]
  const second = boxes[1]
  const gap = first === undefined || second === undefined ? 0 : second.top - (first.top + first.height)
  const step = moved.height + gap
  if (index > from && index <= over) return -step
  if (index < from && index >= over) return step
  return 0
}

/**
 * Returns the position whose row's centre is nearest the centre of the row the pointer carries.
 */
function nearest(boxes: Box[], from: number, dy: number): number {
  const moved = boxes[from]
  if (moved === undefined) return from
  const centre = moved.top + moved.height / 2 + dy
  let best = from
  let distance = Infinity
  boxes.forEach((box, index) => {
    const away = Math.abs(box.top + box.height / 2 - centre)
    if (away < distance) {
      distance = away
      best = index
    }
  })
  return best
}

/**
 * Shows a list whose order matters, drawn like the promos rail. A row moves by dragging its handle,
 * or from the keyboard: Space on the handle, the arrows, Space again. Each move is read out.
 * A row moves through its `style` property and the rail adds no `<style>` element, which the
 * content security policy would refuse.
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
   * Accessible name of the list. Says what its order means.
   */
  label: string
  noun: string
  items: RailItem[]
  selected: number
  onSelect: (index: number) => void
  onMove: (from: number, to: number) => void
}) {
  const keys = railKeys(items.map((item) => item.id))
  const total = items.length
  const instructions = useId()
  const list = useRef<HTMLOListElement>(null)
  const [drag, setDrag] = useState<Drag | null>(null)
  const [announcement, setAnnouncement] = useState('')
  // The handlers read the move from here: a pointer event can arrive before the next render.
  const current = useRef<Drag | null>(null)
  const press = useRef<{ index: number; startY: number } | null>(null)
  const refocus = useRef<number | null>(null)

  const update = (next: Drag | null) => {
    current.current = next
    setDrag(next)
  }

  // React moves a dropped row's element, which takes the focus off its handle.
  useEffect(() => {
    const at = refocus.current
    if (at === null) return
    refocus.current = null
    list.current?.children[at]?.querySelector('button')?.focus()
  })

  const pickUp = (index: number, dy: number | null) => {
    const boxes = [...(list.current?.children ?? [])].map((row) => {
      const { top, height } = row.getBoundingClientRect()
      return { top, height }
    })
    const name = items[index]?.name ?? noun
    update({ from: index, over: dy === null ? index : nearest(boxes, index, dy), dy, boxes, name })
    setAnnouncement(`Picked up ${name}, ${position(index, total)}.`)
  }

  const moveOver = (over: number, dy: number | null) => {
    const active = current.current
    if (active === null) return
    if (over !== active.over) setAnnouncement(`${active.name} is over ${position(over, total)}.`)
    update({ ...active, over, dy })
  }

  const drop = (fromKeyboard: boolean) => {
    const active = current.current
    if (active === null) return
    update(null)
    setAnnouncement(`${active.name} dropped at ${position(active.over, total)}.`)
    if (active.over === active.from) return
    if (fromKeyboard) refocus.current = active.over
    onMove(active.from, active.over)
  }

  const cancel = () => {
    const active = current.current
    press.current = null
    if (active === null) return
    update(null)
    setAnnouncement(`Move cancelled. ${active.name} is back at ${position(active.from, total)}.`)
  }

  const onKeyDown = (index: number) => (event: KeyboardEvent<HTMLButtonElement>) => {
    const active = current.current
    if (event.key === ' ' || event.key === 'Enter') {
      event.preventDefault()
      if (active === null) pickUp(index, null)
      else drop(true)
      return
    }
    if (active === null) return
    if (event.key === 'Escape') {
      event.preventDefault()
      cancel()
    } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      const over = Math.min(total - 1, Math.max(0, active.over + (event.key === 'ArrowDown' ? 1 : -1)))
      moveOver(over, null)
    }
  }

  const onPointerDown = (index: number) => (event: PointerEvent<HTMLButtonElement>) => {
    if (!event.isPrimary || event.button !== 0 || current.current !== null) return
    press.current = { index, startY: event.clientY }
    event.currentTarget.setPointerCapture(event.pointerId)
  }

  const onPointerMove = (event: PointerEvent<HTMLButtonElement>) => {
    const pressed = press.current
    if (pressed === null) return
    const dy = event.clientY - pressed.startY
    const active = current.current
    if (active === null) {
      if (Math.abs(dy) >= DragThreshold) pickUp(pressed.index, dy)
    } else {
      moveOver(nearest(active.boxes, active.from, dy), dy)
    }
  }

  const onPointerUp = () => {
    if (press.current === null) return
    press.current = null
    drop(false)
  }

  // A move from the keyboard ends when its handle loses the focus. One by pointer ends with the pointer.
  const onBlur = () => {
    if (current.current?.dy === null) cancel()
  }

  const styleOf = (index: number): CSSProperties | undefined => {
    if (drag === null) return undefined
    const carried = index === drag.from && drag.dy !== null
    return {
      transform: `translateY(${offsetOf(drag, index)}px)`,
      transition: carried ? undefined : 'transform 150ms ease',
    }
  }

  return (
    <>
      <ol ref={list} aria-label={label} className={`flex flex-col gap-2 ${drag === null ? '' : 'select-none'}`}>
        {items.map((item, index) => (
          <li
            key={keys[index]}
            style={styleOf(index)}
            className={`flex items-stretch gap-1 rounded-xs border-3 border-ink bg-white ${index === selected ? 'shadow-sm' : ''} ${drag?.from === index ? 'relative z-10 shadow-md' : ''}`}
          >
            <button
              type="button"
              aria-roledescription="sortable"
              aria-describedby={instructions}
              aria-label={`Move ${item.name}, ${position(index, total)}`}
              onKeyDown={onKeyDown(index)}
              onBlur={onBlur}
              onPointerDown={onPointerDown(index)}
              onPointerMove={onPointerMove}
              onPointerUp={onPointerUp}
              onPointerCancel={cancel}
              className="flex w-8 shrink-0 cursor-grab touch-none items-center justify-center border-r-2 border-ink text-muted active:cursor-grabbing"
            >
              <span aria-hidden="true" className="font-display text-lg leading-none">
                ⠿
              </span>
            </button>
            <button
              type="button"
              aria-current={index === selected ? 'true' : undefined}
              onClick={() => onSelect(index)}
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
        ))}
      </ol>
      <div id={instructions} hidden>
        {reorderInstructions(noun)}
      </div>
      <div role="status" aria-live="assertive" aria-atomic="true" className="sr-only">
        {announcement}
      </div>
    </>
  )
}
