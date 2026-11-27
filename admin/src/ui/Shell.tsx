import { Link } from '@tanstack/react-router'
import type { ReactNode } from 'react'

/** A screen of the side rail, by its route. */
export type RailEntry = {
  label: string
  to: '/' | '/placements' | '/promos' | '/conditions' | '/experiments' | '/analytics' | '/history' | '/audit'
}

/**
 * The page around every screen: a skip link, a header with who is signed in, the side rail on the
 * ink ground, the main region on paper, and under it [footer], the draft's bar, which stays in view.
 * The rail's links move within the page, so the draft above the routes is kept.
 */
export function Shell({
  rail,
  signedIn,
  footer,
  children,
}: {
  rail: RailEntry[]
  signedIn: ReactNode
  footer?: ReactNode
  children: ReactNode
}) {
  return (
    <div className="min-h-screen md:grid md:grid-cols-[240px_1fr]">
      <a
        href="#main"
        className="sr-only z-10 rounded-xs bg-yellow px-3 py-2 font-display text-ink focus:not-sr-only focus:absolute focus:top-2 focus:left-2"
      >
        Skip to the page
      </a>
      <div className="on-ink bg-ink text-paper md:min-h-screen">
        <header className="border-b-3 border-ink-deep px-5 py-5">
          <p className="font-display text-xl leading-6">PocketVCR</p>
          <p className="text-sm text-muted-on-ink">Store display and analytics</p>
        </header>
        <nav aria-label="Screens" className="px-3 py-4">
          <ul className="flex flex-wrap gap-2 md:flex-col">
            {rail.map((entry) => (
              <li key={entry.to}>
                <Link
                  to={entry.to}
                  activeOptions={{ exact: entry.to === '/' }}
                  className="block rounded-xs border-3 border-transparent px-3 py-2 font-bold aria-[current=page]:border-ink-deep aria-[current=page]:bg-yellow aria-[current=page]:text-ink aria-[current=page]:shadow-rail"
                >
                  {entry.label}
                </Link>
              </li>
            ))}
          </ul>
        </nav>
      </div>
      <div className="flex min-w-0 flex-col">
        <header className="flex items-center justify-end border-b-3 border-ink px-6 py-3 text-sm">{signedIn}</header>
        <main id="main" tabIndex={-1} className="flex-1 px-6 py-8">
          {children}
        </main>
        {footer}
      </div>
    </div>
  )
}
