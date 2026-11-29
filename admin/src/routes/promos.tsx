import { createFileRoute } from '@tanstack/react-router'
import { z } from 'zod'
import { Promos } from '../pages/Promos'

/**
 * `?id=`: selects the promo shown first. Anything but a string is dropped.
 */
const Search = z.object({ id: z.string().optional().catch(undefined) })

export const Route = createFileRoute('/promos')({
  validateSearch: (search) => Search.parse(search),
  component: function PromosRoute() {
    return <Promos selectId={Route.useSearch().id} />
  },
})
