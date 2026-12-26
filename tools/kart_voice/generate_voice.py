"""Race commentary for Layby Grand Prix: lines.json spoken by Chatterbox (Resemble AI, MIT), one built-in voice,
no cloning of anyone's voice. Writes app/src/main/assets/games/kart/voice/<lang>/<id>.ogg (mono 24 kHz Vorbis).
Run from this folder: python3 generate_voice.py  (needs chatterbox-tts, torch, ffmpeg)."""
import json, os, subprocess, sys, tempfile
import torchaudio as ta
from chatterbox.mtl_tts import ChatterboxMultilingualTTS

OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'app', 'src', 'main', 'assets', 'games', 'kart', 'voice')
LINES = json.load(open(os.path.join(os.path.dirname(__file__), 'lines.json'), encoding='utf-8'))
langs = sys.argv[1:] or list(LINES)
m = ChatterboxMultilingualTTS.from_pretrained(device='cpu')
for lang in langs:
    os.makedirs(os.path.join(OUT, lang), exist_ok=True)
    for lid, text in LINES[lang].items():
        dst = os.path.join(OUT, lang, lid + '.ogg')
        if os.path.exists(dst): continue
        wav = m.generate(text, language_id=lang, exaggeration=0.7, cfg_weight=0.4)
        with tempfile.NamedTemporaryFile(suffix='.wav') as t:
            ta.save(t.name, wav, m.sr)
            subprocess.check_call(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-y', '-i', t.name, '-af',
                'silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,loudnorm=I=-16:TP=-1.5',
                '-c:a', 'libvorbis', '-q:a', '4', '-ac', '1', '-ar', '24000', dst])
        print(lang, lid, flush=True)
