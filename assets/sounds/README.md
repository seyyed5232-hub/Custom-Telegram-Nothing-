# Approved Telegram Dot sound family

Place the three already-approved WAV files in this directory with these exact names. Do not regenerate or substitute them.

| File | Role | Native path |
|---|---|---|
| `dot-mech-send.wav` | In-app outgoing message sound | SoundPool, replacing `sound_out` when installed |
| `dot-mech-receive.wav` | In-app incoming message sound | SoundPool, replacing `sound_in` when installed |
| `dot-mech-notify.wav` | Default notification sound for newly created channels | `android.resource://…/raw/dot_mech_notify` |

`scripts/install_sounds.py` installs the family only when all three files are present and validates the WAV headers. Until then, Telegram X's original in-app sounds and Android's default notification sound remain as fallbacks.

Notification channel behavior is deliberately non-destructive:
- A non-empty saved sound URI is preserved.
- An explicitly empty sound remains silent.
- The Dot notification sound is used only when no sound preference is stored and the resource exists.
- Existing Android channels are not version-bumped or forcibly reset; Android retains their user-controlled sound settings.
