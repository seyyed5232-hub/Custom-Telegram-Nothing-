# Timeline gesture spike — isolated proof

Status: prototype only; not wired into Telegram X and not a production feature.

## Scope
This spike isolates pointer ownership before any TDLib or media behavior is touched.
It tests the arbitration rules for a future Timeline card gesture:
- one horizontal direction maps to MARK_READ;
- the other maps to REMOVE_FROM_TIMELINE;
- a reserved physical screen edge can open the drawer;
- reverse motion from that reserved edge is swallowed, never treated as a card action;
- vertical/ambiguous motion, long press, interactive media children, short swipes,
  and ACTION_CANCEL cannot commit an action.

The current test config is deliberately provisional: left edge reserved, edge-open
rightward, leftward card swipe = mark read, rightward card swipe = remove. Final
direction assignment and RTL mapping remain product/integration decisions.

## Integration constraints
1. The Timeline/All Chats outer switch must be tap-only (no horizontal paging).
2. Existing MainController folder/filter pager remains untouched inside All Chats.
3. Drawer edge recognition is owned by one root-level arbiter; it must not run in
   parallel with the card arbiter. The card recognizer must never own an edge-origin
   pointer sequence.
4. A card recognizer must not intercept on ACTION_DOWN. It claims the stream only
   after a horizontal-dominant movement crosses touch slop.
5. Native click and TGX long-press preview remain in control unless a card swipe
   conclusively claims the stream.
6. Media controls/seek bars/interactive descendants opt out of card gestures.
7. Only ACTION_UP after the commit distance can request an action. ACTION_CANCEL,
   detach, pointer replacement, and parent takeover are inert.
8. MARK_READ and REMOVE_FROM_TIMELINE must be separate commands. Removal is a
   Timeline-local tombstone; it must not call TDLib read APIs or mutate unread state.
9. MARK_READ is the only gesture allowed to invoke TGX's explicit read action.
   A visible item, opening its media viewer, and previewing it must not do so.
10. The media viewer must be tested separately with private chat, group, and channel
    unread fixtures, observing TDLib read state and the sender-side read receipt.

## Run locally
```sh
javac -d /tmp/dot-timeline-spike \
  spike/timeline/TimelineGestureArbiter.java \
  spike/timeline/TimelineGestureArbiterTest.java
java -ea -cp /tmp/dot-timeline-spike \
  org.thunderdog.challegram.spike.TimelineGestureArbiterTest
```

This validates the platform-neutral decision core only. It is not an Android build,
not a device test, and does not prove that the real Telegram X drawer, ViewPager,
RecyclerView, Preview, or MediaViewController are correctly wired.
