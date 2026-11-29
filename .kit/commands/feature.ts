// `kit feature` writes the Play Store feature graphic into the Play listing, from the `feature`
// page of shots.pages (brand/feature.html), rendered at twice its size and scaled down.
import { defineCommand } from '@jordond/kit'
import { renderPages } from './_lib/render-page'
import { requireRoot } from './_lib/root'

const OUT = 'mobile/fastlane/metadata/android/en-US/images/featureGraphic.png'

export default defineCommand({
  description: 'Write the Play Store feature graphic from brand/feature.html',
  group: 'Develop',
  examples: 'kit feature\nkit feature --dry-run   # render it, write nothing',
  async run(ctx) {
    const root = requireRoot(ctx, 'kit feature')
    const [made] = await renderPages(
      root,
      'feature',
      [
        {
          page: 'feature',
          rendered: 'feature-2048x1000.png',
          out: OUT,
          // Play asks for a JPEG or a 24-bit PNG with no alpha, so this is a full-colour PNG with
          // the alpha channel dropped, not the 256-colour one `kit og` writes.
          convert: ['-filter', 'Lanczos', '-resize', '1024x500!', '-alpha', 'off'],
          format: 'PNG24',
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
