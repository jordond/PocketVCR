import { type ReactNode, useId } from 'react'

export type FieldIds = { id: string; describedBy: string | undefined; invalid: boolean }

const isInvalid = (error: string | null | undefined): error is string => error != null && error !== ''

/**
 * The ids that describe the control of the field `id`: its hint's when `hasHint`, its error's when
 * `invalid`, or none.
 */
function describedBy(id: string, hasHint: boolean, invalid: boolean): string | undefined {
  return [hasHint ? `${id}-hint` : null, invalid ? `${id}-error` : null].filter(Boolean).join(' ') || undefined
}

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
  const invalid = isInvalid(error)
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm leading-[18px] font-bold">
        {label}
      </label>
      {hint !== undefined && (
        <p id={`${id}-hint`} className="text-sm text-muted">
          {hint}
        </p>
      )}
      {children({ id, describedBy: describedBy(id, hint !== undefined, invalid), invalid })}
      {invalid && <ErrorText id={`${id}-error`}>{error}</ErrorText>}
    </div>
  )
}

/**
 * A field's error: a mark and the words, never the colour alone.
 */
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
  const invalid = isInvalid(error)
  return (
    <fieldset
      aria-describedby={describedBy(id, hint !== undefined, invalid)}
      aria-invalid={invalid || undefined}
      className="flex flex-col gap-2"
    >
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
