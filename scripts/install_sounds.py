#!/usr/bin/env python3
"""Install the approved Telegram Dot WAV family when all three files are present."""
from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
TGX = Path.cwd()
ASSETS = {
    "dot-mech-send.wav": "dot_mech_send.wav",
    "dot-mech-receive.wav": "dot_mech_receive.wav",
    "dot-mech-notify.wav": "dot_mech_notify.wav",
}

source_dir = ROOT / "assets/sounds"
missing = [name for name in ASSETS if not (source_dir / name).is_file()]
if missing:
    print("WARNING: approved Dot WAV family is incomplete; keeping Telegram X fallback sounds.")
    for name in missing:
        print(f" - missing {name}")
    raise SystemExit(0)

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
