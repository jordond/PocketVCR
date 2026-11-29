import { definePreflight, KitError } from '@jordond/kit'

// The PVCR_* values each platform's release must be built with (tools/buildconfig/README.md). A build
// without them is a working app that talks to no server, reports no crash and sells nothing.
const required: Record<'ios' | 'android', string[]> = {
  ios: ['PVCR_API_URL', 'PVCR_SENTRY_DSN', 'PVCR_REVENUECAT_IOS'],
  android: ['PVCR_API_URL', 'PVCR_SENTRY_DSN', 'PVCR_REVENUECAT_ANDROID'],
}

export function missingBuildValues(platform: 'ios' | 'android', env: Record<string, string | undefined>): string[] {
  return required[platform].filter((name) => !env[name]?.trim())
}

export default definePreflight({
  title: 'build config values',
  check(_ctx, info) {
    const missing = missingBuildValues(info.platform, process.env)
    if (missing.length) {
      throw new KitError(
        `The release would ship without ${missing.join(', ')}`,
        'Set them in .env, or in the APP_DOTENV secret on CI (.env.example)',
      )
    }
  },
})
