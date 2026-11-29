import type { ReactNode } from 'react'

/**
 * Shows a screen's title in Bungee, with the app's echo: a hard magenta copy offset
 * down and to the end.
 */
export function ScreenTitle({ children }: { children: ReactNode }) {
  return (
    <h1 className="font-display text-[40px] leading-10 text-ink [text-shadow:3px_3px_0_var(--color-magenta)]">
      {children}
    </h1>
  )
}
