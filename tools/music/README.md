# Game music

`app/src/main/assets/games/music/*.ogg` are the background tracks for the games (kart menu and race, racer,
frontline, tanks, hockey, sumo, chase, snake, and one shared track for the card and board games). Each one is an
original instrumental made for Layby with ACE-Step 1.5 (MIT licence; its output may be used commercially) from the
text descriptions in `tracks.json`. The descriptions name moods, tempos and instruments only, never artists or real
songs. Each track is 46 s with short fades, stored as mono 32 kHz Ogg Vorbis.

To make them again: install ACE-Step 1.5 and its models, then `python3 generate_music.py <acestep folder> [ids...]`.
Players can turn the music off in Settings > Music in games.
