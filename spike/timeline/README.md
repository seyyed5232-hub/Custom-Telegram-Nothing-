# Timeline gesture spike — isolated proof

Status: prototype only. It is not wired into Telegram X and is not a production feature.

## What this spike proves
The platform-neutral arbitration core exercises:
- one horizontal direction maps to MARK_READ; the other maps to REMOVE_FROM_TIMELINE;
- drawer edge gestures are reserved and open inward from logical START;
- logical START/END and drawer edge mirror correctly in RTL;
- reverse motion from the reserved edge is swallowed, never treated as a card action;
- vertical/ambiguous motion, native long press, interactive media children, short swipes,
  and ACTION_CANCEL cannot commit an action.

The provisional mapping is swipe toward logical START = mark read, toward END = remove.
This is only a test setting, not a final product decision.

## Integration constraints
1. Timeline/All Chats outer navigation must be tap-only (no horizontal paging).
2. Existing MainController folder/filter pager remains untouched inside All Chats.
3. Drawer edge recognition must have one owner at the root. The card recognizer must
   never own an edge-origin pointer sequence.
4. The card recognizer must not intercept ACTION_DOWN; it claims only after a
   horizontal-dominant movement crosses touch slop.
5. Native click and TGX long-press preview remain in control unless a card swipe wins.
6. Media controls, links, buttons and nested carousels opt out of card gestures.
7. Only ACTION_UP beyond the commit distance can request an action. ACTION_CANCEL,
   detach, pointer replacement and parent takeover are inert.
8. MARK_READ and REMOVE_FROM_TIMELINE are separate commands. Removal is a local
   Timeline tombstone; it must not call TDLib read APIs or alter unread state.
9. MARK_READ is the only gesture allowed to invoke TGX's explicit read action.
   Scrolling, previewing, opening media, and returning from media must not do so.
10. Media viewer behavior must be verified separately with private chat, group and
    channel unread fixtures by observing TDLib read state and sender-side receipts.

## Run locally
```sh
javac -d /tmp/dot-timeline-spike \
  spike/timeline/TimelineGestureArbiter.java \
  spike/timeline/TimelineGestureArbiterTest.java
java -ea -cp /tmp/dot-timeline-spike \
  org.thunderdog.challegram.spike.TimelineGestureArbiterTest
```

This tests the decision core only. It is not an Android build/device test and does not
prove that the real TGX Drawer, ViewPager, RecyclerView, Preview or MediaViewController
are correctly wired. No Telegram/TDLib read action exists in this spike.
