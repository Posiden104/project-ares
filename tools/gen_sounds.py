#!/usr/bin/env python3
"""Generates Project Ares's sounds.

Like the textures, the sounds are drawn in code: no recordings to license, and a sound that needs
to be quieter or shorter is one number here. Everything is seeded, so a re-run gives the same audio.

    C:\\Python311\\python.exe tools/gen_sounds.py

Needs numpy, and ffmpeg (with libvorbis) on the PATH for the OGG Vorbis files Minecraft plays.
Writes to src/main/resources/assets/redplanet/sounds/.
"""

from __future__ import annotations

import shutil
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

RATE = 44100
OUT_DIR = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/sounds"


def write_ogg(name: str, samples: np.ndarray, peak: float) -> None:
    """Normalises to `peak`, writes a mono 16-bit WAV, and encodes it to OGG Vorbis."""
    samples = samples / max(1e-9, np.max(np.abs(samples))) * peak
    pcm = (np.clip(samples, -1.0, 1.0) * 32767).astype("<i2")
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / (name + ".wav")
        with wave.open(str(wav), "wb") as out:
            out.setnchannels(1)
            out.setsampwidth(2)
            out.setframerate(RATE)
            out.writeframes(pcm.tobytes())
        target = OUT_DIR / (name + ".ogg")
        subprocess.run(
            ["ffmpeg", "-loglevel", "error", "-y", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "4",
             "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(target)],
            check=True)
    print("wrote", target.relative_to(OUT_DIR.parent.parent.parent.parent.parent.parent))


def band(spectrum_freqs: np.ndarray, low: float, high: float, softness: float) -> np.ndarray:
    """A soft-edged band-pass gain curve over the given frequencies."""
    rise = 1.0 / (1.0 + np.exp(-(spectrum_freqs - low) / softness))
    fall = 1.0 / (1.0 + np.exp((spectrum_freqs - high) / softness))
    return rise * fall


def circular_filtered_noise(rng: np.random.Generator, n: int, gain) -> np.ndarray:
    """White noise shaped in the frequency domain. FFT filtering is circular, so the result loops seamlessly."""
    spectrum = np.fft.rfft(rng.standard_normal(n))
    freqs = np.fft.rfftfreq(n, 1.0 / RATE)
    return np.fft.irfft(spectrum * gain(freqs), n)


def storm_wind() -> None:
    """A soft, gusting wind: low rumble plus a breathier band, each swelling on its own slow cycle.

    Every modulation runs a whole number of cycles over the loop, and the noise is filtered
    circularly, so the end runs straight into the start with no click or seam.
    """
    rng = np.random.default_rng(0x57012)
    seconds = 16
    n = RATE * seconds
    t = np.arange(n) / RATE

    # Brownish rumble: most of the energy under 300 Hz, rolled off gently above.
    rumble = circular_filtered_noise(rng, n, lambda f: band(f, 40, 320, 60) / np.sqrt(np.maximum(f, 20) / 20))
    # The hiss of dust in the air: a band around 500-1400 Hz, kept well below the rumble.
    hiss = circular_filtered_noise(rng, n, lambda f: band(f, 450, 1400, 150))
    # A faint high whistle that comes and goes.
    whistle = circular_filtered_noise(rng, n, lambda f: band(f, 1700, 2100, 80))

    def lfo(cycles: int, phase: float) -> np.ndarray:
        return 0.5 + 0.5 * np.sin(2 * np.pi * cycles * t / seconds + phase)

    gust = 0.55 + 0.30 * lfo(3, 0.4) + 0.15 * lfo(7, 2.1)
    breath = 0.35 + 0.65 * lfo(5, 1.3) ** 2
    whistle_env = lfo(2, 4.0) ** 6

    rumble /= np.std(rumble)
    hiss /= np.std(hiss)
    whistle /= np.std(whistle)
    wind = rumble * gust + 0.35 * hiss * gust * breath + 0.08 * whistle * whistle_env
    write_ogg("storm_wind", wind, 0.7)


def radiation() -> None:
    """A Geiger-like crackle: a scatter of tiny, bright ticks over a breath of hiss.

    First drawn as grit on the visor, which it did not sound like; kept for radiation, if that comes.
    """
    rng = np.random.default_rng(0x6217)
    n = int(RATE * 0.9)
    out = np.zeros(n)
    freqs = np.fft.rfftfreq(n, 1.0 / RATE)

    # Each tick: a millisecond or two of bright noise, dying away fast, like a grain on glass.
    ticks = 26
    starts = np.sort(rng.beta(1.3, 2.6, ticks) * (n - RATE * 0.02)).astype(int)
    for start in starts:
        length = int(RATE * rng.uniform(0.004, 0.012))
        decay = np.exp(-np.arange(length) / (length * rng.uniform(0.12, 0.25)))
        grain = rng.standard_normal(length) * decay * rng.uniform(0.25, 1.0)
        out[start:start + length] += grain

    # Keep the ticks bright and small: nothing below 2 kHz, nothing harsh above 9.
    out = np.fft.irfft(np.fft.rfft(out) * band(freqs, 2000, 9000, 400), n)
    hiss = np.fft.irfft(np.fft.rfft(rng.standard_normal(n)) * band(freqs, 1500, 6000, 500), n)
    envelope = np.minimum(1.0, np.arange(n) / (RATE * 0.05)) * np.exp(-np.arange(n) / (RATE * 0.35))
    out = out / np.max(np.abs(out)) + 0.06 * hiss / np.max(np.abs(hiss)) * envelope
    write_ogg("radiation", out, 0.8)


def suit_grit() -> None:
    """One small stone striking the visor: a single bright "plink".

    A short ring of a few inharmonic partials, as a hard little shell sounds when tapped, over a
    millisecond-long click for the strike itself. Deliberately one event, not a scatter.
    """
    rng = np.random.default_rng(0x9117)
    n = int(RATE * 0.35)
    t = np.arange(n) / RATE
    ring = np.zeros(n)
    for freq, amp, decay in ((2650, 1.0, 0.055), (4170, 0.45, 0.035), (6930, 0.2, 0.02), (1580, 0.25, 0.08)):
        ring += amp * np.sin(2 * np.pi * freq * t + rng.uniform(0, 2 * np.pi)) * np.exp(-t / decay)
    click = rng.standard_normal(n) * np.exp(-t / 0.0008)
    attack = np.minimum(1.0, t / 0.0015)
    out = (ring + 0.35 * click) * attack
    write_ogg("suit_grit", out, 0.75)


def tone(freq: float, seconds: float, harmonics: float) -> np.ndarray:
    """A beep with soft edges, so it never clicks; `harmonics` adds an odd overtone for edge."""
    t = np.arange(int(RATE * seconds)) / RATE
    wave_ = np.sin(2 * np.pi * freq * t) + harmonics * np.sin(2 * np.pi * 3 * freq * t) / 3
    ramp = int(RATE * 0.012)
    env = np.ones_like(t)
    env[:ramp] = np.linspace(0, 1, ramp)
    env[-ramp:] = np.linspace(1, 0, ramp)
    return wave_ * env


def silence(seconds: float) -> np.ndarray:
    return np.zeros(int(RATE * seconds))


def suit_o2_low() -> None:
    """A quarter left: two soft, falling tones. A heads-up, not a panic."""
    out = np.concatenate([tone(988, 0.14, 0.0), silence(0.07), tone(784, 0.20, 0.0), silence(0.1)])
    write_ogg("suit_o2_low", out, 0.6)


def suit_o2_critical() -> None:
    """Nearly empty: three rising, edgier beeps, repeated. Meant to make you move."""
    beep = lambda f: np.concatenate([tone(f, 0.11, 0.6), silence(0.05)])
    burst = np.concatenate([beep(880), beep(1047), beep(1319)])
    out = np.concatenate([burst, silence(0.18), burst, silence(0.1)])
    write_ogg("suit_o2_critical", out, 0.9)


def suit_co2() -> None:
    """The suit took over for CO2: one short, level double chirp. Says "switched", not "danger"."""
    out = np.concatenate([tone(1175, 0.07, 0.3), silence(0.05), tone(1175, 0.07, 0.3), silence(0.1)])
    write_ogg("suit_co2", out, 0.6)


def decompression() -> None:
    """A breach: a dull thump, then a roaring hiss of escaping air that dies away over three seconds."""
    rng = np.random.default_rng(0xDEC0)
    seconds = 3.2
    n = int(RATE * seconds)
    t = np.arange(n) / RATE
    roar = circular_filtered_noise(rng, n, lambda f: band(f, 120, 900, 90))
    hiss = circular_filtered_noise(rng, n, lambda f: band(f, 1200, 5200, 400))
    thump = circular_filtered_noise(rng, n, lambda f: band(f, 30, 140, 20))
    roar /= np.std(roar)
    hiss /= np.std(hiss)
    thump /= np.std(thump)
    attack = np.minimum(1.0, t / 0.006)
    body = np.exp(-t / 1.1)
    out = attack * (1.6 * thump * np.exp(-t / 0.09) + roar * body + 0.6 * hiss * np.exp(-t / 0.8))
    out[-int(RATE * 0.05):] *= np.linspace(1, 0, int(RATE * 0.05))
    write_ogg("decompression", out, 0.9)


def air_rush() -> None:
    """Air rushing out through a hole: a steady roar and hiss with a little flutter. Loops seamlessly."""
    rng = np.random.default_rng(0xA1E)
    seconds = 4
    n = RATE * seconds
    t = np.arange(n) / RATE
    roar = circular_filtered_noise(rng, n, lambda f: band(f, 150, 1100, 120))
    hiss = circular_filtered_noise(rng, n, lambda f: band(f, 1500, 6000, 500))
    roar /= np.std(roar)
    hiss /= np.std(hiss)
    flutter = 0.85 + 0.15 * np.sin(2 * np.pi * 11 * t / seconds) * np.sin(2 * np.pi * 3 * t / seconds)
    write_ogg("air_rush", (roar + 0.5 * hiss) * flutter, 0.7)


def pneumatic_door() -> None:
    """A sliding door: a smooth electric whoosh, a motor's soft whine under a short sweep of air."""
    rng = np.random.default_rng(0x5EED)
    seconds = 0.9
    n = int(RATE * seconds)
    t = np.arange(n) / RATE
    air = circular_filtered_noise(rng, n, lambda f: band(f, 400, 3200, 300))
    air /= np.std(air)
    # The sweep: the air band rises and falls in loudness like something sliding past.
    envelope = np.sin(np.pi * np.clip(t / seconds, 0, 1)) ** 1.6
    # A motor whine gliding up then settling.
    pitch = 220 + 160 * np.sin(np.pi * np.clip(t / seconds, 0, 1))
    whine = np.sin(2 * np.pi * np.cumsum(pitch) / RATE) + 0.3 * np.sin(4 * np.pi * np.cumsum(pitch) / RATE)
    thunk = np.sin(2 * np.pi * 90 * t) * np.exp(-np.maximum(0, t - 0.78) / 0.04) * (t > 0.78)
    out = envelope * (0.8 * air + 0.25 * whine) + 0.5 * thunk
    out *= np.minimum(1.0, t / 0.01)
    out[-int(RATE * 0.04):] *= np.linspace(1, 0, int(RATE * 0.04))
    write_ogg("pneumatic_door", out, 0.75)


def pressure_equalise() -> None:
    """Air rushing between two rooms as they even out: a sharp hiss that fades over a second and a half."""
    rng = np.random.default_rng(0xE0A1)
    seconds = 1.6
    n = int(RATE * seconds)
    t = np.arange(n) / RATE
    hiss = circular_filtered_noise(rng, n, lambda f: band(f, 900, 7000, 500))
    rush = circular_filtered_noise(rng, n, lambda f: band(f, 150, 900, 100))
    hiss /= np.std(hiss)
    rush /= np.std(rush)
    out = np.minimum(1.0, t / 0.008) * (hiss * np.exp(-t / 0.45) + 0.7 * rush * np.exp(-t / 0.3))
    out[-int(RATE * 0.05):] *= np.linspace(1, 0, int(RATE * 0.05))
    write_ogg("pressure_equalise", out, 0.8)


def airlock_cycle() -> None:
    """An airlock pumping: a clunk, then a long steady hiss with a pump's pulse, and a closing clunk."""
    rng = np.random.default_rng(0xA1C)
    seconds = 3.2
    n = int(RATE * seconds)
    t = np.arange(n) / RATE
    hiss = circular_filtered_noise(rng, n, lambda f: band(f, 700, 5000, 400))
    hiss /= np.std(hiss)
    pulse = 0.8 + 0.2 * np.sin(2 * np.pi * 6 * t)
    body = np.clip(t / 0.25, 0, 1) * np.clip((seconds - 0.2 - t) / 0.4, 0, 1)
    def clunk(at):
        d = np.maximum(0, t - at)
        return (t >= at) * np.sin(2 * np.pi * 70 * d) * np.exp(-d / 0.05)
    out = 0.6 * hiss * pulse * body + 0.9 * clunk(0.0) + 0.8 * clunk(seconds - 0.25)
    out[-int(RATE * 0.03):] *= np.linspace(1, 0, int(RATE * 0.03))
    write_ogg("airlock_cycle", out, 0.8)


def grit_on_glass() -> None:
    """Wind-blown sand on glass: a dense patter of tiny ticks over a dry hiss. Loops seamlessly."""
    rng = np.random.default_rng(0x6215)
    seconds = 6
    n = RATE * seconds
    t = np.arange(n) / RATE
    hiss = circular_filtered_noise(rng, n, lambda f: band(f, 2500, 9000, 800))
    hiss /= np.std(hiss)
    ticks = np.zeros(n)
    tick_len = int(RATE * 0.004)
    tick_t = np.arange(tick_len) / RATE
    for _ in range(int(seconds * 260)):
        at = rng.integers(0, n)
        freq = rng.uniform(3000, 7500)
        amp = rng.uniform(0.2, 1.0) ** 2
        grain = amp * np.sin(2 * np.pi * freq * tick_t) * np.exp(-tick_t / 0.0012)
        idx = (at + np.arange(tick_len)) % n
        ticks[idx] += grain
    gust = 0.75 + 0.25 * np.sin(2 * np.pi * 2 * t / seconds) * np.sin(2 * np.pi * 5 * t / seconds)
    write_ogg("grit_on_glass", (0.35 * hiss + ticks) * gust, 0.6)


def rocket_countdown() -> None:
    """One second of the countdown: a single clean, mid-high beep."""
    out = np.concatenate([tone(1046.5, 0.16, 0.15), silence(0.05)])
    write_ogg("rocket_countdown", out, 0.6)


def rocket_ignition() -> None:
    """The engine lighting: a deep boom, then a rising roar that settles over four seconds."""
    rng = np.random.default_rng(0x1617)
    seconds = 4.0
    n = int(RATE * seconds)
    t = np.arange(n) / RATE
    boom = circular_filtered_noise(rng, n, lambda f: band(f, 20, 110, 20))
    roar = circular_filtered_noise(rng, n, lambda f: band(f, 60, 700, 80))
    crackle = circular_filtered_noise(rng, n, lambda f: band(f, 900, 3500, 300))
    boom /= np.std(boom)
    roar /= np.std(roar)
    crackle /= np.std(crackle)
    attack = np.minimum(1.0, t / 0.01)
    swell = np.minimum(1.0, t / 0.6)
    tail = np.exp(-np.maximum(0.0, t - 2.4) / 0.6)
    pops = (rng.random(n) < 0.0015).astype(float)
    pops = np.convolve(pops, np.exp(-np.arange(400) / 60.0), mode="same")
    out = attack * (2.2 * boom * np.exp(-t / 0.35) + swell * tail * (roar + 0.3 * crackle * (0.5 + pops)))
    out[-int(RATE * 0.05):] *= np.linspace(1, 0, int(RATE * 0.05))
    write_ogg("rocket_ignition", out, 0.95)


def rocket_engine() -> None:
    """The engine burning: a heavy, rumbling roar with a crackle on top. Loops seamlessly."""
    rng = np.random.default_rng(0xE461)
    seconds = 3
    n = RATE * seconds
    t = np.arange(n) / RATE
    rumble = circular_filtered_noise(rng, n, lambda f: band(f, 25, 180, 30))
    roar = circular_filtered_noise(rng, n, lambda f: band(f, 120, 900, 120))
    crackle = circular_filtered_noise(rng, n, lambda f: band(f, 1000, 4500, 400))
    rumble /= np.std(rumble)
    roar /= np.std(roar)
    crackle /= np.std(crackle)
    pulse = 0.9 + 0.1 * np.sin(2 * np.pi * 7 * t / seconds)
    write_ogg("rocket_engine", (1.4 * rumble + roar + 0.35 * crackle) * pulse, 0.85)


def main() -> None:
    if shutil.which("ffmpeg") is None:
        raise SystemExit("ffmpeg is not on the PATH")
    storm_wind()
    suit_grit()
    radiation()
    suit_o2_low()
    suit_o2_critical()
    suit_co2()
    decompression()
    air_rush()
    pneumatic_door()
    pressure_equalise()
    airlock_cycle()
    grit_on_glass()
    rocket_countdown()
    rocket_ignition()
    rocket_engine()


if __name__ == "__main__":
    main()
