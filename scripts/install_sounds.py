#!/usr/bin/env python3
"""Install approved Telegram Dot WAV assets without synthesizing fallback audio."""
from pathlib import Path
import shutil
import wave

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
# Voice recording cues intentionally reuse the approved mechanical send/receive
# recordings. This keeps the entire interaction sound family timbrally coherent.
VOICE_ASSET_ALIASES = {
    "dot-mech-voice-start.wav": "dot-mech-send.wav",
    "dot-mech-voice-stop.wav": "dot-mech-receive.wav",
}

source_dir = ROOT / "assets/sounds"
destination = TGX / "app/src/main/res/raw"
destination.mkdir(parents=True, exist_ok=True)

# Send, receive, and notification cues form one approved base family. Do not
# partially replace Telegram X's native set while any member is still missing.
CORE_SOUND_FAMILY = (
    "dot-mech-send.wav",
    "dot-mech-receive.wav",
    "dot-mech-notify.wav",
)
core_family_ready = all((source_dir / name).is_file() for name in CORE_SOUND_FAMILY)

installed = []
missing = []
for source_name, target_name in ASSETS.items():
    actual_source_name = VOICE_ASSET_ALIASES.get(source_name, source_name)
    source = source_dir / actual_source_name
    if source_name in CORE_SOUND_FAMILY and not core_family_ready:
        if not source.is_file():
            missing.append(source_name)
        continue
    if source_name in VOICE_ASSET_ALIASES and not core_family_ready:
        continue
    if not source.is_file():
        missing.append(source_name)
        continue

    data = source.read_bytes()
    if len(data) < 44 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        raise SystemExit(f"Invalid WAV file: {source}")
    with wave.open(str(source), "rb") as wav:
        if wav.getnchannels() != 1 or wav.getsampwidth() != 2 or wav.getframerate() != 44100:
            raise SystemExit(f"Unexpected WAV format: {source}")

    shutil.copyfile(source, destination / target_name)
    installed.append(target_name.removesuffix(".wav"))

if installed:
    keep = destination / "keep.xml"
    keep.write_text(
        '<resources xmlns:tools="http://schemas.android.com/tools" '
        f'tools:keep="{",".join("@raw/" + name for name in installed)}" />\n',
        encoding="utf-8",
    )

if not core_family_ready:
    print(
        "WARNING: The approved send/receive/notify family is incomplete; all three native "
        "Telegram X fallbacks remain active."
    )
if missing:
    print(
        "WARNING: Approved WAV sources are missing; native Telegram X fallback remains active: "
        + ", ".join(missing)
    )
print(f"Installed {len(installed)} approved Telegram Dot WAV cue(s).")
