import { createFileRoute } from '@tanstack/react-router'
import { Experiments } from '../pages/Experiments'

/** `/experiments`; `?key=` picks the experiment shown first. */
export const Route = createFileRoute('/experiments')({
  validateSearch: (search: Record<string, unknown>): { key?: string } =>
    typeof search.key === 'string' ? { key: search.key } : {},
  component: function ExperimentsRoute() {
    return <Experiments selectKey={Route.useSearch().key} />
  },
})
