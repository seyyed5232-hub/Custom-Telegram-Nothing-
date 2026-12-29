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

## Geometry

- Base unit: 4dp.
- Common icon viewport: 24dp; preserve upstream 26dp sizing where the control already uses it.
- Linear icon stroke: 1.75dp, square caps, miter joins, transparent fill.
- Keep existing view dimensions, touch targets, listeners and state transitions.
- Avoid global drawable replacement when a resource is shared by unrelated Telegram X surfaces.

## Status language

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
- Theme invalidation redraws the inset surface.

## Voice waveform

- Main message waveform (`MODE_BITMAP`): square columns, native active/inactive theme colors, a 1.5dp red position marker with 10dp half-height.
- Player `MODE_RECT` remains unchanged until its separate layout and contrast are reviewed.
- Preserve waveform data, seeking, self-destruct hiding and public API.

## Motion and sound

- Small state changes target 150–200ms and should not introduce continuous decorative motion.
- Typing matrix step remains 180ms.
- The approved temporary sound family is mechanical and minimal: `dot-mech-send.wav`, `dot-mech-receive.wav`, `dot-mech-notify.wav`. Do not regenerate alternatives.
- In-app send/receive use the native SoundPool path with a fallback to Telegram X's original `sound_out` / `sound_in` resources when the Dot WAVs are absent.
- Notification sound is applied only when a new message channel has no saved sound preference and the Dot resource exists. Explicit silence and custom URIs are preserved; channel IDs are not version-bumped or reset.
- `scripts/install_sounds.py` installs the three files together and adds a resource-shrinker keep rule. The exact approved WAV bytes are still missing from the repository, so the sound installer currently reports a warning and native fallbacks remain active.

## Explicit exclusions

- No font changes: Iran Sharp and NType82 remain fixed.
- No Focus / Dock / custom navigation return.
- No global dotted separators, glass, glow or red-dominant surfaces.
- No TDLib, database, protocol or sync changes.
- No build without separate explicit user approval.
