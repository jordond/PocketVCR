import type { ButtonHTMLAttributes } from 'react'

/**
 * The primary button of the design system: a magenta pill with an ink outline and a hard ink shadow,
 * which it loses when pressed. Its label is in Bungee.
 */
export function Button({ className = '', type = 'button', ...props }: ButtonHTMLAttributes<HTMLButtonElement>) {
  return (
    <button
      type={type}
      className={`rounded-full border-3 border-ink bg-magenta px-5 py-2 font-display text-[15px] leading-[18px] text-white shadow-sm active:translate-x-1 active:translate-y-1 active:shadow-none disabled:border-muted disabled:bg-white disabled:text-muted disabled:shadow-none ${className}`}
      {...props}
    />
  )
}
