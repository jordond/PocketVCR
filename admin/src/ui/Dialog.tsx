import { type ReactNode, useEffect, useId, useRef } from 'react'

/**
 * A modal dialog on the native `<dialog>`: the browser moves focus into it, keeps it there, makes the
 * page behind it inert and closes it on Escape. On closing, focus goes back to what had it before it
 * opened, or to the main region when that is gone. White, an ink outline, `shapes.md` corners and a hard shadow, titled in Bungee. A native
 * element and not a library's, since a library's scroll lock adds a `<style>` element, which the
 * dashboard's content security policy refuses.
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
  /** Called when the dialog asks to close: Escape, or a button of its own that calls it. */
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

  // A dialog removed while open (the bar and its review go once a publish lands) gives focus back too.
  useEffect(
    () => () => {
      if (!shown.current) return
      const back =
        opener.current instanceof HTMLElement && opener.current.isConnected
          ? opener.current
          : document.getElementById('main')
      back?.focus()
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
      // The opener can be gone by now: a publish unmounts the bar's Review button, and the conflict
      // dialog opens from inside the review. Then focus goes to the page's main region, a stable place
      // beside the bar's status line, which reads out what happened.
      const back =
        opener.current instanceof HTMLElement && opener.current.isConnected
          ? opener.current
          : document.getElementById('main')
      back?.focus()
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
