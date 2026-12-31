# Telegram Dot mechanical sound family

The sound family uses one restrained mechanical timbre: short band-limited sine clicks, fast attacks, and compact decays. The reaction and voice-recording cues are designed as variations of the established send/receive sound shapes, not as a separate sound style.

| File | Role | Native resource |
|---|---|---|
| `dot-mech-send.wav` | In-app outgoing message | `raw/dot_mech_send` |
| `dot-mech-receive.wav` | In-app incoming message | `raw/dot_mech_receive` |
| `dot-mech-notify.wav` | Default sound for newly created notification channels | `raw/dot_mech_notify` |
| `dot-mech-reaction.wav` | Reacting to a message | `raw/dot_mech_reaction` |
| `dot-mech-voice-start.wav` | Starting a voice recording | `raw/dot_mech_voice_start` |
| `dot-mech-voice-stop.wav` | Ending a voice recording | `raw/dot_mech_voice_stop` |

`scripts/install_sounds.py` installs all six WAV resources and validates their headers and audio format. If the approved WAV source files are not present in `assets/sounds`, it creates the deterministic temporary mechanical family during installation; it does not start an Android build.

The reaction cue is played after a successful reaction toggle. Voice-start plays on the first real recorder amplitude callback, and voice-stop plays only when an active voice recording ends or is paused. All three use Telegram X's existing in-app SoundPool path and respect the In-App Chat Sounds setting.

Notification channel behavior remains non-destructive:
- A non-empty saved sound URI is preserved.
- An explicitly empty sound remains silent.
- The Dot notification sound is used only when no sound preference is stored and the resource exists.
- Existing Android channels are not version-bumped or forcibly reset; Android retains their user-controlled sound settings.
