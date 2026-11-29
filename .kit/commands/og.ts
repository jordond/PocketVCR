// `kit og` writes the site's Open Graph image, site/public/og.png, from the `og` page of
// shots.pages (brand/og.html), rendered at twice its size and scaled down.
import { defineCommand } from '@jordond/kit'
import { renderPages } from './_lib/render-page'
import { requireRoot } from './_lib/root'

const OUT = 'site/public/og.png'

export default defineCommand({
  description: "Write the site's Open Graph image from brand/og.html",
  group: 'Develop',
  examples: 'kit og\nkit og --dry-run   # render it, write nothing',
  async run(ctx) {
    const root = requireRoot(ctx, 'kit og')
    const [made] = await renderPages(
      root,
      'og',
      [
        {
          page: 'og',
          rendered: 'og-2400x1260.png',
          out: OUT,
          // The art is flat colour, so 256 colours without dithering loses only the smoothing of a
          // few edges and keeps the file far under what a full-colour PNG weighs.
          convert: ['-filter', 'Lanczos', '-resize', '1200x630!', '+dither', '-colors', '256'],
          format: 'PNG8',
        },
      ],
      ctx.flags.dryRun,
    )
    const bytes = made?.bytes ?? 0
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ file: OUT, bytes, written: !ctx.flags.dryRun })}\n`)
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    ctx.log.success(`${verb} ${OUT} (${Math.round(bytes / 1024)} KB)`)
  },
})
