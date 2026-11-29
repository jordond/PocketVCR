import type { ReactNode } from 'react'

/**
 * A white card with an ink outline and a hard offset shadow (`elevation.md`), titled in Bungee.
 */
export function Card({ title, children, className = '' }: { title?: string; children: ReactNode; className?: string }) {
  return (
    <section className={`rounded-xs border-3 border-ink bg-white p-5 shadow-md ${className}`}>
      {title !== undefined && <h2 className="mb-3 font-display text-base leading-[18px]">{title}</h2>}
      {children}
    </section>
  )
}
