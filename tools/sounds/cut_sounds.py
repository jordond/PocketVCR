"""Cuts the deck sounds from public domain recordings, as 16-bit mono 44.1 kHz WAV files.

Usage: python3 tools/sounds/cut_sounds.py [pack ...]
With no pack named, every pack is cut. The packs are rental, top_loader, combo, camcorder and
edit_bay. The Rental's files go in mobile/core/composeResources/files/sounds and a sound pack's in
a directory of its name under it. The sources are downloaded once into tools/sounds/sources, which
git ignores, and checked against the hashes below. ffmpeg decodes them. docs/sounds.md lists each
source and its licence page.

A Freesound source is its high quality preview, because the original file needs an account. To
cut from the originals instead, put them in tools/sounds/sources under the same names and update
the hashes. The Top-loader's source is the file the Internet Archive holds.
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
PREVIEW_URL = "https://cdn.freesound.org/previews/{path}"


@dataclass
class Source:
    """The name it is kept under in tools/sounds/sources, where it is downloaded from and its SHA-256."""
    file: str
    url: str
    sha: str


def freesound(sound_id, preview, sha):
    return Source(f"{sound_id}.ogg", PREVIEW_URL.format(path=preview), sha)


def rental_source(sound_id, sha):
    return freesound(sound_id, f"613/{sound_id}_932556-hq.ogg", sha)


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


@dataclass
class Pack:
    name: str
    """Under files/sounds. Empty for the Rental, whose files are in that directory itself."""
    directory: str
    """A name for each [Source]."""
    sources: dict
    one_shots: list
    loops: list


RENTAL = Pack(
    name="rental",
    directory="",
    sources={
        "play_start": rental_source(613333, "a5c7d6f09a7327526f96eb9779d87822cd080ff74cc092a75107018ad342d8e9"),
        "injecting": rental_source(613334, "d44a163c138f12d9454b5e9c791b4dd8e266440ffcbb4803953c04f19c4087cc"),
        "pause_start": rental_source(613339, "4e60c919f03a2c003c7e1ee3474bfc5174dc43b8c9da1d0923f3c5c3d6a2c9d3"),
        "stop": rental_source(613355, "dee469bc34e20b9de6aaf3af1a6c5ed42011b4da4ee576b8d989c09730033c6c"),
        "rewind_stop": rental_source(613352, "21392012f1a10df1d35a815328e28be5e5561377943f9cacc2b4ee579ac2dca9"),
        "ejecting": rental_source(613347, "54095e9123d52375b456b8dd78b0cee76bed7cb0f819fb628540c03924d5ec46"),
        "cue_start": rental_source(613350, "403b31fd37ed8957eb4a699007947878c95b50a943046e8995af411f99791af8"),
        "cue_loop": rental_source(613349, "5fc54647d579d8fcb85c71a8de3bdc2591c80e07d3b6f37f7b69d3e85e0b29c1"),
        "cue_stop": rental_source(613348, "75b9c08bf4ed11252fcab941b148f72f673db32bee422f32ad06fb7416f2f133"),
        "ff_start": rental_source(613357, "27e5dc20d5a2f6b9de624ce3c7c013ed8de261088684afddb5f6c000abb48503"),
        "ff_loop": rental_source(613356, "8478d70a2dc400ed9ece4d4d8f1a15c9c60a9bd1b4e07735e3a3cb5956f1bfb8"),
        "ff_stop": rental_source(613346, "f6eb6d9769523a25fd8a51fa74e9571b66774590d56e1a8457178fd03337ec5a"),
    },
    one_shots=[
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
    ],
    loops=[
        Loop("search_motor", -24, ("cue_start", 0.13, 0.37), ("cue_loop", 0.40, 0.80), ("cue_stop", 0.20, 0.70)),
        Loop("wind_whine", -24, ("ff_start", 4.74, 5.04), ("ff_loop", 0.50, 0.90), ("ff_stop", 0.00, 0.38),
             end_fade_ms=250),
    ],
)

# The packs below were cut from the level envelope of each recording alone. Nobody has listened to
# them. Every span is where the envelope steps up or sits steady, read against what the uploader
# says the recording is of.

# One take of a Panasonic DMR-EZ37VK, a DVD and VHS combo: play, stop, fast forward and rewind.
COMBO = Pack(
    name="combo",
    directory="combo",
    sources={
        "take": freesound(676888, "676/676888_7680896-hq.ogg", "fb491ae3ec929546b077232b3b47d3663bf5b8048556698b83aea10b1195bb90"),
    },
    one_shots=[
        # The loudest stretch of the take's first half, which is the tape going in. Its first part.
        OneShot("cassette_insert", -6, [("take", 31.98, 33.40)], fade_out_ms=100),
        # The rest of it, which is the mechanism threading.
        OneShot("loading_motor", -6, [("take", 33.60, 35.20)], fade_out_ms=120),
        OneShot("drum_spin_up", -16, [("take", 36.04, 37.04)], fade_in_ms=800, fade_out_ms=150),
        OneShot("play_engage", -9, [("take", 37.50, 37.85)], fade_out_ms=120),
        OneShot("pause_click", -12, [("take", 83.26, 83.48)], fade_out_ms=50),
        OneShot("stop_clunk", -6, [("take", 85.42, 86.74)], fade_out_ms=200),
        OneShot("tape_end_clunk", -6, [("take", 135.38, 136.00)], fade_out_ms=120),
        OneShot("eject", -6, [("take", 162.86, 164.00)], fade_out_ms=120),
    ],
    loops=[
        # A steady stretch at a low level, which follows a stop and is taken for the rewind.
        Loop("search_motor", -24, ("take", 117.82, 118.06), ("take", 125.00, 125.40), ("take", 132.94, 133.34)),
        # A stretch that climbs for eight seconds and holds, taken for the fast forward coming up.
        Loop("wind_whine", -24, ("take", 98.00, 98.30), ("take", 101.50, 101.90), ("take", 102.36, 102.74),
             end_fade_ms=250),
    ],
)

# A VHS camcorder recorded close, for the tape going in and coming out, and one take of a Sony
# CCD-TR55E Video8 camcorder at work, for its mechanism and its motor.
CAMCORDER = Pack(
    name="camcorder",
    directory="camcorder",
    sources={
        "insert": freesound(697931, "697/697931_15116418-hq.ogg", "d966e190452b17181cfacd58332829008e1f88abe47deea1f8573cf6ea6811d3"),
        "eject": freesound(697927, "697/697927_15116418-hq.ogg", "d9bac07bee4b2981907d854182b0adbd304e9f8def6cca02e1770979871cd473"),
        "working": freesound(447887, "447/447887_1637116-hq.ogg", "e30719a585fe236c71e8fce812701ce8fb95a96a6eb43978dd09a95210cf8894"),
    },
    one_shots=[
        OneShot("cassette_insert", -6, [("insert", 0.60, 1.90)], fade_out_ms=100),
        # The start of the take's loudest stretch, which is the door and the loading.
        OneShot("loading_motor", -6, [("working", 8.44, 10.00)], fade_out_ms=120),
        OneShot("drum_spin_up", -16, [("working", 88.00, 89.20)], fade_in_ms=800, fade_out_ms=150),
        # The click before the first long steady stretch.
        OneShot("play_engage", -9, [("working", 85.90, 86.35)], fade_out_ms=120),
        OneShot("pause_click", -12, [("working", 13.54, 13.80)], fade_out_ms=50),
        # The two clicks after the first long steady stretch ends.
        OneShot("stop_clunk", -6, [("working", 180.05, 181.40)], fade_out_ms=200),
        # What ends the second long steady stretch.
        OneShot("tape_end_clunk", -6, [("working", 242.20, 242.80)], fade_out_ms=120),
        # The button, then the door, which is the loudest part of the recording. The wait between is cut.
        OneShot("eject", -6, [("eject", 1.00, 1.46), ("eject", 6.70, 7.40)], fade_out_ms=120),
    ],
    loops=[
        # The first long steady stretch, the quieter of the two.
        Loop("search_motor", -24, ("working", 86.96, 87.20), ("working", 100.00, 100.40), ("working", 179.16, 179.56)),
        # The second, 8 dB louder, taken for the tape winding.
        Loop("wind_whine", -24, ("working", 184.70, 185.00), ("working", 200.00, 200.40), ("working", 241.46, 241.86),
             end_fade_ms=250),
    ],
)

# A Sony DVW-500 Digital Betacam deck, recorded with a microphone inside it, in clips that run on
# from one another. The cassette going in is a Sony DVW-M2000P of the same family.
EDIT_BAY = Pack(
    name="edit_bay",
    directory="edit_bay",
    sources={
        "intake": freesound(845360, "845/845360_16236894-hq.ogg", "8752bcf1e5f09974afce4776da12c9a9c7444feb92989bee4c2caef6adb4aecc"),
        "threading": freesound(91987, "91/91987_623488-hq.ogg", "b7df9fb44342d566ba5766d63d74e59874e64ca2b9bdf2ab01c9cea6298d6314"),
        "capstan_lock": freesound(91988, "91/91988_623488-hq.ogg", "3f519aebefee9af740d0c530451cbc492d73e8b7128320914d205a08da4cfd9d"),
        "fast_forward": freesound(91989, "91/91989_623488-hq.ogg", "48bc7ca9352179e93c98d5d4c9c84fcae88e28169b38486fa8ff8c05274bc176"),
        "stop_unthread": freesound(91990, "91/91990_623488-hq.ogg", "fc0d53ce9f395f10ad8a8651d91e37efe792b2afb980fc72b5ae46bbc1b10aea"),
        "thread_shuttle": freesound(91991, "91/91991_623488-hq.ogg", "ae9c20c87db772c520abe4ebbea9c46af2dad7eee188e5665306289daa3e74a8"),
        "jog_shuttle": freesound(91993, "91/91993_623488-hq.ogg", "cfefd0abd6504ed4bdbb9472e8f7cd74d8b148056574dd02dade57cf8c0b1555"),
        "unthread_eject": freesound(91994, "91/91994_623488-hq.ogg", "5df4fda143a290b29ab92d86d206dee820ae1ac10e5ffa1f180ea7f446081ae5"),
    },
    one_shots=[
        # The loudest stretch of the intake, from where it starts.
        OneShot("cassette_insert", -6, [("intake", 3.80, 5.20)], fade_out_ms=100),
        OneShot("loading_motor", -6, [("threading", 0.30, 2.20)], fade_out_ms=120),
        # The deck's hum coming up over the first second of threading.
        OneShot("drum_spin_up", -16, [("thread_shuttle", 0.00, 1.20)], fade_in_ms=800, fade_out_ms=150),
        OneShot("play_engage", -9, [("thread_shuttle", 4.70, 5.05)], fade_out_ms=120),
        # The capstan locking.
        OneShot("pause_click", -12, [("capstan_lock", 0.05, 0.20)], fade_out_ms=50),
        OneShot("stop_clunk", -6, [("stop_unthread", 0.02, 1.00)], fade_out_ms=200),
        OneShot("tape_end_clunk", -6, [("stop_unthread", 2.06, 2.46)], fade_out_ms=120),
        # The last second of the unthreading and the cassette coming out.
        OneShot("eject", -6, [("unthread_eject", 3.60, 4.72)], fade_out_ms=120),
    ],
    loops=[
        Loop("search_motor", -24, ("jog_shuttle", 11.86, 12.10), ("jog_shuttle", 16.00, 16.40),
             ("jog_shuttle", 23.00, 23.40)),
        Loop("wind_whine", -24, ("fast_forward", 0.00, 0.30), ("fast_forward", 8.00, 8.40),
             ("thread_shuttle", 12.20, 12.70), end_fade_ms=250),
    ],
)

# One take of a Sony Betamax recorder: a tape going in, three runs of the motor and the tape coming
# out. The recording carries the Public Domain Mark and names no model.
TOP_LOADER = Pack(
    name="top_loader",
    directory="top_loader",
    sources={
        "take": Source(
            "betamax_operating.mp3",
            "https://archive.org/download/sony-betamax-operating-sounds-d.-d.-teoli-jr./"
            "Sony%20Betamax%20operating%20sounds%20D.D.Teoli%20Jr..mp3",
            "564e3736ce19073c9d9d022867d0cb72f91c1cabad45931e467229a14df13e7a",
        ),
    },
    one_shots=[
        # The first two clunks of the take, which is the tape going in.
        OneShot("cassette_insert", -6, [("take", 0.95, 2.42)], fade_out_ms=100),
        # The motor that follows, up to the clunk that ends it.
        OneShot("loading_motor", -6, [("take", 4.45, 5.88)], fade_out_ms=120),
        # The start of the first and quietest steady stretch, taken for play.
        OneShot("drum_spin_up", -16, [("take", 9.60, 10.80)], fade_in_ms=800, fade_out_ms=150),
        # The key before it.
        OneShot("play_engage", -9, [("take", 8.62, 8.97)], fade_out_ms=120),
        OneShot("pause_click", -12, [("take", 27.17, 27.32)], fade_out_ms=50),
        # What ends the first steady stretch.
        OneShot("stop_clunk", -6, [("take", 15.72, 16.20)], fade_out_ms=200),
        # What ends the third.
        OneShot("tape_end_clunk", -6, [("take", 38.52, 38.90)], fade_out_ms=120),
        # The key, then the last second of the tape coming out. The four seconds between are cut.
        OneShot("eject", -6, [("take", 42.90, 43.08), ("take", 47.58, 48.44)], fade_out_ms=120),
    ],
    loops=[
        # The second steady stretch, 12 dB over the first, up to the clunk that stops it.
        Loop("search_motor", -24, ("take", 18.96, 19.20), ("take", 21.00, 21.40), ("take", 24.16, 24.66)),
        # The third, which climbs for three seconds and holds 5 dB over the second.
        Loop("wind_whine", -24, ("take", 28.90, 29.20), ("take", 33.00, 33.40), ("take", 38.14, 38.52),
             end_fade_ms=250),
    ],
)

PACKS = [RENTAL, TOP_LOADER, COMBO, CAMCORDER, EDIT_BAY]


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
    def __init__(self, directory, sources):
        self.directory = directory
        self.sources = sources
        self.cache = {}

    def path(self, name):
        source = self.sources[name]
        path = os.path.join(self.directory, source.file)
        if not os.path.isfile(path):
            os.makedirs(self.directory, exist_ok=True)
            request = urllib.request.Request(source.url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(request) as response, open(path, "wb") as out:
                out.write(response.read())
        with open(path, "rb") as f:
            actual = hashlib.sha256(f.read()).hexdigest()
        if actual != source.sha:
            sys.exit(f"{path} has the hash {actual}, not {source.sha}")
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


def cut_pack(pack, here):
    out_dir = os.path.join(here, "..", "..", "mobile", "core", "composeResources", "files", "sounds", pack.directory)
    os.makedirs(out_dir, exist_ok=True)
    sources = Sources(os.path.join(here, "sources"), pack.sources)
    print(f"{pack.name}:")
    for clip in pack.one_shots:
        x = cut_one_shot(sources, clip)
        path = os.path.join(out_dir, clip.name + ".wav")
        write_wav(path, x)
        report(clip.name, x, path)
    for loop in pack.loops:
        start, body, end = cut_loop(sources, loop)
        for suffix, x in (("start", start), ("body", body), ("end", end)):
            path = os.path.join(out_dir, f"{loop.prefix}_{suffix}.wav")
            write_wav(path, x)
            report(f"{loop.prefix}_{suffix}", x, path)
        top = max(abs(b - a) for a, b in zip(body, body[1:]))
        print(f"  {loop.prefix} steps (/32767): max in body {top * 32767:.0f}  wrap {abs(body[0] - body[-1]) * 32767:.0f}  "
              f"start->body {abs(body[0] - start[-1]) * 32767:.0f}  body->end {abs(end[0] - body[-1]) * 32767:.0f}")


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    named = sys.argv[1:]
    known = {pack.name: pack for pack in PACKS}
    for name in named:
        if name not in known:
            sys.exit(f"{name} is not a pack. The packs are {', '.join(known)}.")
    for pack in PACKS:
        if not named or pack.name in named:
            cut_pack(pack, here)


if __name__ == "__main__":
    main()
