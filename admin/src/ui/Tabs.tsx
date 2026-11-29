import { type KeyboardEvent, type ReactNode, useId, useRef } from 'react'

export type TabItem<T extends string> = { value: T; label: string }

/**
 * Shows a row of tab buttons over one panel. The arrow keys, Home and End move between the tabs and
 * select as they go. Tab moves on into the panel. The selected tab is yellow with an ink outline,
 * and marked `aria-selected`, not only coloured.
 */
export function Tabs<T extends string>({
  label,
  tabs,
  value,
  onChange,
  children,
}: {
  label: string
  tabs: TabItem<T>[]
  value: T
  onChange: (value: T) => void
  children: ReactNode
}) {
  const id = useId()
  const refs = useRef(new Map<T, HTMLButtonElement>())

  const move = (event: KeyboardEvent, index: number) => {
    const last = tabs.length - 1
    const next =
      event.key === 'ArrowRight'
        ? (index + 1) % tabs.length
        : event.key === 'ArrowLeft'
          ? (index + last) % tabs.length
          : event.key === 'Home'
            ? 0
            : event.key === 'End'
              ? last
              : null
    if (next === null) return
    event.preventDefault()
    const tab = tabs[next]
    if (tab === undefined) return
    onChange(tab.value)
    refs.current.get(tab.value)?.focus()
  }

  return (
    <div className="flex flex-col gap-4">
      <div role="tablist" aria-label={label} className="flex flex-wrap gap-2">
        {tabs.map((tab, index) => {
          const selected = tab.value === value
          return (
            <button
              key={tab.value}
              ref={(element) => {
                if (element === null) refs.current.delete(tab.value)
                else refs.current.set(tab.value, element)
              }}
              type="button"
              role="tab"
              id={`${id}-${tab.value}`}
              aria-selected={selected}
              aria-controls={`${id}-panel`}
              tabIndex={selected ? 0 : -1}
              onClick={() => onChange(tab.value)}
              onKeyDown={(event) => move(event, index)}
              className="rounded-full border-3 border-ink bg-white px-4 py-1 font-display text-[13px] leading-4 aria-selected:bg-yellow aria-selected:shadow-sm"
            >
              {tab.label}
            </button>
          )
        })}
      </div>
      <div role="tabpanel" id={`${id}-panel`} aria-labelledby={`${id}-${value}`} tabIndex={0}>
        {children}
      </div>
    </div>
  )
}
