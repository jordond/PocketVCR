import { AnalyticsPages, AnalyticsPlatforms, AnalyticsRanges } from '@pocketvcr/shared'
import { createFileRoute } from '@tanstack/react-router'
import { z } from 'zod'
import { Analytics } from '../pages/Analytics'

/**
 * `?page=&range=&platform=`: which page of the analytics is up, over how long and for which platform.
 */
const Search = z.object({
  page: z.enum(AnalyticsPages).default('overview').catch('overview'),
  range: z.enum(AnalyticsRanges).default('30d').catch('30d'),
  platform: z.enum(AnalyticsPlatforms).default('all').catch('all'),
})

export const Route = createFileRoute('/analytics')({
  validateSearch: (search) => Search.parse(search),
  component: function AnalyticsRoute() {
    const search = Route.useSearch()
    const navigate = Route.useNavigate()
    return (
      <Analytics
        {...search}
        onChange={(change) => void navigate({ search: (current) => ({ ...current, ...change }), replace: true })}
      />
    )
  },
})
