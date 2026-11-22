import type { ReactNode } from 'react'

/** A printed tag, tilted a few degrees as the app's are: yellow with ink text, or white. */
export function Tag({ children, tone = 'yellow' }: { children: ReactNode; tone?: 'yellow' | 'white' }) {
  const fill = tone === 'yellow' ? 'bg-yellow' : 'bg-white'
  return (
    <span
      className={`inline-block -rotate-2 rounded-xs border-2 border-ink px-2 py-0.5 font-display text-[13px] leading-4 text-ink ${fill}`}
    >
      {children}
    </span>
  )
}
