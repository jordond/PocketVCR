import { type ReactNode, useEffect, useId, useRef } from 'react'

/**
 * Returns focus to `opener`, or to the page's main region when `opener` is gone. That happens
 * when a publish unmounts the bar's Review button, and when the conflict dialog opens from
 * inside the review. The main region is a stable target beside the bar's status line, which
 * reads out what happened.
 */
function returnFocus(opener: Element | null) {
  const back = opener instanceof HTMLElement && opener.isConnected ? opener : document.getElementById('main')
  back?.focus()
}

/**
 * Modal dialog on the native `<dialog>`. The browser moves focus into it, keeps it there, makes the
 * page behind it inert and closes it on Escape. On closing, focus returns to the element that had
 * it before, or to the main region when that element is gone. It is white, with an ink outline,
 * `shapes.md` corners and a hard shadow, titled in Bungee. It uses the native element instead of a
 * library, since a library's scroll lock adds a `<style>` element, which the dashboard's content
 * security policy refuses.
 */
export function Dialog({
  open,
  onClose,
  title,
  description,
  children,
  footer,
  wide = false,
}: {
  open: boolean
  /**
   * Called when the dialog asks to close: Escape, or a button of its own that calls it.
   */
  onClose: () => void
  title: string
  description?: ReactNode
  children?: ReactNode
  footer?: ReactNode
  wide?: boolean
}) {
  const ref = useRef<HTMLDialogElement>(null)
  const opener = useRef<Element | null>(null)
  const id = useId()
  const shown = useRef(false)

  // A dialog removed while open (the bar and its review go once a publish
  // lands) also returns focus.
  useEffect(
    () => () => {
      if (shown.current) returnFocus(opener.current)
    },
    [],
  )

  useEffect(() => {
    const dialog = ref.current
    if (dialog === null) return
    if (open && !dialog.open) {
      opener.current = document.activeElement
      dialog.showModal()
      shown.current = true
    } else if (!open && dialog.open) {
      dialog.close()
      shown.current = false
      returnFocus(opener.current)
    }
  }, [open])

  return (
    <dialog
      ref={ref}
      aria-labelledby={`${id}-title`}
      aria-describedby={description === undefined ? undefined : `${id}-description`}
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      className={`m-auto max-h-[90vh] w-[calc(100%-2rem)] overflow-auto rounded-md border-3 border-ink bg-white p-0 text-ink shadow-md backdrop:bg-ink/60 ${wide ? 'max-w-[880px]' : 'max-w-[560px]'}`}
    >
      {open && (
        <div className="flex flex-col gap-4 p-6">
          <h2 id={`${id}-title`} className="font-display text-xl leading-6">
            {title}
          </h2>
          {description !== undefined && (
            <div id={`${id}-description`} className="text-muted">
              {description}
            </div>
          )}
          {children}
          {footer !== undefined && <div className="flex flex-wrap justify-end gap-3 pt-2">{footer}</div>}
        </div>
      )}
    </dialog>
  )
}
