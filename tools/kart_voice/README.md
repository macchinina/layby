# Kart race commentary

`app/src/main/assets/games/kart/voice/<lang>/<id>.ogg` are the short spoken lines in the kart game (start, final
lap, best lap, lead, win, podium, finish, hit) in the app's 9 languages. The lines in `lines.json` were written for
Layby and spoken by a built-in voice of Chatterbox Multilingual (Resemble AI, MIT licence); no one's voice is
cloned or imitated. Chatterbox adds an inaudible watermark marking the audio as AI-made.

To make them again: `python3 generate_voice.py [lang...]`, then `python3 qa_voice.py`, which transcribes each clip
and generates it again when it doesn't match the text.
