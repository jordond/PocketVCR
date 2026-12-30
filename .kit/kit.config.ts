import { defineConfig } from '@jordond/kit'

// The release secrets kit derives from `release` (ASC, match, keystore, Play, Sentry), and the app's
// build values.
const RELEASE_SECRETS = ['@release', 'APP_DOTENV']

// kit config: values, and the Cloudflare account resolved from .env and the environment. Paths are relative to the repo root. https://github.com/jordond/kit
export default defineConfig({
  name: 'pocketvcr',
  toolchain: { root: '.' },
  versions: {
    file: 'libs.versions.toml',
    keys: { ios: 'app-ios-version', android: 'app-android-version' },
  },
  targets: {
    // The app's files: a change to one runs the app's jobs in ci.yml (`kit affected app`), and a
    // change to no target's files (a README, docs, another workflow) does not.
    app: {
      kind: 'kotlin',
      dir: '.',
      dev: './kotlin run -m desktop',
      paths: [
        'mobile',
        'tools',
        'contract',
        'templates',
        'libs.versions.toml',
        'project.yaml',
        'kotlin',
        'kotlin.bat',
        'mise.toml',
        '.editorconfig',
        '.kit/kit.config.ts',
        '.kit/build-values.properties',
        '.kit/package.json',
        '.kit/bun.lock',
        '.github/workflows/ci.yml',
        '.github/scripts/ci-*',
      ],
      affected: { unclaimed: false },
    },
    site: {
      kind: 'astro',
      dir: 'site',
      paths: ['brand/app-icons', 'brand/og.html'],
    },
    // The Worker behind api.pocketvcr.com. Its packages install in api/, as the
    // site's do in site/: there is no root package.json (docs/build.md, "Files").
    api: {
      kind: 'worker',
      dir: 'api',
      paths: ['contract'],
    },
    // The dashboard at admin.pocketvcr.com: a Vite SPA on a Worker of its own, which
    // proxies to the api's /v1/admin/* over a service binding. Its packages install in admin/.
    admin: {
      kind: 'vite',
      dir: 'admin',
      paths: ['mobile/core/composeResources/font'],
    },
    // The code api/ and admin/ share. Each takes it as a link: dependency.
    shared: {
      kind: 'package',
      dir: 'packages/shared',
      // The catalog and the config fixtures it reads and writes.
      paths: ['contract'],
    },
  },
  // What each key is for is in .env.example. admin/.dev.vars also opens the dashboard's dev bypass:
  // ENVIRONMENT "dev" and a blank audience, two lines that exist only in that git-ignored file. No
  // schema: kit renders only the keys named here.
  env: {
    outputs: {
      'api/.dev.vars': { pick: ['INTERNAL_API_SECRET', 'REVENUECAT_API_KEY'] },
      'admin/.dev.vars': { vars: { ENVIRONMENT: 'dev', CF_ACCESS_AUD: '' }, pick: ['INTERNAL_API_SECRET'] },
    },
    // CF_ACCESS_TEAM_DOMAIN is no secret, but a Worker secret outlives every deploy and is never in
    // the repo. A Worker without it refuses every request.
    workerSecrets: {
      // The api runs without REVENUECAT_API_KEY: the dashboard's revenue charts say they are not connected.
      api: ['INTERNAL_API_SECRET', { name: 'REVENUECAT_API_KEY', optional: true }],
      admin: ['INTERNAL_API_SECRET', 'CF_ACCESS_TEAM_DOMAIN'],
    },
    // Every workflow job that reads a secret runs in an environment, so none is kept at repo level.
    // distribute.yml runs prod in `production` and every other track in `release`; site-preview.yml
    // runs in `preview` with its own Workers-Scripts-only token, not the deploy token in .env; the
    // workflows that commit to a pull request's branch run in `ci-commit` and push as the GitHub App.
    githubSecrets: {
      environments: {
        release: RELEASE_SECRETS,
        production: RELEASE_SECRETS,
        preview: ['CLOUDFLARE_ACCOUNT_ID', { name: 'CLOUDFLARE_API_TOKEN', from: 'PREVIEW_CLOUDFLARE_API_TOKEN' }],
        'ci-commit': ['CI_APP_ID', 'CI_APP_PRIVATE_KEY_BASE64'],
      },
      // The build values (release.buildValues); PVCR_REVENUECAT_TEST is for debug builds only, and
      // PVCR_META_APP_ID is one a release can go without.
      bundles: { APP_DOTENV: { match: '^PVCR_(API_URL|SENTRY_DSN|REVENUECAT_IOS|REVENUECAT_ANDROID|META_APP_ID)=' } },
    },
  },
  cloudflare: {
    // CLOUDFLARE_ACCOUNT_ID from .env or the shell: no wrangler config names the account. A command
    // that reaches the account stops before it runs when there is no id, or when the two differ.
    accountId: 'from-env',
    d1: {
      main: { name: 'pocketvcr-db', target: 'api', default: true },
      // The usage counts, a database of their own.
      analytics: { name: 'pocketvcr-analytics', target: 'api' },
    },
  },
  release: {
    fastlaneDir: 'mobile',
    // The PVCR_* values the app is built with, as constants in com.pocketvcr.core.platform.app
    // (`BuildValues`, `AndroidBuildValues`, `IosBuildValues`). A release stops when its platform's
    // required values are missing. After a change here, run `kit release build-values` and commit
    // .kit/build-values.properties.
    buildValues: {
      PVCR_API_URL: { constant: 'ApiUrl', hint: '.env.example' },
      PVCR_SENTRY_DSN: { constant: 'SentryDsn', hint: '.env.example' },
      PVCR_REVENUECAT_IOS: { platforms: ['ios'], constant: 'RevenueCat', hint: '.env.example' },
      PVCR_REVENUECAT_ANDROID: { platforms: ['android'], constant: 'RevenueCat', hint: '.env.example' },
      // RevenueCat's Test Store, debug builds only.
      PVCR_REVENUECAT_TEST: { optional: true, constant: 'RevenueCatTest' },
      // Blank, the story button is not shown.
      PVCR_META_APP_ID: { optional: true, constant: 'MetaAppId' },
    },
    buildConstants: { package: 'com.pocketvcr.core.platform.app' },
    ios: {
      bundleIds: ['com.pocketvcr'],
      project: 'mobile/ios/module.xcodeproj',
      scheme: 'app',
      output: 'pocketvcr.ipa',
      teamId: '7YZ4RG7YHP',
      xcconfig: 'mobile/ios/Configuration/Config.xcconfig',
      metadata: 'mobile/fastlane/metadata',
      // An approved version reaches every user at once, without Apple's 7-day phased release.
      phasedRelease: false,
      // Uploads the archive's dSYMs after each release. SENTRY_AUTH_TOKEN is required.
      sentry: { org: 'pocketvcr', project: 'pocketvcr' },
    },
    android: {
      packageName: 'com.pocketvcr',
      module: 'mobile/android',
      metadata: 'mobile/fastlane/metadata/android',
      // Every user at once, without a staged rollout.
      prodRollout: 1,
      // Uploads the R8 mapping after each release. SENTRY_AUTH_TOKEN is required.
      sentry: { org: 'pocketvcr', project: 'pocketvcr' },
    },
  },
  // In-app products as code (`kit iap`): contract/products.json is the source of truth for App Store
  // Connect, Play and RevenueCat. Bundle id and package name come from `release`.
  iap: {
    products: 'contract/products.json',
    apple: { familySharing: true },
    play: {},
    revenuecat: { projectId: 'projd2d1fc4a', testStore: true },
  },
  devices: {
    // The device types kit creates a missing simulator or AVD as: `kit iap-shots` takes the App Review
    // screenshots on pvcr-iphone, and the shots-fold suites run on pvcr_fold (inner 2076 by 2152, outer 1080 by 2364).
    ios: { simulators: { 'pvcr-iphone': 'iPhone 17 Pro Max' } },
    android: { emulatorArgs: ['-feature', '-HardwareDecoder'], avds: { pvcr_fold: 'pixel_10_pro_fold' } },
  },
  maestro: {
    dir: 'mobile/maestro',
    devices: { ios: 'pvcr-iphone', ipad: 'pvcr-ipad', android: 'pvcr_pixel' },
    suites: {
      qa: { stages: [['smoke'], ['empty']], fixture: 'shelf' },
      shots: { fixture: 'shelf' }, // defaults: tags ['screenshots'], statusBar, mobile/maestro/screenshots
      'shots-shelf': { extends: 'shots', tags: ['screenshots-shelf'], fixture: 'full-shelf' }, // the Shelf view, full
      // A tape of several videos: its sleeve first on the shelf, On this tape and the player with the tape's strip.
      'shots-mixtape': { extends: 'shots', tags: ['screenshots-mixtape'], fixture: 'showcase' },
      // Play's foldable screenshots, on one foldable emulator: unfolded upright, on its side, then folded
      // for the outer screen. `kit shots android --suite shots-fold,shots-fold-wide,shots-fold-mixtape,shots-fold-outer,shots-fold-mixtape`, by hand only.
      'shots-fold': {
        extends: 'shots',
        tags: ['screenshots-fold'],
        device: 'pvcr_fold',
        posture: 'unfolded',
        orientation: 'portrait',
      },
      'shots-fold-wide': { extends: 'shots-fold', tags: ['screenshots-fold-wide'], orientation: 'landscape' },
      'shots-fold-outer': { extends: 'shots-fold', tags: ['screenshots-fold-outer'], posture: 'folded' },
      // On this tape on the unfolded emulator on its side, from the showcase fixture: a fourth suite of that run.
      'shots-fold-mixtape': { extends: 'shots-fold-wide', tags: ['screenshots-fold-mixtape'], fixture: 'showcase' },
      'qa-picker': { tags: ['picker'], fixture: false },
      'qa-picker-several': { tags: ['picker-several'], fixture: false }, // three videos onto one tape, by hand only
      screens: { tags: ['screens'], fixture: 'shelf' }, // every screen, by hand only
      'screens-wide': { tags: ['screens-wide'], fixture: 'shelf' }, // the two-pane layouts, on a tablet on its side
      'qa-store': { tags: ['store'], fixture: 'shelf' }, // the store as a guest, by hand only
      // One App Review screenshot for each in-app product, as a guest: `kit iap-shots` runs it and files them in brand/iap, by hand only.
      'shots-iap': { extends: 'shots', tags: ['iap'] },
      'qa-mixtape': { tags: ['mixtape'], fixture: 'mixtape' }, // one tape of three videos, by hand only
      // The promo film's screen recordings, one suite a clip: `kit promo record` runs each through `kit qa`
      // and records the emulator while the flow says (.kit/commands/promo/record.ts). The store
      // screenshots' fixture and status bar, so a clip and its still match.
      'promo-a-taping': { tags: ['promo-a-taping'], fixture: 'shelf', statusBar: true },
      'promo-b-insert': { extends: 'promo-a-taping', tags: ['promo-b-insert'] },
      'promo-c-search': { extends: 'promo-a-taping', tags: ['promo-c-search'] },
      'promo-d-picture': { extends: 'promo-a-taping', tags: ['promo-d-picture'] },
      'promo-f-export': { extends: 'promo-a-taping', tags: ['promo-f-export'] },
      'promo-g-shelf-views': { extends: 'promo-a-taping', tags: ['promo-g-shelf-views'] },
      'promo-h-fullscreen': { extends: 'promo-a-taping', tags: ['promo-h-fullscreen'] },
      'promo-i-vhs': { extends: 'promo-a-taping', tags: ['promo-i-vhs'] },
      // The clip of a tape of several videos, on the fixture that has one.
      'promo-j-mixtape': { extends: 'promo-a-taping', tags: ['promo-j-mixtape'], fixture: 'showcase' },
    },
  },
  fixtures: {
    dir: 'mobile/fixtures',
    files: [
      { from: 'tapes.db', ios: 'Documents/databases/', android: 'databases/', sqlite: true },
      { from: 'settings.json', ios: 'Documents/store/', android: 'files/store/' },
      { from: 'membership.json', ios: 'Documents/store/', android: 'files/store/' },
      { from: 'membership_override.json', ios: 'Documents/store/', android: 'files/store/' },
      { from: 'videos/', ios: 'Library/Application Support/videos/', android: 'files/videos/' },
      { from: 'labels/', ios: 'Library/Caches/labels/', android: 'cache/labels/' },
    ],
    clear: { ios: ['Library/Caches/exports'], android: ['cache/exports'] },
    prepare: 'mobile/fixtures/prepare.ts',
  },
  shots: {
    // The store screenshots: `kit shots export` renders each page of brand/store at the iPhone 6.9 inch,
    // iPad 13 inch and Play phone sizes, around the raw shot `shot` names (brand/store/store.css).
    slides: [
      { name: 'shelf', file: 'brand/store/01-shelf.html', shot: '08-mixtape-shelf', background: '#ffd400' },
      { name: 'mixtape', file: 'brand/store/02-mixtape.html', shot: '09-mixtape-contents', background: '#d6006f' },
      { name: 'player', file: 'brand/store/03-player.html', shot: '10-mixtape-player', background: '#ff5fa8' },
      { name: 'search', file: 'brand/store/04-search.html', shot: '03-search', background: '#2ec4c9' },
      { name: 'picture', file: 'brand/store/05-picture.html', shot: '04-picture', background: '#ffd400' },
      { name: 'export', file: 'brand/store/06-export.html', shot: '06-export', background: '#ff7a1a' },
      { name: 'shelf-full', file: 'brand/store/07-shelf-full.html', shot: '07-shelf-full', background: '#2ec4c9' },
    ],
    // Play's foldable set, from the shots-fold suites, written to images/foldableScreenshots. Play's
    // API takes none, so they are uploaded by hand in Play Console.
    foldable: {
      slides: [
        {
          name: 'shelf',
          file: 'brand/store/fold/01-shelf.html',
          shot: 'fold-01-shelf',
          aspect: '1:1',
          background: '#ffd400',
        },
        {
          name: 'shelf-wide',
          file: 'brand/store/fold/02-shelf-wide.html',
          shot: 'fold-03-shelf-wide',
          aspect: '4:3',
          background: '#d6006f',
        },
        {
          name: 'player',
          file: 'brand/store/fold/03-player.html',
          shot: 'fold-04-player-wide',
          aspect: '4:3',
          background: '#ff5fa8',
        },
        {
          name: 'search',
          file: 'brand/store/fold/04-search.html',
          shot: 'fold-02-search',
          aspect: '1:1',
          background: '#2ec4c9',
        },
        {
          name: 'outer',
          file: 'brand/store/fold/05-outer.html',
          shot: 'outer-01-shelf',
          aspect: '10:16',
          background: '#ff7a1a',
        },
        {
          name: 'mixtape',
          file: 'brand/store/fold/06-mixtape.html',
          shot: 'fold-05-mixtape-wide',
          aspect: '4:3',
          background: '#1b1b3a',
        },
      ],
    },
    // `kit shots <target>` runs all three, with one build: the second writes 07-shelf-full from the full-shelf
    // fixture, and the third 08 to 10 from the showcase fixture.
    suites: ['shots', 'shots-shelf', 'shots-mixtape'],
    fonts: [
      { family: 'Bungee', file: 'mobile/core/composeResources/font/bungee_regular.ttf', weight: '400' },
      { family: 'Rubik', file: 'mobile/core/composeResources/font/rubik.ttf', weight: '300 900' },
    ],
    brand: { mark: 'brand/mark.svg', wordmark: 'PocketVCR', color: '#1B1B3A', font: 'Bungee' },
    // The site's Open Graph image and the Play feature graphic, drawn at twice their size and written
    // at half (`downscale`). `kit og` and `kit feature` render them.
    pages: [
      { name: 'og', file: 'brand/og.html', width: 2400, height: 1260, scale: 2, downscale: 2, background: '#ffd400' },
      {
        name: 'feature',
        file: 'brand/feature.html',
        width: 2048,
        height: 1000,
        scale: 2,
        downscale: 2,
        background: '#ffd400',
      },
      // The App Store's product page header and search results artwork, at Apple's sizes. `kit creative`
      // renders them (brand/creative/creative.css).
      {
        name: 'header',
        file: 'brand/creative/header.html',
        width: 3840,
        height: 1646,
        scale: 2,
        background: '#0c0c22',
      },
      {
        name: 'search',
        file: 'brand/creative/search.html',
        width: 3840,
        height: 2560,
        scale: 2,
        background: '#ffd400',
      },
      // The repo's GitHub social preview, drawn at twice its size and written at half. `kit creative`
      // renders it.
      {
        name: 'social',
        file: 'brand/creative/social.html',
        width: 2560,
        height: 1280,
        scale: 2,
        downscale: 2,
        background: '#0c0c22',
      },
    ],
  },
})
