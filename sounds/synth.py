"""
A small procedural sound toolkit for the JJK mod's sound effects. Everything is synthesized from scratch
(noise, oscillators, filters, modal partials, convolution reverb): no recorded or third-party audio.

Conventions: mono float64 arrays at SR, roughly in [-1, 1]. Times in seconds.
"""
import os, subprocess, tempfile
import numpy as np
from scipy import signal
from scipy.io import wavfile

SR = 44100
rng = np.random.default_rng(1)


def seed(s):
    global rng
    rng = np.random.default_rng(s)


def n(dur):
    return max(1, int(round(dur * SR)))


def tt(dur):
    return np.arange(n(dur)) / SR


# ---------------------------------------------------------------- sources

def noise(dur, color="white"):
    x = rng.standard_normal(n(dur))
    if color == "pink":
        f = np.fft.rfft(x)
        k = np.arange(len(f)); k[0] = 1
        x = np.fft.irfft(f / np.sqrt(k), len(x))
    elif color == "brown":
        x = np.cumsum(x); x = x - np.convolve(x, np.ones(2048) / 2048, mode="same")
    return x / (np.max(np.abs(x)) + 1e-9)


def curve(dur, *points, kind="lin"):
    """Piecewise curve through (time, value) points, sampled over dur. kind='exp' interpolates in log space."""
    ts = np.array([p[0] for p in points], float)
    vs = np.array([p[1] for p in points], float)
    t = tt(dur)
    if kind == "exp":
        return np.exp(np.interp(t, ts, np.log(np.maximum(vs, 1e-6))))
    return np.interp(t, ts, vs)


def osc(freq, dur, shape="sine", phase=0.0):
    """Oscillator; freq may be a number or an array (per-sample Hz)."""
    f = np.broadcast_to(np.asarray(freq, float), (n(dur),))
    ph = 2 * np.pi * np.cumsum(f) / SR + phase
    if shape == "sine":
        return np.sin(ph)
    if shape == "saw":
        return 2 * ((ph / (2 * np.pi)) % 1.0) - 1
    if shape == "square":
        return np.sign(np.sin(ph))
    if shape == "tri":
        return 2 * np.abs(2 * ((ph / (2 * np.pi)) % 1.0) - 1) - 1
    raise ValueError(shape)


def env(dur, attack=0.005, decay=0.3, hold=0.0, curve_pow=1.0):
    """Attack, optional hold, then exponential decay (decay = time constant in seconds)."""
    t = tt(dur)
    a = np.clip(t / max(attack, 1e-5), 0, 1) ** curve_pow
    d = np.where(t < attack + hold, 1.0, np.exp(-(t - attack - hold) / max(decay, 1e-5)))
    return a * d


def fade(x, fin=0.003, fout=0.02):
    x = x.copy()
    a, b = n(fin), n(fout)
    x[:a] *= np.linspace(0, 1, a)
    x[-b:] *= np.linspace(1, 0, b)
    return x


# ---------------------------------------------------------------- filters

def _sos(kind, f, order=2):
    nyq = SR / 2
    if kind == "bp":
        lo, hi = f
        lo = max(20, min(lo, nyq * 0.95)); hi = max(lo * 1.05, min(hi, nyq * 0.98))
        return signal.butter(order, [lo / nyq, hi / nyq], "bandpass", output="sos")
    f = max(20, min(f, nyq * 0.98))
    return signal.butter(order, f / nyq, "lowpass" if kind == "lp" else "highpass", output="sos")


def lp(x, f, order=2):
    return signal.sosfilt(_sos("lp", f, order), x)


def hp(x, f, order=2):
    return signal.sosfilt(_sos("hp", f, order), x)


def bp(x, lo, hi, order=2):
    return signal.sosfilt(_sos("bp", (lo, hi), order), x)


def sweep(x, fc, q=2.0, kind="bp", block=128):
    """Time-varying filter: fc is an array (Hz per sample) or (start, end) pair. Block-wise with carried state."""
    if isinstance(fc, tuple):
        fc = np.geomspace(fc[0], fc[1], len(x))
    out = np.zeros_like(x)
    zi = None
    for i in range(0, len(x), block):
        c = float(np.mean(fc[i:i + block]))
        if kind == "bp":
            bw = c / q
            sos = _sos("bp", (c - bw / 2, c + bw / 2))
        else:
            sos = _sos(kind, c)
        if zi is None:
            zi = np.zeros((sos.shape[0], 2))
        out[i:i + block], zi = signal.sosfilt(sos, x[i:i + block], zi=zi)
    return out


VOWELS = {"a": (800, 1150, 2900), "e": (400, 1600, 2700), "i": (300, 2300, 3000),
          "o": (450, 800, 2830), "u": (325, 700, 2530), "ah": (650, 1080, 2650)}


def formant(x, vowels, times=None, q=8.0):
    """Shape a buzzy source into a voice by morphing through vowels."""
    m = len(x)
    if times is None:
        times = np.linspace(0, m / SR, len(vowels))
    out = np.zeros(m)
    for k, gain in zip(range(3), (1.0, 0.6, 0.3)):
        fc = np.interp(np.arange(m) / SR, times, [VOWELS[v][k] for v in vowels])
        out += gain * sweep(x, fc, q=q)
    return out


# ---------------------------------------------------------------- building blocks

def thump(dur=0.5, f0=140, f1=40, drop=0.06, decay=0.18, click=0.4):
    """Kick-drum style body impact: a sine falling in pitch plus a click."""
    t = tt(dur)
    f = f1 + (f0 - f1) * np.exp(-t / drop)
    body = osc(f, dur) * env(dur, 0.002, decay)
    c = hp(noise(dur), 1500) * env(dur, 0.0005, 0.008) * click
    return body + c


def boom(dur=2.0, cutoff=600, decay=0.6, sub=50, sub_amt=0.8, drive=2.0):
    """Explosion: low-passed noise burst, falling sub, soft distortion."""
    x = lp(noise(dur, "pink"), cutoff, 4) * env(dur, 0.004, decay)
    x += sub_amt * thump(dur, sub * 2.2, sub * 0.7, 0.12, decay * 0.7, 0)
    return np.tanh(x * drive) / np.tanh(drive)


def whoosh(dur=0.5, f0=400, f1=3000, q=1.5, peak=0.5, color="white", width=0.25):
    """Air movement: band-passed noise sweeping in frequency, amplitude swelling to a peak."""
    t = tt(dur)
    a = np.exp(-((t - peak * dur) / (width * dur)) ** 2)
    return sweep(noise(dur, color), (f0, f1), q=q) * a * 3


def partials(dur, freqs, decays, amps=None, detune=0.0):
    """Modal synthesis: a struck object as a sum of decaying sine partials."""
    amps = amps if amps is not None else [1.0] * len(freqs)
    out = np.zeros(n(dur))
    for f, d, a in zip(freqs, decays, amps):
        if f >= SR / 2 * 0.95:
            continue
        s = osc(f, dur, phase=rng.uniform(0, 6.28))
        if detune:   # a slightly detuned twin makes the partial beat, like real metal
            s = s + 0.5 * osc(f * (1 + detune * rng.uniform(-1, 1)), dur, phase=rng.uniform(0, 6.28))
        out += a * s * env(dur, 0.0008, d)
    return out


def metal(dur=1.0, f=900, ring=0.6, bright=1.0):
    """Struck metal: inharmonic partials (beam/plate-like ratios) with beating."""
    ratios = [1.0, 2.76, 5.40, 8.93, 1.51, 3.98]
    decs = [ring, ring * 0.6, ring * 0.35, ring * 0.2, ring * 0.8, ring * 0.45]
    amps = [1.0, 0.6 * bright, 0.4 * bright, 0.25 * bright, 0.5, 0.3 * bright]
    x = partials(dur, [f * r for r in ratios], decs, amps, detune=0.003)
    hit = hp(noise(dur), 3000) * env(dur, 0.0003, 0.004) * 0.6
    return x + hit


def bell(dur=1.5, f=660, ring=1.0):
    """Bell-like: hum, prime, tierce, quint, nominal partials."""
    ratios = [0.5, 1.0, 1.183, 1.506, 2.0, 2.514, 3.011]
    decs = [ring * 1.5, ring, ring * 0.8, ring * 0.6, ring * 0.5, ring * 0.35, ring * 0.25]
    amps = [0.5, 1.0, 0.6, 0.4, 0.5, 0.25, 0.15]
    return partials(dur, [f * r for r in ratios], decs, amps, detune=0.002)


def crackle(dur, rate=60, lo=1500, hi=9000, decay=0.003):
    """Random tiny clicks (fire, electricity, gravel)."""
    x = np.zeros(n(dur))
    k = rng.poisson(rate * dur)
    for p in rng.integers(0, len(x), k):
        L = min(len(x) - p, n(decay * 6))
        x[p:p + L] += rng.uniform(0.3, 1) * rng.choice([-1, 1]) * np.exp(-np.arange(L) / (decay * SR))
    return bp(x, lo, hi)


def grains(dur, rate, fn, spread=None):
    """Scatter copies of fn() (a short sound) at random times."""
    out = np.zeros(n(dur))
    k = max(1, rng.poisson(rate * dur))
    for _ in range(k):
        g = fn()
        p = int(rng.uniform(0, len(out)) if spread is None else spread())
        p = min(max(p, 0), len(out) - 1)
        L = min(len(g), len(out) - p)
        out[p:p + L] += g[:L]
    return out


def gate(x, rate, duty=0.5, smooth=0.002):
    """Chop into random bursts (electric crackle, stutter)."""
    m = len(x)
    g = np.zeros(m)
    i = 0
    while i < m:
        L = int(rng.exponential(SR / rate))
        if rng.random() < duty:
            g[i:i + L] = 1
        i += max(L, 1)
    g = lp(g, 1 / smooth)
    return x * g


def drive(x, amt=2.0):
    return np.tanh(x * amt) / np.tanh(amt)


def reverb(x, size=1.2, decay=0.4, mix=0.25, damp=4000, pre=0.012):
    """Convolution reverb with a synthetic decaying-noise impulse response."""
    x = fade(x, 0.0005, 0.01)
    L = n(size)
    ir = noise(size) * np.exp(-tt(size) / decay)
    ir = lp(ir, damp)
    ir[:n(pre)] = 0
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    wet = signal.fftconvolve(x, ir)
    dry = np.concatenate([x, np.zeros(len(wet) - len(x))])
    wet *= np.max(np.abs(x)) / (np.max(np.abs(wet)) + 1e-9)
    return (1 - mix) * dry + mix * wet


def echo(x, delay=0.12, fb=0.35, taps=4):
    out = np.concatenate([x, np.zeros(n(delay * taps))])
    for k in range(1, taps + 1):
        d = n(delay * k)
        out[d:d + len(x)] += x * fb ** k
    return out


def reverse(x):
    return x[::-1].copy()


def pitch(x, factor):
    """Resample to shift pitch (and length) by factor."""
    m = int(len(x) / factor)
    return np.interp(np.linspace(0, len(x) - 1, m), np.arange(len(x)), x)


def add(*xs):
    """Sum signals of different lengths (shorter ones are zero-padded)."""
    out = np.zeros(max(len(x) for x in xs))
    for x in xs:
        out[:len(x)] += x
    return out


def mix(*parts, dur=None):
    """mix((signal, start_seconds, gain), ...) into one track."""
    end = max(n(s) + len(x) for x, s, *_ in parts)
    if dur:
        end = max(end, n(dur))
    out = np.zeros(end)
    for x, s, *g in parts:
        a = n(s) if s > 0 else 0
        if len(x) > n(0.02):
            x = fade(x, 0.0005, 0.008)   # every layer ends cleanly: no clicks where one stops
        out[a:a + len(x)] += x * (g[0] if g else 1.0)
    return out


def trim(x, thresh=1e-3, tail=0.05):
    """Drop trailing silence."""
    idx = np.where(np.abs(x) > thresh * np.max(np.abs(x)))[0]
    end = min(len(x), (idx[-1] if len(idx) else len(x)) + n(tail))
    return x[:end]


def finish(x, peak_db=-1.0):
    x = x - np.mean(x)
    x = hp(x, 25)
    x = trim(x)
    x = fade(x, 0.001, 0.03)
    return x * (10 ** (peak_db / 20)) / (np.max(np.abs(x)) + 1e-9)


def write_ogg(path, x, q=5):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        tmp = f.name
    wavfile.write(tmp, SR, (np.clip(x, -1, 1) * 32767).astype(np.int16))
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-ac", "1", "-c:a", "libvorbis", "-q:a", str(q), path], check=True)
    os.unlink(tmp)
