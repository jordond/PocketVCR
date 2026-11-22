import { useQuery } from '@tanstack/react-query'
import { createRootRoute, Outlet, useRouterState } from '@tanstack/react-router'
import { getMe } from '../lib/api'
import { type RailEntry, Shell } from '../ui/Shell'

/** The rail: the overview, then the screens the editor brings (epic milestone 7b), shown as to come. */
const screens = (path: string): RailEntry[] => [
  { label: 'Overview', href: '/', current: path === '/' },
  { label: 'Placements' },
  { label: 'Promos' },
  { label: 'History' },
  { label: 'Audit' },
]

function SignedIn() {
  const me = useQuery({ queryKey: ['me'], queryFn: getMe })
  if (me.isPending) return <span className="text-muted">Checking who is signed in…</span>
  if (me.isError) return <span className="text-danger">{me.error.message}</span>
  return (
    <span>
      Signed in as <strong>{me.data.actor}</strong>
    </span>
  )
}

function Root() {
  const path = useRouterState({ select: (state) => state.location.pathname })
  return (
    <Shell rail={screens(path)} signedIn={<SignedIn />}>
      <Outlet />
    </Shell>
  )
}

export const Route = createRootRoute({ component: Root })
