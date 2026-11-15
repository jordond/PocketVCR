# Fixtures

A fixture is a set of files that [kit](https://github.com/jordond/kit) copies into the installed app
before a Maestro run, so every run starts from the same shelf. The `fixtures` block in
`.kit/kit.config.ts` says where each file goes on each platform.

## `shelf`

| File | What it is |
|---|---|
| `shelf/tapes.db` | The Room database, schema version 3, with six tapes |
| `shelf/settings.json` | The app's settings at their defaults, with the intro marked seen so that a flow starts on the shelf |
| `shelf/membership.json`, `shelf/membership_override.json` | A member's standing, stored and as the development override, so no flow is stopped by a gate. With `PVCR_GUEST=1` set, `prepare.ts` makes both a guest's, for the `store` flow |
| `shelf/videos/*.mp4` | The six clips the tapes play |
| `shelf/labels/*.jpg` | The six label pictures, one for each tape, named by tape id |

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

## Rebuilding it

```sh
bun mobile/fixtures/build.ts
```

`build.ts` makes `tapes.db` from the newest schema in `mobile/core/schemas`, takes each tape's length
from its clip with `ffprobe`, and writes `settings.json`. It gives the same rows every time. Run it
again after a schema change or after a clip is replaced, then add the label pictures again.

## Videos on each platform

The database stores each video as `VideoRef.Kept`, which is what iOS plays from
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

Each clip was cut from the item's 640x480 `.mp4` with:

```sh
ffmpeg -ss <start> -i <film>.mp4 -t <seconds> -vf scale=640:480 -c:v libx264 -crf 30 \
  -maxrate 200k -bufsize 400k -pix_fmt yuv420p -c:a aac -b:a 64k -map_metadata -1 \
  -movflags +faststart <clip>.mp4
```

The `-maxrate` cap keeps the six clips at about 6 MB. Film grain makes them twice that without it.
