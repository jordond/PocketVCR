"""Synthesises the placeholder VCR mechanical sounds as 16-bit mono 44.1 kHz WAV files.

Usage: python3 tools/sounds/synth_sounds.py [output-dir] [name ...]
The output directory defaults to mobile/core/composeResources/files/sounds. With names, only those
one-shots are written. The output is byte-identical on every run. cut_sounds.py writes the real
recordings under the same names (docs/sounds.md), except the television's, tube_on and tube_off,
which have no recording and are always these.
"""

import math
import os
import random
import struct
import sys
import wave

SR = 44100
TAU = 2 * math.pi
ONE_SHOT_PEAK_DB = -7.0
LOOP_PEAK_DB = -13.0
FADE_MS = 4


def n_of(seconds):
    return int(round(seconds * SR))


def white(rng, n):
    return [rng.uniform(-1.0, 1.0) for _ in range(n)]


def lowpass(x, cutoff):
    a = math.exp(-TAU * cutoff / SR)
    y, prev = [], 0.0
    for v in x:
        prev = a * prev + (1 - a) * v
        y.append(prev)
    return y


def highpass(x, cutoff):
    return [v - m for v, m in zip(x, lowpass(x, cutoff))]


def bandpass(x, lo, hi):
    return lowpass(highpass(x, lo), hi)


def circular_lowpass(x, cutoff):
    """Lowpass whose output wraps seamlessly: the second pass starts from the settled state."""
    a = math.exp(-TAU * cutoff / SR)
    prev = 0.0
    y = []
    for _ in range(2):
        y = []
        for v in x:
            prev = a * prev + (1 - a) * v
            y.append(prev)
    return y


def circular_bandpass(x, lo, hi):
    high = [v - m for v, m in zip(x, circular_lowpass(x, lo))]
    return circular_lowpass(high, hi)


def decay(n, tau):
    return [math.exp(-i / SR / tau) for i in range(n)]


def smooth(u):
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def mix(length, *parts):
    out = [0.0] * length
    for start, sig in parts:
        for i, v in enumerate(sig):
            j = start + i
            if 0 <= j < length:
                out[j] += v
    return out


def thump(freq, tau, length, amp=1.0):
    env = decay(length, tau)
    out, phase = [], 0.0
    for i in range(length):
        phase += TAU * freq * (0.5 + 0.5 * math.exp(-i / SR / (tau * 0.6))) / SR
        out.append(amp * env[i] * math.sin(phase))
    return out


def noise_burst(rng, tau, length, lo, hi, amp=1.0):
    band = bandpass(white(rng, length), lo, hi)
    return [amp * e * v * 3 for e, v in zip(decay(length, tau), band)]


def ring(freq, tau, length, amp=1.0):
    return [amp * e * math.sin(TAU * freq * i / SR) for i, e in enumerate(decay(length, tau))]


def sweep_tones(length, freq_at, harmonics, ripple=0.0, ripple_hz=0.0):
    out, phase = [], 0.0
    for i in range(length):
        t = i / SR
        phase += TAU * freq_at(t) / SR
        rip = 1 + ripple * math.sin(TAU * ripple_hz * t)
        out.append(rip * sum(a * math.sin(h * phase) for h, a in harmonics))
    return out


def ticks(rng, length, rate, jitter, tau, amp):
    out = [0.0] * length
    t = 0.0
    while t < length / SR:
        click = noise_burst(rng, tau, n_of(tau * 6), 800, 7000, amp * rng.uniform(0.5, 1.0))
        for k, v in enumerate(click):
            j = int(t * SR) + k
            if j < length:
                out[j] += v
        t += (1 + rng.uniform(-jitter, jitter)) / rate
    return out


def envelope(length, attack, release):
    return [smooth(i / SR / attack) * smooth((length - i) / SR / release) for i in range(length)]


def scaled(x, gain):
    return [v * gain for v in x]


def fade_ends(x, start=True, end=True):
    f = n_of(FADE_MS / 1000)
    x = list(x)
    for i in range(min(f, len(x))):
        g = i / f
        if start:
            x[i] *= g
        if end:
            x[len(x) - 1 - i] *= g
    return x


def peak(x):
    return max(abs(v) for v in x)


def normalise(x, target_db):
    return scaled(x, 10 ** (target_db / 20) / peak(x))


def cassette_insert(rng):
    n = n_of(1.15)
    slide_len = n_of(0.8)
    band = bandpass(white(rng, slide_len), 1500, 6500)
    env = envelope(slide_len, 0.08, 0.15)
    rattle = ticks(rng, slide_len, 55, 0.4, 0.002, 0.25)
    slide = [
        (v * (0.6 + 0.4 * math.sin(TAU * 38 * i / SR)) * 2.5 + r) * e
        for i, (v, r, e) in enumerate(zip(band, rattle, env))
    ]
    thud = mix(
        n_of(0.3),
        (0, thump(75, 0.05, n_of(0.3), 1.4)),
        (0, noise_burst(rng, 0.012, n_of(0.1), 80, 900, 0.7)),
        (n_of(0.11), thump(95, 0.03, n_of(0.19), 0.4)),
    )
    return mix(n, (0, slide), (n_of(0.83), thud))


def loading_motor(rng):
    n = n_of(1.4)
    whirr = sweep_tones(
        n, lambda t: 95 * (1 + 0.01 * math.sin(TAU * 7 * t)), [(1, 1.0), (2, 0.55), (3, 0.35), (5, 0.15)]
    )
    hiss = bandpass(white(rng, n), 900, 4500)
    gear = ticks(rng, n, 190, 0.08, 0.0012, 0.35)
    env = envelope(n, 0.12, 0.1)
    return [(w * 0.6 + h * 0.5 + g) * e for w, h, g, e in zip(whirr, hiss, gear, env)]


def drum_spin_up(rng):
    n = n_of(1.4)
    whine = sweep_tones(
        n, lambda t: 60 + 380 * (1 - math.exp(-t / 0.35)), [(1, 1.0), (2, 0.5), (3, 0.3), (4, 0.12)], 0.02, 11
    )
    hiss = bandpass(white(rng, n), 1500, 6000)
    env = envelope(n, 0.05, 0.12)
    rise = [0.2 + 0.8 * (1 - math.exp(-i / SR / 0.3)) for i in range(n)]
    return [(w * 0.7 + h * 0.18 * r) * e * r for w, h, r, e in zip(whine, hiss, rise, env)]


def play_engage(rng):
    n = n_of(0.2)
    return mix(
        n,
        (0, thump(95, 0.035, n, 1.3)),
        (0, noise_burst(rng, 0.004, n_of(0.03), 600, 6000, 1.0)),
        (n_of(0.045), noise_burst(rng, 0.006, n_of(0.05), 1500, 7000, 0.7)),
        (n_of(0.045), ring(420, 0.03, n_of(0.12), 0.3)),
    )


def pause_click(rng):
    n = n_of(0.07)
    return mix(
        n,
        (0, noise_burst(rng, 0.004, n_of(0.04), 1200, 8000, 1.0)),
        (0, ring(1900, 0.008, n_of(0.05), 0.35)),
        (0, thump(200, 0.01, n_of(0.04), 0.4)),
    )


def stop_clunk(rng):
    n = n_of(0.55)
    wl = n_of(0.4)
    whirr = sweep_tones(wl, lambda t: 300 - 180 * t / 0.4, [(1, 1.0), (2, 0.5), (3, 0.25)])
    hiss = bandpass(white(rng, wl), 900, 4000)
    env = envelope(wl, 0.04, 0.2)
    whirr = [(w * 0.35 + h * 0.25) * e for w, h, e in zip(whirr, hiss, env)]
    clunk = mix(
        n_of(0.15),
        (0, thump(85, 0.05, n_of(0.15), 1.4)),
        (0, noise_burst(rng, 0.008, n_of(0.06), 300, 5000, 0.8)),
    )
    return mix(n, (0, clunk), (n_of(0.12), whirr))


def tape_end_clunk(rng):
    def one(amp):
        return mix(
            n_of(0.2),
            (0, thump(62, 0.06, n_of(0.2), 1.5 * amp)),
            (0, noise_burst(rng, 0.01, n_of(0.08), 150, 3500, 0.9 * amp)),
        )

    return mix(n_of(0.38), (0, one(1.0)), (n_of(0.17), one(0.8)))


def eject(rng):
    n = n_of(1.33)
    ul = n_of(0.75)
    whirr = sweep_tones(ul, lambda t: 170 + 40 * t, [(1, 1.0), (2, 0.5), (3, 0.3)], 0.02, 9)
    hiss = bandpass(white(rng, ul), 900, 4500)
    gear = ticks(rng, ul, 170, 0.1, 0.0012, 0.25)
    env = envelope(ul, 0.06, 0.04)
    unthread = [(w * 0.4 + h * 0.35 + g) * e for w, h, g, e in zip(whirr, hiss, gear, env)]
    cl = n_of(0.45)
    carriage = sweep_tones(cl, lambda t: 105 - 12 * t, [(1, 1.0), (2, 0.6), (3, 0.3)], 0.05, 23)
    rough = bandpass(white(rng, cl), 200, 2500)
    cenv = envelope(cl, 0.04, 0.05)
    carriage = [(c * 0.6 + r * 0.5) * e for c, r, e in zip(carriage, rough, cenv)]
    pop = mix(
        n_of(0.13),
        (0, thump(120, 0.03, n_of(0.13), 1.2)),
        (0, noise_burst(rng, 0.006, n_of(0.05), 500, 6000, 0.9)),
        (n_of(0.012), ring(900, 0.015, n_of(0.1), 0.3)),
    )
    return mix(n, (0, unthread), (ul, carriage), (n - n_of(0.13), pop))


class Loop:
    """A body that wraps exactly, with a start and end that join it without a step.

    Every tone makes a whole number of cycles over the body and the noise is filtered circularly,
    so the body repeats exactly. The start and end continue the same signal backwards and forwards
    in time, with the pitch gliding to or from the body pitch and the level fading in or out.
    """

    def __init__(self, rng, body_s, start_s, end_s, cycles, harmonics, noise_band, noise_amp,
                 start_ratio, end_ratio):
        self.n = n_of(body_s)
        self.cycles = cycles
        self.harmonics = harmonics
        self.phases = [rng.uniform(0, TAU) for _ in harmonics]
        self.noise_amp = noise_amp
        self.start_n = n_of(start_s)
        self.end_n = n_of(end_s)
        self.start_ratio = start_ratio
        self.end_ratio = end_ratio
        self.noise = circular_bandpass(white(rng, self.n), *noise_band)
        self.noise_scale = 1.0 / peak(self.noise)
        self.f = cycles * SR / self.n

    def tone(self, theta):
        return sum(a * math.sin(h * theta + p) for (h, a), p in zip(self.harmonics, self.phases)) * 0.5

    def noise_at(self, i):
        return self.noise_amp * self.noise[i % self.n] * self.noise_scale

    def body(self):
        return [self.tone(TAU * self.cycles * i / self.n) + self.noise_at(i) for i in range(self.n)]

    def start(self):
        length = self.start_n
        thetas, theta = [0.0] * length, 0.0
        for j in range(length - 1, -1, -1):
            ratio = self.start_ratio + (1 - self.start_ratio) * smooth((j + 0.5) / length)
            theta -= TAU * self.f * ratio / SR
            thetas[j] = theta
        return [
            smooth((j + 1) / length) * (self.tone(thetas[j]) + self.noise_at(self.n - length + j))
            for j in range(length)
        ]

    def end(self):
        out, theta = [], 0.0
        for j in range(self.end_n):
            u = j / self.end_n
            ratio = 1 + (self.end_ratio - 1) * smooth(u)
            out.append(smooth(1 - u) ** 1.5 * (self.tone(theta) + self.noise_at(j)))
            theta += TAU * self.f * ratio / SR
        return out


def tube_on(rng):
    """A set switching on: the relay, the degauss coil's hum dying away, and static on the glass."""
    n = n_of(0.9)
    hl = n_of(0.75)
    hum = sweep_tones(hl, lambda t: 60, [(1, 1.0), (2, 0.8), (3, 0.35), (5, 0.15)], ripple=0.5, ripple_hz=9)
    hum = [v * e * smooth(i / SR / 0.02) for i, (v, e) in enumerate(zip(hum, decay(hl, 0.16)))]
    crackle = highpass(ticks(rng, n_of(0.6), 45, 0.9, 0.0015, 0.5), 2500)
    crackle = [v * e for v, e in zip(crackle, decay(len(crackle), 0.2))]
    return mix(
        n,
        (0, noise_burst(rng, 0.004, n_of(0.03), 900, 7000, 0.9)),
        (0, thump(140, 0.012, n_of(0.05), 0.5)),
        (n_of(0.03), scaled(hum, 0.55)),
        (n_of(0.06), crackle),
    )


def tube_off(rng):
    """A set switching off: the relay, the raster collapsing, and the charge leaving the glass."""
    n = n_of(0.45)
    fizz = highpass(white(rng, n_of(0.35)), 3000)
    fizz = [v * e * 0.25 for v, e in zip(fizz, decay(len(fizz), 0.07))]
    return mix(
        n,
        (0, noise_burst(rng, 0.004, n_of(0.03), 900, 7000, 1.0)),
        (0, thump(110, 0.03, n_of(0.12), 0.9)),
        (n_of(0.02), fizz),
    )


def make_loop(rng, kind):
    if kind == "search":
        loop = Loop(rng, 0.2, 0.12, 0.16, 36, [(1, 1.0), (2, 0.6), (3, 0.35), (4, 0.15)],
                    (300, 4500), 0.9, 0.7, 0.6)
    else:
        loop = Loop(rng, 0.2, 0.14, 0.28, 220, [(1, 1.0), (2, 0.3), (3, 0.12)],
                    (1500, 7000), 0.45, 0.45, 0.4)
    parts = [loop.start(), loop.body(), loop.end()]
    gain = 10 ** (LOOP_PEAK_DB / 20) / peak(parts[1])
    parts = [scaled(p, gain) for p in parts]
    parts[0] = fade_ends(parts[0], end=False)
    parts[2] = fade_ends(parts[2], start=False)
    return parts


def write_wav(path, x):
    pcm = b"".join(struct.pack("<h", max(-32768, min(32767, int(round(v * 32767))))) for v in x)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm)


def db(v):
    return 20 * math.log10(v) if v > 0 else -999.0


def report(name, x, path):
    rms = math.sqrt(sum(v * v for v in x) / len(x))
    print(f"{name:20s} {len(x) / SR * 1000:7.1f} ms  peak {db(peak(x)):6.1f} dBFS  "
          f"rms {db(rms):6.1f} dBFS  {os.path.getsize(path):7d} B")


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    default = os.path.join(here, "..", "..", "mobile", "core", "composeResources", "files", "sounds")
    out_dir = sys.argv[1] if len(sys.argv) > 1 else default
    only = set(sys.argv[2:])
    os.makedirs(out_dir, exist_ok=True)
    one_shots = [cassette_insert, loading_motor, drum_spin_up, play_engage, pause_click, stop_clunk,
                 tape_end_clunk, eject, tube_on, tube_off]
    unknown = only - {fn.__name__ for fn in one_shots}
    if unknown:
        sys.exit(f"No one-shot is named {', '.join(sorted(unknown))}")
    for index, fn in enumerate(one_shots):
        if only and fn.__name__ not in only:
            continue
        x = normalise(fade_ends(fn(random.Random(1000 + index))), ONE_SHOT_PEAK_DB)
        path = os.path.join(out_dir, fn.__name__ + ".wav")
        write_wav(path, x)
        report(fn.__name__, x, path)
    if only:
        return
    for index, (kind, prefix) in enumerate([("search", "search_motor"), ("wind", "wind_whine")]):
        start, body, end = make_loop(random.Random(2000 + index), kind)
        for suffix, x in (("start", start), ("body", body), ("end", end)):
            path = os.path.join(out_dir, f"{prefix}_{suffix}.wav")
            write_wav(path, x)
            report(f"{prefix}_{suffix}", x, path)
        top = max(abs(b - a) for a, b in zip(body, body[1:]))
        print(f"  {prefix} steps (/32767): max in body {top * 32767:.0f}  wrap {abs(body[0] - body[-1]) * 32767:.0f}  "
              f"start->body {abs(body[0] - start[-1]) * 32767:.0f}  body->end {abs(end[0] - body[-1]) * 32767:.0f}")


if __name__ == "__main__":
    main()
