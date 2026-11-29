import type { ReactNode } from 'react'

export type TagTone = 'yellow' | 'white' | 'teal' | 'danger'

const Fill: Record<TagTone, string> = {
  yellow: 'border-ink bg-yellow text-ink',
  white: 'border-ink bg-white text-ink',
  teal: 'border-ink bg-teal text-white',
  danger: 'border-danger bg-white text-danger',
}

/**
 * Shows a printed tag, tilted a few degrees like the app's. Yellow with ink text, white,
 * teal with white text, or white with danger text and outline. The words carry the meaning.
 * The colour only helps.
 */
export function Tag({ children, tone = 'yellow' }: { children: ReactNode; tone?: TagTone }) {
  return (
    <span
      className={`inline-block shrink-0 -rotate-2 rounded-xs border-2 px-2 py-0.5 font-display text-[13px] leading-4 whitespace-nowrap ${Fill[tone]}`}
    >
      {children}
    </span>
  )
}
