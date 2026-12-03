# Fixtures

A fixture is a set of files that [kit](https://github.com/jordond/kit) copies into the installed app
before a Maestro run, so every run starts from the same shelf. The `fixtures` block in
`.kit/kit.config.ts` says where each file goes on each platform. There are four: `shelf`, `full-shelf`, `mixtape` and `showcase`.

## `shelf`

| File | What it is |
|---|---|
| `shelf/tapes.db` | The Room database, schema version 2, with six tapes of one video each: a row in `tape` and a row in `tape_part` for each |
| `shelf/settings.json` | The app's settings at their defaults, with the intro marked seen so that a flow starts on the shelf |
| `shelf/membership.json`, `shelf/membership_override.json` | A member's standing, stored and as the development override, so no flow is stopped by a gate. With `PVCR_GUEST=1` set, `prepare.ts` makes both a guest's, for the `store` flow |
| `shelf/videos/*.mp4` | The six clips the tapes play |
| `shelf/labels/*.jpg` | The six label pictures, one for each tape, named by tape id: `tape-lake.jpg` |

| Tape | Clip | Length | Sleeve | Shot on | Played |
|---|---|---|---|---|---|
| Lake weekend | `lake.mp4` | 31 s | Magenta | 2024-07-06 | Last, so it is first on the shelf |
| No name | `garden.mp4` | 9 s | Teal | 2025-05-11 | Never, so it shows the "New" sticker |
| Birthday party | `birthday.mp4` | 48 s | Yellow | 2023-03-18 | Yes |
| Road trip | `roadtrip.mp4` | 64 s | InkSoft | 2024-08-14 | Yes |
| First steps | `steps.mp4` | 14 s | Teal | 2022-10-02 | Yes |
| No name | `christmas.mp4` | 22 s | Magenta | 2023-12-25 | First, so it is last on the shelf |

The rows are in the order the shelf shows them when it is sorted by "Recently played". Every date
is fixed and none is moved at load time, because the shelf only shows the day a tape was shot.
Each one is at 12:00 UTC. The app shows a date in the device's time zone, and midday is the same
day in every zone from UTC-11 to UTC+11, so the dates the flows wait for are the same wherever the
flows run. The part of the day on the two sleeves with no name ("Sunday morning") does follow the
device's zone, and no flow waits for it.

Each tape stores what its label picture was taken from, in two columns of `tape`: `labelPart` is the
id of its video (`tape-lake-part`) and `labelFromMs` is that video's in point in milliseconds, here
0. That is what the app writes when it makes a picture. With both set and the picture in `labels/`,
the app shows the stored picture on its first launch and writes nothing. If a load leaves the
pictures out, the app makes each one from the tape's video and stores the same two values.

## `full-shelf`

Thirty-two tapes of one video each, in the Shelf view (`shelfView` is `Shelf` in its `settings.json`),
for the store screenshot of a full wooden case. Each tape plays one of the six clips of `shelf`. The
clips are not committed here: `prepare.ts` copies `shelf/videos/` into the staged copy when kit loads
this fixture. It ships no label pictures, so the app makes each one from its clip on the first launch.
The rows are in `build.ts`. "Lake weekend" was played last and is first on the shelf, and the second
tape was never played, so it shows the "New" sticker.

```sh
kit shots ios   # runs shots, then shots-shelf, then shots-mixtape
```

## `mixtape`

One tape of three videos, for the grid, the contents list, the trim screen and the deck's list. It
has the same settings and membership files as `shelf`, and no label pictures. Its `labelPart` and
`labelFromMs` are null, which is a tape with no picture yet. On its first launch the app takes the
picture from the first video, `wide.mp4`, when the shelf first draws the tape, keeps it as
`tape-camping.jpg` in its cache, and stores `tape-camping-part-0` and 0 in the two columns. A label
with no source is never out of date, so nothing offers to make it again.

| Part | Clip | Shape | Source length | On the tape |
|---|---|---|---|---|
| 0 | `wide.mp4` | 16:9, 640x360 | 10 s | Whole |
| 1 | `tall.mp4` | 9:16, 360x640 | 12 s | Whole |
| 2 | `garden.mp4` | 4:3, 640x480 | 9 s | Trimmed, from 2.000 s to 7.000 s (5 s) |

The tape is named "Camping trip", its frame is 16:9, the shape of its first video, and every part is
stored not ready, as said below. `wide.mp4` and `tall.mp4` are cut from the shelf's clips, and `garden.mp4` is the shelf's:

```sh
ffmpeg -ss 4 -i shelf/videos/lake.mp4 -t 10 -vf crop=640:360,scale=640:360 <encoder settings below> mixtape/videos/wide.mp4
ffmpeg -ss 1 -i shelf/videos/steps.mp4 -t 12 -vf crop=270:480,scale=360:640 <encoder settings below> mixtape/videos/tall.mp4
```
 The trim is on the 30 fps grid, as the app stores it.

A copy is found by the video's size and modified time on the device, so the fixture cannot ship
copies. Every video on a tape of several is copied, and none is held on a first launch, so
`build.ts` stores the parts of a tape of several not ready, and the app makes the copies, one at a
time, when it starts. The tape plays when they are made. Wait for that before a flow presses
anything.

```sh
kit qa ios --suite qa-mixtape
```

## `showcase`

Six tapes, the first a tape of six videos, for the store screenshots and the promo clip of a tape of
several videos. "Summer holidays" was played last, so it is first on the shelf. After it come five of the
tapes of `shelf`: Birthday party is left out, since its clip opens the tape and gives the label its
picture. Like `full-shelf` it commits no clips and no label pictures: `prepare.ts` copies `shelf/videos/`
in, and the app makes each picture on the first launch.

| Part | Clip | On the tape |
|---|---|---|
| 0 | `birthday.mp4` | 1 s to 17 s |
| 1 | `lake.mp4` | 4 s to 18 s |
| 2 | `garden.mp4` | Whole, 9 s |
| 3 | `roadtrip.mp4` | 25 s to 43 s, Hoover Dam |
| 4 | `steps.mp4` | Whole, 14 s |
| 5 | `christmas.mp4` | 2 s to 14 s |

Every part is stored not ready, as in `mixtape`, so a flow waits for the sleeve to read "6 videos"
before it presses anything.

```sh
kit shots ios --suite shots-mixtape
```

## Rebuilding it

```sh
kit fixture-db   # runs bun mobile/fixtures/build.ts
```

`build.ts` makes each fixture's `tapes.db` from the newest schema in `mobile/core/schemas`, takes each video's length
and each tape's frame from its clip with `ffprobe`, and writes `settings.json` and the membership files. It gives the same rows every time. Run it
again after a schema change or after a clip is replaced, then make the label pictures again. It stops
if one of the `shelf` pictures is missing, since it stores a source for each.

## Videos on each platform

Each database stores each video, in the `tape_part` table, as `VideoRef.Kept`, which is what iOS plays from
`Library/Application Support/videos`. Android has nothing that opens a kept video, so
`prepare.ts` changes each one to a `VideoRef.File` under
`/data/user/0/com.pocketvcr/files/videos/` when kit loads the fixture on Android. kit runs
`prepare.ts` on a copy, so the files here are never changed. On iOS it does nothing.

Dump the fixture from iOS only. A dump from Android would store the Android paths.

## Label pictures

The app makes a label picture the first time it shows a tape and keeps it in its cache. The six in
`shelf/labels/` came from the iOS simulator, so a load puts them back and the shelf is drawn in full
from the first frame. After a clip is replaced, make them again:

```sh
IOS=$(kit device boot ios --device pvcr-iphone --yes --json | jq -r .id)
kit app install ios --device $IOS
rm -r mobile/fixtures/shelf/labels
kit fixture load ios shelf --device $IOS
xcrun simctl launch $IOS com.pocketvcr
# wait until all six sleeves show a picture
kit fixture dump ios shelf --device $IOS
git checkout mobile/fixtures/shelf/tapes.db mobile/fixtures/shelf/settings.json mobile/fixtures/shelf/videos
```

The dump writes all of `shelf/` again from the device. The rows come back the same, but the bytes of
`tapes.db` do not, so the last line keeps the committed database, settings and clips and leaves
only the new `labels/`.

## Where the clips come from

All four films are amateur films from the Prelinger Archives on archive.org. Each item's licence is
the Creative Commons public domain statement (`http://creativecommons.org/licenses/publicdomain/`).
The films are silent, so each clip's sound track is silence.

| Clip | Film | Cut from |
|---|---|---|
| `lake.mp4` | [Amateur Film: Northwest](https://archive.org/details/amateur_northwest) | 3:12, 31 s. Sylvan Lake |
| `birthday.mp4` | [Saga of the Happy Wanderers](https://archive.org/details/Sagaofth1957) | 14:30, 26 s, then 15:03, 22 s. A seventh birthday party, then a picnic |
| `steps.mp4` | [Texas Farm Family](https://archive.org/details/TexasFar1952) | 1:19, 14 s. A toddler on the porch steps |
| `roadtrip.mp4` | [Saga of the Happy Wanderers](https://archive.org/details/Sagaofth1957) | 0:06, 64 s. The map, the trailer and Hoover Dam |
| `christmas.mp4` | [Wathen collection: Greenwich Village, New York Snowstorm, and Coney Island](https://archive.org/details/Wathenco1944) | 10:05, 22 s. A fir tree and a church in the snow. No public domain film of a Christmas was found, so this is a winter scene |
| `garden.mp4` | [Saga of the Happy Wanderers](https://archive.org/details/Sagaofth1957) | 13:03, 9 s. Azaleas in a Charleston garden |
| `wide.mp4` | [Amateur Film: Northwest](https://archive.org/details/amateur_northwest) | `lake.mp4` from 0:04, 10 s, cropped to 16:9. For `mixtape` only |
| `tall.mp4` | [Texas Farm Family](https://archive.org/details/TexasFar1952) | `steps.mp4` from 0:01, 12 s, cropped to 9:16. For `mixtape` only |

Each clip was cut from the item's 640x480 `.mp4` with:

```sh
ffmpeg -ss <start> -i <film>.mp4 -t <seconds> -vf scale=640:480 -c:v libx264 -crf 30 \
  -maxrate 200k -bufsize 400k -pix_fmt yuv420p -c:a aac -b:a 64k -map_metadata -1 \
  -movflags +faststart <clip>.mp4
```

The `-maxrate` cap keeps the six clips at about 6 MB. Film grain makes them twice that without it.
