# Telegram Dot mechanical sound family

The six sound roles are mapped to native Telegram X playback paths. Only approved WAV files physically present in this directory are installed; the installer never synthesizes substitute audio.

| File | Role | Native resource |
|---|---|---|
| `dot-mech-send.wav` | In-app outgoing message | `raw/dot_mech_send` |
| `dot-mech-receive.wav` | In-app incoming message | `raw/dot_mech_receive` |
| `dot-mech-notify.wav` | Default sound for newly created notification channels | `raw/dot_mech_notify` |
| `dot-mech-reaction.wav` | Reacting to a message | `raw/dot_mech_reaction` |
| `dot-mech-voice-start.wav` | Starting a voice recording | `raw/dot_mech_voice_start` |
| `dot-mech-voice-stop.wav` | Ending a voice recording | `raw/dot_mech_voice_stop` |

All approved WAVs must be mono, 16-bit PCM, and 44.1 kHz. The installer validates each available source and adds only installed resources to `keep.xml`.

When a source WAV is absent, its resource is not created and Telegram X's original in-app sound remains the fallback. The send/receive/notify trio is atomic: unless all three approved files are present, none of those three replace the native sounds. Reaction and voice cues can be installed independently when their approved files are present. This is intentional: missing approved audio must never be replaced by a synthetic placeholder during a build.

The reaction cue is played after a successful reaction toggle. Voice-start plays on the first real recorder amplitude callback, and voice-stop plays only when an active voice recording ends or is paused. These use Telegram X's existing in-app SoundPool path and respect the In-App Chat Sounds setting.

Notification channel behavior remains non-destructive:
- A non-empty saved sound URI is preserved.
- An explicitly empty sound remains silent.
- The Dot notification sound is assigned only when no sound preference is stored and the approved resource is installed.
- The channel URI uses the stable resource-name form `android.resource://package/raw/dot_mech_notify`, not a generated numeric resource ID.
- Existing Android channels are not version-bumped or forcibly reset; Android retains their user-controlled sound settings.
