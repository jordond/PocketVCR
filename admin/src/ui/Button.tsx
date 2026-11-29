import type { ButtonHTMLAttributes } from 'react'

export type ButtonVariant = 'primary' | 'outline' | 'danger'

const Fill: Record<ButtonVariant, string> = {
  primary: 'bg-magenta text-white',
  outline: 'bg-white text-ink',
  danger: 'bg-danger text-white',
}

/**
 * A button of the design system: a pill with an ink outline and a hard ink shadow, which it loses
 * when pressed, its label in Bungee. `primary` is magenta, the one main action of a place. `outline`
 * is white, for the others. `danger` is for what removes or throws away. `small` is the compact size.
 */
export function Button({
  className = '',
  type = 'button',
  variant = 'primary',
  small = false,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: ButtonVariant; small?: boolean }) {
  const size = small ? 'px-3 py-1 text-[13px] leading-4' : 'px-5 py-2 text-[15px] leading-[18px]'
  return (
    <button
      type={type}
      className={`rounded-full border-3 border-ink font-display shadow-sm active:translate-x-1 active:translate-y-1 active:shadow-none disabled:translate-0 disabled:border-muted disabled:bg-white disabled:text-muted disabled:shadow-none ${Fill[variant]} ${size} ${className}`}
      {...props}
    />
  )
}
