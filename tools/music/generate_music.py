"""Game music for Layby: tracks.json made with ACE-Step 1.5 (MIT; its output may be used commercially), instrumental
only, prompts that describe a mood and genre, never an artist or a real song. Each track keeps its seed, so it can
be made again. Writes app/src/main/assets/games/music/<id>.ogg (mono 32 kHz Vorbis), trimmed into a loop.
Run inside an ACE-Step checkout's venv: python generate_music.py /path/to/ACE-Step-1.5 [id ...]"""
import json, os, subprocess, sys, glob, tempfile
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'app', 'src', 'main', 'assets', 'games', 'music')
ACE = sys.argv[1]; only = set(sys.argv[2:])
os.environ.setdefault('ACESTEP_INIT_LLM', 'false')
sys.path.insert(0, ACE)
from acestep.handler import AceStepHandler
from acestep.inference import GenerationParams, GenerationConfig, generate_music
dit = AceStepHandler()
dit.initialize_service(project_root=ACE, config_path='acestep-v15-turbo', device='cpu')
os.makedirs(OUT, exist_ok=True)
for t in json.load(open(os.path.join(HERE, 'tracks.json'))):
    if only and t['id'] not in only: continue
    dst = os.path.join(OUT, t['id'] + '.ogg')
    with tempfile.TemporaryDirectory() as d:
        p = GenerationParams(caption=t['caption'], lyrics='[Instrumental]', instrumental=True, bpm=t['bpm'], keyscale=t['key'],
                             duration=48, seed=t["seed"], thinking=False)
        r = generate_music(dit, None, p, GenerationConfig(batch_size=1, audio_format='wav', use_random_seed=False, seeds=[t['seed']]), save_dir=d)
        if not r.success: print('FAILED', t['id'], r.error, flush=True); continue
        src = r.audios[0]['path']
        # 2 s fades so the loop seam is soft; normalise to the same loudness as the sound effects
        subprocess.check_call(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-y', '-i', src, '-t', '46',
            '-af', 'afade=t=in:d=1.5,afade=t=out:st=44:d=2,loudnorm=I=-20:TP=-2', '-c:a', 'libvorbis', '-q:a', '3',
            '-ac', '1', '-ar', '32000', dst])
    print(t['id'], flush=True)
