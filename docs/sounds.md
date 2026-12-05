# Deck sounds

The television's two sounds, `tube_on` and `tube_off`, are not recordings: see "The television"
at the end. Where the 14 deck sound files come from, how each is cut, and what is still to be checked.

**Status: cut, not yet approved.** The files in `mobile/core/composeResources/files/sounds` are cut
from the recordings below. Nobody has listened to them: the cuts were chosen from level
envelopes and spectrograms. The approval is left to the maintainer, by ear. To go back to the
synthesised placeholders, run `python3 tools/sounds/synth_sounds.py`.

## Source

Every clip comes from one pack, so the deck sounds like one machine.

- Pack: [VCR Sounds](https://freesound.org/people/gear_clinkz/packs/33817/) by gear_clinkz on
  Freesound, uploaded 2021-12-30. 24 recordings of a Panasonic NV-J30HQ, with a start, a loop and
  a stop for each transport mode.
- Licence: Creative Commons 0 (public domain dedication). The licence line on each of the 12
  sound pages used was read on 2026-11-12, and each links to
  `creativecommons.org/publicdomain/zero/1.0/`. CC0 asks for no attribution. The uploader is
  named in the app's licences screen only if the maintainer wants it there.
- Files: Freesound's high quality previews (Ogg Vorbis, 48 kHz stereo, about 192 kbit/s), because
  the original WAV files need a Freesound account. The script checks each against a SHA-256
  hash. Cutting from the originals is a matter of putting them in `tools/sounds/sources` and
  updating the hashes.

## The cuts

`python3 tools/sounds/cut_sounds.py rental` downloads the sources, cuts them and writes the 14
files. It needs `ffmpeg`. Spans are in seconds from the start of the source. With no pack named the
script cuts the sound packs too (see "Sound packs" below).

| File | Source | Span | Notes |
|---|---|---|---|
| `cassette_insert` | [02_INJECTING VHS](https://freesound.org/people/gear_clinkz/sounds/613334/) | 0.12 to 0.50, 0.70 to 1.52 | The carriage pulls the cassette in and drops it. 0.2 s of the motor is cut out to fit the seating phase, which was 1200 ms when the clip was cut. Seating is 2400 ms now, so the clip ends about halfway through it. |
| `loading_motor` | [03_PLAY START](https://freesound.org/people/gear_clinkz/sounds/613333/) | 0.74 to 2.20 | Threading, clunk to clunk. |
| `drum_spin_up` | [03_PLAY START](https://freesound.org/people/gear_clinkz/sounds/613333/) | 2.46 to 3.58 | The hum of the running drum, faded in over 800 ms. The recording has no audible spin-up by itself. |
| `play_engage` | [03_PLAY START](https://freesound.org/people/gear_clinkz/sounds/613333/) | 4.00 to 4.35 | The last clunk before the picture. |
| `pause_click` | [05_PAUSE START](https://freesound.org/people/gear_clinkz/sounds/613339/) | 0.172 to 0.31 | |
| `stop_clunk` | [14_STOP](https://freesound.org/people/gear_clinkz/sounds/613355/) | 0.70 to 1.80 | The clunk and the first of the unthreading. |
| `tape_end_clunk` | [17_REWIND STOP](https://freesound.org/people/gear_clinkz/sounds/613352/) | 0.35 to 0.81 | The brake. |
| `eject` | [21_EJECTING VHS](https://freesound.org/people/gear_clinkz/sounds/613347/) | 0.42 to 0.90, 1.96 to 2.62 | The button's clunk, then the carriage lifting the cassette out. 1.1 s of unthreading and the last 0.2 s of the lift are cut out to fit the 1100 ms eject. The shipped file was shortened from the 1300 ms cut by trimming its end and fading the last 120 ms, not by running the script again. |
| `search_motor_start` | [11_CUE START](https://freesound.org/people/gear_clinkz/sounds/613350/) | 0.13 to 0.37 | |
| `search_motor_body` | [12_CUE LOOP](https://freesound.org/people/gear_clinkz/sounds/613349/) | 0.40 to 0.80 | |
| `search_motor_end` | [13_CUE STOP](https://freesound.org/people/gear_clinkz/sounds/613348/) | 0.20 to 0.70 | Ends on the click that stops the motor. |
| `wind_whine_start` | [18_FAST FORWARD START](https://freesound.org/people/gear_clinkz/sounds/613357/) | 4.74 to 5.04 | The motor coming up. |
| `wind_whine_body` | [19_FAST FORWARD LOOP](https://freesound.org/people/gear_clinkz/sounds/613356/) | 0.50 to 0.90 | |
| `wind_whine_end` | [20_FAST FORWARD STOP](https://freesound.org/people/gear_clinkz/sounds/613346/) | 0.00 to 0.38 | Faded out before the brake, which `stop_clunk` or `tape_end_clunk` supplies. |

## Processing

- Mixed to mono, resampled to 44.1 kHz, and high-passed at 70 Hz.
- One-shots are compressed 2:1 above 24 dB under their peak, so a clunk does not bury the motor
  beside it, then set to a peak: -6 dBFS for the clunks, -9 for `play_engage`, -12 for
  `pause_click` and -16 for `drum_spin_up`.
- Each loop body is 400 ms at -24 dBFS RMS. Its head is crossfaded over 60 ms from the samples
  that follow its tail in the source, so the wrap is a join the recording already made. The start
  ends on the body's tail and the end begins on the body's head. A click in a start or an end is
  compressed 3:1 above the body's peak.
- The loop stops at the end of the body that is playing (`LoopSequencer`), so the motor runs on
  for up to 400 ms after a search or a wind ends.

All 14 files come to about 830 KB.

## In copies

`play_engage` is also written into copies, approved by ear for that on 2026-12-04. A VHS or Betamax copy with the tape leader opens on it at 0 s, mixed under
the tape's sound (`TapeAudio`), so it carries the copy's band limit, wow and hiss. The Rental's file is used whatever
sound set the deck plays, so a copy sounds the same to whoever receives it. Hi8, CCTV and Broadcast copies have none,
and neither do the player and the previews. The WAV goes to filmstrip as bytes with no hint, which names it `.wav`
from its header. `CompositionFactory.leader()` lays it.

## To check by ear

- Whether a 400 ms body sounds like a loop. A longer body hides the repeat and stops later.
- The levels against each other and against a playing video.
- `drum_spin_up`, which is a fade and not a real spin-up.
- The two joins inside `cassette_insert` and `eject`.
- `loading_motor` and `drum_spin_up` play together. Both come from the same recording, a second
  apart.

## Sound packs

The four sound packs are cut from recordings. They are the same 14 files as the
Rental's, in a directory of the pack's name under `files/sounds`, cut and processed by the same
script: `python3 tools/sounds/cut_sounds.py top_loader combo camcorder edit_bay`. A file a pack does
not have is read from the Rental's, so a pack never plays nothing.

**Status: cut, not listened to.** Every span below was chosen from the level envelope of its
recording alone, read against what its uploader says it is a recording of: where the level steps
up for a clunk, and where it sits steady for a motor. Nobody has heard any of them. A span named
for a mode ("the rewind") is a guess at what the machine was doing. The sources are quiet, so the
gain that brings a clip to its level also brings up the room. Each pack needs the same check by
ear as the Rental's, and its packs should not be sold before it.

Every source but the Top-loader's is CC0. The licence line on each sound's page was read on
2026-11-15, and each links to `creativecommons.org/publicdomain/zero/1.0/`. The files are
Freesound's high quality previews, checked against a SHA-256 hash, as the Rental's are. The
Top-loader's source carries the Public Domain Mark, which the maintainer accepted.

### Combo

One take of a Panasonic DMR-EZ37VK, a DVD and VHS combo recorder from the 2000s:
[VCR Panasonic DMR-EZ37VK foley](https://freesound.org/people/tullisdr/sounds/676888/) by tullisdr,
169.7 s, "Play, Stop, FF, Rewind, etc.". It is one machine, and a combo, though not a 1990s
television with a deck in it.

| File | Span | Why there |
|---|---|---|
| `cassette_insert` | 31.98 to 33.40 | The start of the loudest stretch of the first half, taken for the tape going in. |
| `loading_motor` | 33.60 to 35.20 | The rest of that stretch. |
| `drum_spin_up` | 36.04 to 37.04 | The second that follows it, faded in. |
| `play_engage` | 37.50 to 37.85 | A click before the long quiet stretch that is taken for play. |
| `pause_click` | 83.26 to 83.48 | A click after it. |
| `stop_clunk` | 85.42 to 86.74 | |
| `tape_end_clunk` | 135.38 to 136.00 | What follows the long steady stretch. |
| `eject` | 162.86 to 164.00 | One of the two loudest events of the take, near its end. |
| `search_motor` | 117.82 to 118.06, 125.00 to 125.40, 132.94 to 133.34 | A steady stretch at a low level. |
| `wind_whine` | 98.00 to 98.30, 101.50 to 101.90, 102.36 to 102.74 | A stretch that climbs for eight seconds and holds. |

### Camcorder

Two machines. The tape going in and coming out are a VHS camcorder recorded close, from the pack
[Camcorder Mechanical Sounds - Normal Distance](https://freesound.org/people/collacot/packs/38956/)
by collacot: [insert_tape_in_camcorder](https://freesound.org/people/collacot/sounds/697931/) and
[eject1](https://freesound.org/people/collacot/sounds/697927/). The mechanism and the motor are one
take of a Sony CCD-TR55E Video8 camcorder at work,
[Sony CCD-TR55E Video8 Camcorder](https://freesound.org/people/StefanoPTesta/sounds/447887/) by
StefanoPTesta, 250.8 s.

| File | Source | Span | Why there |
|---|---|---|---|
| `cassette_insert` | insert | 0.60 to 1.90 | Both events of the clip. |
| `loading_motor` | working | 8.44 to 10.00 | The start of the take's loudest stretch. |
| `drum_spin_up` | working | 88.00 to 89.20 | The start of the first long steady stretch, faded in. |
| `play_engage` | working | 85.90 to 86.35 | The click before it. |
| `pause_click` | working | 13.54 to 13.80 | |
| `stop_clunk` | working | 180.05 to 181.40 | The two clicks after it ends. |
| `tape_end_clunk` | working | 242.20 to 242.80 | What ends the second long steady stretch. |
| `eject` | eject | 1.00 to 1.46, 6.70 to 7.40 | The button, then the door. The five seconds between are cut. |
| `search_motor` | working | 86.96 to 87.20, 100.00 to 100.40, 179.16 to 179.56 | The first long steady stretch. |
| `wind_whine` | working | 184.70 to 185.00, 200.00 to 200.40, 241.46 to 241.86 | The second, which is 8 dB louder. |

Whether a zoom motor or a record beep is in either recording is not known, so the pack's words do
not promise them.

### Edit bay

A Sony DVW-500 Digital Betacam deck recorded with a microphone inside it, in clips that run on from
one another: the DVW500 series by blaukreuz,
[0102 threading](https://freesound.org/people/blaukreuz/sounds/91987/),
[0103 capstan lock](https://freesound.org/people/blaukreuz/sounds/91988/),
[0104 fast forward](https://freesound.org/people/blaukreuz/sounds/91989/),
[0105 stop, unthread](https://freesound.org/people/blaukreuz/sounds/91990/),
[0106 thread, shuttle, stop](https://freesound.org/people/blaukreuz/sounds/91991/),
[0108 jog, shuttle, stop](https://freesound.org/people/blaukreuz/sounds/91993/) and
[0109 unthread, eject](https://freesound.org/people/blaukreuz/sounds/91994/). The cassette going in
is a Sony DVW-M2000P of the same family,
[cassette intake](https://freesound.org/people/LukaCafuka/sounds/845360/) by LukaCafuka. The deck
hums at a steady level under everything, so every clip has it.

| File | Source | Span |
|---|---|---|
| `cassette_insert` | intake | 3.80 to 5.20 |
| `loading_motor` | threading | 0.30 to 2.20 |
| `drum_spin_up` | thread, shuttle, stop | 0.00 to 1.20, the hum coming up |
| `play_engage` | thread, shuttle, stop | 4.70 to 5.05 |
| `pause_click` | capstan lock | 0.05 to 0.20 |
| `stop_clunk` | stop, unthread | 0.02 to 1.00 |
| `tape_end_clunk` | stop, unthread | 2.06 to 2.46 |
| `eject` | unthread, eject | 3.60 to 4.72 |
| `search_motor` | jog, shuttle, stop | 11.86 to 12.10, 16.00 to 16.40, 23.00 to 23.40 |
| `wind_whine` | fast forward, then thread, shuttle, stop | 0.00 to 0.30 and 8.00 to 8.40, then 12.20 to 12.70 |

### Top-loader

One take of a Sony Betamax recorder:
[Sony Betamax Operating Sounds](https://archive.org/details/sony-betamax-operating-sounds-d.-d.-teoli-jr.)
by D. D. Teoli Jr. on the Internet Archive, 50.2 s, "Tape insertion, fast forward, rewinding and
ejection sounds". The file is the item's original, a 128 kbit/s MP3, checked against a SHA-256
hash.

- Licence: the item's licence is `creativecommons.org/publicdomain/mark/1.0/`, read from its
  metadata on 2026-11-15. The Public Domain Mark is a label its uploader put on the recording to
  say it is free of copyright. It is not a dedication, as CC0 is, so it rests on the uploader's
  word. The maintainer accepted that on 2026-11-15. It asks for no attribution.
- No CC0 recording of a top-loading video recorder was found. The item names no model, so whether
  this machine loads from the top is not known, and the pack's words promise keys, clunks and a
  motor and no lid. It is a Betamax and not a VHS recorder.
- The same uploader's "Sony Betamax Tape Insertion & Ejection Sounds" is not used: its loudest
  clunk reaches full scale, and one take keeps the pack to one session.

| File | Span | Why there |
|---|---|---|
| `cassette_insert` | 0.95 to 2.42 | The first two clunks of the take. |
| `loading_motor` | 4.45 to 5.88 | The motor that follows, up to the clunk that ends it. |
| `drum_spin_up` | 9.60 to 10.80 | The start of the first steady stretch, the quietest of three, faded in. |
| `play_engage` | 8.62 to 8.97 | The key before it. |
| `pause_click` | 27.17 to 27.32 | A click between two of the stretches. |
| `stop_clunk` | 15.72 to 16.20 | What ends the first steady stretch. |
| `tape_end_clunk` | 38.52 to 38.90 | What ends the third. |
| `eject` | 42.90 to 43.08, 47.58 to 48.44 | The key, then the last second of the tape coming out. The four seconds between are cut. |
| `search_motor` | 18.96 to 19.20, 21.00 to 21.40, 24.16 to 24.66 | The second steady stretch, 12 dB over the first. Ends on the clunk that stops it. |
| `wind_whine` | 28.90 to 29.20, 33.00 to 33.40, 38.14 to 38.52 | The third, which climbs for three seconds and holds 5 dB over the second. |

The uploader names fast forward and rewind and no play, so the first stretch may not be play, and
which of the other two is which is a guess.

The four packs come to about 3.4 MB.

## The television

`tube_on` and `tube_off` are synthesised by `tools/sounds/synth_sounds.py`, which writes only them
when they are named: `python3 tools/sounds/synth_sounds.py mobile/core/composeResources/files/sounds tube_on tube_off`.
No recording of a television has been found and checked, so `cut_sounds.py` does not write them.

| File | Length | What it is |
|---|---|---|
| `tube_on` | 900 ms | The relay's click, the degauss coil's 60 Hz hum dying away, and static on the glass. |
| `tube_off` | 450 ms | The relay's click, a thump as the raster collapses, and the charge leaving the glass. |

They are heard when the player's tube switches, and not on a deck event: the set comes on partway
through threading, once the takeover has landed it, and goes dark as the tape unthreads. The player
tells the deck's feedback (`DeckFeedback.onTube`), which plays them under the Deck sounds setting.
A camera's viewfinder has no tube and plays neither. Every sound set plays the same two. There is no line whistle: a phone's speaker barely makes 15.7 kHz and most adults cannot hear
it. Nobody has listened to either sound.
