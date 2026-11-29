# Deck sounds

`cut_sounds.py` cuts the deck sounds from public domain recordings and `synth_sounds.py` writes the synthesised placeholders, both as WAV files in `mobile/core/composeResources/files/sounds` ([docs/sounds.md](../../docs/sounds.md) lists each source and its licence).
Run them with Python 3 and nothing else installed (`cut_sounds.py` also needs `ffmpeg` on PATH): `python3 tools/sounds/cut_sounds.py [pack ...]`, `python3 tools/sounds/synth_sounds.py`.
