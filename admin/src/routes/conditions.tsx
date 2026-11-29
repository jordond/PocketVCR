import { createFileRoute } from '@tanstack/react-router'
import { z } from 'zod'
import { Conditions } from '../pages/Conditions'

/**
 * `?id=`: selects the condition shown first. Anything but a string is dropped.
 */
const Search = z.object({ id: z.string().optional().catch(undefined) })

export const Route = createFileRoute('/conditions')({
  validateSearch: (search) => Search.parse(search),
  component: function ConditionsRoute() {
    return <Conditions selectId={Route.useSearch().id} />
  },
})
