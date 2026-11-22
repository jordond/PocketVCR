import type { ReactNode } from 'react'
import { Tag } from './Tag'

/** A screen of the side rail. One without `href` is to come, shown and not a link. */
export type RailEntry = { label: string; href?: string; current?: boolean }

/**
 * The page around every screen: a skip link, a header with who is signed in, the side rail on the
 * ink ground, and the main region on paper.
 */
export function Shell({ rail, signedIn, children }: { rail: RailEntry[]; signedIn: ReactNode; children: ReactNode }) {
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
          <p className="text-sm text-muted-on-ink">Store display admin</p>
        </header>
        <nav aria-label="Screens" className="px-3 py-4">
          <ul className="flex flex-col gap-2">
            {rail.map((entry) => (
              <li key={entry.label}>
                {entry.href === undefined ? (
                  <span
                    aria-disabled="true"
                    className="flex items-center justify-between gap-2 rounded-xs px-3 py-2 text-muted-on-ink"
                  >
                    {entry.label}
                    <Tag tone="white">Soon</Tag>
                  </span>
                ) : (
                  <a
                    href={entry.href}
                    aria-current={entry.current === true ? 'page' : undefined}
                    className="block rounded-xs border-3 border-transparent px-3 py-2 font-bold aria-[current=page]:border-ink-deep aria-[current=page]:bg-yellow aria-[current=page]:text-ink aria-[current=page]:shadow-rail"
                  >
                    {entry.label}
                  </a>
                )}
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
      </div>
    </div>
  )
}
