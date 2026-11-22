import { type ReactNode, useId } from 'react'

/** The ids that tie a control to its label, its hint and its error. */
export type FieldIds = { id: string; describedBy: string | undefined; invalid: boolean }

/**
 * A labelled field: the label in Rubik 700, a hint under it, the control, and the error under the
 * control, in words and in the danger colour, tied to it with `aria-describedby` and `aria-invalid`.
 */
export function Field({
  label,
  hint,
  error,
  children,
}: {
  label: ReactNode
  hint?: ReactNode
  error?: string | null | undefined
  children: (ids: FieldIds) => ReactNode
}) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const invalid = error != null && error !== ''
  const describedBy =
    [hint === undefined ? null : hintId, invalid ? errorId : null].filter(Boolean).join(' ') || undefined
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm leading-[18px] font-bold">
        {label}
      </label>
      {hint !== undefined && (
        <p id={hintId} className="text-sm text-muted">
          {hint}
        </p>
      )}
      {children({ id, describedBy, invalid })}
      {invalid && <ErrorText id={errorId}>{error}</ErrorText>}
    </div>
  )
}

/** A field's error: a mark and the words, never the colour alone. */
export function ErrorText({ id, children }: { id?: string; children: ReactNode }) {
  return (
    <p id={id} className="text-sm font-bold text-danger">
      <span aria-hidden="true">✖ </span>
      {children}
    </p>
  )
}

/**
 * A group of checks or choices under one legend, with a hint and an error tied to the group.
 */
export function FieldSet({
  legend,
  hint,
  error,
  children,
}: {
  legend: ReactNode
  hint?: ReactNode
  error?: string | null | undefined
  children: ReactNode
}) {
  const id = useId()
  const invalid = error != null && error !== ''
  const describedBy =
    [hint === undefined ? null : `${id}-hint`, invalid ? `${id}-error` : null].filter(Boolean).join(' ') || undefined
  return (
    <fieldset aria-describedby={describedBy} aria-invalid={invalid || undefined} className="flex flex-col gap-2">
      <legend className="mb-1.5 text-sm leading-[18px] font-bold">{legend}</legend>
      {hint !== undefined && (
        <p id={`${id}-hint`} className="-mt-1 text-sm text-muted">
          {hint}
        </p>
      )}
      {children}
      {invalid && <ErrorText id={`${id}-error`}>{error}</ErrorText>}
    </fieldset>
  )
}
