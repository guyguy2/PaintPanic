#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Paint Panic:
- 6 Tchaikovsky Nutcracker Suite (Op. 71a, Public Domain) tracks in BOTH
  16-Bit Orchestra (FM brass, pizzicato strings, celesta, timpani/snare) AND
  Atari POKEY Classic (4-channel pulse/square/buzz chiptune voices),
  peak-normalized to -6.0 dB.
- 24 upgraded 16-bit arcade foley SFX peak-normalized to -0.7 dB.
- 2 seamless mechanical loops (elevator_hum_loop, mixer_spin_loop) peak-normalized to -4.0 dB.
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-0.7 / 20.0)   # ~0.9226 (-0.7 dB)
LOOP_PEAK = 10.0 ** (-4.0 / 20.0)  # ~0.6310 (-4.0 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    n = int(round(dur_sec * SR))
    return np.arange(n, dtype=np.float64) / SR


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def pulse_wave(freq: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    phase = (t * freq) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def pulse_sweep(f_start: float, f_end: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u)
    phase = np.cumsum(freq / SR) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def triangle_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * np.abs(2.0 * ((t * freq) % 1.0) - 1.0) - 1.0


def chip_noise(dur_sec: float, step_div: int = 4, seed: int = 1983) -> np.ndarray:
    n = int(round(dur_sec * SR))
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    rng = np.random.default_rng(seed)
    div = max(1, int(step_div))
    m = (n + div - 1) // div
    raw = np.where(rng.random(m) >= 0.5, 1.0, -1.0)
    return np.repeat(raw, div)[:n]


def env_ad(n: int, attack_sec: float, decay_power: float = 1.6) -> np.ndarray:
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    a = max(1, int(round(attack_sec * SR)))
    a = min(a, n)
    out = np.ones(n, dtype=np.float64)
    out[:a] = np.linspace(0.0, 1.0, a, endpoint=False)
    if n > a:
        rem = np.linspace(1.0, 0.0, n - a)
        out[a:] = rem ** decay_power
    return out


def midi_to_hz(midi: int) -> float:
    return 440.0 * (2.0 ** ((midi - 69) / 12.0))


def write_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = np.nan_to_num(samples, nan=0.0, posinf=0.0, neginf=0.0).astype(np.float64)
    x = x - np.mean(x)
    peak = float(np.max(np.abs(x)))
    if peak > 1e-9:
        x = x * (target_peak / peak)
    pcm = np.clip(np.round(x * 32767.0), -32768, 32767).astype("<i2")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def mix_into(buf: np.ndarray, start_sec: float, sig: np.ndarray, gain: float = 1.0) -> None:
    idx = int(round(start_sec * SR))
    if idx >= len(buf) or len(sig) == 0:
        return
    if idx < 0:
        sig = sig[-idx:]
        idx = 0
    end = min(len(buf), idx + len(sig))
    buf[idx:end] += sig[: end - idx] * gain


# ---------------------------------------------------------------------------
# 16-Bit Orchestra vs Atari POKEY Classic Synthesis Voices
# ---------------------------------------------------------------------------

def voice_orch_brass(freq: float, dur: float) -> np.ndarray:
    t = t_axis(dur)
    mod_idx = 2.4 * np.exp(-t * 5.0) + 0.8
    mod = np.sin(2.0 * np.pi * freq * t) * mod_idx
    car = np.sin(2.0 * np.pi * freq * t + mod) + 0.35 * np.sin(2.0 * np.pi * freq * 2.0 * t)
    sig = lowpass(car, min(4200.0, freq * 5.5))
    return sig * env_ad(len(sig), 0.018, 0.65)


def voice_orch_pizz(freq: float, dur: float) -> np.ndarray:
    t = t_axis(dur)
    sig = 0.7 * triangle_wave(freq, dur) + 0.45 * np.sin(2.0 * np.pi * freq * t)
    sig = lowpass(sig, min(2600.0, freq * 4.0))
    return sig * env_ad(len(sig), 0.005, 2.8)


def voice_orch_celesta(freq: float, dur: float) -> np.ndarray:
    t = t_axis(dur)
    bell = (
        np.sin(2.0 * np.pi * freq * t)
        + 0.45 * np.sin(2.0 * np.pi * freq * 2.0 * t) * np.exp(-t * 7.0)
        + 0.25 * np.sin(2.0 * np.pi * freq * 3.98 * t) * np.exp(-t * 14.0)
    )
    return bell * env_ad(len(bell), 0.004, 1.8)


def voice_orch_bass(freq: float, dur: float) -> np.ndarray:
    t = t_axis(dur)
    sig = 0.75 * np.sin(2.0 * np.pi * freq * t) + 0.35 * triangle_wave(freq, dur)
    sig = lowpass(sig, 650.0)
    return sig * env_ad(len(sig), 0.012, 1.1)


def voice_pokey_lead(freq: float, dur: float, duty: float = 0.25) -> np.ndarray:
    sig = pulse_wave(freq, dur, duty=duty)
    return sig * env_ad(len(sig), 0.004, 1.1)


def voice_pokey_bass(freq: float, dur: float) -> np.ndarray:
    # Classic Atari POKEY gritty distorted square bass
    t = t_axis(dur)
    sq = np.where(((t * freq) % 1.0) < 0.5, 1.0, -1.0)
    grit = np.where(((t * freq * 1.498) % 1.0) < 0.3, 0.35, -0.35)
    sig = lowpass(sq + grit, 900.0)
    return sig * env_ad(len(sig), 0.004, 1.3)


def hit_snare(dur: float = 0.11, pokey: bool = False) -> np.ndarray:
    n_sig = chip_noise(dur, step_div=3 if pokey else 2, seed=71)
    n_sig = bandpass(n_sig, 900.0, 5200.0)
    tone = sine_sweep(210.0, 120.0, dur) * 0.4
    sig = n_sig + tone
    return sig * env_ad(len(sig), 0.002, 2.5)


def hit_kick(dur: float = 0.14) -> np.ndarray:
    sig = sine_sweep(145.0, 44.0, dur)
    return sig * env_ad(len(sig), 0.002, 2.2)


def render_nutcracker_track(
    filename: str,
    bpm: float,
    total_beats: float,
    lead_notes: list[tuple[float, float, int]],
    harm_notes: list[tuple[float, float, int]],
    bass_notes: list[tuple[float, float, int]],
    lead_kind: str = "brass",
    snare_beats: list[float] | None = None,
    kick_beats: list[float] | None = None,
) -> None:
    beat_sec = 60.0 / bpm
    total_sec = total_beats * beat_sec
    n_samples = int(round(total_sec * SR))

    for pokey in (False, True):
        buf = np.zeros(n_samples, dtype=np.float64)
        for b, d, m in lead_notes:
            if m <= 0:
                continue
            f = midi_to_hz(m)
            dur = max(0.05, d * beat_sec * 0.92)
            if pokey:
                sig = voice_pokey_lead(f, dur, duty=0.25 if lead_kind != "celesta" else 0.5)
            else:
                sig = when_orch_lead(lead_kind, f, dur)
            mix_into(buf, b * beat_sec, sig, 0.62)

        for b, d, m in harm_notes:
            if m <= 0:
                continue
            f = midi_to_hz(m)
            dur = max(0.05, d * beat_sec * 0.88)
            sig = voice_pokey_lead(f, dur, duty=0.18) if pokey else voice_orch_pizz(f, dur)
            mix_into(buf, b * beat_sec, sig, 0.34)

        for b, d, m in bass_notes:
            if m <= 0:
                continue
            f = midi_to_hz(m)
            dur = max(0.05, d * beat_sec * 0.90)
            sig = voice_pokey_bass(f, dur) if pokey else voice_orch_bass(f, dur)
            mix_into(buf, b * beat_sec, sig, 0.48)

        if snare_beats:
            for sb in snare_beats:
                mix_into(buf, sb * beat_sec, hit_snare(0.10, pokey=pokey), 0.26)
        if kick_beats:
            for kb in kick_beats:
                mix_into(buf, kb * beat_sec, hit_kick(0.13), 0.35)

        suffix = "_pokey.wav" if pokey else ".wav"
        write_wav(os.path.join(MUSIC_DIR, f"{filename}{suffix}"), buf, BGM_PEAK)


def when_orch_lead(kind: str, freq: float, dur: float) -> np.ndarray:
    if kind == "celesta":
        return voice_orch_celesta(freq, dur)
    if kind == "pizz":
        return voice_orch_pizz(freq, dur)
    return voice_orch_brass(freq, dur)


# March (Op. 71a No. 2a), bars 1-16, G major, 4/4. Notes follow the public-domain
# Tchaikovsky score; transcription source is a CC0 MuseScore piano arrangement
# (arr. Hinci, via vivace-music.org / PDMX) cross-checked against the 1922 Schirmer
# piano score (archive.org nutcrackersuiteo00tcha). Entries are (beat, beats, "NOTE NOTE ...").
MARCH_LEAD = [
    (0, 0.5, "G4 B4 D5"), (1, 0.333, "G4 B4 D5"), (1.333, 0.333, "G4 B4 D5"),
    (1.667, 0.333, "G4 B4 D5"), (2, 0.5, "G4 B4 E5"), (3, 0.5, "G4 B4 E5"),
    (4, 0.5, "F#4 B4 F#5"), (5, 0.5, "G4 B4 D5"), (6, 2, "G4 B4 E5"),
    (8, 0.5, "G4 B4 D5"), (9, 0.333, "G4 B4 D5"), (9.333, 0.333, "G4 B4 D5"),
    (9.667, 0.333, "G4 B4 D5"), (10, 0.5, "G4 B4 E5"), (11, 0.5, "G4 B4 E5"),
    (12, 0.5, "F#4 B4 F#5"), (13, 0.5, "G4 B4 D5"), (14, 1.5, "G4 B4 E5"),
    (15.75, 0.25, "E4"), (16, 0.5, "C5"), (16.75, 0.25, "D5"),
    (17, 0.5, "C5"), (17.75, 0.25, "B4"), (18, 0.5, "A4"),
    (18.75, 0.25, "G4"), (19, 0.5, "F#4"), (19.75, 0.25, "D4"),
    (20, 0.5, "B4"), (20.75, 0.25, "C5"), (21, 0.5, "B4"),
    (21.75, 0.25, "A4"), (22, 0.5, "G4"), (22.75, 0.25, "F#4"),
    (23, 0.5, "E4"), (23.75, 0.25, "G4"), (24, 0.5, "F#4"),
    (24.75, 0.25, "E4"), (25, 0.5, "F#3 D#4"), (25.75, 0.25, "A4"),
    (26, 0.5, "G4"), (26.75, 0.25, "F#4"), (27, 0.5, "E4"),
    (27.75, 0.25, "B4"), (28, 0.5, "C5"), (28.75, 0.25, "B4"),
    (29, 0.5, "A4"), (29.75, 0.25, "G4"), (30, 0.5, "D5"),
    (30.5, 0.125, "A5"), (30.625, 0.125, "B5"), (30.75, 0.125, "C6"),
    (30.875, 0.125, "C#6"), (31, 0.5, "D5 F#5 A5 D6"), (32, 0.5, "G4 B4 D5"),
    (33, 0.333, "G4 B4 D5"), (33.333, 0.333, "G4 B4 D5"), (33.667, 0.333, "G4 B4 D5"),
    (34, 0.5, "G4 B4 E5"), (35, 0.5, "G4 B4 E5"), (36, 0.5, "F#4 B4 F#5"),
    (37, 0.5, "G4 B4 D5"), (38, 2, "G4 B4 E5"), (40, 0.5, "G4 B4 D5"),
    (41, 0.333, "G4 B4 D5"), (41.333, 0.333, "G4 B4 D5"), (41.667, 0.333, "G4 B4 D5"),
    (42, 0.5, "G4 B4 E5"), (43, 0.5, "G4 B4 E5"), (44, 0.5, "F#4 B4 F#5"),
    (45, 0.5, "G4 B4 D5"), (46, 1.5, "G4 B4 E5"), (47.75, 0.25, "E4"),
    (48, 0.5, "C5"), (48.75, 0.25, "D5"), (49, 0.5, "C5"),
    (49.75, 0.25, "B4"), (50, 0.5, "A4"), (50.75, 0.25, "G4"),
    (51, 0.5, "F#4"), (51.75, 0.25, "A4"), (52, 0.5, "D5"),
    (52.75, 0.25, "E5"), (53, 0.5, "D5"), (53.75, 0.25, "C5"),
    (54, 0.5, "B4"), (54.75, 0.25, "A4"), (55, 0.5, "G4"),
    (55.75, 0.25, "B4"), (56, 0.5, "E5"), (56.75, 0.25, "D5"),
    (57, 0.5, "C5"), (57.75, 0.25, "E5"), (58, 0.5, "F#5"),
    (58.75, 0.25, "E5"), (59, 0.5, "D5"), (59.75, 0.25, "F#5"),
    (60, 0.5, "G5"), (60.75, 0.25, "F#5"), (61, 0.5, "E5"),
    (61.75, 0.25, "F#5"), (62, 0.5, "F#4 D#5"), (62.5, 0.125, "F#5"),
    (62.625, 0.125, "G5"), (62.75, 0.125, "A5"), (62.875, 0.125, "A#5"),
    (63, 0.5, "B4 D#5 F#5 B5"),
]
MARCH_HARM = [
    (16, 3, "E4"), (19, 1, "A3"), (20, 3, "D4"),
    (23, 1, "G3"), (24, 1, "C4"), (26, 1.5, "B3"),
    (48, 3, "E4"), (51, 1, "A3"), (52, 3, "F#4"),
    (55, 1, "B3"), (56, 1, "G4"), (57, 2, "A4"),
    (59, 2, "B4"), (61, 1, "C5"),
]
MARCH_BASS = [
    (16, 0.5, "A2"), (16.5, 0.5, "G#2"), (17, 0.5, "A2"),
    (17.5, 0.5, "B2"), (18, 0.5, "C3"), (18.5, 0.5, "C#3"),
    (19, 0.5, "D3"), (19.5, 0.5, "F#2"), (20, 0.5, "G2"),
    (20.5, 0.5, "F#2"), (21, 0.5, "G2"), (21.5, 0.5, "A2"),
    (22, 0.5, "A#2"), (22.5, 0.5, "B2"), (23, 0.5, "C3"),
    (23.5, 0.5, "E2"), (24, 0.5, "A2"), (24.5, 0.5, "A#2"),
    (25, 0.5, "B2"), (25.5, 0.5, "C3"), (26, 0.5, "C#3"),
    (26.5, 0.5, "D#3"), (27, 0.5, "E3"), (27.5, 0.5, "G3"),
    (28, 0.5, "A3"), (28, 2, "E4"), (28.5, 0.5, "B3"),
    (29, 0.5, "C4"), (29.5, 0.5, "C#4"), (30, 0.5, "F#3 A3 D4"),
    (48, 0.5, "A2"), (48.5, 0.5, "G#2"), (49, 0.5, "A2"),
    (49.5, 0.5, "B2"), (50, 0.5, "C3"), (50.5, 0.5, "C#3"),
    (51, 0.5, "D3"), (51.5, 0.5, "C3"), (52, 0.5, "B2"),
    (52.5, 0.5, "A#2"), (53, 0.5, "B2"), (53.5, 0.5, "C3"),
    (54, 0.5, "D3"), (54.5, 0.5, "D#3"), (55, 0.5, "E3"),
    (55.5, 0.5, "D3"), (56, 0.5, "C3"), (56.5, 0.5, "B2"),
    (57, 0.5, "A2"), (57.5, 0.5, "C3"), (58, 0.5, "D3"),
    (58.5, 0.5, "C3"), (59, 0.5, "B2"), (59.5, 0.5, "D3"),
    (60, 0.5, "E3"), (60.5, 0.5, "G3"), (61, 0.5, "A3"),
    (61.5, 0.5, "A#3"), (62, 0.5, "F#3 B3"),
]


def _notes(entries: list[tuple[float, float, str]]) -> list[tuple[float, float, int]]:
    steps = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}
    out = []
    for beat, dur, names in entries:
        for name in names.split():
            sharp = 1 if name[1] == "#" else 0
            octave = int(name[-1])
            out.append((beat, dur, 12 * (octave + 1) + steps[name[0]] + sharp))
    return out


def generate_music() -> None:
    print("Generating 6 Nutcracker Suite tracks (16-Bit Orchestra + Atari POKEY Classic)...")
    # 1. March (Op. 71a No. 2a) - 16-bar fanfare and theme, see MARCH_* above
    render_nutcracker_track(
        "nutcracker_march", bpm=136.0, total_beats=64.0,
        lead_notes=_notes(MARCH_LEAD), harm_notes=_notes(MARCH_HARM), bass_notes=_notes(MARCH_BASS),
        lead_kind="brass",
        snare_beats=[i + 0.5 for i in range(64)],
        kick_beats=[float(i) for i in range(64)],
    )

    # 2. Russian Dance / Trepak (Op. 71a No. 2c) - high-energy rapid motif
    trepak_lead = [
        (0.0, 0.25, 79), (0.25, 0.25, 78), (0.5, 0.25, 79), (0.75, 0.25, 76),
        (1.0, 0.5, 74), (1.5, 0.5, 71),
        (2.0, 0.25, 79), (2.25, 0.25, 78), (2.5, 0.25, 79), (2.75, 0.25, 76),
        (3.0, 0.5, 74), (3.5, 0.5, 71),
        (4.0, 0.5, 72), (4.5, 0.5, 74), (5.0, 0.5, 76), (5.5, 0.5, 78),
        (6.0, 0.5, 79), (6.5, 0.5, 76), (7.0, 1.0, 74),
        (8.0, 0.25, 83), (8.25, 0.25, 81), (8.5, 0.25, 79), (8.75, 0.25, 78),
        (9.0, 0.5, 76), (9.5, 0.5, 74),
        (10.0, 0.5, 72), (10.5, 0.5, 71), (11.0, 0.5, 69), (11.5, 0.5, 67),
    ]
    trepak_harm = [(b, 0.35, m - 4) for b, _, m in trepak_lead]
    trepak_bass = [(i * 0.5, 0.4, 43 if i % 2 == 0 else 55) for i in range(24)]
    render_nutcracker_track(
        "nutcracker_trepak", bpm=158.0, total_beats=12.0,
        lead_notes=trepak_lead, harm_notes=trepak_harm, bass_notes=trepak_bass,
        lead_kind="brass",
        snare_beats=[i * 0.5 for i in range(24)],
        kick_beats=[float(i) for i in range(12)],
    )

    # 3. Chinese Dance / Tea (Op. 71a No. 2e) - playful Betsy mischief motif
    chinese_lead = [
        (0.0, 0.5, 76), (0.5, 0.5, 79), (1.0, 0.5, 81), (1.5, 0.5, 79),
        (2.0, 0.5, 76), (2.5, 0.5, 74), (3.0, 1.0, 72),
        (4.0, 0.5, 74), (4.5, 0.5, 76), (5.0, 0.5, 79), (5.5, 0.5, 81),
        (6.0, 0.5, 84), (6.5, 0.5, 81), (7.0, 1.0, 79),
        (8.0, 0.25, 86), (8.25, 0.25, 84), (8.5, 0.5, 81), (9.0, 0.5, 79), (9.5, 0.5, 76),
        (10.0, 0.5, 74), (10.5, 0.5, 72), (11.0, 1.0, 72),
    ]
    chinese_harm = [(b, 0.3, m - 12) for b, _, m in chinese_lead]
    chinese_bass = [(i * 0.5, 0.4, 48 if i % 4 == 0 else 55) for i in range(24)]
    render_nutcracker_track(
        "nutcracker_chinese", bpm=138.0, total_beats=12.0,
        lead_notes=chinese_lead, harm_notes=chinese_harm, bass_notes=chinese_bass,
        lead_kind="celesta",
        snare_beats=[i * 1.0 + 0.5 for i in range(12)],
        kick_beats=[float(i) for i in range(12)],
    )

    # 4. Miniature Overture - sparkling bright title & tier-select theme
    overture_lead = [
        (0.0, 0.5, 70), (0.5, 0.5, 74), (1.0, 0.5, 77), (1.5, 0.5, 82),
        (2.0, 0.5, 81), (2.5, 0.5, 79), (3.0, 1.0, 77),
        (4.0, 0.5, 75), (4.5, 0.5, 74), (5.0, 0.5, 72), (5.5, 0.5, 70),
        (6.0, 1.0, 69), (7.0, 1.0, 70),
        (8.0, 0.5, 77), (8.5, 0.5, 79), (9.0, 0.5, 82), (9.5, 0.5, 84),
        (10.0, 1.0, 86), (11.0, 1.0, 82),
    ]
    overture_harm = [(b, 0.4, m - 4) for b, _, m in overture_lead]
    overture_bass = [(float(i), 0.7, 46 if i % 2 == 0 else 53) for i in range(12)]
    render_nutcracker_track(
        "nutcracker_overture", bpm=132.0, total_beats=12.0,
        lead_notes=overture_lead, harm_notes=overture_harm, bass_notes=overture_bass,
        lead_kind="pizz",
        snare_beats=[1.5, 3.5, 5.5, 7.5, 9.5, 11.5],
        kick_beats=[0.0, 2.0, 4.0, 6.0, 8.0, 10.0],
    )

    # 5. Dance of the Sugar Plum Fairy - celesta stealth motif for Dark House
    sugar_lead = [
        (0.0, 0.5, 79), (0.5, 0.5, 76), (1.0, 0.5, 79), (1.5, 0.5, 78),
        (2.0, 0.5, 75), (2.5, 0.5, 76), (3.0, 1.0, 74),
        (4.0, 0.5, 72), (4.5, 0.5, 71), (5.0, 0.5, 69), (5.5, 0.5, 67),
        (6.0, 1.0, 66), (7.0, 1.0, 64),
        (8.0, 0.5, 79), (8.5, 0.5, 76), (9.0, 0.5, 83), (9.5, 0.5, 79),
        (10.0, 1.0, 78), (11.0, 1.0, 76),
    ]
    sugar_harm = [(b, 0.45, m - 12) for b, _, m in sugar_lead]
    sugar_bass = [(float(i * 2), 0.8, 40 if i % 2 == 0 else 47) for i in range(6)]
    render_nutcracker_track(
        "nutcracker_sugarplum", bpm=104.0, total_beats=12.0,
        lead_notes=sugar_lead, harm_notes=sugar_harm, bass_notes=sugar_bass,
        lead_kind="celesta",
        kick_beats=[0.0, 4.0, 8.0],
    )

    # 6. March Fanfare (House Complete & Motto Reveal stinger)
    fanfare_lead = [
        (0.0, 0.35, 67), (0.35, 0.35, 71), (0.7, 0.35, 74),
        (1.1, 0.9, 79), (2.1, 0.4, 78), (2.5, 0.4, 79),
        (3.0, 1.8, 83),
    ]
    fanfare_harm = [(b, d, m - 5) for b, d, m in fanfare_lead]
    fanfare_bass = [(0.0, 1.0, 43), (1.1, 1.0, 50), (3.0, 1.8, 43)]
    render_nutcracker_track(
        "nutcracker_fanfare", bpm=128.0, total_beats=5.0,
        lead_notes=fanfare_lead, harm_notes=fanfare_harm, bass_notes=fanfare_bass,
        lead_kind="brass",
        snare_beats=[0.0, 0.5, 1.0, 2.0, 3.0],
        kick_beats=[0.0, 1.1, 3.0],
    )


# ---------------------------------------------------------------------------
# 24 Upgraded 16-Bit SFX + 2 Seamless Loops
# ---------------------------------------------------------------------------

def generate_sfx_and_loops() -> None:
    print("Generating 24 upgraded 16-bit SFX (-0.7 dB) + 2 loops (-4.0 dB)...")

    def save_sfx(name: str, samples: np.ndarray) -> None:
        write_wav(os.path.join(SFX_DIR, f"{name}.wav"), samples, SFX_PEAK)

    # 1. brush_wet_swish
    noise_w = bandpass(chip_noise(0.11, step_div=2, seed=1), 900.0, 3800.0)
    sw_w = sine_sweep(340.0, 620.0, 0.11)
    s = noise_w * env_ad(len(noise_w), 0.015, 1.8) + sw_w * 0.45 * env_ad(len(sw_w), 0.008, 1.6)
    save_sfx("brush_wet_swish", s)

    # 2. brush_dry_scrape
    noise_d = bandpass(chip_noise(0.13, step_div=5, seed=2), 1400.0, 4800.0)
    sw_d = pulse_sweep(260.0, 190.0, 0.13, duty=0.18)
    s = noise_d * env_ad(len(noise_d), 0.005, 2.2) + sw_d * 0.35 * env_ad(len(sw_d), 0.004, 2.0)
    save_sfx("brush_dry_scrape", s)

    # 3. roller_wide_coat
    s = sine_sweep(280.0, 740.0, 0.14) * 0.7 + bandpass(chip_noise(0.14, step_div=2, seed=3), 700.0, 3000.0) * 0.5
    save_sfx("roller_wide_coat", s * env_ad(len(s), 0.01, 1.5))

    # 4. vat_dip_glug
    s = sine_sweep(190.0, 420.0, 0.12) * 0.65 + np.roll(sine_sweep(240.0, 560.0, 0.12), int(0.06 * SR)) * 0.65
    save_sfx("vat_dip_glug", s * env_ad(len(s), 0.008, 1.4))

    # 5. room_complete_chord
    dur = 0.36
    t = t_axis(dur)
    s = (
        voice_orch_celesta(523.25, dur) * 0.55
        + np.roll(voice_orch_celesta(659.25, dur), int(0.04 * SR)) * 0.55
        + np.roll(voice_orch_celesta(783.99, dur), int(0.08 * SR)) * 0.70
        + np.roll(voice_orch_celesta(1046.5, dur), int(0.12 * SR)) * 0.80
    )
    save_sfx("room_complete_chord", s)

    # 6. dark_wall_sonar
    dur = 0.24
    t = t_axis(dur)
    s = np.sin(2.0 * np.pi * 880.0 * t) * env_ad(len(t), 0.005, 2.4)
    save_sfx("dark_wall_sonar", s)

    # 7. ladder_clack
    s = (triangle_wave(310.0, 0.055) + bandpass(chip_noise(0.055, step_div=3, seed=7), 800.0, 2800.0))
    save_sfx("ladder_clack", s * env_ad(len(s), 0.002, 3.0))

    # 8. jump_hop
    s = pulse_sweep(220.0, 640.0, 0.14, duty=0.30) * 0.55 + sine_sweep(220.0, 640.0, 0.14) * 0.55
    save_sfx("jump_hop", s * env_ad(len(s), 0.005, 1.5))

    # 9. steam_hiss
    n_h = highpass(chip_noise(0.32, step_div=2, seed=9), 1800.0)
    s = n_h * env_ad(len(n_h), 0.02, 1.4)
    save_sfx("steam_hiss", s)

    # 10. steam_trip
    s = pulse_sweep(480.0, 140.0, 0.22, duty=0.25) + chip_noise(0.22, step_div=4, seed=10) * 0.45
    save_sfx("steam_trip", s * env_ad(len(s), 0.004, 1.8))

    # 11. elevator_bell
    dur = 0.28
    t = t_axis(dur)
    s = (np.sin(2.0 * np.pi * 1174.66 * t) + 0.45 * np.sin(2.0 * np.pi * 2349.32 * t)) * env_ad(len(t), 0.003, 2.2)
    save_sfx("elevator_bell", s)

    # 12. shaft_fall_whistle
    sw_f = sine_sweep(980.0, 210.0, 0.48)
    s = sw_f * env_ad(len(sw_f), 0.01, 0.9)
    save_sfx("shaft_fall_whistle", s)

    # 13. shaft_land_thud
    s = sine_sweep(130.0, 42.0, 0.20) * 0.85 + lowpass(chip_noise(0.20, step_div=5, seed=13), 750.0) * 0.65
    save_sfx("shaft_land_thud", s * env_ad(len(s), 0.003, 2.0))

    # 14. pint_buzz_bonk
    s = pulse_sweep(340.0, 160.0, 0.16, duty=0.20) * 0.7 + sine_sweep(260.0, 110.0, 0.16) * 0.5
    save_sfx("pint_buzz_bonk", s * env_ad(len(s), 0.003, 1.8))

    # 15. bucket_clang_steal
    t = t_axis(0.24)
    s = (
        np.sin(2.0 * np.pi * 415.0 * t)
        + 0.7 * np.sin(2.0 * np.pi * 622.0 * t)
        + 0.5 * np.sin(2.0 * np.pi * 987.0 * t)
    ) * env_ad(len(t), 0.002, 2.2)
    save_sfx("bucket_clang_steal", s)

    # 16. roller_pickup
    s = pulse_sweep(440.0, 990.0, 0.18, duty=0.35) + sine_sweep(554.0, 1108.0, 0.18) * 0.6
    save_sfx("roller_pickup", s * env_ad(len(s), 0.005, 1.3))

    # 17. betsy_giggle
    buf = np.zeros(int(round(0.28 * SR)), dtype=np.float64)
    for idx, freq in enumerate((660.0, 784.0, 880.0, 988.0)):
        pw = pulse_wave(freq, 0.06, duty=0.35)
        note = pw * env_ad(len(pw), 0.004, 1.8)
        mix_into(buf, idx * 0.06, note, 0.8)
    save_sfx("betsy_giggle", buf)

    # 18. handprint_slap
    s = lowpass(chip_noise(0.09, step_div=2, seed=18), 1800.0) * 0.8 + sine_sweep(220.0, 90.0, 0.09) * 0.6
    save_sfx("handprint_slap", s * env_ad(len(s), 0.002, 2.8))

    # 19. candy_cane_pickup
    buf = np.zeros(int(0.24 * SR), dtype=np.float64)
    for idx, freq in enumerate((587.3, 740.0, 880.0, 1174.6)):
        mix_into(buf, idx * 0.05, voice_orch_celesta(freq, 0.09), 0.8)
    save_sfx("candy_cane_pickup", buf)

    # 20. betsy_pacify_chime
    buf = np.zeros(int(0.42 * SR), dtype=np.float64)
    for idx, freq in enumerate((523.25, 659.25, 783.99, 1046.5, 1318.5)):
        mix_into(buf, idx * 0.065, voice_orch_celesta(freq, 0.16), 0.75)
    save_sfx("betsy_pacify_chime", buf)

    # 21. mixer_activate
    s = sine_sweep(160.0, 420.0, 0.18) * 0.7 + bandpass(chip_noise(0.18, step_div=3, seed=21), 500.0, 2000.0) * 0.5
    save_sfx("mixer_activate", s * env_ad(len(s), 0.004, 1.6))

    # 22. boss_trapped_bonus
    buf = np.zeros(int(0.46 * SR), dtype=np.float64)
    for idx, freq in enumerate((392.0, 493.88, 587.33, 783.99, 987.77)):
        mix_into(buf, idx * 0.07, voice_orch_brass(freq, 0.16), 0.75)
    save_sfx("boss_trapped_bonus", buf)

    # 23. timer_urgent_tick
    t = t_axis(0.065)
    s = np.sin(2.0 * np.pi * 1046.5 * t) * env_ad(len(t), 0.002, 3.2)
    save_sfx("timer_urgent_tick", s)

    # 24. ui_click
    t = t_axis(0.045)
    s = (np.sin(2.0 * np.pi * 740.0 * t) + 0.5 * triangle_wave(1480.0, 0.045)) * env_ad(len(t), 0.002, 3.2)
    save_sfx("ui_click", s)

    # Loop 1: elevator_hum_loop (integer cycle at 22050 Hz for zero-click wrap)
    dur_hum = 0.50
    t_h = t_axis(dur_hum)
    # 60 Hz & 120 Hz integer multiples over 0.50 s
    hum = (
        0.55 * np.sin(2.0 * np.pi * 60.0 * t_h)
        + 0.35 * np.sin(2.0 * np.pi * 120.0 * t_h)
        + 0.18 * np.sin(2.0 * np.pi * 180.0 * t_h)
        + 0.10 * np.sin(2.0 * np.pi * 240.0 * t_h)
    )
    write_wav(os.path.join(SFX_DIR, "elevator_hum_loop.wav"), hum, LOOP_PEAK)

    # Loop 2: mixer_spin_loop (rhythmic agitating chug over 0.40 s)
    dur_mix = 0.40
    t_m = t_axis(dur_mix)
    pulse_lfo = 0.55 + 0.45 * np.sin(2.0 * np.pi * 10.0 * t_m)
    chug = (
        0.6 * np.sin(2.0 * np.pi * 95.0 * t_m)
        + 0.4 * np.sin(2.0 * np.pi * 190.0 * t_m)
        + 0.25 * np.sin(2.0 * np.pi * 380.0 * t_m)
    ) * pulse_lfo
    write_wav(os.path.join(SFX_DIR, "mixer_spin_loop.wav"), chug, LOOP_PEAK)


def main() -> None:
    generate_music()
    generate_sfx_and_loops()
    print("Audio synthesis complete.")


if __name__ == "__main__":
    main()
