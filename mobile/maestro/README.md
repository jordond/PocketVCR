# Maestro flows

UI automation for the app on a simulator or an emulator. Maestro drives the accessibility tree, so
the flows run against the debug build with nothing added to it. [kit](https://github.com/jordond/kit)
runs them:

- **On-device QA**: `kit qa <ios|android>`
- **Store screenshots**: `kit shots <ios|ipad|android>`, which runs `shots`, `shots-shelf` and `shots-mixtape`, then `kit shots export`

Both build and install the app and load the `shelf` fixture (`mobile/fixtures/`) first, so every run
starts from the same six tapes. `shots-shelf`, `shots-mixtape` and the promo clip `j` load a fixture of their own. `kit shots` also pins the status bar to 9:41.

Always pass `--device` with a simulator UDID or an adb serial (`kit device list`). Without it kit
takes whatever simulator is running, which may be one somebody else is using.

## Layout

```
config.yaml   says that only flows/ holds flows
flows/        one file for each run, each with a tag
subflows/     the shared pieces, not run on their own
media/        the clip `add-video` puts in the gallery
screenshots/  the PNGs `kit shots` wrote for each target, which `kit shots export` reads (not committed)
output/       Maestro's logs and failure screenshots (not committed)
recordings/   the promo clips `kit promo record` wrote (not committed)
```

| Flow | Tag | What runs it |
|---|---|---|
| `smoke` | `smoke` | `kit qa`, first stage |
| `empty-shelf` | `empty` | `kit qa`, second stage |
| `shots` | `screenshots` | `kit shots` |
| `shelf-full` | `screenshots-shelf` | `kit shots`, after `shots` (`shots.suites`). Loads the `full-shelf` fixture and writes `07-shelf-full` beside the six of `shots` |
| `shots-mixtape` | `screenshots-mixtape` | `kit shots`, after `shelf-full` (`shots.suites`). Loads the `showcase` fixture, waits for the sleeve of "Summer holidays" to read "6 videos", which it does once the app has made the six copies, and writes `08-mixtape-shelf`, `09-mixtape-contents` (On this tape, the second video picked) and `10-mixtape-player` |
| `shots-fold` | `screenshots-fold` | `kit shots android --suite shots-fold,shots-fold-wide,shots-fold-mixtape,shots-fold-outer`, by hand only. On the `pvcr_fold` emulator, unfolded and stood up by kit: the inner screen upright, for Play's foldable slides (`shots.foldable`) |
| `shots-fold-wide` | `screenshots-fold-wide` | The second suite of that run: kit turns the unfolded emulator on its side by its sensor (Maestro's `setOrientation` is ignored there) |
| `shots-fold-outer` | `screenshots-fold-outer` | The fourth suite of that run: kit folds the emulator and the flow takes the shelf on the outer screen |
| `shots-fold-mixtape` | `screenshots-fold-mixtape` | The third suite of that run, on the `showcase` fixture: On this tape on the inner screen on its side, `fold-05-mixtape-wide` |
| `add-video` | `picker` | `kit qa <target> --suite qa-picker`, by hand only |
| `tape-several` | `picker-several` | `kit qa <target> --suite qa-picker-several`, by hand only. Puts the clip in the gallery three times, picks three cells with Select, tapes them onto one tape and waits for the count over the headline to read "3 on the tape", then for the sleeve to read "3 videos" |
| `screens` | `screens` | `kit shots <target> --suite screens`, by hand only |
| `screens-wide` | `screens-wide` | `kit shots <ipad\|android> --suite screens-wide`, by hand only, on a tablet or an unfolded foldable |
| `store` | `store` | `PVCR_GUEST=1 kit qa <target> --suite qa-store`, by hand only |
| `iap` | `iap` | `kit iap-shots`, by hand only: it runs the `shots-iap` suite as a guest and copies each file to `brand/iap/<id>.png`. One screenshot for each in-app product, named by its id, for App Review (`apple.reviewScreenshot` in `contract/products.json`): the card's page, Own the Store, each kind's category for its bundle, and each pack's page |
| `mixtape` | `mixtape` | `kit qa <target> --suite qa-mixtape`, by hand only. Loads the `mixtape` fixture, launches, and waits for the sleeve of its one tape, "Camping trip", to read "3 videos", which it does only once the app has made the three copies. `mixtape-contents` has the same tag and runs in the same suite: it opens On this tape and, from the picked video's bar, moves a video later, takes one off and trims one in place, taking each back with its Undo, so the tape is left as it was |
| `promo-a-taping` … `promo-j-mixtape` | the same as the file | `kit promo record`, by hand only: the promo film's screen recordings (brand/README.md). They launch without `IS_AUTOMATION` (`subflows/launch-live.yaml`), so the loops move, and tap through `subflows/record.js` from the machine, at fixed places on the 1344 by 2992 emulator. `a` puts the clip in the gallery three times and tapes the three onto one tape. `j` loads the `showcase` fixture and taps by words, since On this tape is still while its picture is paused |

`store` walks the store as a guest in a debug build and stops short of buying. The fixture is a
member's, so the other flows meet no gate, and `PVCR_GUEST=1` turns it into a guest's. It has not
been run yet: its words are from the strings and not from a device.

`screens` takes one screenshot of every screen, sheet and dialog into `output/`. It ends with
`clearState` too, so it also leaves the app empty.

`screens-wide` turns the device on its side and takes the screens that have two panes on an
expanded window. On a tablet `screens` itself takes the medium
layouts, since a tablet upright is a medium window.

`empty-shelf` starts with `clearState`, which removes the fixture. Maestro chooses the order of
the flows in one run, so it is a stage of its own and the last one. `kit qa` leaves the app empty.

`smoke` is one flow so its order is fixed. It plays a tape and renames it, and the steps after
those rely on it.

## Motion

Maestro decides that a screen has settled by comparing frames, so one endless animation means the
screen is never still and every `waitForAnimationToEnd` runs to its timeout. `subflows/launch.yaml`
sets the launch switch `com.pocketvcr.automation.IS_AUTOMATION`, which the app provides as
`LocalMotionFrozen`. The app's one motion clock then holds every endless loop, which reads it
through `designsystem/motion/rememberLoopPhase`, on one frame. A new endless animation must do the same. A
sequence that ends on its own still runs: the insert takeover, the eject, a sheet sliding up.

Write the switch as a boolean. Maestro passes a boolean as a bare key in the process arguments,
which is what iOS looks for. A quoted `"true"` arrives as `-key true` and the app does not see it.
Android reads the same key as an intent extra.

A second switch, `com.pocketvcr.automation.OWNS_EVERYTHING`, sets the development override to
own everything, so the store screenshots show no price, lock or watermark. `shots` and `shelf-full`
start with `subflows/own-everything.yaml`, which launches once with it. The override is kept, so the
`launch.yaml` after it starts the app owning everything, and the next fixture load puts the
fixture's standing back.

The switch does not stop a playing tape, and it must not. So while a tape plays or searches:

- A tap takes Maestro about four seconds on iOS, and up to fourteen on a busy machine: it waits
  for a still screen before and after the tap, and gives up after three seconds each time.
- Picture search runs at three times the speed, so nobody can say where the tape is when the
  next step runs. `smoke` presses nothing during a search: it lets the tape run out, which ends
  in a known state, because the deck rewinds it and stops at 0:00:00. `shots` searches in Road
  trip, the longest tape, and takes the picture while the counter reads 25 to 29 seconds. A slow
  tap misses those five seconds, so the search is tried up to three times, and a tape that is
  winding back (`REW`) fails the try.
- The on-screen display (PLAY, FF) shows for four seconds after the deck changes mode, which is
  about how long the tap takes. It is a gate only where the tap was on a still screen, as in
  `open-tape.yaml`. Everywhere else the gate is the transport key itself, which stays down while
  the deck is in its mode. Compose reports that as `selected` on iOS and as `checked` on Android,
  so `press-key.yaml` has a branch for each. Play and pause are one key, down in both
  modes, so `play-pause.yaml` waits for the key's name instead: Pause while playing, Play while
  paused. There is no stop key.
- A screenshot either has the on-screen display for certain or waits until it has gone
  (`notVisible`). `02-player` has it, `03-search` and `04-picture` wait.
- The tape counter is text (`0:00:25`), so a flow can wait for a position.

On the iOS simulator a long search sometimes ends in "The tape stopped playing" (AVFoundation
error -12307). It happened once in about ten runs, on a busy machine. If `smoke` fails on the
`0:00:00` gate, look at the failure screenshot before the flow.

## The settle gate

Compose puts a node in the accessibility tree before it has painted it, so `assertVisible` can
return on a blank screen. `subflows/settle.yaml` waits twice:

1. For a piece of content, passed as `SETTLED`. Use something that is only there once the data
   is, such as `"Lake weekend.*"` from the fixture, not a screen title.
2. `waitForAnimationToEnd`, now that there is something to animate.

Two rules for `SETTLED`:

- `settle.yaml` has no default for it. A subflow's own `env` replaces what the caller passes, so a
  default would become every caller's gate.
- `text` is a regular expression that must match the whole string, ignoring case. On iOS a
  sleeve is also one node with all its text (`Lake weekend, Jul 6, 2024, 31 sec`), and on
  Android it is not, so match a sleeve with `"Lake weekend.*"`, which fits both. The two tapes
  with no name start with their date: `"May 11, 2025.*"`.
- The name of the tape in the VCR is on the player too. A gate for "the shelf is back" is the
  date on a sleeve (`Jul 6, 2024`), as in `eject.yaml`.

The label maker has a gate of its own, `subflows/open-label-maker.yaml`: the tape's name under
the screen's title. The name alone is also on the sleeve and on the player, where Rename is.

A gate on text that was there before the step proves nothing. After "Save" the new name is
already in the label maker's field, so `smoke` first waits until the label maker has gone. After
a change of sort order the menu already shows the order's name, so `smoke` asserts where the
sleeves are (`rightOf`, `above`). A segment in picture controls, or a tape speed key on the remote, reports the chosen
one as `selected` on both platforms. On Android the text is a child of the tab, so
`assert-segment.yaml` has a branch for each.

Check a new gate by pointing it at text that is not there. The run must fail.

There are no sleeps. If a step seems to need one, find what is still moving.

## Taps that lie

`tapOn` waits for an element to exist. It does not check that the element is on the screen, and a
tap on something below the fold reports COMPLETED and does nothing. The failure then shows up one
step later. So for anything that may be below the fold: `scrollUntilVisible`, then
`waitForAnimationToEnd`, then the tap. `subflows/eject.yaml` does this.

An element that is half off the top of the screen is the same trap from the other side: Maestro
calls it visible, so `scrollUntilVisible` does not move, and the tap does nothing. In settings
`smoke` swipes the list back down before it taps Back.

## What to gate on

From the most lasting to the least:

1. **Fixture content**: `"Lake weekend.*"`. It is committed, and a change to it is reviewed.
2. **A test tag** (`ui/TestTags.kt`), where a flow reads a control's state or text cannot tell
   two things apart. The five transport keys have tags because a flow reads whether a key is down
   (`selected` or `checked`) by its id, and the export button has one because "Make a copy" is
   also the screen's title. A tag is `id` in a flow on both platforms.
3. **Text on a control**: `Rename`, `Eject`. Good as something to tap, weak as a gate, because it
   is on the screen before the content is.

The tape action menu opens with a long press on a sleeve. All six sleeves have a "More" button
with the same label, so the flows do not use it.

The third row of the shelf is partly under the "Add a video" button. A tap on a sleeve there can
land on the button and open the video grid, so the flows only tap sleeves in the first two
rows.

## The video grid

`add-video` is the only flow that depends on what is on the device outside the app. It puts
`media/steps.mp4` in the device's gallery with `addMedia`, taps "Add a video", picks the clip in
the app's video grid and waits for it to play. A cell of the grid reads its length and the day it
was added (`14 sec, Nov 12, 2026`), the same on both platforms, so the flow has no branch. It
allows access to the gallery at launch. Without access "Add a video" opens the system's photo
picker, which no flow covers. It is not part of `kit qa`, because every run adds the clip to the
gallery again.

`media/steps.mp4` is a copy of `mobile/fixtures/shelf/videos/steps.mp4`. Maestro only reads media from
inside this directory, and the simulator cannot add a symbolic link.

`media/puppy.mp4` is the promo film's before and after (`promo-i-vhs`): eight seconds of
[Dog At The Beach](https://www.pexels.com/video/dog-at-the-beach-853936/) from Pexels, under the
[Pexels licence](https://www.pexels.com/license/), cropped to 4:3 and cut to 960 by 720.

## No pixel comparison

`kit qa` asserts text and state, never pixels. A frame of a playing tape is different every run.
For a visual check, write a JVM screenshot test of the composable with preview data.

## Device state

- **The fixture needs a debug build on Android.** kit copies it into app-private storage with
  `run-as`.
- **Videos are stored differently on each platform.** `mobile/fixtures/prepare.ts` rewrites them for
  Android. See `mobile/fixtures/README.md`.
- **Permissions are allowed at launch**, so the photo and notification prompts do not land on
  a step.
- **`kit shots` leaves the status bar pinned.** `kit device statusbar <target> --clear --device
  <id>` puts it back.
