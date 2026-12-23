"""Generates Crazy Clock's original alarm sounds as small, loopable OGG Vorbis files.

Run:  pip install soundfile numpy && python3 tools/make_sounds.py
Output goes to app/src/main/res/raw/. (OGG is about 7x smaller than WAV and loops without a gap on Android.)
"""
import math
import os
import random

import soundfile

RATE = 24000
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")


def note(name):
    """'C5' -> frequency in Hz."""
    names = {"C": 0, "C#": 1, "D": 2, "D#": 3, "E": 4, "F": 5, "F#": 6, "G": 7, "G#": 8, "A": 9, "A#": 10, "B": 11}
    pitch, octave = name[:-1], int(name[-1])
    midi = 12 * (octave + 1) + names[pitch]
    return 440.0 * 2 ** ((midi - 69) / 12)


def additive(freq, dur, partials):
    """Sum of decaying sine partials: [(ratio, amp, decay_seconds)]."""
    n = int(dur * RATE)
    out = [0.0] * n
    for ratio, amp, decay in partials:
        f = freq * ratio
        if f >= RATE / 2:
            continue
        w = 2 * math.pi * f / RATE
        for i in range(n):
            t = i / RATE
            attack = min(1.0, t / 0.004)
            out[i] += amp * attack * math.exp(-t / decay) * math.sin(w * i)
    return out


def bell(freq, dur=2.5):
    return additive(freq, dur, [(1, 1.0, 1.4), (2.0, 0.5, 0.9), (3.01, 0.3, 0.6), (4.17, 0.18, 0.4), (5.43, 0.12, 0.3)])


def marimba(freq, dur=0.9):
    return additive(freq, dur, [(1, 1.0, 0.35), (3.93, 0.3, 0.08), (9.2, 0.08, 0.03)])


def pluck(freq, dur=1.6):
    """Karplus-Strong plucked string (harp-like)."""
    period = int(RATE / freq)
    rng = random.Random(int(freq))
    buf = [rng.uniform(-1, 1) for _ in range(period)]
    n = int(dur * RATE)
    out = [0.0] * n
    for i in range(n):
        cur = buf[i % period]
        nxt = buf[(i + 1) % period]
        buf[i % period] = 0.996 * 0.5 * (cur + nxt)
        out[i] = cur
    return out


def synth(freq, dur=0.35):
    """Bright synth pluck: band-limited saw with a fast decay."""
    harmonics = [(k, 1.0 / k, 0.12 if k > 3 else 0.2) for k in range(1, 9)]
    return additive(freq, dur, harmonics)


def beep(freq=1000, dur=0.1):
    n = int(dur * RATE)
    out = []
    for i in range(n):
        edge = min(1.0, i / 120, (n - i) / 120)
        s = math.sin(2 * math.pi * freq * i / RATE)
        out.append(edge * (s + 0.3 * math.sin(3 * 2 * math.pi * freq * i / RATE)))
    return out


def render(length, events, reverb=0.0):
    """Mixes [(start_s, samples, gain)] into a loop of `length` seconds; tails wrap to the start."""
    n = int(length * RATE)
    tail = int(3 * RATE)
    mix = [0.0] * (n + tail)
    for start, samples, gain in events:
        s = int(start * RATE)
        for i, v in enumerate(samples):
            if s + i < len(mix):
                mix[s + i] += v * gain
    if reverb:
        for delay_ms, fb in ((37, 0.5), (53, 0.45), (71, 0.4)):
            d = int(delay_ms / 1000 * RATE)
            wet = mix[:]
            for i in range(d, len(wet)):
                wet[i] += wet[i - d] * fb
            mix = [a + reverb * (b - a) for a, b in zip(mix, wet)]
    loop = mix[:n]
    for i in range(tail):  # wrap the tail so the loop is seamless
        loop[i % n] += mix[n + i]
    return loop


def save(name, samples):
    peak = max(abs(v) for v in samples) or 1
    scale = 0.89 / peak * 32767
    os.makedirs(OUT, exist_ok=True)
    pcm = [max(-32767, min(32767, int(v * scale))) / 32767 for v in samples]
    soundfile.write(os.path.join(OUT, name + ".ogg"), pcm, RATE, format="OGG", subtype="VORBIS", compression_level=0.45)
    print("wrote", name)


def sunrise():
    notes = ["C5", "E5", "G5", "A5", "C6", "E6"]
    events = [(i * 0.28, bell(note(n)), 0.6) for i, n in enumerate(notes)]
    events += [(2.0, bell(note("G5")), 0.5), (2.0, bell(note("C6")), 0.5), (2.0, bell(note("E6")), 0.35)]
    return render(4.0, events, reverb=0.35)


def marimba_morning():
    step = 0.2
    melody = ["G5", "D5", "G5", "A5", "B5", "A5", "G5", "D5",
              "E5", "G5", "A5", "D6", "B5", "G5", "A5", None]
    events = [(i * step, marimba(note(n)), 0.7) for i, n in enumerate(melody) if n]
    bass = ["G3", None, None, None, "D4", None, None, None, "C4", None, None, None, "D4", None, None, None]
    events += [(i * step, marimba(note(n), 1.2), 0.5) for i, n in enumerate(bass) if n]
    return render(len(melody) * step, events, reverb=0.15)


def gentle_harp():
    step = 0.17
    arp = ["C4", "E4", "G4", "B4", "C5", "E5", "G5", "E5", "C5", "B4", "G4", "E4",
           "A3", "C4", "E4", "G4", "A4", "C5", "E5", "C5", "A4", "G4", "E4", "C4"]
    events = [(i * step, pluck(note(n)), 0.6) for i, n in enumerate(arp)]
    return render(len(arp) * step, events, reverb=0.4)


def rise_and_shine():
    step = 0.15
    lead = ["C5", "C5", "G5", "C6", "A#5", "G5", "F5", "G5",
            "C5", "C5", "G5", "C6", "D6", "C6", "A#5", "C6"]
    events = [(i * step, synth(note(n)), 0.55) for i, n in enumerate(lead)]
    bass = ["C3", "C3", "C3", "C3", "A#2", "A#2", "F2", "G2"]
    events += [(i * 2 * step, synth(note(n), 0.3), 0.6) for i, n in enumerate(bass)]
    return render(len(lead) * step, events, reverb=0.1)


def classic_beep():
    events = [(i * 0.18, beep(), 0.8) for i in range(4)]
    return render(1.4, events)


def noise_lowpass(n, alpha, seed=1):
    """White noise through a one-pole low-pass filter (smaller alpha = darker)."""
    rng = random.Random(seed)
    out, y = [], 0.0
    for _ in range(n):
        y += alpha * (rng.uniform(-1, 1) - y)
        out.append(y)
    return out


def square(freq, dur, duty=0.5, decay=None):
    n = int(dur * RATE)
    out = []
    for i in range(n):
        phase = (i * freq / RATE) % 1.0
        v = 1.0 if phase < duty else -1.0
        env = min(1.0, i / 60, (n - i) / 60)
        if decay:
            env *= math.exp(-i / RATE / decay)
        out.append(0.5 * v * env)
    return out


def chirp(f0, f1, dur):
    """Bird-like chirp: a fast pitch sweep with vibrato."""
    n = int(dur * RATE)
    out, phase = [], 0.0
    for i in range(n):
        t = i / n
        f = f0 + (f1 - f0) * math.sin(math.pi * t) + 120 * math.sin(2 * math.pi * 38 * i / RATE)
        phase += 2 * math.pi * f / RATE
        out.append(math.sin(phase) * math.sin(math.pi * t) ** 2)
    return out


def soft_piano():
    step = 0.3
    melody = ["E5", "G5", "C6", "B5", "G5", "A5", "E5", "G5", "D5", "F5", "B5", "G5"]
    piano = lambda f, d=1.8: additive(f, d, [(1, 1.0, 0.9), (2.0, 0.4, 0.5), (3.0, 0.2, 0.3), (4.02, 0.1, 0.2)])
    events = [(i * step, piano(note(n)), 0.6) for i, n in enumerate(melody)]
    events += [(0, piano(note("C3"), 2.5), 0.4), (1.8, piano(note("A2"), 2.5), 0.4)]
    return render(len(melody) * step, events, reverb=0.35)


def retro_game():
    step = 0.11
    seq = ["C5", "E5", "G5", "C6", "G5", "E5", "D5", "F5", "A5", "D6", "A5", "F5",
           "E5", "G5", "B5", "E6", "B5", "G5", "G5", "C6", "E6", "G6", None, None]
    events = [(i * step, square(note(n), 0.1, 0.25), 0.5) for i, n in enumerate(seq) if n]
    return render(len(seq) * step, events)


def birdsong():
    rng = random.Random(7)
    events = []
    t = 0.1
    while t < 5.2:
        base = rng.uniform(2600, 3800)
        for k in range(rng.randint(2, 4)):
            events.append((t + k * 0.11, chirp(base, base + rng.uniform(-900, 900), 0.09), 0.5))
        t += rng.uniform(0.5, 1.0)
    return render(6.0, events, reverb=0.3)


def ocean_waves():
    n = int(8.0 * RATE)
    noise = noise_lowpass(n, 0.06, seed=3)
    out = []
    for i in range(n):
        t = i / RATE
        swell = 0.25 + 0.75 * (0.5 - 0.5 * math.cos(2 * math.pi * t / 4.0)) ** 2
        out.append(noise[i] * swell)
    return render(8.0, [(0, out, 1.0)])


def rain():
    n = int(5.0 * RATE)
    hiss = noise_lowpass(n, 0.5, seed=5)
    rng = random.Random(11)
    events = [(0, [v * 0.35 for v in hiss], 1.0)]
    for _ in range(140):
        events.append((rng.uniform(0, 5.0), additive(rng.uniform(1800, 4200), 0.04, [(1, 1.0, 0.01)]), rng.uniform(0.1, 0.35)))
    return render(5.0, events)


def siren():
    n = int(2.0 * RATE)
    out, phase = [], 0.0
    for i in range(n):
        t = i / RATE
        f = 650 + 550 * (0.5 - 0.5 * math.cos(2 * math.pi * t / 2.0))
        phase += 2 * math.pi * f / RATE
        out.append(math.sin(phase) + 0.35 * math.sin(3 * phase))
    return render(2.0, [(0, out, 0.8)])


def buzzer():
    events = []
    for i in range(3):
        events.append((i * 0.42, square(440, 0.3, 0.5), 0.8))
        events.append((i * 0.42, square(660, 0.3, 0.5), 0.4))
    return render(1.6, events)


def cuckoo():
    coo = lambda f: additive(f, 0.5, [(1, 1.0, 0.25), (2, 0.15, 0.1)])
    events = []
    for i in range(3):
        events.append((i * 0.75, coo(note("E5")), 0.7))
        events.append((i * 0.75 + 0.28, coo(note("C5")), 0.7))
    return render(2.6, events, reverb=0.2)


def crazy_bells():
    rng = random.Random(21)
    scale = ["C5", "D5", "E5", "G5", "A5", "C6", "D6", "E6", "G6"]
    events = [(i * 0.09, bell(note(rng.choice(scale)), 1.2), 0.35) for i in range(32)]
    return render(32 * 0.09, events, reverb=0.25)


def render_once(length, events, reverb=0.0):
    """Like render(), but for one-shot sounds: no looping, with a gentle fade at the end."""
    n = int(length * RATE)
    mix = [0.0] * n
    for start, samples, gain in events:
        st = int(start * RATE)
        for i, v in enumerate(samples):
            if st + i < n:
                mix[st + i] += v * gain
    if reverb:
        for delay_ms, fb in ((41, 0.55), (59, 0.5), (83, 0.45)):
            d = int(delay_ms / 1000 * RATE)
            wet = mix[:]
            for i in range(d, n):
                wet[i] += wet[i - d] * fb
            mix = [a + reverb * (b - a) for a, b in zip(mix, wet)]
    fade = int(0.8 * RATE)
    for i in range(fade):
        mix[n - fade + i] *= 1 - i / fade
    return mix


def morning_glow():
    """Success sound: three soft rising bells settling into a warm chord."""
    soft_bell = lambda f, d=3.2: additive(f, d, [(1, 1.0, 1.2), (2.0, 0.25, 0.7), (3.0, 0.08, 0.4)])
    events = [
        (0.00, soft_bell(note("C5")), 0.5),
        (0.18, soft_bell(note("E5")), 0.5),
        (0.36, soft_bell(note("G5")), 0.5),
        (0.62, soft_bell(note("C6"), 3.0), 0.45),
        (0.62, soft_bell(note("E5"), 3.0), 0.25),
        (0.62, soft_bell(note("G4"), 3.0), 0.3),
    ]
    return render_once(3.6, events, reverb=0.45)


if __name__ == "__main__":
    save("alarm_sunrise", sunrise())
    save("alarm_marimba", marimba_morning())
    save("alarm_harp", gentle_harp())
    save("alarm_rise", rise_and_shine())
    save("alarm_beep", classic_beep())
    save("alarm_piano", soft_piano())
    save("alarm_retro", retro_game())
    save("alarm_birds", birdsong())
    save("alarm_waves", ocean_waves())
    save("alarm_rain", rain())
    save("alarm_siren", siren())
    save("alarm_buzzer", buzzer())
    save("alarm_cuckoo", cuckoo())
    save("alarm_crazy", crazy_bells())
    save("success_glow", morning_glow())
