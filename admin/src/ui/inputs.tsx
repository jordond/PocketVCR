import type { InputHTMLAttributes, ReactNode, SelectHTMLAttributes, TextareaHTMLAttributes } from 'react'
import type { FieldIds } from './Field'

/**
 * Form controls: native elements in the design system's look. White, with a
 * `borders.regular` ink outline, `shapes.sm` corners, and the danger outline when invalid.
 * Each takes the ids of its `Field`.
 */
const Control =
  'w-full rounded-sm border-3 border-ink bg-white px-3 py-2 text-base text-ink aria-[invalid=true]:border-danger disabled:border-muted disabled:text-muted [&[readonly]]:bg-paper'

const fieldProps = (ids: FieldIds | undefined) =>
  ids === undefined ? {} : { id: ids.id, 'aria-describedby': ids.describedBy, 'aria-invalid': ids.invalid || undefined }

export function TextInput({
  ids,
  className = '',
  ...props
}: InputHTMLAttributes<HTMLInputElement> & { ids?: FieldIds }) {
  return <input type="text" className={`${Control} ${className}`} {...fieldProps(ids)} {...props} />
}

export function TextArea({
  ids,
  className = '',
  ...props
}: TextareaHTMLAttributes<HTMLTextAreaElement> & { ids?: FieldIds }) {
  return <textarea className={`${Control} font-mono text-sm leading-5 ${className}`} {...fieldProps(ids)} {...props} />
}

export function Select({
  ids,
  className = '',
  children,
  ...props
}: SelectHTMLAttributes<HTMLSelectElement> & { ids?: FieldIds; children: ReactNode }) {
  return (
    <select className={`${Control} ${className}`} {...fieldProps(ids)} {...props}>
      {children}
    </select>
  )
}

type ChoiceProps = InputHTMLAttributes<HTMLInputElement> & { label: ReactNode; description?: ReactNode }

function ChoiceInput({ type, label, description, ...props }: ChoiceProps & { type: 'checkbox' | 'radio' }) {
  return (
    <label className="flex items-start gap-3">
      <input type={type} className="mt-0.5 size-5 shrink-0 accent-magenta" {...props} />
      <span className="flex flex-col">
        <span className="font-bold">{label}</span>
        {description !== undefined && <span className="text-sm text-muted">{description}</span>}
      </span>
    </label>
  )
}

/**
 * Shows a check box with its label beside it, and a sentence under the label when one is given.
 */
export function Check(props: ChoiceProps) {
  return <ChoiceInput {...props} type="checkbox" />
}

/**
 * Shows one choice of a group of radio buttons, with its label and a line under
 * it when one is given.
 */
export function Choice(props: ChoiceProps) {
  return <ChoiceInput {...props} type="radio" />
}

/**
 * Shows an on/off switch: a button with the `switch` role. Its state is written in words beside the
 * track, as well as shown by the thumb's position and colour.
 */
export function Switch({
  checked,
  onChange,
  label,
  disabled,
  describedBy,
}: {
  checked: boolean
  onChange: (checked: boolean) => void
  label: string
  disabled?: boolean
  describedBy?: string
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      aria-describedby={describedBy}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className="group inline-flex items-center gap-3 rounded-full disabled:text-muted"
    >
      <span
        aria-hidden="true"
        className="relative h-7 w-12 rounded-full border-3 border-ink bg-white transition-colors group-aria-checked:bg-teal"
      >
        <span className="absolute top-0.5 left-0.5 size-4 rounded-full border-2 border-ink bg-white transition-transform group-aria-checked:translate-x-5 group-aria-checked:bg-yellow" />
      </span>
      <span className="font-bold">{checked ? 'On' : 'Off'}</span>
    </button>
  )
}
