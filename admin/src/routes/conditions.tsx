import { createFileRoute } from '@tanstack/react-router'
import { Conditions } from '../pages/Conditions'

/** `/conditions`; `?id=` picks the condition shown first. */
export const Route = createFileRoute('/conditions')({
  validateSearch: (search: Record<string, unknown>): { id?: string } =>
    typeof search.id === 'string' ? { id: search.id } : {},
  component: function ConditionsRoute() {
    return <Conditions selectId={Route.useSearch().id} />
  },
})
