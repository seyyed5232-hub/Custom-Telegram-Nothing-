# Telegram Dot icon family

## Nova system marks

- `dot_launcher.png` is the original 1536×1536 Nova launcher reference. It is immutable; build-time density outputs are generated from this file.
- `dot_mark_monochrome.xml` is a separate, simplified white-only reduction of the Nova folded-ribbon mark. It is used where Android requires a monochrome glyph: notification small icons and the adaptive launcher's themed-icon layer.
- The monochrome derivative must never replace or modify the original launcher reference.

## Interface icon rules

- Standard outline controls use a 24×24 viewport and 1.75dp stroke with round caps and joins.
- Stroke icons use transparent fills; their tint is supplied by the consuming Telegram X view/theme.
- The send action uses a clean upward arrow; scheduled send adds a compact clock mark. Both follow the shared outline geometry.
- Message delivery/read receipt assets are intentionally filled square marks, not outline controls. They are staged by the installer but are not yet connected to a pinned-source receipt renderer; do not wire them as generic checkmarks. The actual sent/delivered/read state redesign and its native renderer integration are reserved for Phase 3.1, where semantic distinctions and accessibility will be reviewed together.
- Dot resources use unique names and are applied only to verified high-frequency Dot surfaces. Shared Telegram X resources remain unchanged unless a scoped replacement is explicitly reviewed.
- Keep hit targets, listeners, state transitions, RTL mirroring, and business logic native.

## Current resource inventory

The active set includes send, scheduled send, microphone, attachment, camera, gallery, video, search, emoji, GIF, sticker, keyboard, chevron-down, back, reply, forward, pin/unpin, edit, delete, mute, folder, settings, single/double message receipts, and the Nova monochrome system mark. The six message-action glyphs are scoped to the message context menu and selected-message header actions; they do not globally replace unrelated Telegram X surfaces.

The gallery glyph is applied only to the attachment panel's Gallery action; the folder glyph is used only as the fallback for native chat-folder section icons (custom folder icons remain intact); and the settings glyph is applied only to the drawer Settings item. The mute glyph is wired only to the native muted-chat indicator in `ChatView`, using the existing RTL-aware drawing path and native tint/paint. Android notification small icons and notification-channel assets remain unchanged. Before adding more icons, inventory the actual pinned-source consumers and prioritize frequently used Dot-facing controls. Do not replace every similarly named Telegram X drawable globally.
