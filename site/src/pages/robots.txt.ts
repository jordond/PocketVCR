import type { APIRoute } from 'astro'
import { site } from '../site'

// Allows every crawler and names the sitemap that `@astrojs/sitemap` writes.
export const GET: APIRoute = () => {
  const lines = ['User-agent: *', 'Allow: /', `Sitemap: ${site.url}/sitemap-index.xml`, '']

  return new Response(lines.join('\n'), { headers: { 'Content-Type': 'text/plain; charset=utf-8' } })
}
