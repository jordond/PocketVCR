# Deck sounds

Where the 14 deck sound files come from, how each is cut, and what is still to be checked (D113
in [decisions.md](decisions.md)). What each sound is for is in [vcr-spec.md](vcr-spec.md), under
"Sound".

**Status: cut, not yet approved.** The files in `mobile/core/composeResources/files/sounds` are cut
from the recordings below. Nobody has listened to them: the cuts were chosen from level
envelopes and spectrograms. D113 leaves the approval to the owner, by ear. To go back to the
synthesised placeholders, run `python3 tools/sounds/synth_sounds.py`.

## Source

Every clip comes from one pack, so the deck sounds like one machine.

- Pack: [VCR Sounds](https://freesound.org/people/gear_clinkz/packs/33817/) by gear_clinkz on
  Freesound, uploaded 2021-12-30. 24 recordings of a Panasonic NV-J30HQ, with a start, a loop and
  a stop for each transport mode.
- Licence: Creative Commons 0 (public domain dedication). The licence line on each of the 12
  sound pages used was read on 2026-11-12, and each links to
  `creativecommons.org/publicdomain/zero/1.0/`. CC0 asks for no attribution. The uploader is
  named in the app's licences screen only if the owner wants it there.
- Files: Freesound's high quality previews (Ogg Vorbis, 48 kHz stereo, about 192 kbit/s), because
  the original WAV files need a Freesound account. The script checks each against a SHA-256
  hash. Cutting from the originals is a matter of putting them in `tools/sounds/sources` and
  updating the hashes.

## The cuts

`python3 tools/sounds/cut_sounds.py` downloads the sources, cuts them and writes the 14 files. It
needs `ffmpeg`. Spans are in seconds from the start of the source.

| File | Source | Span | Notes |
|---|---|---|---|
| `cassette_insert` | [02_INJECTING VHS](https://freesound.org/people/gear_clinkz/sounds/613334/) | 0.12 to 0.50, 0.70 to 1.52 | The carriage pulls the cassette in and drops it. 0.2 s of the motor is cut out to fit the seating phase, which was 1200 ms when the clip was cut. Seating is 2400 ms now, so the clip ends about halfway through it. |
| `loading_motor` | [03_PLAY START](https://freesound.org/people/gear_clinkz/sounds/613333/) | 0.74 to 2.20 | Threading, clunk to clunk. |
| `drum_spin_up` | [03_PLAY START](https://freesound.org/people/gear_clinkz/sounds/613333/) | 2.46 to 3.58 | The hum of the running drum, faded in over 800 ms. The recording has no audible spin-up by itself. |
| `play_engage` | [03_PLAY START](https://freesound.org/people/gear_clinkz/sounds/613333/) | 4.00 to 4.35 | The last clunk before the picture. |
| `pause_click` | [05_PAUSE START](https://freesound.org/people/gear_clinkz/sounds/613339/) | 0.172 to 0.31 | Also the frame step. |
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

## To check by ear

- Whether a 400 ms body sounds like a loop. A longer body hides the repeat and stops later.
- The levels against each other and against a playing video.
- `drum_spin_up`, which is a fade and not a real spin-up.
- The two joins inside `cassette_insert` and `eject`.
- `loading_motor` and `drum_spin_up` play together. Both come from the same recording, a second
  apart.
