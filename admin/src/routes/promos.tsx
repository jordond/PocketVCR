import { createFileRoute } from '@tanstack/react-router'
import { Promos } from '../pages/Promos'

export const Route = createFileRoute('/promos')({ component: Promos })
