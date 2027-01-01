# Telegram Dot mechanical sound family

The six sound roles use one coherent mechanical sound family. The voice-recording start and stop cues deliberately reuse the approved send and receive recordings rather than separate voice-only samples.

| Role | Native resource | Source |
|---|---|---|
| In-app outgoing message | `raw/dot_mech_send` | `dot-mech-send.wav` |
| In-app incoming message | `raw/dot_mech_receive` | `dot-mech-receive.wav` |
| Default sound for newly created notification channels | `raw/dot_mech_notify` | `dot-mech-notify.wav` |
| Reacting to a message | `raw/dot_mech_reaction` | `dot-mech-reaction.wav` |
| Starting a voice recording | `raw/dot_mech_voice_start` | Alias of `dot-mech-send.wav` |
| Ending a voice recording | `raw/dot_mech_voice_stop` | Alias of `dot-mech-receive.wav` |

All source WAVs must be mono, 16-bit PCM, and 44.1 kHz. The installer validates each source and adds only installed resources to `keep.xml`. Voice aliases are installed only when the complete approved send/receive/notify family is present.

When a source WAV is absent, its resource is not created and Telegram X's original in-app sound remains the fallback. The send/receive/notify trio is atomic: unless all three approved files are present, none of those three replace the native sounds. Reaction can be installed independently when its approved file is present.

Voice-start plays on the first real recorder amplitude callback, and voice-stop plays when an active voice recording ends or is paused. Both cues are permitted through the existing SoundPool guard while the recorder is active and respect the In-App Chat Sounds setting.

Notification channel behavior remains non-destructive:
- A non-empty saved sound URI is preserved.
- An explicitly empty sound remains silent.
- The Dot notification sound is assigned only when no sound preference is stored and the approved resource is installed.
- The channel URI uses the stable resource-name form `android.resource://package/raw/dot_mech_notify`, not a generated numeric resource ID.
- Existing Android channels are not version-bumped or forcibly reset; Android retains their user-controlled sound settings.
