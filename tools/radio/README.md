# F1 team radio recordings

`app/src/main/assets/radio/*.ogg` are the 40 team-radio messages the F1 cockpits play. Each line was written for
Layby and spoken by a built-in voice of Chatterbox (Resemble AI, MIT licence), then given a radio sound (narrow
band, light compression, a little hiss and a short squelch) by `generate_radio_chatterbox.py` from `phrases.json`.
Chatterbox adds an inaudible watermark marking the audio as AI-made. They're stored as mono 24 kHz Ogg
Vorbis (`ffmpeg -i x.wav -c:a libvorbis -q:a 4 -ac 1 -ar 24000 x.ogg`).

No real team, broadcast or game recordings are used, and no real person's voice is imitated.
The older Flite version can still be made with `generate_radio.py` (Flite's licence is in
`app/src/main/assets/radio/FLITE_LICENSE.txt`).

To make them again: `python3 generate_radio_chatterbox.py` (needs chatterbox-tts, torch, numpy, scipy and ffmpeg). The file name is the message id used in `TeamRadio.kt`.
