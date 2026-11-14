"""Cuts the deck sounds from CC0 recordings of a VCR, as 16-bit mono 44.1 kHz WAV files.

Usage: python3 tools/sounds/cut_sounds.py [output-dir]
The output directory defaults to mobile/core/composeResources/files/sounds. The sources are downloaded
once into tools/sounds/sources, which git ignores, and checked against the hashes below. ffmpeg
decodes them. docs/sounds.md lists each source and its licence page.

Every source is Freesound's high quality preview, because the original file needs an account. To
cut from the originals instead, put them in tools/sounds/sources under the same names and update
the hashes.
"""

import array
import hashlib
import math
import os
import subprocess
import sys
import urllib.request
import wave
from dataclasses import dataclass

SR = 44100
HIGHPASS_HZ = 70
EDGE_FADE_MS = 4
CEILING_DB = -1.0
RELEASE_MS = 60
ONE_SHOT_THRESHOLD_DB = -24
ONE_SHOT_RATIO = 2
LOOP_CLICK_RATIO = 3
PREVIEW_URL = "https://cdn.freesound.org/previews/613/{id}_932556-hq.ogg"

SOURCES = {
    "play_start": (613333, "a5c7d6f09a7327526f96eb9779d87822cd080ff74cc092a75107018ad342d8e9"),
    "injecting": (613334, "d44a163c138f12d9454b5e9c791b4dd8e266440ffcbb4803953c04f19c4087cc"),
    "pause_start": (613339, "4e60c919f03a2c003c7e1ee3474bfc5174dc43b8c9da1d0923f3c5c3d6a2c9d3"),
    "stop": (613355, "dee469bc34e20b9de6aaf3af1a6c5ed42011b4da4ee576b8d989c09730033c6c"),
    "rewind_stop": (613352, "21392012f1a10df1d35a815328e28be5e5561377943f9cacc2b4ee579ac2dca9"),
    "ejecting": (613347, "54095e9123d52375b456b8dd78b0cee76bed7cb0f819fb628540c03924d5ec46"),
    "cue_start": (613350, "403b31fd37ed8957eb4a699007947878c95b50a943046e8995af411f99791af8"),
    "cue_loop": (613349, "5fc54647d579d8fcb85c71a8de3bdc2591c80e07d3b6f37f7b69d3e85e0b29c1"),
    "cue_stop": (613348, "75b9c08bf4ed11252fcab941b148f72f673db32bee422f32ad06fb7416f2f133"),
    "ff_start": (613357, "27e5dc20d5a2f6b9de624ce3c7c013ed8de261088684afddb5f6c000abb48503"),
    "ff_loop": (613356, "8478d70a2dc400ed9ece4d4d8f1a15c9c60a9bd1b4e07735e3a3cb5956f1bfb8"),
    "ff_stop": (613346, "f6eb6d9769523a25fd8a51fa74e9571b66774590d56e1a8457178fd03337ec5a"),
}


@dataclass
class OneShot:
    name: str
    peak_db: float
    """Spans of a source, in seconds, joined end to end with a crossfade of join_ms."""
    pieces: list
    fade_in_ms: float = EDGE_FADE_MS
    fade_out_ms: float = 60
    join_ms: float = 40


@dataclass
class Loop:
    prefix: str
    body_rms_db: float
    start: tuple
    body: tuple
    end: tuple
    end_fade_ms: float = 120
    seam_ms: float = 60


ONE_SHOTS = [
    # The carriage pulls the cassette in and drops it. A quiet stretch of the motor is cut out so
    # the clip fits the seating phase, which was 1200 ms when it was cut and is 2400 ms now.
    OneShot("cassette_insert", -6, [("injecting", 0.12, 0.50), ("injecting", 0.70, 1.52)], fade_out_ms=100),
    # Threading, from the clunk that starts it to the clunk that ends it.
    OneShot("loading_motor", -6, [("play_start", 0.74, 2.20)], fade_out_ms=120),
    # The hum of the running drum between two clunks, faded in.
    OneShot("drum_spin_up", -16, [("play_start", 2.46, 3.58)], fade_in_ms=800, fade_out_ms=150),
    OneShot("play_engage", -9, [("play_start", 4.00, 4.35)], fade_out_ms=120),
    OneShot("pause_click", -12, [("pause_start", 0.172, 0.31)], fade_out_ms=50),
    OneShot("stop_clunk", -6, [("stop", 0.70, 1.80)], fade_out_ms=200),
    OneShot("tape_end_clunk", -6, [("rewind_stop", 0.35, 0.81)], fade_out_ms=120),
    # The clunk of the button and the start of unthreading, then the carriage lifting the cassette
    # out. The unthreading between them and the end of the lift are cut so the clip fits the 1100 ms
    # eject.
    OneShot("eject", -6, [("ejecting", 0.42, 0.90), ("ejecting", 1.96, 2.62)], fade_out_ms=120),
]

LOOPS = [
    Loop("search_motor", -24, ("cue_start", 0.13, 0.37), ("cue_loop", 0.40, 0.80), ("cue_stop", 0.20, 0.70)),
    Loop("wind_whine", -24, ("ff_start", 4.74, 5.04), ("ff_loop", 0.50, 0.90), ("ff_stop", 0.00, 0.38),
         end_fade_ms=250),
]


def n_of(seconds):
    return int(round(seconds * SR))


def gain_of(db):
    return 10 ** (db / 20)


def db_of(v):
    return 20 * math.log10(v) if v > 0 else -999.0


def peak(x):
    return max(abs(v) for v in x)


def rms(x):
    return math.sqrt(sum(v * v for v in x) / len(x))


def scaled(x, g):
    return [v * g for v in x]


def highpass(x, cutoff):
    a = math.exp(-2 * math.pi * cutoff / SR)
    for _ in range(2):
        low, y = 0.0, []
        for v in x:
            low = a * low + (1 - a) * v
            y.append(v - low)
        x = y
    return x


def fade_in(x, ms):
    n = min(n_of(ms / 1000), len(x))
    return [v * (0.5 - 0.5 * math.cos(math.pi * i / n)) for i, v in enumerate(x[:n])] + x[n:]


def fade_out(x, ms):
    return fade_in(x[::-1], ms)[::-1]


def compressed(x, threshold, ratio):
    """Turns down what is above the threshold, so a clunk does not bury the motor beside it."""
    release = math.exp(-1 / (RELEASE_MS / 1000 * SR))
    envelope, y = 0.0, []
    for v in x:
        envelope = max(abs(v), envelope * release)
        y.append(v * (envelope / threshold) ** (1 / ratio - 1) if envelope > threshold else v)
    return y


def crossfaded(a, b):
    """Equal-power crossfade that starts exactly on a and ends on b."""
    n = len(a)
    out = []
    for i in range(n):
        u = (i / n) * math.pi / 2
        out.append(a[i] * math.cos(u) + b[i] * math.sin(u))
    return out


def joined(a, b, ms):
    n = n_of(ms / 1000)
    return a[:-n] + crossfaded(a[-n:], b[:n]) + b[n:]


class Sources:
    def __init__(self, directory):
        self.directory = directory
        self.cache = {}

    def path(self, name):
        sound_id, sha = SOURCES[name]
        path = os.path.join(self.directory, f"{sound_id}.ogg")
        if not os.path.isfile(path):
            os.makedirs(self.directory, exist_ok=True)
            request = urllib.request.Request(PREVIEW_URL.format(id=sound_id), headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(request) as response, open(path, "wb") as out:
                out.write(response.read())
        with open(path, "rb") as f:
            actual = hashlib.sha256(f.read()).hexdigest()
        if actual != sha:
            sys.exit(f"{path} has the hash {actual}, not {sha}")
        return path

    def samples(self, name):
        if name not in self.cache:
            raw = subprocess.run(
                ["ffmpeg", "-v", "error", "-i", self.path(name), "-ac", "1", "-ar", str(SR), "-f", "s16le", "-"],
                check=True, capture_output=True,
            ).stdout
            pcm = array.array("h")
            pcm.frombytes(raw)
            self.cache[name] = highpass([v / 32768 for v in pcm], HIGHPASS_HZ)
        return self.cache[name]

    def span(self, name, begin, end):
        x = self.samples(name)
        if n_of(end) > len(x):
            sys.exit(f"{name} is {len(x) / SR:.2f} s, shorter than the span that ends at {end} s")
        return x[n_of(begin):n_of(end)]


def cut_one_shot(sources, clip):
    x = sources.span(*clip.pieces[0])
    for piece in clip.pieces[1:]:
        x = joined(x, sources.span(*piece), clip.join_ms)
    x = compressed(x, peak(x) * gain_of(ONE_SHOT_THRESHOLD_DB), ONE_SHOT_RATIO)
    x = fade_out(fade_in(x, clip.fade_in_ms), clip.fade_out_ms)
    return scaled(x, gain_of(clip.peak_db) / peak(x))


def cut_loop(sources, loop):
    """A body that wraps without a step, and a start and end that join it the same way.

    The body's head is crossfaded from the samples that follow its tail in the source, so the wrap
    is a join the recording already made. The start ends on the body's tail and the end begins on
    the body's head, so both seams are that same join. A click in the start or the end is held
    near the body's own peak, because the gain that makes the motor audible would clip it.
    """
    seam = n_of(loop.seam_ms / 1000)
    name, begin, end = loop.body
    raw = sources.span(name, begin, end + loop.seam_ms / 1000)
    n = len(raw) - seam
    body = crossfaded(raw[n:], raw[:seam]) + raw[seam:n]
    gain = gain_of(loop.body_rms_db) / rms(body)
    body = scaled(body, gain)

    start = compressed(scaled(sources.span(*loop.start), gain), peak(body), LOOP_CLICK_RATIO)
    start = fade_in(start[:-seam], EDGE_FADE_MS) + crossfaded(start[-seam:], body[-seam:])

    tail = compressed(scaled(sources.span(*loop.end), gain), peak(body), LOOP_CLICK_RATIO)
    tail = fade_out(crossfaded(body[:seam], tail[:seam]) + tail[seam:], loop.end_fade_ms)
    return start, body, tail


def write_wav(path, x):
    top = peak(x)
    if db_of(top) > CEILING_DB:
        sys.exit(f"{os.path.basename(path)} peaks at {db_of(top):.1f} dBFS, above {CEILING_DB} dBFS")
    pcm = array.array("h", (int(round(v * 32767)) for v in x))
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def report(name, x, path):
    print(f"{name:20s} {len(x) / SR * 1000:7.1f} ms  peak {db_of(peak(x)):6.1f} dBFS  "
          f"rms {db_of(rms(x)):6.1f} dBFS  {os.path.getsize(path):7d} B")


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    default = os.path.join(here, "..", "..", "mobile", "core", "composeResources", "files", "sounds")
    out_dir = sys.argv[1] if len(sys.argv) > 1 else default
    os.makedirs(out_dir, exist_ok=True)
    sources = Sources(os.path.join(here, "sources"))
    for clip in ONE_SHOTS:
        x = cut_one_shot(sources, clip)
        path = os.path.join(out_dir, clip.name + ".wav")
        write_wav(path, x)
        report(clip.name, x, path)
    for loop in LOOPS:
        start, body, end = cut_loop(sources, loop)
        for suffix, x in (("start", start), ("body", body), ("end", end)):
            path = os.path.join(out_dir, f"{loop.prefix}_{suffix}.wav")
            write_wav(path, x)
            report(f"{loop.prefix}_{suffix}", x, path)
        top = max(abs(b - a) for a, b in zip(body, body[1:]))
        print(f"  {loop.prefix} steps (/32767): max in body {top * 32767:.0f}  wrap {abs(body[0] - body[-1]) * 32767:.0f}  "
              f"start->body {abs(body[0] - start[-1]) * 32767:.0f}  body->end {abs(end[0] - body[-1]) * 32767:.0f}")


if __name__ == "__main__":
    main()
