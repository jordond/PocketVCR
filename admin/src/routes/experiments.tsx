import { createFileRoute } from '@tanstack/react-router'
import { z } from 'zod'
import { Experiments } from '../pages/Experiments'

/**
 * `?key=`: selects the experiment shown first. Anything but a string is dropped.
 */
const Search = z.object({ key: z.string().optional().catch(undefined) })

export const Route = createFileRoute('/experiments')({
  validateSearch: (search) => Search.parse(search),
  component: function ExperimentsRoute() {
    return <Experiments selectKey={Route.useSearch().key} />
  },
})
