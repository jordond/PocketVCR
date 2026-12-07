// `kit feature` writes the Play Store feature graphic into the Play listing, from the `feature`
// page of shots.pages (brand/feature.html), which `kit shots pages` draws at twice its size and
// writes at half.
import { defineCommand, requireProject } from '@jordond/kit'
import { renderPages } from './_lib/render-page'

const OUT = 'mobile/fastlane/metadata/android/en-US/images/featureGraphic.png'

export default defineCommand({
  description: 'Write the Play Store feature graphic from brand/feature.html',
  group: 'Develop',
  examples: 'kit feature\nkit feature --dry-run   # render it, write nothing',
  async run(ctx) {
    const root = requireProject(ctx).root
    const [made] = await renderPages(
      root,
      'feature',
      [
        {
          page: 'feature',
          rendered: 'feature-1024x500.png',
          out: OUT,
          // Play asks for a JPEG or a 24-bit PNG with no alpha. A downscaled page comes out as one,
          // so it is copied as it is, not cut to the 256 colours `kit og` writes.
          exact: '1024x500',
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
