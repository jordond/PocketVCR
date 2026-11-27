import { useQuery } from '@tanstack/react-query'
import { createRootRoute, Outlet } from '@tanstack/react-router'
import { ConflictDialog } from '../editor/ConflictDialog'
import { DraftBar } from '../editor/DraftBar'
import { DraftProvider } from '../editor/DraftProvider'
import { getMe } from '../lib/api'
import { type RailEntry, Shell } from '../ui/Shell'

/** The rail: the overview, the editors, the usage counts, and the record of what was published. */
const Screens: RailEntry[] = [
  { label: 'Overview', to: '/' },
  { label: 'Placements', to: '/placements' },
  { label: 'Promos', to: '/promos' },
  { label: 'Conditions', to: '/conditions' },
  { label: 'Experiments', to: '/experiments' },
  { label: 'Analytics', to: '/analytics' },
  { label: 'History', to: '/history' },
  { label: 'Audit', to: '/audit' },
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

/** Every screen, under the one draft that the editors share (docs/admin.md, "The draft"). */
function Root() {
  return (
    <DraftProvider>
      <Shell rail={Screens} signedIn={<SignedIn />} footer={<DraftBar />}>
        <Outlet />
      </Shell>
      <ConflictDialog />
    </DraftProvider>
  )
}

export const Route = createRootRoute({ component: Root })
