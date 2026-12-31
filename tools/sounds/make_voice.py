"""Makes the voice of the rocket launches, assets/sounds_voice_*.ogg. Needs numpy, scipy, soundfile, sherpa-onnx and ffmpeg.

    python make_voice.py kokoro-en-v0_19 ../../assets

The voice is no real person's: it is worked out by Kokoro 82M (https://huggingface.co/hexgrad/Kokoro-82M, Apache 2.0), and mixed from
two of its made-up voices. The first argument is the folder in kokoro-en-v0_19.tar.bz2, from
https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models. A new line needs its name here and in Announcer.java.
"""
import os, subprocess, sys, tempfile
import numpy as np
import sherpa_onnx, soundfile as sf
from scipy.signal import butter, resample_poly, sosfiltfilt

R = 24000
MIX = {6: .6, 9: .4}  # Numbers of voices in Kokoro's file, and how much of each.
SPEED = 0.95

NUMBERS = 'ten nine eight seven six five four three two one'.split()
LINES = {
    'min3': 'T minus three minutes.',
    'min2': 'T minus two minutes.',
    'min1': 'T minus one minute.',
    'sec30': 'T minus thirty seconds.',
    'hold': 'Hold, hold, hold. The countdown has stopped.',
    'resume': 'The hold is over. The countdown goes on.',
    'moved': 'There is a new time for the liftoff.',
    'late': 'The launch has been put off.',
    'standby': 'Standing by for word of the liftoff.',
    'noword': 'There is still no word of the liftoff.',
    'liftoff': 'Liftoff! We have a liftoff.',
    'sides': 'Coming up now: the side boosters drop off.',
    'stage': 'Coming up now: stage separation.',
    'boostback': 'Coming up now: the boostback burn.',
    'entry': 'Coming up now: the entry burn.',
    'landing': 'Landing burn. Stand by for touchdown.',
    'touchdown': 'Touchdown is expected now.',
    'landed': 'Touchdown! The landing worked.',
    'lost': 'The landing did not work out.',
    'orbit': 'The rocket should be in orbit by now.',
    'success': 'It is confirmed. The rocket is in orbit.',
    'failure': 'There was a problem. The rocket did not make it to orbit.',
}

def voices(folder, mix):
    v = np.fromfile(os.path.join(folder, 'voices.bin'), np.float32).reshape(-1, 511 * 256)
    f = tempfile.NamedTemporaryFile(suffix='.bin', delete=False)
    f.write(sum(v[i] * w for i, w in mix.items()).astype(np.float32).tobytes() * len(v))
    f.close()
    return f.name

def speaker(folder, mix):
    k = sherpa_onnx.OfflineTtsKokoroModelConfig(model=folder + '/model.onnx', voices=voices(folder, mix), tokens=folder + '/tokens.txt', data_dir=folder + '/espeak-ng-data')
    return sherpa_onnx.OfflineTts(sherpa_onnx.OfflineTtsConfig(model=sherpa_onnx.OfflineTtsModelConfig(kokoro=k, num_threads=4)))

def say(tts, words, speed=SPEED):
    a = tts.generate(words, sid=0, speed=speed)
    x = np.asarray(a.samples)
    loud = np.flatnonzero(np.abs(x) > .02 * np.abs(x).max())
    x = x[max(0, loud[0] - R // 100):loud[-1] + R // 8].copy()
    n = R // 100
    x[:n] *= np.linspace(0, 1, n); x[-n:] *= np.linspace(1, 0, n)
    return x

def clear(x, db=-1):
    """For a small speaker: without the depths, evened out."""
    x = sosfiltfilt(butter(2, 160, 'high', fs=R, output='sos'), x)
    x = np.tanh(2 * x / np.abs(x).max())
    return x / np.abs(x).max() * 10 ** (db / 20)

def count(tts):
    """Ten to one, each beginning on its second."""
    x = np.zeros(10 * R)
    for i, w in enumerate(NUMBERS):
        s = say(tts, w.capitalize() + '.')
        if len(s) > R: raise SystemExit(w + ' takes too long')
        x[i * R:i * R + len(s)] += s / np.abs(s).max()
    return x

def write(x, file):
    with tempfile.TemporaryDirectory() as d:
        sf.write(d + '/a.wav', x, R)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', d + '/a.wav', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '2', file], check=True)

if __name__ == '__main__':
    folder, out = sys.argv[1:3]
    mix = eval(sys.argv[3]) if len(sys.argv) > 3 else MIX
    os.makedirs(out, exist_ok=True)
    tts, all = speaker(folder, mix), 0
    for name, x in [('count', count(tts))] + [(n, say(tts, w)) for n, w in LINES.items()]:
        f = os.path.join(out, 'sounds_voice_' + name + '.ogg')
        write(clear(x), f)
        all += os.path.getsize(f)
        print(name, round(len(x) / R, 2), 's', os.path.getsize(f))
    print(all, 'bytes')
