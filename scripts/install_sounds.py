#!/usr/bin/env python3
"""Install the Telegram Dot mechanical sound family."""
from pathlib import Path
import shutil
import math
import struct
import wave
import tempfile

ROOT = Path(__file__).resolve().parents[1]
TGX = Path.cwd()
ASSETS = {
    "dot-mech-send.wav": "dot_mech_send.wav",
    "dot-mech-receive.wav": "dot_mech_receive.wav",
    "dot-mech-notify.wav": "dot_mech_notify.wav",
    "dot-mech-reaction.wav": "dot_mech_reaction.wav",
    "dot-mech-voice-start.wav": "dot_mech_voice_start.wav",
    "dot-mech-voice-stop.wav": "dot_mech_voice_stop.wav",
}

# The new cues use the same short, band-limited sine-click timbre and envelope
# as the established send/receive/notify family, with distinct two-pulse shapes.
source_dir = ROOT / "assets/sounds"
temporary = None
if not all((source_dir / name).is_file() for name in ASSETS):
    temporary = tempfile.TemporaryDirectory()
    source_dir = Path(temporary.name)
    rate = 44100
    patterns = {
        "dot-mech-send.wav": [(0.000, 820, 0.045), (0.035, 1180, 0.055)],
        "dot-mech-receive.wav": [(0.000, 1080, 0.045), (0.045, 760, 0.065)],
        "dot-mech-notify.wav": [(0.000, 720, 0.055), (0.075, 980, 0.060), (0.150, 1240, 0.075)],
        "dot-mech-reaction.wav": [(0.000, 1320, 0.035), (0.028, 1580, 0.042)],
        "dot-mech-voice-start.wav": [(0.000, 620, 0.045), (0.040, 920, 0.055)],
        "dot-mech-voice-stop.wav": [(0.000, 920, 0.045), (0.040, 620, 0.055)],
    }
    for name, pulses in patterns.items():
        duration = max(start + length for start, _, length in pulses) + 0.025
        frames = bytearray()
        for i in range(int(duration * rate)):
            t = i / rate
            value = 0.0
            for start, frequency, length in pulses:
                u = t - start
                if 0 <= u < length:
                    envelope = min(1.0, u / 0.002) * math.exp(-5.5 * u / length) * min(1.0, (length-u)/0.008)
                    value += 0.42 * envelope * (math.sin(2*math.pi*frequency*u) + 0.22*math.sin(2*math.pi*frequency*2.7*u))
            frames.extend(struct.pack("<h", int(max(-1.0, min(1.0, value)) * 32767)))
        with wave.open(str(source_dir / name), "wb") as out:
            out.setnchannels(1)
            out.setsampwidth(2)
            out.setframerate(rate)
            out.writeframes(frames)
    print("Generated temporary six-cue mechanical Dot WAV family.")

destination = TGX / "app/src/main/res/raw"
destination.mkdir(parents=True, exist_ok=True)
for source_name, target_name in ASSETS.items():
    source = source_dir / source_name
    data = source.read_bytes()
    if len(data) < 44 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        raise SystemExit(f"Invalid WAV file: {source}")
    with wave.open(str(source), "rb") as wav:
        if wav.getnchannels() != 1 or wav.getsampwidth() != 2 or wav.getframerate() != 44100:
            raise SystemExit(f"Unexpected WAV format: {source}")
    shutil.copyfile(source, destination / target_name)

keep = destination / "keep.xml"
keep.write_text(
    '<resources xmlns:tools="http://schemas.android.com/tools" '
    'tools:keep="@raw/dot_mech_send,@raw/dot_mech_receive,@raw/dot_mech_notify,'
    '@raw/dot_mech_reaction,@raw/dot_mech_voice_start,@raw/dot_mech_voice_stop" />\n',
    encoding="utf-8",
)
print(f"Installed all {len(ASSETS)} Telegram Dot WAV cues.")
