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

## Pinned Telegram X source audit (v0.28.3.1785)

Reviewed source paths:
- `component/chat/MessagesManager.java`
- `telegram/TdlibMessageViewer.java`
- `mediaview/data/MediaItem.java`
- `mediaview/MediaViewController.java`
- `data/TGSourceChat.java`
- `ui/MessageStatisticsController.java`

Findings:
- Normal chat reading is coupled to a chat message viewport: `MessagesManager.viewMessages(...)`
  evaluates displayed messages, and the loader creates a `TdlibMessageViewer.Viewport`.
  Timeline must not create/reuse a chat-history viewport or call the chat's automatic
  `viewMessages` path.
- `TdlibMessageViewer` sends `TdApi.ViewMessages` for messages collected by its
  registered visible-chat viewports. This is the path to audit when opening the
  original conversation; Timeline itself must not register as a chat-history viewport.
- In `MediaItem.viewContent(false)`, ordinary media does not issue `ViewMessages`.
  The method only reads a secret-photo payload in that branch. When closing, view-once
  media invokes `OpenMessageContent`; this is Telegram's intentional one-time-content
  consumption behavior and must be treated as an explicit exception, not silently
  overridden.
- The media controller source audit did not find a separate normal-message
  `ViewMessages` call. This is encouraging for standard photo/video safety, but it
  does not replace runtime verification with unread private/group/channel fixtures.
- TGX has a direct `TdlibUi.openMessage(controller, chatId, MessageId, ...)` path,
  used elsewhere to open a message at its source location. This is the preferred
  route for Timeline card taps, subject to verifying topic/thread destinations.
- `MessagesController` has preview-mode construction paths, but reusing the exact
  native long-press preview still requires checking the entry point, lifecycle, and
  read behavior in an Android runtime.


- `TdlibUi.openMessage(context, chatId, MessageId, threadInfo, ...)` routes to
  `openChat(...highlightMessage(...).ensureHighlightAvailable())`, so the native
  message-specific navigation/highlight path exists. Forum-topic metadata still
  needs to be carried separately and verified.
- `BaseView` already owns TGX's Force Touch chat-preview pipeline. Its
  `setPreviewChatId(..., highlightMessageId, ...)` and
  `createChatPreviewArguments(...)` can construct a preview anchored to a
  specific message. A Timeline card implemented as a suitable `BaseView`
  subclass can potentially reuse this native path rather than inventing a
  second preview system. It remains subject to the user's native preview setting
  and TGX's secret-chat restriction (`needForceTouch` returns NONE for secret chats).


### Drawer swipe conflict — confirmed in source

- `NavigationGestureController.onDown` enables its horizontal navigation listener using
  `canSlideBack(currentController, startX, startY)`.
- The default `ViewController.canSlideBackFrom(...)` returns `true`, so the gesture
  is not edge-limited by default.
- In the root-stack case (`stackSize == 1`), a qualifying horizontal swipe is routed
  to `DrawerController.prepare()` and `DrawerController.translate()`. The opening
  direction is rightward in LTR and leftward in RTL.
- Therefore the current native drawer gesture genuinely conflicts with a right/left
  card swipe across most of the Timeline surface. Merely putting an edge zone inside
  the card recognizer is not enough: the root navigation recognizer currently claims
  the gesture first.

**Proposed narrow fix:** while Timeline is the active top-level tab, have
`MainController.canSlideBackFrom(...)` allow the drawer gesture only when the initial
pointer is inside the logical START edge strip (provisionally 24dp). Outside that strip,
the root navigation controller declines the gesture and the Timeline card may own it.
When All Chats is active, preserve the native `canSlideBackFrom` behavior unchanged.
The existing drawer still opens by tapping its hamburger control. The outer
Timeline/All Chats switch remains tap-only; the existing inner folder ViewPager remains
untouched inside All Chats.

This is a source-grounded integration design, not yet patched or runtime-verified.

## Local validation

The pure Java arbitration core was compiled with `javac -Xlint:all -Werror` and its
executable regression suite completed successfully:
`PASS: 21 gesture arbitration assertions`.

This result covers only the platform-neutral arbitration model. It does not prove
Android ViewGroup interception, Drawer integration, RecyclerView nested scrolling,
TGX preview lifecycle, actual TDLib read receipts, or media viewer runtime behavior.

## Next proof gate

Before any production integration:
1. [x] Create a disposable Android ViewGroup/ScrollView dispatch harness, separate from TGX and MainController.
2. Run pointer-sequence tests on device/emulator in LTR and RTL; this remains pending.
3. Verify the real TGX Drawer edge, card swipe, outer tab taps, and native All Chats folder pager cannot claim the same gesture.
4. Verify TGX tap-to-message and native long-press preview preserve the original behavior.
5. Verify standard photo/video opening and closing does not change unread state.
6. Verify view-once/secret media behavior is explicitly documented and follows Telegram.
7. Only then consider a narrow integration patch. No APK build without separate approval.

## Disposable Android dispatch harness

A standalone Android app now lives in `spike/timeline/android-harness/`. It is deliberately separate from the Telegram Dot app and uses a different application ID (`org.telegramx.dot.timelineprobe`).

It exercises Android's real `ViewGroup.onInterceptTouchEvent` / child dispatch path with:
- a vertically scrollable card surface;
- a native Android long-click placeholder;
- a media-control child and an RTL/LTR toggle that must be excluded from card swipes;
- edge-origin drawer classification and card swipe classification;
- visible probe labels for MARK_READ / REMOVE / DRAWER events.

**Safety boundary:** these labels are simulated only. The harness has no Telegram, TDLib, chat, message, notification, or read-receipt dependency. It cannot change any real unread state. The long-click is an Android placeholder, not TGX's Force Touch preview. The drawer event is a classification result, not the actual TGX drawer.

Open `spike/timeline/android-harness/` as a separate Android Studio project, allow Gradle sync, then run the `app` configuration on an emulator or device. Test both layout directions, both card swipe directions, the reserved drawer edge, vertical scrolling, long press, taps, media-control taps, short swipes, and cancellation/multi-touch. No APK was built as part of this change.

Passing this harness is only an Android dispatch proof. It does not prove TGX's `NavigationGestureController`, `MainController.canSlideBackFrom`, RecyclerView nested scrolling, message preview lifecycle, media viewer, or TDLib read behavior. Those remain separate integration/runtime gates.
