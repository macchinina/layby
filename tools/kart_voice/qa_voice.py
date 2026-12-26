"""Check every commentary clip by transcribing it (faster-whisper) and comparing with lines.json.
Clips that don't match are generated again (up to 4 tries) and the closest take is kept.
Run from this folder after generate_voice.py: python3 qa_voice.py [lang ...]"""
import difflib, json, os, re, subprocess, sys, tempfile, unicodedata
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'app', 'src', 'main', 'assets', 'games', 'kart', 'voice')
LINES = json.load(open(os.path.join(HERE, 'lines.json'), encoding='utf-8'))
langs = sys.argv[1:] or list(LINES)
GOOD = 0.8

from faster_whisper import WhisperModel
asr = WhisperModel('small', device='cpu', compute_type='int8', cpu_threads=2)
tts = None


def norm(s):
    s = unicodedata.normalize('NFKC', s).lower()
    return re.sub(r'[\W_]+', '', s)


def load(p):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', p, '-f', 'f32le', '-ac', '1', '-ar', '16000', '-'],
                         capture_output=True).stdout
    return np.frombuffer(raw, np.float32)


def score(path, lang, text):
    audio = load(path)
    if len(audio) > 16000 * 4.5:  # a short line that runs on has extra babble after it
        return 0.0, '(too long)'
    segs, _ = asr.transcribe(audio, language=lang, beam_size=5)
    heard = ' '.join(x.text.strip() for x in segs)
    return difflib.SequenceMatcher(None, norm(text), norm(heard)).ratio(), heard


def make(lang, text, dst):
    global tts
    if tts is None:
        import torchaudio  # noqa
        from chatterbox.mtl_tts import ChatterboxMultilingualTTS
        tts = ChatterboxMultilingualTTS.from_pretrained(device='cpu')
    import torchaudio as ta
    wav = tts.generate(text, language_id=lang, exaggeration=0.6, cfg_weight=0.5)
    with tempfile.NamedTemporaryFile(suffix='.wav') as t:
        ta.save(t.name, wav, tts.sr)
        subprocess.check_call(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-y', '-i', t.name, '-af',
            'silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,loudnorm=I=-16:TP=-1.5',
            '-c:a', 'libvorbis', '-q:a', '4', '-ac', '1', '-ar', '24000', dst])


report = []
for lang in langs:
    for lid, text in LINES[lang].items():
        dst = os.path.join(OUT, lang, lid + '.ogg')
        best, heard = score(dst, lang, text)
        tries = 0
        while best < GOOD and tries < 4:
            tries += 1
            tmp = dst + '.try.ogg'
            make(lang, text, tmp)
            s, h = score(tmp, lang, text)
            if s > best:
                os.replace(tmp, dst); best, heard = s, h
            elif os.path.exists(tmp):
                os.remove(tmp)
        report.append((lang, lid, round(best, 2), tries, text, heard))
        print(lang, lid, round(best, 2), tries, '|', text, '|', heard, flush=True)

bad = [r for r in report if r[2] < GOOD]
print('DONE', len(report), 'clips,', len(bad), 'below', GOOD)
for r in bad:
    print('LOW', *r)
