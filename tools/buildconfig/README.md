# Build config plugin

A local Kotlin Toolchain plugin (`product: jvm/amper-plugin`) that writes `BuildConfig`, the values the app takes from
the environment at build time. It is enabled on `mobile/core` (`plugins: { buildconfig: enabled }`) and registered in
`project.yaml`. Nothing from this module is in the app binaries.

On every build it reads these variables and writes `com.pocketvcr.core.platform.app.BuildConfig` into the build
directory as a generated source:

| Variable | Property | Unset |
|---|---|---|
| `PVCR_API_URL` | `ApiUrl` | No server: the built-in config, no usage counts. A debug build can still point at one in Internal settings. |
| `PVCR_SENTRY_DSN` | `SentryDsn` | No crash reports. |
| `PVCR_REVENUECAT_IOS` | `RevenueCatIos` | No store on iOS. |
| `PVCR_REVENUECAT_ANDROID` | `RevenueCatAndroid` | No store on Android. |
| `PVCR_REVENUECAT_TEST` | `RevenueCatTest` | Debug builds have no RevenueCat Test Store. |
| `PVCR_META_APP_ID` | `MetaAppId` | No "Add to your story" button on a finished copy. |

A build with none of them set is a working app that talks to nothing of ours. `kit` loads `.env` into the environment
of every command it runs, so `kit build`, `kit dev` and `kit release` read the values from there; a build started
from the IDE or a bare `./kotlin` sees only the shell's environment. CI releases get them from the `APP_DOTENV` secret.

The values still end up readable in a shipped binary. Keeping them out of the repo stops a build from source talking
to production, not a determined reader of the app.
