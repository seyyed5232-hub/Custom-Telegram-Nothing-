#!/usr/bin/env python3
"""Install the approved Telegram Dot WAV family when all three files are present."""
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
}

# Generate the approved temporary mechanical family when binary assets are absent.
# Short, deterministic, band-limited clicks; no external samples or network.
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
    print("Generated temporary mechanical Dot WAV family.")
destination = TGX / "app/src/main/res/raw"
destination.mkdir(parents=True, exist_ok=True)
for source_name, target_name in ASSETS.items():
    source = source_dir / source_name
    data = source.read_bytes()
    if len(data) < 44 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        raise SystemExit(f"Invalid WAV file: {source}")
    shutil.copyfile(source, destination / target_name)

keep = destination / "keep.xml"
keep.write_text(
    '<resources xmlns:tools="http://schemas.android.com/tools" '
    'tools:keep="@raw/dot_mech_send,@raw/dot_mech_receive,@raw/dot_mech_notify" />\n',
    encoding="utf-8",
)
print(f"Installed all {len(ASSETS)} approved Telegram Dot WAV files.")
