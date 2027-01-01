# Telegram Dot — Visual System

This document consolidates the currently approved visual tokens and the implementation constraints for the pinned Telegram X base. It is a working specification, not a claim of device-level validation.

## Palette

| Token | Dark AMOLED | Technical Light |
|---|---:|---:|
| Main background | `#000000` | `#F1F1EF` |
| Base surface | `#080808` | `#FAFAF8` |
| Raised / pressed surface | `#101010` | `#E7E7E4` |
| Primary text | `#F5F5F5` | `#171717` |
| Secondary text | `#A6A6A6` | `#666666` |
| Muted text / icon | `#666666` | `#929292` |
| Main icon | `#D8D8D8` | `#353535` |
| Error accent | `#E1262F` | `#D9212B` |

Red is reserved for meaningful error or danger states. Read status uses neutral `ColorId.ticks`; read/unread is communicated by one versus two square points, not by red.

## Theme profiles and DotLine

- The native theme registry contains two first-class profiles: **Dot Dark** (id 12, Night Black parent) and **Dot Light** (id 13, Classic parent).
- New installations default to Dot Dark; the native day/night system uses Dot Light for the light profile. Existing users' saved theme choices are not overwritten.
- Dot Light explicitly overrides inherited Telegram blue accents with neutral white/gray surfaces and typography; non-accent semantic colors are preserved only where useful, while vivid green/lime variants are neutralized.
- DotLine's header, subtitle, empty state, message rows, section divider, floating controls and home Dock read active ColorId values and refresh when Telegram X changes themes.
- Chat style, wallpaper and text-size/list-density choices remain in Telegram X's native settings rather than being duplicated with scattered Dot controls.
- Notification sound selection and preview remain in the native ringtone picker. The In-App Chat Sounds toggle continues to control in-chat cues.

## Geometry

- Base unit: 4dp.
- Common icon viewport: 24dp; preserve upstream 26dp sizing where the control already uses it.
- Linear icon stroke: 1.75dp, square caps, miter joins, transparent fill.
- Keep existing view dimensions, touch targets, listeners and state transitions.
- Avoid global drawable replacement when a resource is shared by unrelated Telegram X surfaces.

## Status language

- The adaptive launcher uses the 108dp Nova monochrome layer; Android notifications use a separate centered 24dp white vector so the mark remains legible at status-bar scale.
- Pending send: retain the native clock.
- Sent / not yet read: one neutral 4dp square point.
- Read: two neutral 4dp square points, aligned on the same baseline.
- Failed send: one 4dp square point in the theme error color.
- Chat list and message bubbles share the same one/two-point assets and semantic mapping.

## Typing indicator

- 3×3 square matrix.
- Dot size 1.5dp; row gap 2.5dp; column gap 5dp.
- 180ms step; active / next / remaining column alpha: 1.0 / 0.52 / 0.22.
- Occupy the existing 24dp status slot and respect native RTL direction.
- Change only the typing action branch; other chat actions and generic progress components remain independent.

## Composer

- The text editor remains the native `InputView`; do not rewrite InputConnection, filters, selection, mentions, inline results, reply/edit or attach/record state machines.
- A quiet inset surface is drawn behind the text field: 50dp horizontal inset, 5dp vertical inset, 10dp corner radius, `ColorId.fillingPressed`.
- Emoji/attachment/send controls remain separate native views. Their dimensions and hit targets are unchanged.
- The send action uses a 40dp rounded-square surface with an 11dp radius, `ColorId.fillingPressed`, and a neutral `ColorId.icon` glyph. Press feedback scales the surface to 96%; the existing send/edit/inline state machine and tap/long-press behavior remain native.
- Scheduled send uses a dedicated Dot outline glyph: the same plane geometry plus a compact clock, matching the 1.75dp stroke family; the upstream filled scheduled-send asset is not used in the composer.
- Theme invalidation redraws the inset surface and native send control.

## Voice waveform

- Main message waveform (`MODE_BITMAP`): square columns, native active/inactive theme colors, a 1.5dp red position marker with 10dp half-height.
- Player `MODE_RECT` remains unchanged until its separate layout and contrast are reviewed.
- Preserve waveform data, seeking, self-destruct hiding and public API.

## Music player waveform

- The full music player seekbar uses a 96-sample Dot waveform derived from decoded PCM audio, not a generated or randomized visual.
- Analyze only a locally available, fully downloaded track file with Android `MediaExtractor` + `MediaCodec`; compute per-bin RMS amplitude on a single background executor.
- Cache the compact waveform by canonical file path, file size and modification time. Cancel stale work when the current track changes.
- Render a fixed horizontal grid of small square cells; amplitude controls the number of vertically stacked cells (up to seven). Avoid circles and pill-shaped bars.
- Played, downloaded/buffered and unavailable ranges use the active theme's existing `seekDone`, `seekReady` and `seekEmpty` colors. The seek cursor is a narrow square-corner vertical marker.
- Keep the native seek gesture, duration labels, player controls, playlist, download state and collapsed-player behavior unchanged.
- If the track is not downloaded or its codec/PCM format is unsupported, show a neutral one-row square-dot baseline rather than inventing a waveform.
- This is a separate full-player treatment; voice-message `Waveform` data and `MODE_RECT` remain untouched.

## Motion and sound

- Small state changes target 150–200ms and should not introduce continuous decorative motion.
- Typing matrix step remains 180ms.
- The temporary mechanical sound family is present in the repository: `dot-mech-send.wav`, `dot-mech-receive.wav`, and `dot-mech-notify.wav` (mono, 16-bit PCM, 44.1 kHz).
- In-app send/receive use Telegram X's native SoundPool path with a fallback to the original `sound_out` / `sound_in` resources if the Dot WAVs are absent.
- Notification sound is applied only when a new message channel has no saved sound preference and the Dot resource exists. Explicit silence and custom URIs are preserved; existing channel IDs are not version-bumped or reset.
- `scripts/install_sounds.py` installs the three approved files together and adds a resource-shrinker keep rule. Reaction and voice-start/voice-stop WAVs remain intentionally absent until separately approved; native fallbacks remain active for those cues.

## Explicit exclusions

- No font changes: Iran Sharp and NType82 remain fixed.
- No Focus / Dock / custom navigation return.
- No global dotted separators, glass, glow or red-dominant surfaces.
- No TDLib, database, protocol or sync changes.
- No build without separate explicit user approval.


## Counter labels

- Native count indicators are text-only bracket labels: `[6]`, `[12]`, `[99+]`; no filled badge, circle, outline or container.
- Counter typography follows the app's configured Latin typeface, medium visual weight and stable digit widths; preserve native count animation and measured width.
- Default and muted chat counters use the same neutral theme color (`ColorId.textLight`).
- A chat whose actual notification sound is enabled uses the theme's dedicated Dot red for its unread, mention and reaction counters (`ColorId.textNegative`: Dark `#E1262F`, Light `#D9212B`).
- Aggregate counters that do not belong to one chat remain neutral. Do not recolor Dock/folder totals based on an individual chat's notification state.
