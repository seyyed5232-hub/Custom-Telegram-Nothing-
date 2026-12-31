#!/usr/bin/env python3
"""Install Telegram Dot vector assets into the pinned Telegram X checkout."""
from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
TGX = Path.cwd()
ASSETS = {
    "send.xml": "dot_baseline_send_24.xml",
    "send_schedule.xml": "dot_baseline_send_schedule_24.xml",
    "mic.xml": "dot_baseline_msg_voice_24.xml",
    "paperclip.xml": "dot_baseline_attach_26.xml",
    "camera.xml": "dot_baseline_camera_26.xml",
    "video.xml": "dot_baseline_msg_video_24.xml",
    "search.xml": "dot_baseline_search_24.xml",
    "emoji.xml": "dot_baseline_emoji_24.xml",
    "gif.xml": "dot_baseline_gif_24.xml",
    "sticker.xml": "dot_baseline_sticker_24.xml",
    "keyboard.xml": "dot_baseline_keyboard_24.xml",
    "chevron_down.xml": "dot_baseline_chevron_down_24.xml",
    "arrow_left.xml": "dot_baseline_arrow_back_24.xml",
    "tick_single.xml": "deproko_baseline_check_single_24.xml",
    "tick_double.xml": "deproko_baseline_check_double_24.xml",
    "dot_mark_monochrome.xml": "dot_mark_monochrome.xml",
    "dot_notification_small.xml": "dot_notification_small.xml",
    "reply.xml": "dot_baseline_reply_24.xml",
    "forward.xml": "dot_baseline_forward_24.xml",
    "pin.xml": "dot_baseline_pin_24.xml",
    "pin_undo.xml": "dot_baseline_pin_undo_24.xml",
    "edit.xml": "dot_baseline_edit_24.xml",
    "delete.xml": "dot_baseline_delete_24.xml",
    "gallery.xml": "dot_baseline_gallery_24.xml",
    "mute.xml": "dot_baseline_mute_24.xml",
    "folder.xml": "dot_baseline_folder_24.xml",
    "settings.xml": "dot_baseline_settings_24.xml",
}

destination = TGX / "app/src/main/res/drawable"
destination.mkdir(parents=True, exist_ok=True)
for source_name, target_name in ASSETS.items():
    source = ROOT / "assets/icons" / source_name
    if not source.is_file():
        raise SystemExit(f"Missing Dot icon asset: {source}")
    shutil.copyfile(source, destination / target_name)

print(f"Installed {len(ASSETS)} Telegram Dot vector resources.")
