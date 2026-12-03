# Brand

Every image and film here is an HTML page that a kit command renders. The comment at the top of each
folder's CSS file explains its layout, and each command's source in `.kit/commands/` explains how
it renders.

| Path | What | Command | Output |
|---|---|---|---|
| `store/` | Store screenshots, one page per slide | `kit shots export` | The store listing under `mobile/fastlane` |
| `store/fold/` | Play's foldable screenshots | `kit shots export` | `images/foldableScreenshots` in the Play listing |
| `og.html` | The site's link preview image | `kit og` | `site/public/og.png` |
| `feature.html` | The Play Store feature graphic | `kit feature` | The Play listing under `mobile/fastlane` |
| `promo/` | The promo film, 30 seconds in three cuts | `kit promo` | `build/promo/*.mp4` |
| `creative/` | The App Store's product page header and search results artwork, and the repo's GitHub social preview | `kit creative` | `creative/*.png` |
| `iap/` | The App Review screenshot of each in-app product | `kit iap-shots` | `iap/<id>.png`, which `kit iap sync` reads |
| `app-icons/` | The app icon's masters and recipes | `kit icons` | See [App icons](#app-icons) |
| `watermark.svg` | The drawing `Watermark.kt` takes its proportions from | | |

## Everything at once

`kit artwork` regenerates all of it in order: the stills and promo clips on the iPhone, the iPad, the
Pixel and the foldable, then the store screenshots, the film and the artwork that read them. It
boots each simulator and emulator in turn and shuts down the ones it booted.

```sh
kit artwork                        # every step
kit artwork --dry-run              # list the steps
kit artwork --from android-shots   # carry on after a failed step
kit artwork --only export,promo    # render again from the captures already there
```

It stops at the first step that fails. A flow fails when a screen's words or layout have changed
since it was written: fix the flow, then run `--from` that step. A promo clip can pass with a tap
in the wrong place, so watch the clips in `mobile/maestro/recordings` after a change to a screen
they show.

## Store screenshots

`kit shots <ios|ipad|android>` captures the app's screens with Maestro, and `kit shots export`
renders the slides around them. After a change to the words or the styles, `kit shots export` alone
is enough.

For the foldable set, capture with
`kit shots android --suite shots-fold,shots-fold-wide,shots-fold-mixtape,shots-fold-outer` on the `pvcr_fold`
emulator. Play's API takes no foldable images, so upload `images/foldableScreenshots` by hand in
Play Console.

## Promo film

The cuts are `landscape.html` for Play and YouTube, `portrait.html` for the social apps and
`appstore.html`, the App Store's app preview. `kit promo` renders all three, `kit promo portrait`
renders one, and `--fps 60` renders at 60 frames a second instead of 30. It needs Chrome and
`brew install ffmpeg`.

The phones in the film play screen recordings. On a fresh checkout, record them first:

```sh
kit shots android                                      # the stills
kit device boot android --device kit_pixel_10_pro_xl
kit promo record                                       # clips a to j, Android
kit promo record --platform ios a b c d f g j          # the clips of the App Store cut
```

`kit promo record b j` records clips b and j only. Each clip is a Maestro flow,
`mobile/maestro/flows/promo-*.yaml`, and the recordings go to `mobile/maestro/recordings`, which
git ignores. A phone with no recording shows its still.

Open a page in a browser to watch it loop, or add `?t=12.5` to hold it at one moment. The film is
cut to the bars of its music: see `promo/music/README.md` before changing either.

## App Store artwork

`kit creative` also writes `creative/hero-1920x1280.png`, the search results artwork at half its size,
for the top of the repo's README.

App Store Connect shows the header and search results artwork on iOS 27 and later, and refuses a
PNG with alpha. fastlane does not upload them, so add them by hand in the version's Header and
Search Results tab or the Asset Library. Apple crops each differently on every device and keeps
only its art safe area: open a page with `?guides` to see it. The search art's phones show the
shots `kit shots ios` writes, so render again after new ones.

`kit creative` writes `creative/social-1280x640.png` from `social.html` too. Upload it by hand in the
repo's Settings, under Social preview. GitHub may crop the card, so the logo and the tagline stay 80
px in from every edge.

## App icons

The app ships six home-screen icons. Every icon file is generated from the masters and recipes in
`app-icons/`, and none is drawn by hand.

- `cassette.svg` is the colour master. Each part has a class named after its role (`shell`,
  `raised`, `stripe`, and so on). A class fills its part, and the same name with `-line` strokes
  it.
- `cassette-small.svg` is the small cut for the site's browser tab icon, with the detail that turns
  to noise at 16 px left out. It uses the same class names.
- `cassette-mono.svg` is the silhouette for the iOS tinted icon and the Android monochrome layer.
- `recipes.json` holds the colours. `defaults` are the hardware colours. Each icon has a `light`
  and a `dark` variant, each with a `ground` and the colours it changes. A ground is one colour, or
  a list of `[colour, start, end]` bands across the diagonal (Stripes).

`kit icons` writes everything, and `kit icons --dry-run` renders without writing. It needs
`brew install librsvg imagemagick webp`. A run that changes nothing leaves no diff.

### What it writes

| Where | What |
|---|---|
| `mobile/ios/src/Assets.xcassets/<name>.appiconset/` | Light, dark and tinted images at 1024 px. `<name>` is `AppIcon` for the default and `AppIcon-<Name>` for the others. |
| `mobile/android/res/mipmap-*/`, `values/`, `drawable/` | Each adaptive icon: foreground, ground and the shared monochrome layer. The launcher is `ic_launcher` for the default and `ic_launcher_<id>` for the others. |
| `brand/mark.svg`, `.idea/icon.svg` | The brand mark: the default icon's cassette alone, in a square. |
| `brand/icon.png` | The default icon at 1024 px, for the store consoles, RevenueCat and the Access application. |
| `mobile/fastlane/metadata/android/en-US/images/icon.png` | The same at 512 px, the Play listing's icon. |
| `site/public/` | `favicon.svg` and `favicon.ico` from the small cut, `icon-192.png` and `icon-512.png` from the mark, and the touch and maskable icons from the default icon on its ground. |

On Android an icon does not change with the system theme: every ground is the light variant's.

### Adding or changing an icon

A shipped icon's id, Android alias and iOS name are permanent. To change colours, edit
`recipes.json`, edit `AppIcon.colors` in `AppIconArt.kt` to match, and run the generator. To add
an icon, also add it to the `AppIcon` enum, the manifest's aliases, both build configurations'
`ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES` in `project.pbxproj`, and the shipped list in
`AppIconRegistryTest`. `AppIconRegistryTest` and `AppIconRecipesTest` fail until all of them
agree.
