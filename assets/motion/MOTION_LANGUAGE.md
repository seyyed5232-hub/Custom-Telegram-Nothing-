# Telegram Dot — Motion Language

Status: Phase 1.4 motion contract and scoped runtime integration. Static source integration is recorded below; compilation and device verification remain a separate build-authorized gate.

## Character

Dot motion is quiet, precise, tactile, and quick. It should make state changes easier to understand, not decorate every tap. Prefer a short settle over bounce, overshoot, elastic motion, or repeated pulsing. Motion must never delay the underlying Telegram X action.

## Timing tokens

| Token | Duration | Use |
|---|---:|---|
| `tap` | 90–120 ms | pressed/released feedback; no layout movement |
| `micro` | 130–160 ms | icon swap, copy/selection confirmation |
| `state` | 170–210 ms | checkbox, read-state, compact control transition |
| `panel` | 220–260 ms | small menu/panel enter or dismiss |
| `navigation` | 260–320 ms | larger surface transition, only where native navigation does not already animate |

These are target ranges, not permission to replace Telegram X timings globally. Prefer the lower end for frequent interactions. Do not chain multiple full-duration animations for one action.

## Easing and movement

- Primary: native decelerate / fast-out-slow-in curves already available in the pinned Android codebase.
- Enter: decelerate; elements settle into place rather than overshoot.
- Exit: accelerate or fade quickly; dismissals should feel lighter than entrances.
- State change: smooth, symmetric transition when reversing a toggle.
- Scale: subtle only (normally 0.96–1.00); avoid large pop/bounce effects.
- Translation: short distances, normally 2–8dp for micro feedback. Larger travel is reserved for a real panel or navigation transition.
- Alpha may support a transition, but must not be the only cue for critical states.

## Interaction rules

1. The action executes immediately; animation is never a gate before sending, copying, selecting, or dismissing.
2. Success feedback is tied to confirmed success, not merely to a tap. Error feedback must be distinguishable and must not look like success.
3. No decorative animation on every message row, every incoming message, or every repeated event.
4. Cancel or replace an in-flight animation when a newer state supersedes it; do not let stale callbacks restore an old state.
5. Preserve touch targets, click listeners, scroll physics, native gesture arbitration, and RTL behavior.
6. Avoid layout-affecting animation in recycled list rows unless the holder lifecycle and cancellation path are explicitly handled.

## Accessibility and performance

- Respect Android's system animator duration scale. Do not add a custom animation loop that bypasses system animation settings.
- When system animations are disabled, state changes must remain immediate and fully understandable.
- Keep alpha/translation/scale on the view layer where possible; avoid repeated layout passes, bitmap allocation, or per-frame work on the UI thread.
- Motion must not flash, strobe, or rely on color alone to communicate status.

## Haptics

- Reuse existing native Android haptic feedback only where it already communicates a meaningful gesture (for example, Telegram X long-press).
- Do not add a second vibration to an interaction that already triggers native haptics or device/system feedback.
- No custom vibration waveform in this phase. Send/copy success must remain quiet unless a verified existing haptic path is found and audited.
- Respect device haptic settings by using Android view feedback APIs, not direct vibrator calls.

### Pinned-source audit (TGX v0.28.3.1785)

- `MessageView`: long-press uses `HapticFeedbackConstants.LONG_PRESS`.
- `CustomTouchHelper`: selected-item drag/selection uses long-press feedback.
- `Text`: text selection/handle interaction uses long-press feedback.
- `ColorPickerView`: color selection uses long-press feedback.
- `PieChartView`: text-handle move and keyboard-tap feedback are explicitly requested with `FLAG_IGNORE_GLOBAL_SETTING`; do not duplicate these interactions.
- `UI.forceVibrate`: routes through `ViewUtils.hapticVibrate` and user vibration preferences; reuse this native policy rather than adding a second call.
- `ForceTouchView`: the legacy direct haptic call is commented out.
- `SendButton`: no direct haptic API call found in the pinned source. This is not proof that its parent/click path has no other feedback; inspect the caller before changing it.
- No Dot-specific haptic was added. This audit covers the direct call sites returned by the pinned-source search, not every indirect vibration path.

## Sound + motion coordination

- One interaction gets at most one primary confirmation cue. Do not stack a Dot sound, a new vibration, and a large animation for the same event.
- Send feedback may be paired only after the message is accepted by the native send path; failure/restriction paths must not play a success cue.
- Copy feedback is a brief visual state change; no extra sound or vibration by default.
- Notification sound remains owned by Android NotificationChannel behavior and user preferences.
- If an approved sound asset is missing, keep the native fallback. Never synthesize a temporary substitute during installation.

## Initial candidate interactions

| Interaction | Visual response | Haptic | Sound |
|---|---|---|---|
| Send message | brief send-control state transition; no full-row animation | none added | approved send cue only after accepted send path |
| Copy text/link | short icon/state confirmation | none | none |
| Select message | restrained check-state transition | existing native selection behavior only | none |
| Success | compact confirmation, no toast duplication | none by default | none by default |
| Error/restriction | native error presentation; no success animation | none added | native behavior |

## Runtime integration (Phase 1.4)

The motion contract is now connected to a small, verified interaction surface. It deliberately reuses Telegram X behavior elsewhere instead of layering duplicate feedback over it.

| Interaction | Runtime behavior | Dot change |
|---|---|---|
| Send control press | `SendButton` animates the whole control to 0.96 scale over 100 ms on down, then returns to 1.00 over 120 ms on up/cancel. | Scoped patch; decelerate easing; any in-flight press animation is cancelled before the next target state. |
| Voice/video control press | `VoiceVideoButtonView` scales to 0.96 on touch-down and returns to 1.00 on release/cancel, including long-press recording gestures. | Scoped patch; existing record, drag, cancel and tap semantics remain unchanged. |
| Copy | Telegram X `UI.copyText` routes through `UIHandler.COPY_TEXT` and its existing confirmation toast. | No duplicate toast, sound, or vibration. |
| Select | Native Telegram X selection-state transition and existing selection feedback remain authoritative. | No extra haptic or row animation. |
| Send success/failure | Telegram X exposes distinct send-success and send-failure callbacks, but the composer button is not the authoritative message lifecycle owner. | No speculative success animation; native message-state presentation remains authoritative. |
| Error/restriction | Existing native error/restriction presentation. | No success-shaped motion and no extra sound/haptic. |

`ViewPropertyAnimator` follows Android's animator duration scale. Down/up/cancel transitions replace any in-flight animation, and the underlying touch/action path is not delayed. The send and voice/video controls now have scoped press motion. Larger navigation, message-row and waveform motion belong to their owning phases.

### Feedback coordination in the shipped source path

- Haptics remain native and preference-aware. No custom vibrator call or duplicate haptic was introduced.
- Copy remains visual/native-toast only.
- Send/receive sounds remain on the existing TGX sound path until approved WAV assets are actually present. No placeholder sound is generated or installed.
- Android notification-channel sound remains owned by the channel and existing user choices.

## Implementation gate

Before applying a token to a runtime surface, inspect the exact pinned-source call path and verify lifecycle, cancellation, reduced-motion behavior, and existing haptic/sound triggers. Implement one interaction family at a time. This specification alone is not evidence of code integration, compilation, or device testing.
