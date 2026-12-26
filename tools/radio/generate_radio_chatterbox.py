#!/usr/bin/env python3
"""5.2: the 40 team-radio lines spoken by Chatterbox (Resemble AI, MIT licence) with its built-in voice, then given
the same radio sound as generate_radio.py (narrow band, light compression, hiss, a short squelch). No real person's
voice is cloned. Writes app/src/main/assets/radio/<id>.ogg directly.
Needs chatterbox-tts, torch, numpy, scipy, ffmpeg. Run: python3 generate_radio_chatterbox.py [id ...]"""
import json, pathlib, subprocess, sys, tempfile, wave
import numpy as np
from scipy.signal import butter, sosfilt, resample_poly
from chatterbox.tts import ChatterboxTTS

ROOT = pathlib.Path(__file__).resolve().parent
OUT = ROOT.parent.parent / 'app' / 'src' / 'main' / 'assets' / 'radio'
RATE = 24000
phrases = json.loads((ROOT / 'phrases.json').read_text())
only = set(sys.argv[1:])
rng = np.random.default_rng(42)

def band(x, lo=300, hi=3400): return sosfilt(butter(3, [lo, hi], fs=RATE, btype='bandpass', output='sos'), x)
def fade(x, sec=.012):
    n = min(len(x) // 2, int(RATE * sec))
    if n: x[:n] *= np.linspace(0, 1, n); x[-n:] *= np.linspace(1, 0, n)
    return x

m = ChatterboxTTS.from_pretrained(device='cpu')
for row in phrases:
    if only and row['id'] not in only: continue
    wav = m.generate(row['text'], exaggeration=0.55, cfg_weight=0.45).squeeze(0).numpy().astype(float)
    speech = resample_poly(wav, RATE, m.sr) if m.sr != RATE else wav
    pts = np.where(np.abs(speech) > .01)[0]
    if len(pts): speech = speech[max(0, pts[0] - int(.04 * RATE)):min(len(speech), pts[-1] + int(.08 * RATE))]
    speech = band(speech)
    speech = np.tanh(speech / max(np.max(np.abs(speech)), 1e-8) * 2.6)
    speech = speech / max(np.max(np.abs(speech)), 1e-8) * .72
    lead, tail = int(.15 * RATE), int(.20 * RATE)
    full = np.zeros(lead + len(speech) + tail); full[lead:lead + len(speech)] = speech
    noise = band(rng.standard_normal(len(full))); noise /= max(np.max(np.abs(noise)), 1e-8)
    env = np.full(len(full), .022); env[:lead] = .11; env[-tail:] = .08
    full += fade(noise * env, .018)
    n = int(.045 * RATE); t = np.arange(n) / RATE
    full[int(.04 * RATE):int(.04 * RATE) + n] += fade(.12 * np.sin(2 * np.pi * 950 * t), .008)
    full = np.clip(fade(full, .016), -.92, .92)
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        with wave.open(f.name, 'wb') as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE); w.writeframes((full * 32767).astype('<i2').tobytes())
        subprocess.check_call(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-y', '-i', f.name,
                               '-c:a', 'libvorbis', '-q:a', '4', '-ac', '1', '-ar', str(RATE), str(OUT / (row['id'] + '.ogg'))])
    print(row['id'], flush=True)
