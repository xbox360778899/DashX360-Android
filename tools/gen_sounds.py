#!/usr/bin/env python3
"""Generate original, synthesized CC0-style launcher tones. No external assets."""
import math
import os
import random
import struct
import wave

RATE = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")
random.seed(360)


def envelope(i, total, attack=0.08, release=0.25):
    t = i / max(1, total - 1)
    return min(1.0, t / attack) * min(1.0, (1.0 - t) / release)


def tone(path, duration, notes, noise=0.0):
    total = int(RATE * duration)
    frames = bytearray()
    for i in range(total):
        t = i / RATE
        value = 0.0
        for start, length, frequency, amplitude in notes:
            if start <= t < start + length:
                local = t - start
                value += math.sin(2.0 * math.pi * frequency * local) * amplitude
                value += math.sin(2.0 * math.pi * frequency * 2.01 * local) * amplitude * 0.08
        value += (random.random() * 2.0 - 1.0) * noise
        value *= envelope(i, total)
        sample = max(-32767, min(32767, int(value * 32767)))
        frames.extend(struct.pack("<hh", sample, sample))
    with wave.open(path, "wb") as wav:
        wav.setnchannels(2)
        wav.setsampwidth(2)
        wav.setframerate(RATE)
        wav.writeframes(frames)


os.makedirs(OUT, exist_ok=True)
tone(os.path.join(OUT, "sfx_focus.wav"), 0.05, [(0.0, 0.05, 980, 0.20)], 0.005)
tone(os.path.join(OUT, "sfx_open.wav"), 0.12, [(0.0, 0.06, 520, 0.24), (0.025, 0.095, 1180, 0.16)], 0.008)
tone(os.path.join(OUT, "sfx_back.wav"), 0.10, [(0.0, 0.10, 330, 0.22), (0.018, 0.07, 220, 0.10)], 0.004)
tone(os.path.join(OUT, "sfx_boot.wav"), 0.40, [(0.0, 0.20, 523.25, 0.18), (0.18, 0.22, 783.99, 0.18)], 0.003)
