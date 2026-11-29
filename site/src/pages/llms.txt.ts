import type { APIRoute } from 'astro'
import { legal, liveStores, site } from '../site'

// Follows llmstxt.org: a title, a quoted summary, detail, then link sections. Reads the page's own
// constants, so it cannot drift from the page.
export const GET: APIRoute = () => {
  const lines = [
    `# ${site.name}`,
    '',
    `> ${site.description}`,
    '',
    `${site.name} is an app for iOS and Android. It puts the videos already on a phone onto virtual VHS tapes with handwritten labels, plays them on a deck with working transport controls and the look of a tape recording, and exports the result as a video to share.`,
    '',
    '## Links',
    '',
    `- [${site.name}](${site.url}): the home page`,
    ...liveStores().map(({ name, url }) => `- [${name}](${url}): ${site.name} on the ${name}`),
    `- [Help](${site.url}${site.helpUrl}): how to contact support`,
    ...legal.pages.map((page) => `- [${page.title}](${site.url}${page.href})`),
    '',
  ]

  return new Response(lines.join('\n'), { headers: { 'Content-Type': 'text/plain; charset=utf-8' } })
}
