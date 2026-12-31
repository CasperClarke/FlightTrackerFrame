"""Makes assets/sounds_*.ogg. Needs numpy, scipy, soundfile and ffmpeg.

    python make_sounds.py engines.wav ../../assets

The chime and the ship's horn are worked out here from nothing, so they belong to nobody else. The engines are NASA's own
recording, which NASA leaves free to use (https://www.nasa.gov/nasa-brand-center/images-and-media/): the first 7 minutes of
"Artemis I Isolated Launch Views" (KSC-20221116-MH-AJN01-0001-..._Views-3314595) at https://images.nasa.gov, cut out with
ffmpeg -i VIDEO -t 420 -vn -ac 1 -ar 44100 engines.wav. The voice comes from make_voice.py.
"""
import os, subprocess, sys
import numpy as np
import soundfile as sf
from scipy.signal import butter, fftconvolve, sosfiltfilt

R = 44100
rnd = np.random.default_rng(11)

def band(x, low, high):
    if low: x = sosfiltfilt(butter(2, low, 'high', fs=R, output='sos'), x)
    return sosfiltfilt(butter(2, high, 'low', fs=R, output='sos'), x) if high else x

def level(x, db):
    """Evens out loud and soft a little, and brings the loudest part to this many decibels: such speakers are small."""
    x = np.tanh(1.6 * x / np.abs(x).max())
    return x / np.abs(x).max() * 10 ** (db / 20)

def ramp(t, points): return np.interp(t, *zip(*points))

def room(x, seconds, wet):
    n = int(seconds * R)
    tail = band(rnd.standard_normal(n), 150, 3000) * np.exp(-6 * np.arange(n) / n)
    y = np.concatenate([x, np.zeros(n)])
    w = np.append(fftconvolve(x, tail), 0)
    return y + wet * w / np.abs(w).max() * np.abs(x).max()

def tone(pitch):
    t = np.arange(int(2.6 * R)) / R
    x = sum(a * np.sin(2 * np.pi * pitch * k * t) * np.exp(-t / d) for k, a, d in ((1, 1, .75), (2, .42, .5), (3, .16, .3), (4.02, .07, .16)))
    return x * ramp(t, ((0, 0), (.004, 1), (2.2, 1), (2.6, 0)))

def chime():
    """Bing, bong: the high and the low tone heard on board."""
    high, low, n = tone(659.3), tone(523.3), int(.7 * R)
    x = np.zeros(n + len(low))
    x[:len(high)] += high
    x[n:] += low
    return x

def blast(seconds):
    """Three horns together, as on a big ship. The low tones are beyond a small speaker, so much of it lies in the ones above."""
    t = np.arange(int((seconds + .5) * R)) / R
    x = np.zeros(len(t))
    for f, a, late in ((77.8, 1, 0), (98.0, .85, .05), (116.5, .75, .09)):
        s = np.maximum(0, t - late)
        pitch = f * (1 - .035 * np.exp(-s / .16) - .03 * np.maximum(0, s - seconds) / .5) * (1 + .0012 * np.sin(2 * np.pi * 4.1 * t + f))
        turn = 2 * np.pi * np.cumsum(pitch) / R
        for k in range(1, 26): x += a * np.sin(k * turn + k * k * .7) * k ** -.75 / (1 + (k * f / 1100) ** 2)
    x += .05 * band(rnd.standard_normal(len(t)), 300, 2500) * np.abs(x).max()
    return x * ramp(t, ((0, 0), (.12, .75), (.4, 1), (seconds, .95), (seconds + .5, 0)))

def horn():
    x = band(room(blast(4.2), 2.2, .35), 60, 4500)
    n = R // 2
    x[-n:] *= np.linspace(1, 0, n)
    return x

def engine(engines):
    """From the ignition, 3 seconds before the liftoff, until the rocket is far away."""
    n = int(42 * R)
    t = np.arange(n) / R - 3
    # Only the moments of the recording in which nobody speaks, laid over each other so that it goes on.
    calm = [(83.2, 90.8), (127.2, 134.6), (179.2, 186.6), (255.2, 262.2)]
    roar, long = np.zeros(n + 2 * R), int(1.6 * R)
    window = np.sin(np.pi * np.arange(long) / long)
    for at in range(0, n, long // 4):
        a, b = calm[rnd.integers(len(calm))]
        s = int(rnd.uniform(a, b - 1.6) * R)
        g = engines[s:s + long]
        roar[at:at + long] += window * g / np.sqrt((g ** 2).mean())
    roar = band(roar[:n], 70, 9000)
    roar += 1.5 * band(roar, 250, 2500)  # What a small speaker can give.
    roar /= np.abs(roar).max()
    far = band(roar, None, 900)
    away = ramp(t, ((8, 0), (28, 1)))
    return (roar * (1 - away) + 1.3 * far * away) * ramp(t, ((-3, 0), (-2, .3), (0, .7), (3, 1), (14, .9), (39, 0)))

def read(f):
    x, r = sf.read(f)
    if r != R: raise SystemExit(f + ' has to have %d samples a second' % R)
    return x if x.ndim == 1 else x.mean(1)

engines, out = sys.argv[1:]
os.makedirs(out, exist_ok=True)
for name, x in (('chime', level(chime(), -3)), ('horn', level(horn(), -1)), ('engine', level(engine(read(engines)), -1))):
    sf.write(os.path.join(out, 'sounds_' + name + '.wav'), x, R)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', os.path.join(out, 'sounds_' + name + '.wav'), '-map_metadata', '-1', '-fflags', '+bitexact', '-c:a', 'libvorbis', '-q:a', '3', os.path.join(out, 'sounds_' + name + '.ogg')], check=True)
    os.remove(os.path.join(out, 'sounds_' + name + '.wav'))
    print(name, round(len(x) / R, 1), 's', os.path.getsize(os.path.join(out, 'sounds_' + name + '.ogg')), 'bytes')
