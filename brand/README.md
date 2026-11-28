# Brand

`store/` holds the store screenshots: one HTML page per slide, rendered at the iPhone 6.9 inch, iPad
13 inch and Play phone sizes around the app's screens. `kit shots <ios|ipad|android>` captures the
screens with Maestro, and `kit shots export` renders the 18 PNGs into the store listing under
`mobile/fastlane`. After a change to the words or the styles, `kit shots export` alone renders them
again from the screens already captured. `store/store.css` says how the set fits together.

`store/fold/` holds Play's foldable screenshots: five pages at 1:1, 4:3 and 10:16 (`shots.foldable`).
`kit shots android --suite shots-fold,shots-fold-wide,shots-fold-outer` captures them on the `pvcr_fold` emulator,
unfolded and then folded, and `kit shots export` writes them to
`images/foldableScreenshots`. Play's API takes no foldable images, so upload that folder by hand in
Play Console. `store/fold/fold.css` says how the set works.

`og.html` is the
site's link preview image, which `kit og` renders to `site/public/og.png` at 1200 by 630.
`feature.html` is the Play Store feature graphic, which `kit feature` renders at 1024 by 500 as a
24-bit PNG with no alpha, as Play asks, into the Play listing under `mobile/fastlane`.

`promo/` is the promo film, 30 seconds in three cuts: `landscape.html` at 1920 by 1080 for Play and
YouTube, `portrait.html` at 1080 by 1920 for the social apps, and `appstore.html` at 886 by 1920,
the App Store's app preview. Apple takes screen captures of the iOS app only, with no device around
them, so that cut is the iOS footage edge to edge with a caption on each scene, and it opens on
footage, with the logo at its end. `kit promo` renders each to an MP4 in `build/promo`, which git
ignores; `kit promo portrait` renders one, and `--fps 60` doubles the 30 frames a second. It needs Chrome and `brew install ffmpeg`. The phones in the film play
clips cut from the screen footage below: before it renders, `kit promo` cuts each recording to the
window `CLIPS` names in `.kit/commands/promo.ts`, into `build/promo/clips`, and a phone plays its
clip over the seconds its `data-for` gives, so a long window plays fast. A phone with no recording
shows its still, the Android raw shot that `kit shots android` writes. On a fresh checkout run
`kit shots android` and `kit promo record` first. Open a page in a browser to watch it loop, or add
`?t=12.5` to hold it at one moment. `promo/promo.css` says how the film works.

The music is `promo/music/oldskool.mp3`, a public domain (CC0) loop at 120 beats a minute, and the
film is cut to its bars: the logo has one, each scene two and the end card two. `kit promo` mixes
it in. `promo/music/README.md` has where it came from and how to change it.

The screen footage for the film is `kit promo record`: one MP4 for each of eight clips, from
`a-taping` to `h-fullscreen`, in `mobile/maestro/recordings/android`, which git ignores. Boot the
emulator the Android shots are taken on first (`kit device boot android --device
kit_pixel_10_pro_xl`); `kit promo record b e` records some. `kit promo record --platform ios`
records a to g from the iPhone simulator into `mobile/maestro/recordings/ios`, for the App Store
cut. Each clip is a Maestro flow,
`mobile/maestro/flows/promo-*.yaml`, with the shots' fixture and 9:41 status bar, and the command
records the emulator's display while the flow says. The clips are at the display's size, 1344 by
2992 (h on its side), at the frame times the emulator drew, about 50 a second. The film uses a to g;
h, fullscreen playback on its side, is there for a cut that opens on the picture.

`creative/` is the App Store's product page header and search results artwork, which App Store
Connect shows on iOS 27 and later: `header.html` at 3840 by 1646 and `search.html` at 3840 by 2560.
`kit creative` renders them to `creative/header-3840x1646.png` and
`creative/search-results-3840x2560.png`, as 24-bit PNGs with no alpha, which App Store Connect
refuses. fastlane does not upload them: they go in by hand, in the version's Header and Search
Results tab or the Asset Library. Apple crops each differently on every device and keeps only its
art safe area, so the logo and tagline of the header and the tops of the search art's phones stay
inside it; open a page with `?guides` to see it. The search art's phones show the iOS raw shots
`kit shots ios` writes, so render again after new ones. `creative/creative.css` has the numbers.

The rest of this folder is the app icon.

## App icons

The app ships six home-screen icons (D156 in [decisions.md](../docs/decisions.md)). Every icon
file is generated from one master and six recipes, and none is drawn by hand.

- `app-icons/cassette.svg` is the colour master: the cassette of `Cassette.kt`'s top view on its
  374 by 206 grid, with a 7 unit outline, an offset shadow and a squiggle for the name. Each part
  has a class named after its role (`shell`, `raised`, `stripe`, and so on). A class fills its
  part, and the same name with `-line` strokes it. The `<style>` block in the file holds Blank
  tape's colours so that the file opens in a browser alone. The generator replaces it.
- `app-icons/cassette-small.svg` is the small cut, for the site's browser tab icon. At 16 px the
  colour master's outline is a third of a pixel and its squiggles, ribs and hub ticks turn to
  noise. The small cut keeps the shell, the two reel windows with their tape packs and hubs, and
  the label as a flat block, with a 22 unit outline and no shadow, so the cassette fills the
  width of its square. It uses the same class names, so a recipe's colours apply.
- `app-icons/cassette-mono.svg` is the silhouette that every icon shares for the iOS tinted icon
  and the Android monochrome layer. It is drawn in `currentColor`, and the generator sets white.
- `app-icons/recipes.json` holds the colours. `defaults` are the hardware colours. Each icon
  has a `light` and a `dark` variant, each with a `ground` and the colours it changes. A ground
  is one colour, or a list of `[colour, start, end]` bands across the diagonal (Stripes).
- `mark.svg` is the brand mark: the default icon's cassette alone, in a square. It is generated
  too.

```sh
kit icons
```

The generator is the repo's own kit command, `.kit/commands/icons.ts`. `kit icons --dry-run`
renders everything and writes nothing. It needs `brew install librsvg imagemagick webp`.
Everything is rendered into a temporary folder first, so a tool that fails leaves the repository
as it was. A run that changes nothing leaves no diff.

### What it writes

| Where | What |
|---|---|
| `mobile/ios/src/Assets.xcassets/<name>.appiconset/` | Three 1024 px images and `Contents.json`, keyed by `luminosity`: any (the light variant), dark and tinted. Light and dark are opaque. Tinted is the white silhouette on transparent. `<name>` is `AppIcon` for the default and `AppIcon-<Name>` for the others. |
| `mobile/android/res/mipmap-<density>/<launcher>_foreground.webp` | The cassette in the light variant's colours on transparent, at 108, 162, 216, 324 and 432 px. `<launcher>` is `ic_launcher` for the default and `ic_launcher_<id>` for the others. |
| `mobile/android/res/mipmap-<density>/ic_launcher_monochrome.webp` | The silhouette, which every adaptive icon names. |
| `mobile/android/res/mipmap-anydpi-v26/<launcher>.xml` | The adaptive icon: background, foreground and monochrome. |
| `mobile/android/res/values/<launcher>_background.xml` | The ground colour. Stripes has `drawable/ic_launcher_stripes_background.xml` instead, a vector with one path for each band. |
| `brand/mark.svg`, `.idea/icon.svg` | The mark. IntelliJ shows `.idea/icon.svg` as the project's icon; `.gitignore` lets that one file through. |
| `brand/icon.png` | The default app icon on its ground, opaque, 1024 px: for the store consoles, RevenueCat and the Access application. |
| `mobile/fastlane/metadata/android/en-US/images/icon.png` | The same at 512 px, the Play listing's icon. |
| `site/public/favicon.svg`, `favicon.ico` | The small cut in the default icon's colours, on transparent. The `.ico` holds 16, 32 and 48 px. |
| `site/public/icon-192.png`, `icon-512.png` | The mark, on transparent. |
| `site/public/apple-touch-icon.png` (180 px), `icon-192-maskable.png`, `icon-512-maskable.png` | The default app icon on its ground, opaque and full bleed: iOS fills a transparent touch icon with black, and a maskable icon is cropped by the launcher. |

On Android an icon does not change with the system theme: every ground is the light variant's.

### Sizes

On the 1024 px iOS canvas the cassette is 710 px wide, and it sits left of centre by half its
shadow so that the cassette and the shadow together are centred. On Android the same drawing is
scaled to 0.6 about the centre of the 108 dp canvas, which is 0.9 of the 72 dp a launcher's
mask shows and keeps the art inside the 66 dp safe zone.

### Adding or changing an icon

A shipped icon's id, Android alias and iOS name are permanent. To change colours, edit
`recipes.json`, edit `AppIcon.colors` in `AppIconArt.kt` to match, and run the generator. To add
an icon, also add it to the `AppIcon` enum, the manifest's aliases, both build configurations'
`ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES` in `project.pbxproj`, and the shipped list in
`AppIconRegistryTest`. `AppIconRegistryTest` and `AppIconRecipesTest` fail until all of them
agree.
