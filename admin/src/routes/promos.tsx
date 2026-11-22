import { createFileRoute } from '@tanstack/react-router'
import { Promos } from '../pages/Promos'

/** `/promos`; `?id=` picks the promo shown first. */
export const Route = createFileRoute('/promos')({
  validateSearch: (search: Record<string, unknown>): { id?: string } =>
    typeof search.id === 'string' ? { id: search.id } : {},
  component: function PromosRoute() {
    return <Promos selectId={Route.useSearch().id} />
  },
})
