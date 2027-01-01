#!/usr/bin/env python3
"""Apply scoped Telegram Dot resource and Canvas patches to the pinned TGX checkout."""
from pathlib import Path
import re
import shutil

patches = [
    (
        "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
        "    final float editFactor = inEditModeAnimator.getFloatValue();\n\n    if (sendScale > 0f) {",
        "    final float editFactor = inEditModeAnimator.getFloatValue();\n\n    if (sendScale > 0f) {\n      final float halfButtonSize = Screen.dpf(20f);\n      final float buttonRadius = Screen.dpf(11f);\n      final int backgroundColor = ColorUtils.color((int) (255f * sendScale), Theme.getColor(ColorId.fillingPressed));\n      c.drawRoundRect(cx - halfButtonSize, cy - halfButtonSize, cx + halfButtonSize, cy + halfButtonSize, buttonRadius, buttonRadius, Paints.fillingPaint(backgroundColor));\n    }\n\n    if (sendScale > 0f) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
        "  public boolean onTouchEvent (MotionEvent event) {\n    return Views.onTouchEvent(this, event) && super.onTouchEvent(event);\n  }",
        "  public boolean onTouchEvent (MotionEvent event) {\n    int action = event.getActionMasked();\n    if (action == MotionEvent.ACTION_DOWN) {\n      animate().cancel();\n      animate().scaleX(0.96f).scaleY(0.96f).setDuration(100L).setInterpolator(new android.view.animation.DecelerateInterpolator());\n    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {\n      animate().cancel();\n      animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(new android.view.animation.DecelerateInterpolator());\n    }\n    return Views.onTouchEvent(this, event) && super.onTouchEvent(event);\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
        "final Paint paint = Paints.getSendButtonPaint();",
        "final Paint paint = PorterDuffPaint.get(ColorId.icon);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
        "final int sourceAlpha = Color.alpha(Theme.chatSendButtonColor());",
        "final int sourceAlpha = Color.alpha(Theme.getColor(ColorId.icon));"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
        "final int activeColor = ColorUtils.color((int) (255f * editScaleFactor), Theme.chatSendButtonColor());",
        "final int activeColor = ColorUtils.color((int) (255f * editScaleFactor), Theme.getColor(ColorId.icon));"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
        "final int color = ColorUtils.color((int) (255f * editScaleFactor), ColorUtils.fromToArgb(Theme.iconLightColor(), Theme.chatSendButtonColor(), activeFactor));",
        "final int color = ColorUtils.color((int) (255f * editScaleFactor), Theme.getColor(ColorId.icon));"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
        "final int inactiveColor = ColorUtils.color((int) (255f * editScaleFactor), Theme.iconLightColor());",
        "final int inactiveColor = ColorUtils.color((int) (255f * editScaleFactor), Theme.getColor(ColorId.icon));"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "areScheduled ? R.drawable.dotvhs_baseline_send_schedule_24 : R.drawable.deproko_baseline_send_24",
        "areScheduled ? R.drawable.dot_baseline_send_schedule_24 : R.drawable.dot_baseline_send_24"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
        "sendIcon = Drawables.get(getResources(), R.drawable.deproko_baseline_send_24);",
        "sendIcon = Drawables.get(getResources(), R.drawable.dot_baseline_send_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
        "micIcon = Drawables.get(getResources(), R.drawable.deproko_baseline_msg_voice_24);",
        "micIcon = Drawables.get(getResources(), R.drawable.dot_baseline_msg_voice_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
        "videoIcon = Drawables.get(getResources(), R.drawable.deproko_baseline_msg_video_24);",
        "videoIcon = Drawables.get(getResources(), R.drawable.dot_baseline_msg_video_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
        "searchIcon = Drawables.get(getResources(), R.drawable.baseline_search_24);",
        "searchIcon = Drawables.get(getResources(), R.drawable.dot_baseline_search_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/EmojiLayout.java",
        "return isMessage ? R.drawable.deproko_baseline_insert_emoticon_26 : R.drawable.baseline_emoticon_outline_24;",
        "return isMessage ? R.drawable.dot_baseline_emoji_24 : R.drawable.baseline_emoticon_outline_24;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/widget/EmojiLayout.java",
        "return section == EmojiMediaType.GIF ? R.drawable.deproko_baseline_gif_24 : R.drawable.deproko_baseline_insert_sticker_26;",
        "return section == EmojiMediaType.GIF ? R.drawable.dot_baseline_gif_24 : R.drawable.dot_baseline_sticker_24;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "emojiButton.setImageResource(R.drawable.baseline_keyboard_24);",
        "emojiButton.setImageResource(R.drawable.dot_baseline_keyboard_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "emojiButton.setImageResource(R.drawable.baseline_direction_arrow_down_24);",
        "emojiButton.setImageResource(R.drawable.dot_baseline_chevron_down_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "mediaButton.setImageResource(R.drawable.deproko_baseline_attach_26);",
        "mediaButton.setImageResource(R.drawable.dot_baseline_attach_26);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "cameraButton.setImageResource(R.drawable.deproko_baseline_camera_26);",
        "cameraButton.setImageResource(R.drawable.dot_baseline_camera_26);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/Waveform.java",
        "    public void draw (Canvas c, int startX, float centerY, Paint paint) {\n      float height = minimumHeight + heightDiff;\n      rect.left = startX;\n      rect.top = centerY - height;\n      rect.bottom = centerY + height;\n      rect.right = startX + width;\n      c.drawRoundRect(rect, radius, radius, paint);\n    }",
        "    public void draw (Canvas c, int startX, float centerY, Paint paint) {\n      float height = minimumHeight + heightDiff;\n      rect.left = startX;\n      rect.top = centerY - height;\n      rect.bottom = centerY + height;\n      rect.right = startX + width;\n      c.drawRect(rect, paint);\n    }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/Waveform.java",
        "      }\n    }\n  }\n\n  public int getHeight () {",
        "      }\n    }\n    if (mode == MODE_BITMAP && !hideActive && chunks != null && currentWidth > 0) {\n      float markerX = startX + Math.max(0f, Math.min(1f, progress)) * currentWidth;\n      float markerHalfWidth = Screen.dpf(0.75f);\n      float markerHalfHeight = Screen.dpf(5f);\n      rect.set(markerX - markerHalfWidth, centerY - markerHalfHeight, markerX + markerHalfWidth, centerY + markerHalfHeight);\n      c.drawRect(rect, Paints.fillingPaint(Theme.getColor(ColorId.textNegative)));\n    }\n  }\n\n  public int getHeight () {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "      } else if (isFailed()) {\n        // TODO failure icon\n      } else if (shouldShowTicks() && getViewCountMode() != VIEW_COUNT_MAIN) {",
        "      } else if (isFailed()) {\n        float dotSize = Screen.dp(4f);\n        float dotX = viewsX + Screen.dp(10f);\n        float dotY = pTicksTop - Screen.dp(Icons.TICKS_SHIFT_Y) + Screen.dp(10f);\n        c.drawRect(dotX, dotY, dotX + dotSize, dotY + dotSize, Paints.fillingPaint(Theme.getColor(ColorId.textNegative)));\n      } else if (shouldShowTicks() && getViewCountMode() != VIEW_COUNT_MAIN) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "      if (isFailed) {\n        // TODO failure icon\n      } else if (isSending) {",
        "      if (isFailed) {\n        float dotSize = Screen.dp(4f);\n        float dotX = startX - Screen.dp(Icons.TICKS_SHIFT_X) + Screen.dp(10f);\n        float dotY = top - Screen.dp(Icons.TICKS_SHIFT_Y) + Screen.dp(10f);\n        c.drawRect(dotX, dotY, dotX + dotSize, dotY + dotSize, Paints.fillingPaint(Theme.getColor(ColorId.textNegative)));\n      } else if (isSending) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "backButton.setIcon(R.drawable.baseline_arrow_back_24, animated, false);",
        "backButton.setIcon(R.drawable.dot_baseline_arrow_back_24, animated, false);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "backButton.setIcon(R.drawable.baseline_arrow_back_24, false, false);",
        "backButton.setIcon(R.drawable.dot_baseline_arrow_back_24, false, false);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "      inputView = new InputView(context, tdlib, this) {\n        @Override\n        protected void onMeasure",
        "      inputView = new InputView(context, tdlib, this) {\n        @Override\n        protected void onDraw (Canvas c) {\n          float inset = Screen.dp(50f);\n          float verticalInset = Screen.dp(5f);\n          float radius = Screen.dp(10f);\n          c.drawRoundRect(inset, verticalInset, getMeasuredWidth() - inset, getMeasuredHeight() - verticalInset, radius, radius, Paints.fillingPaint(Theme.getColor(ColorId.fillingPressed)));\n          super.onDraw(c);\n        }\n\n        @Override\n        protected void onMeasure"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "      ViewSupport.setThemedBackground(inputView, ColorId.filling, this);",
        "      ViewSupport.setThemedBackground(inputView, ColorId.filling, this);\n      addThemeInvalidateListener(inputView);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "Drawables.draw(c, unread ? Icons.getSingleTick(ColorId.ticks) : Icons.getDoubleTick(ColorId.ticksRead), viewsX, pTicksTop - Screen.dp(Icons.TICKS_SHIFT_Y), unread ? Paints.getTicksPaint() : Paints.getTicksReadPaint());",
        "Drawables.draw(c, unread ? Icons.getSingleTick(ColorId.ticks) : Icons.getDoubleTick(ColorId.ticks), viewsX, pTicksTop - Screen.dp(Icons.TICKS_SHIFT_Y), Paints.getTicksPaint());"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "      ticksPaint = Paints.getBubbleTicksPaint();\n      ticksReadPaint = Paints.getBubbleTicksReadPaint();",
        "      ticksPaint = Paints.getTicksPaint();\n      ticksReadPaint = Paints.getTicksPaint();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "        boolean unread = isUnread() && !noUnread();\n        Drawables.draw(c, unread ? Icons.getSingleTick(iconColorId) : Icons.getDoubleTick(iconColorId), startX - Screen.dp(Icons.TICKS_SHIFT_X), top - Screen.dp(Icons.TICKS_SHIFT_Y), unread ? ticksPaint : ticksReadPaint);",
        "        boolean unread = isUnread() && !noUnread();\n        int ticksColorId = isWhite ? iconColorId : ColorId.ticks;\n        Drawables.draw(c, unread ? Icons.getSingleTick(ticksColorId) : Icons.getDoubleTick(ticksColorId), startX - Screen.dp(Icons.TICKS_SHIFT_X), top - Screen.dp(Icons.TICKS_SHIFT_Y), unread ? ticksPaint : ticksReadPaint);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
        "Drawables.drawRtl(c, unread ? Icons.getSingleTick(ColorId.ticks) : Icons.getDoubleTick(ColorId.ticks), iconX, y - Screen.dp(Icons.TICKS_SHIFT_Y), unread ? Paints.getTicksPaint() : Paints.getTicksReadPaint(), viewWidth, rtl);",
        "Drawables.drawRtl(c, unread ? Icons.getSingleTick(ColorId.ticks) : Icons.getDoubleTick(ColorId.ticks), iconX, y - Screen.dp(Icons.TICKS_SHIFT_Y), Paints.getTicksPaint(), viewWidth, rtl);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationManager.java",
        "  private void playOutgoingSound () {",
        "  private int getDotSoundOrFallback (String resourceName, @RawRes int fallback) {\n    Context context = UI.getAppContext();\n    int resourceId = context.getResources().getIdentifier(resourceName, \"raw\", context.getPackageName());\n    return resourceId != 0 ? resourceId : fallback;\n  }\n\n  private void playOutgoingSound () {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationManager.java",
        "  private void playOutgoingSound () {\n    if (areInAppChatSoundsEnabled()) {",
        "  public void playDotUiSound (String resourceName, @RawRes int fallback) {\n    if (areInAppChatSoundsEnabled()) {\n      playSound(getDotSoundOrFallback(resourceName, fallback), 100);\n    }\n  }\n\n  private void playOutgoingSound () {\n    if (areInAppChatSoundsEnabled()) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationManager.java",
        "if (audioManager() == null || Recorder.instance().isRecording()) {",
        "if (audioManager() == null || (Recorder.instance().isRecording() && soundResource != getDotSoundOrFallback(\"dot_mech_voice_start\", R.raw.sound_out) && soundResource != getDotSoundOrFallback(\"dot_mech_voice_stop\", R.raw.sound_in))) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGReactions.java",
        "import org.thunderdog.challegram.telegram.Tdlib;",
        "import org.thunderdog.challegram.telegram.Tdlib;\nimport org.thunderdog.challegram.R;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGReactions.java",
        "    boolean hasReaction = !hasReaction(reactionType);\n    if (hasReaction) {",
        "    boolean hasReaction = !hasReaction(reactionType);\n    tdlib.notifications().playDotUiSound(\"dot_mech_reaction\", R.raw.sound_out);\n    if (hasReaction) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/player/RecordAudioVideoController.java",
        "  private int currentRecording;\n  private int roundCloseMode;",
        "  private int currentRecording;\n  private boolean dotVoiceSoundStarted;\n  private int roundCloseMode;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/player/RecordAudioVideoController.java",
        "      } else {\n        startTimers(SystemClock.uptimeMillis());\n      }",
        "      } else {\n        if (currentRecording == RECORD_MODE_AUDIO && !dotVoiceSoundStarted && tdlib != null) {\n          dotVoiceSoundStarted = true;\n          tdlib.notifications().playDotUiSound(\"dot_mech_voice_start\", R.raw.sound_out);\n        }\n        startTimers(SystemClock.uptimeMillis());\n      }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/player/RecordAudioVideoController.java",
        "    this.currentRecording = RECORD_MODE_NONE;\n    stopTimers();",
        "    if (currentRecording == RECORD_MODE_AUDIO && dotVoiceSoundStarted && tdlib != null) {\n      tdlib.notifications().playDotUiSound(\"dot_mech_voice_stop\", R.raw.sound_in);\n      dotVoiceSoundStarted = false;\n    }\n    this.currentRecording = RECORD_MODE_NONE;\n    stopTimers();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationManager.java",
        "playSound(R.raw.sound_out, 100);",
        "playSound(getDotSoundOrFallback(\"dot_mech_send\", R.raw.sound_out), 100);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationManager.java",
        "playSound(R.raw.sound_in, 500);",
        "playSound(getDotSoundOrFallback(\"dot_mech_receive\", R.raw.sound_in), 500);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationChannelGroup.java",
        "    if (sound != null) {\n      channel.setSound(sound.isEmpty() ? null : Uri.parse(sound), null);\n    }",
        "    if (sound != null) {\n      channel.setSound(sound.isEmpty() ? null : Uri.parse(sound), null);\n    }\n    if (sound == null) {\n      // New channels use Dot's notification sound when the asset is installed.\n      // Existing Android channel choices and explicit custom URIs are left untouched.\n      Context context = UI.getAppContext();\n      int dotSound = context.getResources().getIdentifier(\"dot_mech_notify\", \"raw\", context.getPackageName());\n      if (dotSound != 0) {\n        channel.setSound(Uri.parse(\"android.resource://\" + context.getPackageName() + \"/raw/dot_mech_notify\"), null);\n      }\n    }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "  private OverlayButtonWrap composeWrap;\n",
        "  private OverlayButtonWrap composeWrap;\n  private DotTimelineHomeOverlay dotTimelineHomeOverlay;\n  private boolean dotTimelineSelected;\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "  protected View onCreateView (Context context) {\n    initPagerSections();\n    return super.onCreateView(context);\n  }",
        "  protected View onCreateView (Context context) {\n    initPagerSections();\n    View view = super.onCreateView(context);\n    if (dotTimelineHomeOverlay != null) {\n      dotTimelineHomeOverlay.destroy();\n      dotTimelineHomeOverlay = null;\n    }\n    dotTimelineHomeOverlay = DotTimelineHomeOverlay.install(this, (FrameLayoutFix) view, mainWrap, composeWrap);\n    return view;\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "  public void destroy () {\n    super.destroy();",
        "  public void destroy () {\n    if (dotTimelineHomeOverlay != null) {\n      dotTimelineHomeOverlay.destroy();\n      dotTimelineHomeOverlay = null;\n    }\n    super.destroy();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "  @Override\n  protected void onBottomInsetChanged (int extraBottomInset, int extraBottomInsetWithoutIme, boolean isImeInset) {",
        "  public void setDotTimelineSelected (boolean selected) {\n    if (dotTimelineSelected == selected) return;\n    dotTimelineSelected = selected;\n    if (!selected) {\n      ensureDotTimelineCurrentPageFocused();\n    }\n  }\n\n  private void ensureDotTimelineCurrentPageFocused () {\n    if (!dotTimelineSelected && isFocused() && getAttachState()) {\n      ViewController<?> current = getCurrentPagerItem();\n      if (current != null && current.getAttachState() && !current.isFocused()) {\n        current.onFocus();\n      }\n    }\n  }\n\n  @Override\n  protected void onBottomInsetChanged (int extraBottomInset, int extraBottomInsetWithoutIme, boolean isImeInset) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "  public void onFocus () {\n    super.onFocus();\n    // FIXME check tdlib.isUnauthorized()",
        "  public void onFocus () {\n    super.onFocus();\n    ensureDotTimelineCurrentPageFocused();\n    if (dotTimelineHomeOverlay != null) dotTimelineHomeOverlay.setHomeVisible(true);\n    // FIXME check tdlib.isUnauthorized()"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "    if (!super.canSlideBackFrom(navigationController, x, y)) {\n      return false;\n    }\n    if (headerCell != null) {",
        "    if (!super.canSlideBackFrom(navigationController, x, y)) {\n      return false;\n    }\n    if (dotTimelineSelected) {\n      int edge = Screen.dp(24f);\n      View root = getWrapUnchecked();\n      int width = root != null && root.getWidth() > 0\n        ? root.getWidth() : context().getResources().getDisplayMetrics().widthPixels;\n      return Lang.rtl() ? x >= width - edge : x <= edge;\n    }\n    if (headerCell != null) {"
    ),

    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java",
        "  private final MessagesController controller;\n  private final Tdlib tdlib;",
        "  private final MessagesController controller;\n  private final Tdlib tdlib;\n  private boolean dotTimelineReadOnlyRendering;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java",
        "  public void release () {\n    controller.context().removePasscodeListener(this);\n  }",
        "  public void release () {\n    controller.context().removePasscodeListener(this);\n  }\n\n  /** Configures native message rendering without opening a chat or attaching a read viewport. */\n  public void configureForTimelineRendering (TdApi.Chat chat) {\n    if (chat == null) throw new IllegalArgumentException(\"chat == null\");\n    dotTimelineReadOnlyRendering = true;\n    loader.setChatForTimelineRendering(chat);\n    if (adapter == null) adapter = new MessagesAdapter(controller.context(), this, controller);\n    adapter.setChatType(chat.type);\n    useReactionBubblesValue = checkReactionBubbles();\n  }\n\n  /** Releases only resources acquired by the read-only Timeline rendering context. */\n  public void destroyForTimelineRendering () {\n    if (!dotTimelineReadOnlyRendering) return;\n    unsubscribeFromUpdates();\n    tdlib.settings().removePinnedMessageDismissListener(this);\n    clearHeaderMessage();\n    loader.destroyForTimelineRendering();\n    release();\n    dotTimelineReadOnlyRendering = false;\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "  public final boolean hasDate () {\n    return (flags & FLAG_SHOW_DATE) != 0;\n  }",
        "  public final boolean hasDate () {\n    return (flags & FLAG_SHOW_DATE) != 0;\n  }\n\n  /** Removes the date separator when a message is rendered as an independent Timeline row. */\n  public final void clearTimelineDateBadge () {\n    flags &= ~FLAG_SHOW_DATE;\n    if ((flags & FLAG_LAYOUT_BUILT) != 0) {\n      height = computeHeight();\n    }\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessagesLoader.java",
        "  public void setChat (@Nullable TdApi.Chat chat, @Nullable ThreadInfo messageThread, @Nullable TdApi.MessageTopic topicId, int mode, TdApi.SearchMessagesFilter filter) {\n    this.chat = chat;\n    this.messageThread = messageThread;\n    this.topicId = topicId;\n    this.specialMode = mode;\n    this.searchFilter = filter;\n    this.messageSource = newMessageSource();\n    recycleMessageViewer();\n    this.viewport = tdlib.messageViewer().createViewport(messageSource, manager.controller());\n  }",
        "  public void setChat (@Nullable TdApi.Chat chat, @Nullable ThreadInfo messageThread, @Nullable TdApi.MessageTopic topicId, int mode, TdApi.SearchMessagesFilter filter) {\n    this.chat = chat;\n    this.messageThread = messageThread;\n    this.topicId = topicId;\n    this.specialMode = mode;\n    this.searchFilter = filter;\n    this.messageSource = newMessageSource();\n    recycleMessageViewer();\n    this.viewport = tdlib.messageViewer().createViewport(messageSource, manager.controller());\n  }\n\n  /** Sets only the metadata required by native Timeline rendering; deliberately creates no viewport. */\n  public void setChatForTimelineRendering (@Nullable TdApi.Chat chat) {\n    reuse();\n    recycleMessageViewer();\n    this.chat = chat;\n    this.messageThread = null;\n    this.topicId = null;\n    this.specialMode = SPECIAL_MODE_NONE;\n    this.searchFilter = null;\n    this.messageSource = new TdApi.MessageSourceHistoryPreview();\n  }\n\n  /** Releases Timeline-only loader state without opening or closing a chat. */\n  public void destroyForTimelineRendering () {\n    reuse();\n    recycleMessageViewer();\n    this.chat = null;\n    this.messageThread = null;\n    this.topicId = null;\n    this.specialMode = SPECIAL_MODE_NONE;\n    this.searchFilter = null;\n    this.messageSource = null;\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java",
        "  public boolean useBubbles () {\n    TdlibSettingsManager settings = controller().tdlib().settings();\n    return (loader.isChannel() ? !settings.forcePlainModeInChannels() : settings.useBubbles()) || controller.inWallpaperMode();\n  }",
        "  public boolean useBubbles () {\n    if (dotTimelineReadOnlyRendering) return false;\n    TdlibSettingsManager settings = controller().tdlib().settings();\n    return (loader.isChannel() ? !settings.forcePlainModeInChannels() : settings.useBubbles()) || controller.inWallpaperMode();\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java",
        "  public boolean readMessagesDisabled () {\n    return controller.isInForceTouchMode() || Settings.instance().dontReadMessages();\n  }",
        "  public boolean readMessagesDisabled () {\n    return dotTimelineReadOnlyRendering || controller.isInForceTouchMode() || Settings.instance().dontReadMessages();\n  }\n\n  public boolean isDotTimelineReadOnlyRendering () {\n    return dotTimelineReadOnlyRendering;\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java",
        "  public void onMessageHeightChanged (final long chatId, final long messageId, final int oldHeight, final int newHeight) {\n    final long playingRoundVideoId",
        "  public void onMessageHeightChanged (final long chatId, final long messageId, final int oldHeight, final int newHeight) {\n    if (dotTimelineReadOnlyRendering || manager == null) return;\n    final long playingRoundVideoId"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java",
        "  public int getRecyclerHeight () {\n    int height = manager.getHeight();",
        "  public int getRecyclerHeight () {\n    if (manager == null) return controller.makeGuessAboutHeight();\n    int height = manager.getHeight();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "  protected final void highlightOtherMessage (MessageId messageId) {\n    manager.controller().highlightMessage(messageId, toMessageId());\n  }",
        "  protected final void highlightOtherMessage (MessageId messageId) {\n    // Timeline rows use a read-only manager without a RecyclerView layout manager.\n    // Do not route in-message reply links through the live chat scroll controller.\n    if (manager.isDotTimelineReadOnlyRendering()) return;\n    manager.controller().highlightMessage(messageId, toMessageId());\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java",
        "        if (msg.allowLongPress(touchX, touchY)) {\n          postLongPress();\n        } else {",
        "        if (msg.allowLongPress(touchX, touchY) && !msg.manager().isDotTimelineReadOnlyRendering()) {\n          postLongPress();\n        } else {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "  public void onBlur () {\n    super.onBlur();\n    if (composeWrap != null) {",
        "  public void onBlur () {\n    super.onBlur();\n    if (dotTimelineHomeOverlay != null) dotTimelineHomeOverlay.setHomeVisible(false);\n    if (composeWrap != null) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "      case ANIMATOR_REVEAL: {\n        if (finalFactor == 0f) {\n          showCurrentCell();",
        "      case ANIMATOR_REVEAL: {\n        org.thunderdog.challegram.ui.DotTimelineHomeOverlay.setMediaViewerVisible(finalFactor == 1f);\n        if (finalFactor == 0f) {\n          showCurrentCell();"
    ),
    (
        "app/src/main/res/values/ids.xml",
        "</resources>",
        '  <item type="id" name="more_btn_dotLineToggle" />\n</resources>'
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ProfileController.java",
        "import org.thunderdog.challegram.telegram.Tdlib;",
        "import org.thunderdog.challegram.telegram.Tdlib;\nimport org.thunderdog.challegram.component.timeline.DotTimelineDismissStore;\nimport org.thunderdog.challegram.component.timeline.DotTimelineRepository;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ProfileController.java",
        "    showMore(ids.get(), strings.get(), 0);\n  }\n\n  private void showCommonMore () {",
        '    DotTimelineDismissStore dotStore = new DotTimelineDismissStore(context().getSharedPreferences("telegram_dot_timeline", Context.MODE_PRIVATE), tdlib.accountId());\n    boolean dotLineHidden = dotStore.isChatHidden(chatId);\n    ids.append(R.id.more_btn_dotLineToggle);\n    strings.append(dotLineHidden ? "Add to DotLine" : "Delete from DotLine");\n\n    showMore(ids.get(), strings.get(), 0);\n  }\n\n  private void showCommonMore () {'
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ProfileController.java",
        "    tdlib.ui().addDeleteChatOptions(getChatId(), ids, strings, false, true);",
        '    DotTimelineDismissStore dotStore = new DotTimelineDismissStore(context().getSharedPreferences("telegram_dot_timeline", Context.MODE_PRIVATE), tdlib.accountId());\n    boolean dotLineHidden = dotStore.isChatHidden(getChatId());\n    ids.append(R.id.more_btn_dotLineToggle);\n    strings.append(dotLineHidden ? "Add to DotLine" : "Delete from DotLine");\n\n    tdlib.ui().addDeleteChatOptions(getChatId(), ids, strings, false, true);'
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ProfileController.java",
        "  @Override\n  public void onMoreItemPressed (int id) {",
        '  private void toggleDotLineExclusion () {\n    DotTimelineDismissStore store = new DotTimelineDismissStore(context().getSharedPreferences("telegram_dot_timeline", Context.MODE_PRIVATE), tdlib.accountId());\n    boolean hide = !store.isChatHidden(getChatId());\n    store.setChatHidden(getChatId(), hide);\n    DotTimelineRepository.setChatDismissedForAccount(tdlib.accountId(), getChatId(), hide);\n    UI.showToast(hide ? "Removed from DotLine" : "Added to DotLine", Toast.LENGTH_SHORT);\n  }\n\n  @Override\n  public void onMoreItemPressed (int id) {'
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ProfileController.java",
        "      case Mode.USER:\n      case Mode.SECRET: {\n        if (userFull != null && !tdlib.ui().handleProfileMore(this, id, user, userFull)) {",
        "      case Mode.USER:\n      case Mode.SECRET: {\n        if (id == R.id.more_btn_dotLineToggle) {\n          toggleDotLineExclusion();\n        } else if (userFull != null && !tdlib.ui().handleProfileMore(this, id, user, userFull)) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ProfileController.java",
        "      case Mode.SUPERGROUP:\n      case Mode.CHANNEL:\n      case Mode.GROUP: {\n        if (id == R.id.more_btn_addMember) {",
        "      case Mode.SUPERGROUP:\n      case Mode.CHANNEL:\n      case Mode.GROUP: {\n        if (id == R.id.more_btn_dotLineToggle) {\n          toggleDotLineExclusion();\n        } else if (id == R.id.more_btn_addMember) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationStyle.java",
        '      .setSmallIcon(R.mipmap.app_notification)\n      .setContentText(textContent)',
        '      .setSmallIcon(R.drawable.dot_notification_small)\n      .setContentText(textContent)'
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationStyle.java",
        '    b.setSmallIcon(R.mipmap.app_notification);\n    b.setWhen(timeMs);',
        '    b.setSmallIcon(R.drawable.dot_notification_small);\n    b.setWhen(timeMs);'
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java",
        "icons.append(R.drawable.baseline_reply_24);",
        "icons.append(R.drawable.dot_baseline_reply_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java",
        "icons.append(R.drawable.baseline_forward_24);",
        "icons.append(R.drawable.dot_baseline_forward_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java",
        "icons.append(R.drawable.deproko_baseline_pin_24);",
        "icons.append(R.drawable.dot_baseline_pin_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java",
        "icons.append(R.drawable.deproko_baseline_pin_undo_24);",
        "icons.append(R.drawable.dot_baseline_pin_undo_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java",
        "icons.append(R.drawable.baseline_edit_24);",
        "icons.append(R.drawable.dot_baseline_edit_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java",
        "icons.append(R.drawable.baseline_delete_24);",
        "icons.append(R.drawable.dot_baseline_delete_24);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java",
        "R.drawable.baseline_reply_24",
        "R.drawable.dot_baseline_reply_24"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java",
        "R.drawable.baseline_edit_24",
        "R.drawable.dot_baseline_edit_24"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java",
        "R.drawable.baseline_delete_24",
        "R.drawable.dot_baseline_delete_24"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java",
        "R.drawable.baseline_forward_24",
        "R.drawable.dot_baseline_forward_24"
    ),

    (
        "app/src/main/java/org/thunderdog/challegram/component/attach/MediaLayout.java",
        "new MediaBottomBar.BarItem(R.drawable.baseline_location_on_24, R.string.Location, ColorId.attachLocation, Screen.dp(1f)),\n            new MediaBottomBar.BarItem(R.drawable.baseline_image_24, R.string.Gallery, ColorId.attachPhoto),",
        "new MediaBottomBar.BarItem(R.drawable.baseline_location_on_24, R.string.Location, ColorId.attachLocation, Screen.dp(1f)),\n      new MediaBottomBar.BarItem(R.drawable.dot_baseline_gallery_24, R.string.Gallery, ColorId.attachPhoto),"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/attach/MediaLayout.java",
        "new MediaBottomBar.BarItem(R.drawable.baseline_insert_drive_file_24, R.string.File, ColorId.attachFile),\n            new MediaBottomBar.BarItem(R.drawable.baseline_image_24, R.string.Gallery, ColorId.attachPhoto),",
        "new MediaBottomBar.BarItem(R.drawable.baseline_insert_drive_file_24, R.string.File, ColorId.attachFile),\n      new MediaBottomBar.BarItem(R.drawable.dot_baseline_gallery_24, R.string.Gallery, ColorId.attachPhoto),"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "TD.findFolderIcon(chatFolderInfo.icon, R.drawable.baseline_folder_24)",
        "TD.findFolderIcon(chatFolderInfo.icon, R.drawable.dot_baseline_folder_24)"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/navigation/DrawerController.java",
        "new ListItem(ListItem.TYPE_DRAWER_ITEM, R.id.btn_settings, R.drawable.baseline_settings_24, R.string.Settings)",
        "new ListItem(ListItem.TYPE_DRAWER_ITEM, R.id.btn_settings, R.drawable.dot_baseline_settings_24, R.string.Settings)"
    ),
  (
    "app/src/main/java/org/thunderdog/challegram/tool/DrawAlgorithms.java",
    "      if (rectF.width() == rectF.height()) {\n        if (haveOutline) {\n          if (outlineColor == fillingColor) {\n            c.drawCircle(cx, cy, fillingRadius + outlineWidth, Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n          } else if (Color.alpha(outlineColor) == 0xFF && Color.alpha(fillingColor) == 0xFF && backgroundAlpha == 1f) {\n            c.drawCircle(cx, cy, fillingRadius + outlineWidth, Paints.fillingPaint(outlineColor));\n            c.drawCircle(cx, cy, fillingRadius, Paints.fillingPaint(fillingColor));\n          } else {\n            if (haveFilling) {\n              c.drawCircle(cx, cy, fillingRadius, Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n            }\n            c.drawCircle(cx, cy, outlineRadius, Paints.getCounterOutlinePaint(outlineWidth, ColorUtils.alphaColor(backgroundAlpha, outlineColor)));\n          }\n        } else if (haveFilling) {\n          c.drawCircle(cx, cy, fillingRadius, Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n        }\n      } else {\n        if (haveOutline) {\n          if (outlineColor == fillingColor) {\n            if (outlineAffectsBackgroundSize) {\n              rectF.inset(-outlineWidth, -outlineWidth);\n            }\n            c.drawRoundRect(rectF, fillingRadius + outlineWidth, fillingRadius + outlineWidth, Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n          } else if (Color.alpha(outlineColor) == 0xFF && Color.alpha(fillingColor) == 0xFF && backgroundAlpha == 1f) {\n            if (outlineAffectsBackgroundSize) {\n              rectF.inset(-outlineWidth, -outlineWidth);\n            }\n            c.drawRoundRect(rectF, fillingRadius + outlineWidth, fillingRadius + outlineWidth, Paints.fillingPaint(outlineColor));\n            rectF.inset(outlineWidth, outlineWidth);\n            c.drawRoundRect(rectF, fillingRadius, fillingRadius, Paints.fillingPaint(fillingColor));\n          } else {\n            if (!outlineAffectsBackgroundSize) {\n              rectF.inset(outlineWidth, outlineWidth);\n            }\n            if (haveFilling) {\n              c.drawRoundRect(rectF, fillingRadius, fillingRadius, Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n            }\n            rectF.inset(-outlineWidth * 0.5f, -outlineWidth * 0.5f);\n            c.drawRoundRect(rectF, outlineRadius, outlineRadius, Paints.getCounterOutlinePaint(outlineWidth, ColorUtils.alphaColor(backgroundAlpha, outlineColor)));\n          }\n        } else if (haveFilling) {\n          c.drawRoundRect(rectF, fillingRadius, fillingRadius, Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n        }\n      }",
    "      {\n        if (haveOutline) {\n          if (outlineColor == fillingColor) {\n            if (outlineAffectsBackgroundSize) {\n              rectF.inset(-outlineWidth, -outlineWidth);\n            }\n            c.drawRoundRect(rectF, Math.min(fillingRadius + outlineWidth, drawRectHeight * .60f), Math.min(fillingRadius + outlineWidth, drawRectHeight * .60f), Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n          } else if (Color.alpha(outlineColor) == 0xFF && Color.alpha(fillingColor) == 0xFF && backgroundAlpha == 1f) {\n            if (outlineAffectsBackgroundSize) {\n              rectF.inset(-outlineWidth, -outlineWidth);\n            }\n            c.drawRoundRect(rectF, Math.min(fillingRadius + outlineWidth, drawRectHeight * .60f), Math.min(fillingRadius + outlineWidth, drawRectHeight * .60f), Paints.fillingPaint(outlineColor));\n            rectF.inset(outlineWidth, outlineWidth);\n            c.drawRoundRect(rectF, Math.min(fillingRadius, drawRectHeight * .60f), Math.min(fillingRadius, drawRectHeight * .60f), Paints.fillingPaint(fillingColor));\n          } else {\n            if (!outlineAffectsBackgroundSize) {\n              rectF.inset(outlineWidth, outlineWidth);\n            }\n            if (haveFilling) {\n              c.drawRoundRect(rectF, Math.min(fillingRadius, drawRectHeight * .60f), Math.min(fillingRadius, drawRectHeight * .60f), Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n            }\n            rectF.inset(-outlineWidth * 0.5f, -outlineWidth * 0.5f);\n            c.drawRoundRect(rectF, Math.min(outlineRadius, drawRectHeight * .60f), Math.min(outlineRadius, drawRectHeight * .60f), Paints.getCounterOutlinePaint(outlineWidth, ColorUtils.alphaColor(backgroundAlpha, outlineColor)));\n          }\n        } else if (haveFilling) {\n          c.drawRoundRect(rectF, Math.min(fillingRadius, drawRectHeight * .60f), Math.min(fillingRadius, drawRectHeight * .60f), Paints.fillingPaint(ColorUtils.alphaColor(backgroundAlpha, fillingColor)));\n        }\n      }"
  ),
]

# Use one rounded-square avatar radius throughout Telegram X surfaces.
patches.append((
    "app/src/main/java/org/thunderdog/challegram/loader/AvatarReceiver.java",
    "      return maxRadius * radiusFactor * (1f - fullScreen);",
    "      return maxRadius * 0.5f * (1f - fullScreen);"
))

# Keep Telegram X's native chat-list mute glyph unchanged.


patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "  @Override\n  protected boolean applyPlayerOffset (float factor, float top) {",
        "  @Override\n  protected boolean shouldApplyPlayerMargin () {\n    return false;\n  }\n\n  @Override\n  protected boolean applyPlayerOffset (float factor, float top) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
        "    boolean result = super.applyPlayerOffset(factor, top);\n    if (result) {",
        "    boolean result = super.applyPlayerOffset(factor, top);\n    if (mainWrap != null) {\n      ViewGroup.LayoutParams raw = mainWrap.getLayoutParams();\n      if (raw instanceof ViewGroup.MarginLayoutParams) {\n        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) raw;\n        int inset = Math.max(0, Math.round(top));\n        if (params.topMargin != inset || params.bottomMargin != 0) {\n          params.topMargin = inset;\n          params.bottomMargin = 0;\n          mainWrap.setLayoutParams(params);\n        }\n      }\n      mainWrap.setTranslationY(0f);\n    }\n    if (dotTimelineHomeOverlay != null) dotTimelineHomeOverlay.setPlayerInset(top);\n    if (result) {"
    ),
])

patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGChat.java",
        "  public boolean notificationsEnabled () {\n    if (isArchive()) {\n      TdlibCounter counter = tdlib.getCounter(ChatPosition.CHAT_LIST_ARCHIVE);\n      return counter.chatUnmutedCount > 0;\n    } else {\n      return tdlib.chatNotificationsEnabled(chat);\n    }\n  }",
        "  public boolean notificationsEnabled () {\n    if (isArchive()) {\n      TdlibCounter counter = tdlib.getCounter(ChatPosition.CHAT_LIST_ARCHIVE);\n      return counter.chatUnmutedCount > 0;\n    } else {\n      return tdlib.chatNotificationsEnabled(chat);\n    }\n  }\n\n  public boolean notificationsSoundEnabled () {\n    return !isArchive() && notificationsEnabled() && tdlib.notifications().isSoundEnabled(getChatId());\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java",
        "      final int separatorLeft = Screen.dp(72f);\n      final int separatorHeight = Math.max(1, Screen.dp(.5f, 3f));\n      final int separatorColor = Theme.separatorColor();\n      final float maxAlpha = Theme.getShadowDepth();",
        "      final float maxAlpha = Theme.getShadowDepth();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java",
        "                if (lineFactor != 0f) {\n                  final int color = ColorUtils.alphaColor(lineFactor, Theme.separatorColor());\n                  c.drawRect(0, top - separatorHeight, right, top, Paints.fillingPaint(color));\n                }",
        "                // Dot keeps the native section shadow without drawing a divider line."
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java",
        "                if (lineFactor != 0f) {\n                  final int color = ColorUtils.alphaColor(lineFactor, Theme.separatorColor());\n                  c.drawRect(0, top, right, top + separatorHeight, Paints.fillingPaint(color));\n                  c.drawRect(0, bottom - separatorHeight, right, bottom, Paints.fillingPaint(color));\n                }",
        "                // Dot keeps native pinned/archive spacing and shadows without divider lines."
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java",
        "      final int separatorLeft = Screen.dp(72f);\n",
        "      // Dot has no per-row divider inset.\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java",
        "          boolean needSeparator = true;\n",
        "          // Dot intentionally omits per-row separators.\n"

    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java",
        "                needSeparator = false;\n",
        "                // Native section gap remains; divider drawing is omitted.\n"

    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java",
        "          if (needSeparator) {\n            int separatorTop = view.getBottom() + offsetTop;\n            if (Lang.rtl()) {\n              c.drawRect(0, separatorTop, right - separatorLeft, separatorTop + separatorHeight, Paints.fillingPaint(separatorColor));\n            } else {\n              c.drawRect(separatorLeft, separatorTop, right, separatorTop + separatorHeight, Paints.fillingPaint(separatorColor));\n            }\n          }",
        "          // Dot uses spacing and contrast instead of per-row divider lines.\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
        "  public static final int DEFAULT_DARK_THEME = ThemeId.NIGHT_BLUE;\n  public static final int DEFAULT_LIGHT_THEME = ThemeId.CLASSIC;",
        "  public static final int DEFAULT_DARK_THEME = ThemeId.DOT_DARK;\n  public static final int DEFAULT_LIGHT_THEME = ThemeId.DOT_LIGHT;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
        "      case ThemeId.WHITE_BLACK:\n        return R.string.ThemeWhiteBlack;",
        "      case ThemeId.WHITE_BLACK:\n        return R.string.ThemeWhiteBlack;\n      case ThemeId.DOT_DARK:\n        return R.string.ThemeDotDark;\n      case ThemeId.DOT_LIGHT:\n        return R.string.ThemeDotLight;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
        "      ThemeId.BLACK_WHITE,\n      ThemeId.WHITE_BLACK,\n    } : new int[] {",
        "      ThemeId.BLACK_WHITE,\n      ThemeId.WHITE_BLACK,\n      ThemeId.DOT_DARK,\n      ThemeId.DOT_LIGHT,\n    } : new int[] {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
        "      ThemeId.NIGHT_BLUE,\n      ThemeId.NIGHT_BLACK\n    };",
        "      ThemeId.NIGHT_BLUE,\n      ThemeId.NIGHT_BLACK,\n      ThemeId.DOT_DARK,\n      ThemeId.DOT_LIGHT\n    };"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/theme/ThemeSet.java",
        "import org.thunderdog.challegram.theme.builtin.ThemeDefault;",
        "import org.thunderdog.challegram.theme.builtin.ThemeDefault;\nimport org.thunderdog.challegram.theme.builtin.ThemeDotDark;\nimport org.thunderdog.challegram.theme.builtin.ThemeDotLight;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/theme/ThemeSet.java",
        "      case ThemeId.BLACK_WHITE:\n        return new ThemeBlackWhite();",
        "      case ThemeId.BLACK_WHITE:\n        return new ThemeBlackWhite();\n      case ThemeId.DOT_DARK:\n        return new ThemeDotDark();\n      case ThemeId.DOT_LIGHT:\n        return new ThemeDotLight();"
    ),
    (
        "app/src/main/res/values/strings.xml",
        "</resources>",
        "  <string name=\"ThemeDotDark\">Dot Dark</string>\n  <string name=\"ThemeDotLight\">Dot Light</string>\n</resources>"
    )
])

# Dot built-in themes also need a preview swatch color; otherwise Settings > Themes
# throws from Theme.getCircleColorId when it encounters theme IDs 12 and 13.
patches.append((
    "app/src/main/java/org/thunderdog/challegram/theme/Theme.java",
    "      case ThemeId.WHITE_BLACK:\n        return ColorId.themeWhiteBlack;",
    "      case ThemeId.WHITE_BLACK:\n        return ColorId.themeWhiteBlack;\n      case ThemeId.DOT_DARK:\n        return ColorId.themeNightBlack;\n      case ThemeId.DOT_LIGHT:\n        return ColorId.themeWhiteBlack;"
))

patches.append((
    "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
    "    return Lang.getDate(getComparingDate(), TimeUnit.SECONDS);",
    "    return org.thunderdog.challegram.util.DotJalaliDate.format(getComparingDate(), Lang.getDate(getComparingDate(), TimeUnit.SECONDS));"
))

# Last-seen dates use the same display-only Jalali formatter as message date headers.
patches.append((
    "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
    "      String date;\n      if (fromYear == year) {\n        date = dateShort(c);\n      } else {\n        date = dateYearShort(c);\n      }\n      return getString(LangUtils.getRelativeDateForm(res, RelativeDateForm.DATE), date, time);",
    "      String date;\n      String fallbackDate = fromYear == year ? dateShort(c) : dateYearShort(c);\n      date = org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(unixTime), fallbackDate);\n      return getString(LangUtils.getRelativeDateForm(res, RelativeDateForm.DATE), date, time);"
))



# Convert central user-facing date formatters to Jalali display text. Unix values,
# comparisons, relative-time calculations and date-picker state remain untouched.
patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "  public static String getDate (long unixDate, TimeUnit unit) {\n    if (DateUtils.isThisYear(unixDate, unit)) {\n      return dateFull(unixDate, unit);\n    } else {\n      return dateYearFull(unixDate, unit);\n    }\n  }",
        "  public static String getDate (long unixDate, TimeUnit unit) {\n    String fallback = DateUtils.isThisYear(unixDate, unit) ? dateFull(unixDate, unit) : dateYearFull(unixDate, unit);\n    return org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(unixDate), fallback);\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "  public static String getUntilDate (long unixTime, TimeUnit unit) {\n    if (DateUtils.isToday(unixTime, unit)) {\n      return time(unixTime, unit);\n    } else if (DateUtils.isTomorrow(unixTime, unit)) {\n      return Lang.getString(R.string.format_tomorrow, time(unixTime, unit));\n    } else if (DateUtils.isThisYear(unixTime, unit)) {\n      return Lang.getString(R.string.format_dateTime, dateFull(unixTime, unit), time(unixTime, unit));\n    } else {\n      return Lang.getString(R.string.format_dateTime, dateYearFull(unixTime, unit), time(unixTime, unit));\n    }\n  }",
        "  public static String getUntilDate (long unixTime, TimeUnit unit) {\n    if (DateUtils.isToday(unixTime, unit)) {\n      return time(unixTime, unit);\n    } else if (DateUtils.isTomorrow(unixTime, unit)) {\n      return Lang.getString(R.string.format_tomorrow, time(unixTime, unit));\n    } else {\n      String fallback = DateUtils.isThisYear(unixTime, unit) ? dateFull(unixTime, unit) : dateYearFull(unixTime, unit);\n      String date = org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(unixTime), fallback);\n      return Lang.getString(R.string.format_dateTime, date, time(unixTime, unit));\n    }\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "  public static String getDateRange (long timeStart, long timeEnd, TimeUnit unit, boolean needTime) {\n    Formatter f = new Formatter(new StringBuilder(50), locale());\n    return android.text.format.DateUtils.formatDateRange(UI.getAppContext(), f, unit.toMillis(timeStart), unit.toMillis(timeEnd), (needTime ? android.text.format.DateUtils.FORMAT_ABBREV_ALL | android.text.format.DateUtils.FORMAT_SHOW_TIME : android.text.format.DateUtils.FORMAT_ABBREV_ALL)).toString();\n  }",
        "  public static String getDateRange (long timeStart, long timeEnd, TimeUnit unit, boolean needTime) {\n    String start = org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(timeStart), dateFull(timeStart, unit));\n    String end = org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(timeEnd), dateFull(timeEnd, unit));\n    String range = start.equals(end) ? start : start + \" – \" + end;\n    if (needTime) {\n      String startTime = time(timeStart, unit);\n      String endTime = time(timeEnd, unit);\n      range += startTime.equals(endTime) ? \" \" + startTime : \" \" + startTime + \" – \" + endTime;\n    }\n    return range;\n  }"
    )
])


# Jalali month/year labels and compact date/time stamps used by secondary screens.
patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "      if (DateUtils.isThisYear(unixTime, unit)) {\n        return dateFull(unixTime, unit);\n      } else {\n        return dateYearFull(unixTime, unit);\n      }",
        "      String fallback = DateUtils.isThisYear(unixTime, unit) ? dateFull(unixTime, unit) : dateYearFull(unixTime, unit);\n      return org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(unixTime), fallback);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "      return monthYearFull(unixTime, unit);",
        "      return org.thunderdog.challegram.util.DotJalaliDate.formatMonthYear(unit.toSeconds(unixTime), monthYearFull(unixTime, unit));"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "      return systemDate(unixTime, STYLE_SHORT, \"dd.MM.yyyy\");",
        "      return org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(time), systemDate(unixTime, STYLE_SHORT, \"dd.MM.yyyy\"));"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "      return systemDateTime(unixTime, STYLE_SHORT, STYLE_SHORT, UI.needAmPm() ? \"dd.MM.yyyy h:mm a\" : \"dd.MM.yyyy H:mm\");",
        "      return org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(time), systemDate(unixTime, STYLE_SHORT, \"dd.MM.yyyy\")) + \" \" + time(unixTime, unit);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
        "    return getString(R.string.format_timestamp, day, month, year, time(target));",
        "    return org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(time), systemDate(unixTime, STYLE_SHORT, \"dd.MM.yyyy\")) + \" \" + time(target);"
    )
])

# Even when native number shaping is enabled, date-only labels stay in Dot's
# transliterated Jalali format.
patches.append((
    "app/src/main/java/org/thunderdog/challegram/core/Lang.java",
    "    return getString(R.string.format_datestamp, day, month, year);",
    "    return org.thunderdog.challegram.util.DotJalaliDate.format(unit.toSeconds(time), getString(R.string.format_datestamp, day, month, year));"
))

# Dot bracket counters: enable the typographic treatment only for counters
# rendered in the chat list. Message statistics keep bracket text; only the
# unread count attached to the down-arrow button uses native Telegram styling.
patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "  private final boolean visibleIfZero;",
        "  private boolean dotBracketStyle;\n  private boolean dotBracketText;\n  private Boolean dotSoundEnabled;\n  private long dotLastCount;\n  private String dotLastTextRepresentation;\n  private final boolean visibleIfZero;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "  public void setMuted (boolean isMuted, boolean animated) {",
        "  public void setDotBracketStyle (boolean enabled) {\n    dotBracketStyle = enabled;\n    setDotBracketText(enabled);\n  }\n\n  public void setDotBracketText (boolean enabled) {\n    if (dotBracketText == enabled) return;\n    dotBracketText = enabled;\n    setCount(dotLastCount, isMuted(), dotLastTextRepresentation, false);\n  }\n\n  public void setDotSoundEnabled (@Nullable Boolean enabled) {\n    dotSoundEnabled = enabled;\n  }\n\n  public void setMuted (boolean isMuted, boolean animated) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "  public void setCount (long count, boolean muted, @Nullable String textRepresentation, boolean animated) {\n    if (animated",
        "  public void setCount (long count, boolean muted, @Nullable String textRepresentation, boolean animated) {\n    dotLastCount = count;\n    dotLastTextRepresentation = textRepresentation;\n    if (animated"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "      counter.setCounter(count, textRepresentation != null ? textRepresentation : Strings.buildCounter(count), animateChanges);",
        "      String displayText = textRepresentation != null ? textRepresentation : Strings.buildCounter(count);\n      counter.setCounter(count, dotBracketText ? \"[\" + displayText + \"]\" : displayText, animateChanges);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "  public float getWidth () {\n    return DrawAlgorithms.getCounterWidth(textSize, BitwiseUtils.hasFlag(flags, FLAG_NEED_BACKGROUND), counter, getDrawableWidth(), Screen.dp(backgroundPadding));\n  }",
        "  private float getDotTextSize () {\n    return dotBracketStyle ? textSize + 3f : textSize;\n  }\n\n  private boolean needCounterBackground () {\n    return !dotBracketStyle && BitwiseUtils.hasFlag(flags, FLAG_NEED_BACKGROUND);\n  }\n\n  public float getWidth () {\n    return DrawAlgorithms.getCounterWidth(getDotTextSize(), needCounterBackground(), counter, getDrawableWidth(), Screen.dp(backgroundPadding));\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "    return DrawAlgorithms.getCounterWidth(textSize, BitwiseUtils.hasFlag(flags, FLAG_NEED_BACKGROUND), targetTotalWidth, getDrawableWidth(), Screen.dp(backgroundPadding));",
        "    return DrawAlgorithms.getCounterWidth(getDotTextSize(), needCounterBackground(), targetTotalWidth, getDrawableWidth(), Screen.dp(backgroundPadding));"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "    boolean needBackground = BitwiseUtils.hasFlag(flags, FLAG_NEED_BACKGROUND);",
        "    boolean needBackground = needCounterBackground();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "      DrawAlgorithms.drawCounter(c, cx, cy, gravity, counter, textSize, textAlpha * getVisibility(),",
        "      DrawAlgorithms.drawCounter(c, cx, cy, gravity, counter, getDotTextSize(), textAlpha * getVisibility(),"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "    return new Text.Builder(text, Integer.MAX_VALUE, Paints.robotoStyleProvider(textSize), this).noSpacing().allBold(BitwiseUtils.hasFlag(flags, FLAG_ALL_BOLD)).build();",
        "    return new Text.Builder(text, Integer.MAX_VALUE, Paints.robotoStyleProvider(getDotTextSize()), this).noSpacing().allBold(dotBracketStyle || BitwiseUtils.hasFlag(flags, FLAG_ALL_BOLD)).build();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java",
        "  public int defaultTextColor () {\n    return colorSet != null ? colorSet.defaultTextColor() : getColor(getMuteFactor(), textColorId, mutedTextColorId, failedTextColorId);\n  }",
        "  public int defaultTextColor () {\n    if (dotBracketStyle && dotSoundEnabled != null && !isFailed.getValue()) {\n      return Theme.getColor(dotSoundEnabled ? ColorId.textNegative : ColorId.textLight);\n    }\n    return colorSet != null ? colorSet.defaultTextColor() : getColor(getMuteFactor(), textColorId, mutedTextColorId, failedTextColorId);\n  }"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
        "          chat.getViewCounter().draw(c, x + Screen.dp(3f), y + Screen.dp(14f) / 2f, Gravity.RIGHT, 1f, this, ColorId.ticksRead);",
        "          chat.getViewCounter().setDotBracketStyle(true);\n          chat.getViewCounter().draw(c, x + Screen.dp(3f), y + Screen.dp(14f) / 2f, Gravity.RIGHT, 1f, this, ColorId.ticksRead);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
        "    Counter counter = chat.getCounter();\n    float counterRight = viewWidth - getRightPadding();",
        "    Counter counter = chat.getCounter();\n    counter.setDotBracketStyle(true);\n    counter.setDotSoundEnabled(chat.notificationsSoundEnabled());\n    float counterRight = viewWidth - getRightPadding();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
        "    Counter mentionCounter = chat.getMentionCounter();\n    mentionCounter.draw",
        "    Counter mentionCounter = chat.getMentionCounter();\n    mentionCounter.setDotBracketStyle(true);\n    mentionCounter.setDotSoundEnabled(chat.notificationsSoundEnabled());\n    mentionCounter.draw"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
        "    Counter reactionCounter = chat.getReactionsCounter();\n    reactionCounter.draw",
        "    Counter reactionCounter = chat.getReactionsCounter();\n    reactionCounter.setDotBracketStyle(true);\n    reactionCounter.setDotSoundEnabled(chat.notificationsSoundEnabled());\n    reactionCounter.draw"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/CounterBadgeView.java",
        "    setMinimumHeight(Screen.dp(28f));",
        "    setMinimumHeight(Screen.dp(28f));\n    counter.setDotBracketText(true);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/CounterBadgeView.java",
        "  public void setCounter (int count, boolean isMuted, boolean animated) {",
        "  public void setDotBracketText (boolean enabled) {\n    counter.setDotBracketText(enabled);\n  }\n\n  public void setCounter (int count, boolean isMuted, boolean animated) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
        "    unreadCountView.setLayoutParams(fparams);",
        "    unreadCountView.setLayoutParams(fparams);\n    unreadCountView.setDotBracketText(false);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "      .drawable(R.drawable.baseline_share_arrow_14, 14f, 3f, Gravity.LEFT)\n      .build();\n    this.reactionsCounterDrawable",
        "      .drawable(R.drawable.baseline_share_arrow_14, 14f, 3f, Gravity.LEFT)\n      .build();\n    if (this.viewCounter != null) this.viewCounter.setDotBracketText(true);\n    this.replyCounter.setDotBracketText(true);\n    this.shareCounter.setDotBracketText(true);\n    this.reactionsCounterDrawable"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "      .colorSet(() -> messageReactions.hasChosen() ? Theme.getColor(ColorId.badge) : this.getTimePartTextColor())\n      .build();\n    this.shrinkedReactionsCounter",
        "      .colorSet(() -> messageReactions.hasChosen() ? Theme.getColor(ColorId.badge) : this.getTimePartTextColor())\n      .build();\n    this.reactionsCounter.setDotBracketText(true);\n    this.shrinkedReactionsCounter"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
        "      .drawable(R.drawable.baseline_favorite_14, 14f, 0f, Gravity.CENTER_HORIZONTAL)\n      .build();\n\n    this.isTranslatedCounterDrawable",
        "      .drawable(R.drawable.baseline_favorite_14, 14f, 0f, Gravity.CENTER_HORIZONTAL)\n      .build();\n    this.shrinkedReactionsCounter.setDotBracketText(true);\n\n    this.isTranslatedCounterDrawable"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
        "      case MotionEvent.ACTION_DOWN: {\n        trackDownX = e.getX();",
        "      case MotionEvent.ACTION_DOWN: {\n        animate().cancel();\n        animate().scaleX(0.96f).scaleY(0.96f).setDuration(100L).setInterpolator(new android.view.animation.DecelerateInterpolator());\n        trackDownX = e.getX();"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
        "      case MotionEvent.ACTION_UP: {\n        if (isDown) {",
        "      case MotionEvent.ACTION_UP: {\n        animate().cancel();\n        animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(new android.view.animation.DecelerateInterpolator());\n        if (isDown) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
        "      case MotionEvent.ACTION_CANCEL: {\n        if (isDown) {",
        "      case MotionEvent.ACTION_CANCEL: {\n        animate().cancel();\n        animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(new android.view.animation.DecelerateInterpolator());\n        if (isDown) {"
    ),
])

patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGChat.java",
        "      .drawable(R.drawable.baseline_visibility_14, 14f, 3f, Gravity.RIGHT)\n      .build();\n    setCounter(false);",
        "      .drawable(R.drawable.baseline_visibility_14, 14f, 3f, Gravity.RIGHT)\n      .build();\n    // Configure every chat-list counter at construction time, before any\n    // asynchronous TDLib count update or alternate row-rendering path.\n    this.counter.setDotBracketStyle(true);\n    this.mentionCounter.setDotBracketStyle(true);\n    this.reactionsCounter.setDotBracketStyle(true);\n    this.viewCounter.setDotBracketStyle(true);\n    setCounter(false);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/data/TGChat.java",
        "      .callback(this)\n      .build();\n    this.viewCounter = null;\n    this.flags |= FLAG_ARCHIVE;",
        "      .callback(this)\n      .build();\n    // Archive rows use the same Dot bracket treatment for their counters.\n    this.counter.setDotBracketStyle(true);\n    this.mentionCounter.setDotBracketStyle(true);\n    this.reactionsCounter.setDotBracketStyle(true);\n    this.viewCounter = null;\n    this.flags |= FLAG_ARCHIVE;"
    ),
])

# Real audio-derived waveform and square-cell Dot seekbar for the native music player.
patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/ui/PlaybackController.java",
        "    requestDotWaveform(item != null && item.getTrackFile().local != null && item.getTrackFile().local.path != null && !item.getTrackFile().local.path.isEmpty() ? item.getTrackFile().local.path : null, item != null ? item.getTrackAudio().duration * 1000L : 0L, item != null && item.getTrackFile().local != null ? item.getTrackFile().local.downloadedPrefixSize : 0L, item != null && item.getTrackFile().local != null && item.getTrackFile().local.isDownloadingCompleted);\n    requestFiles(false);\n    }\n\n    private void requestFiles",
        "    requestDotWaveform(item != null && item.getTrackFile().local != null && item.getTrackFile().local.isDownloadingCompleted ? TD.getFilePath(item.getTrackFile()) : null, item != null ? item.getTrackAudio().duration * 1000L : 0L);\n    requestFiles(false);\n    }\n\n    private void requestFiles"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/PlaybackController.java",
        "    private float bufferingFactor;\n    private BoolAnimator bufferAnimator;",
        """    private byte[] dotWaveform;
    private String dotWaveformPath;
    private long dotWaveformRequestId;
    private long dotWaveformAvailableBytes;
    private long dotWaveformLastRequestMillis;
    private boolean dotWaveformComplete;
    private java.util.concurrent.Future<?> dotWaveformTask;

    private void requestDotWaveform (String path, long durationMillis, long availablePrefixBytes, boolean complete) {
      if (path == null || path.isEmpty()) {
        dotWaveformRequestId++;
        if (dotWaveformTask != null) dotWaveformTask.cancel(true);
        dotWaveformTask = null;
        dotWaveformPath = null;
        dotWaveformAvailableBytes = 0L;
        dotWaveformComplete = false;
        dotWaveform = null;
        invalidate();
        return;
      }
      java.io.File source = new java.io.File(path);
      if (!source.isFile() || source.length() <= 0L) return;
      long readableBytes = complete ? source.length() : Math.min(source.length(), Math.max(0L, availablePrefixBytes));
      if (!complete && readableBytes < 65536L) return;
      long now = android.os.SystemClock.uptimeMillis();
      if (path.equals(dotWaveformPath) && dotWaveformComplete == complete &&
          readableBytes <= dotWaveformAvailableBytes + 262144L) return;
      if (!complete && now - dotWaveformLastRequestMillis < 900L) return;
      dotWaveformRequestId++;
      final long requestId = dotWaveformRequestId;
      if (dotWaveformTask != null) dotWaveformTask.cancel(true);
      dotWaveformPath = path;
      dotWaveformAvailableBytes = readableBytes;
      dotWaveformComplete = complete;
      dotWaveformLastRequestMillis = now;
      // Keep the last valid waveform visible while the next downloaded prefix is analyzed.
      invalidate();
      dotWaveformTask = org.thunderdog.challegram.player.DotAudioWaveformAnalyzer.request(
        getContext(), path, durationMillis, readableBytes, complete, samples -> {
          if (requestId == dotWaveformRequestId && path.equals(dotWaveformPath)) {
            dotWaveformTask = null;
            if (samples != null && samples.length == 96) {
              dotWaveform = samples;
            }
            invalidate();
          }
        }
      );
    }

    private float bufferingFactor;
    private BoolAnimator bufferAnimator;"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/PlaybackController.java",
        "      final int seekStroke = Screen.dp(2f);\n      int doneColor = Theme.getColor(ColorId.seekDone);\n      if (seekDistanceReadyStart > 0 || seekDistanceReadyEnd < seekDistance) {\n        c.drawLine(seekX, seekY, seekX + seekDistance, seekY, Paints.getProgressPaint(Theme.getColor(ColorId.seekEmpty), seekStroke));\n      }\n      c.drawLine(seekX + seekDistanceReadyStart, seekY, seekX + seekDistanceReadyEnd, seekY, Paints.getProgressPaint(Theme.getColor(ColorId.seekReady), seekStroke));\n      c.drawLine(seekX, seekY, seekX + seekDistanceDone, seekY, Paints.getProgressPaint(doneColor, seekStroke));\n      float seekCenterX = seekX + seekDistance * getSeekFactor();\n      c.drawCircle(seekCenterX, seekY, Screen.dp(6f) + Screen.dp(4f) * seekDesireFactor, Paints.fillingPaint(doneColor));",
        """      int doneColor = Theme.getColor(ColorId.seekDone);
      org.thunderdog.challegram.player.DotAudioWaveform.draw(
        c, seekX, seekY, seekDistance, dotWaveform, seekDisplayProgress, getSeekFactor(),
        fileOffset, fileProgress, doneColor, Theme.getColor(ColorId.seekReady), Theme.getColor(ColorId.seekEmpty)
      );
      float seekCenterX = seekX + seekDistance * getSeekFactor();"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/PlaybackController.java",
        "      final float seekDistanceDone = seekDistance * seekDisplayProgress;\n      final float seekDistanceReadyStart = seekDistance * fileOffset;\n      final float seekDistanceReadyEnd = seekDistance * fileProgress;\n",
        "      // Dot waveform maps audio samples directly; legacy linear seek distances are unused.\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/ui/PlaybackController.java",
        "    if (currentItem != null && file.id == currentItem.getTrackFile().id) {\n      coverView.setFileProgress(TD.getFileOffsetProgress(file), TD.getFilePrefixProgress(file), true);\n      if (file.local != null && file.local.path != null && !file.local.path.isEmpty()) {\n        coverView.requestDotWaveform(file.local.path, currentItem.getTrackAudio().duration * 1000L, file.local.downloadedPrefixSize, file.local.isDownloadingCompleted);\n      }\n    }",
        """    if (currentItem != null && file.id == currentItem.getTrackFile().id) {
      coverView.setFileProgress(TD.getFileOffsetProgress(file), TD.getFilePrefixProgress(file), true);
      if (file.local != null && file.local.isDownloadingCompleted) {
        String localPath = TD.getFilePath(file);
        if (localPath != null) {
          coverView.requestDotWaveform(localPath, currentItem.getTrackAudio().duration * 1000L);
        }
      }
    }"""
    ),
]);

patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/navigation/HeaderFilling.java",
        """    if (seekFactor != 0f) {
      c.drawRect(0, playerBottom - (Screen.dp(1f) + 1), (int) (width * seekFactor), playerBottom, Paints.fillingPaint(ColorUtils.alphaColor(dropShadowAlpha, Theme.getColor(ColorId.headerBarCallActive))));
    }""",
        """    org.thunderdog.challegram.player.DotAudioWaveform.drawProgressDots(
      c, 0, playerBottom - (Screen.dp(1f) + 1) / 2, width, seekFactor,
      ColorUtils.alphaColor(dropShadowAlpha, Theme.getColor(ColorId.seekDone)),
      ColorUtils.alphaColor(dropShadowAlpha, Theme.getColor(ColorId.seekEmpty))
    );"""
    ),
])


patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "import androidx.media3.common.Player;\n",
        "import androidx.media3.common.Player;\nimport androidx.media3.common.PlaybackParameters;\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "import android.os.Message;\n",
        "import android.os.Message;\nimport android.os.SystemClock;\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "  private boolean noProgressUpdates;\n",
        "  private boolean noProgressUpdates;\n  private int dotPlaybackSpeed = 100;\n  private long lastResumeWriteMillis;\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "    this.currentItem = mediaItem;",
        """    if (this.currentItem != null && this.currentItem != mediaItem) {
      saveResumePosition(true);
    }
    boolean itemChanged = this.currentItem != mediaItem;
    this.currentItem = mediaItem;
    if (itemChanged) {
      dotPlaybackSpeed = 100;
      if (player != null) {
        player.setPlaybackParameters(new PlaybackParameters(1f, 1f));
      }
    }
"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "    if (seekToSavedPosition) {\n      seekToSavedPosition = false;\n      player.seekTo(savedPosition);\n    }\n    if (forcePlay) {",
        """    if (seekToSavedPosition) {\n      seekToSavedPosition = false;\n      player.seekTo(savedPosition);\n    } else {\n      long resumePosition = org.thunderdog.challegram.player.DotVideoResumeStore.read(context, mediaItem);\n      if (resumePosition > 0L) {\n        player.seekTo(resumePosition);\n        lastPosition = resumePosition;\n      }\n    }\n    if (forcePlay) {"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "  private void reset () {\n    setPlaying(false);\n    if (player != null) {",
        """  private void reset () {
    setPlaying(false);
    org.thunderdog.challegram.player.DotVideoResumeStore.clear(context, currentItem);
    if (player != null) {"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "      lastPosition = player.getCurrentPosition();\n      callback.onPlayProgress(player.getDuration(), lastPosition);",
        """      lastPosition = player.getCurrentPosition();
      if (SystemClock.uptimeMillis() - lastResumeWriteMillis >= 1200L) {
        saveResumePosition(false);
      }
      callback.onPlayProgress(player.getDuration(), lastPosition);"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "  public boolean isPlaying () {\n    return isPlaying;\n  }",
        """  public boolean isPlaying () {
    return isPlaying;
  }

  public int getDotPlaybackSpeed () {
    return dotPlaybackSpeed;
  }

  public int cycleDotPlaybackSpeed () {
    int next = dotPlaybackSpeed == 100 ? 150 : dotPlaybackSpeed == 150 ? 200 : dotPlaybackSpeed == 200 ? 50 : 100;
    dotPlaybackSpeed = next;
    if (player != null) {
      float speed = next / 100f;
      player.setPlaybackParameters(new PlaybackParameters(speed, 1f));
    }
    return dotPlaybackSpeed;
  }

  public void seekBy (long deltaMillis) {
    if (player != null && currentItem != null && currentItem.canSeekVideo()) {
      long duration = player.getDuration();
      if (duration != C.TIME_UNSET && duration > 0L) {
        long target = Math.max(0L, Math.min(duration, player.getCurrentPosition() + deltaMillis));
        player.seekTo(target);
        updateTimes();
      }
    }
  }

  private void saveResumePosition (boolean force) {
    if (player == null || currentItem == null || !currentItem.isVideo() || currentItem.isGifType() || currentItem.isSecret()) {
      return;
    }
    long now = SystemClock.uptimeMillis();
    if (!force && now - lastResumeWriteMillis < 1200L) {
      return;
    }
    long duration = player.getDuration();
    long position = player.getCurrentPosition();
    if (duration != C.TIME_UNSET && duration > 0L) {
      org.thunderdog.challegram.player.DotVideoResumeStore.write(context, currentItem, position, duration);
      lastResumeWriteMillis = now;
    }
  }"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "      detachedItem = currentItem;\n      savedPosition = lastPosition;",
        "      detachedItem = currentItem;\n      savedPosition = lastPosition;\n      saveResumePosition(true);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellViewDetector.java",
        "    boolean canDoubleTap(float x, float y);\n",
        "    boolean canDoubleTap(float x, float y);\n    default boolean onDoubleTap (float x, float y) { return false; }\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellViewDetector.java",
        "  private void performDoubleTap (float x, float y) {\n    if (zoom > 1f) {",
        """  private void performDoubleTap (float x, float y) {
    if (callback.onDoubleTap(x, y)) {
      ViewUtils.onClick(target);
      return;
    }
    if (zoom > 1f) {"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "import android.view.ViewGroup;\n",
        "import android.view.ViewGroup;\nimport android.view.Gravity;\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "import org.thunderdog.challegram.tool.Paints;\n",
        "import org.thunderdog.challegram.tool.Paints;\nimport org.thunderdog.challegram.theme.Theme;\nimport org.thunderdog.challegram.theme.ColorId;\nimport org.thunderdog.challegram.tool.Drawables;\nimport org.thunderdog.challegram.navigation.PlaybackSpeedLayout;\nimport org.thunderdog.challegram.util.CounterPlaybackSpeedDrawableSet;\nimport org.thunderdog.challegram.util.text.Counter;\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "import me.vkryl.android.AnimatorUtils;\n",
        "import me.vkryl.android.AnimatorUtils;\nimport me.vkryl.android.animator.BoolAnimator;\n"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "    public ForegroundView (Context context) {\n      super(context);\n    }",
        """    private final BoolAnimator speedIsActive = new BoolAnimator(0, (a, b, c, d) -> invalidate(), AnimatorUtils.DECELERATE_INTERPOLATOR, 180L);
    private final Counter speedCounter;

    public ForegroundView (Context context) {
      super(context);
      speedCounter = new Counter.Builder()
        .noBackground()
        .allBold(true)
        .drawable(Drawables.get(R.drawable.baseline_playback_speed_x_5), 0, Gravity.LEFT)
        .setCustomTextPartBuilder(new CounterPlaybackSpeedDrawableSet())
        .textSize(13f)
        .colorSet(() -> ColorUtils.fromToArgb(Theme.getColor(ColorId.icon), Theme.getColor(ColorId.iconActive), speedIsActive.getFloatValue()))
        .callback((a, b) -> invalidate())
        .build();
      setVideoSpeed(100, false);
    }

    public void setVideoSpeed (int speed, boolean animated) {
      speedIsActive.setValue(speed != 100, animated);
      speedCounter.setCount(speed, false, PlaybackSpeedLayout.getSpeedText(speed), animated);
      invalidate();
    }

    public void drawVideoSpeed (Canvas c, int width) {
      if (playerView != null && media != null && media.isVideo() && !media.isGifType()) {
        speedCounter.draw(c, width - Screen.dp(30f), Screen.dp(30f), Gravity.CENTER, 1f);
      }
    }"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "    protected void onDraw (@NonNull Canvas c) {\n      if (receiver != null && imageAlpha != 0f && revealFactor != 0f) {\n        c.drawRect(receiver.getLeft(), receiver.getTop(), receiver.getRight(), receiver.getBottom(), Paints.fillingPaint(ColorUtils.color((int) (255f * backgroundAlpha), forceTouchMode ? 0xffffffff : 0)));\n      }\n    }",
        """    protected void onDraw (@NonNull Canvas c) {
      if (receiver != null && imageAlpha != 0f && revealFactor != 0f) {
        c.drawRect(receiver.getLeft(), receiver.getTop(), receiver.getRight(), receiver.getBottom(), Paints.fillingPaint(ColorUtils.color((int) (255f * backgroundAlpha), forceTouchMode ? 0xffffffff : 0)));
      }
      drawVideoSpeed(c, getMeasuredWidth());
    }"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "  public boolean canDoubleTap (float x, float y) {",
        "  public boolean canDoubleTap (float x, float y) {\n    if (media != null && media.isVideo() && !media.isGifType() && media.canSeekVideo() && playerView != null &&\n        (x < getMeasuredWidth() * .35f || x > getMeasuredWidth() * .65f)) {\n      return true;\n    }"
    ),    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "  @Override\n  public boolean canMoveZoomedView () {",
        """  @Override
  public boolean onDoubleTap (float x, float y) {
    if (media != null && media.isVideo() && !media.isGifType() && media.canSeekVideo() && playerView != null) {
      if (x < getMeasuredWidth() * .35f) {
        playerView.seekBy(-10000L);
        return true;
      } else if (x > getMeasuredWidth() * .65f) {
        playerView.seekBy(10000L);
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean canMoveZoomedView () {"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "  @Override\n  public void onClick (float x, float y) {\n    Receiver tReceiver = receiver;",
        """  @Override
  public void onClick (float x, float y) {
    Receiver tReceiver = receiver;"""
    ),
]);



patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "    this.media = media;\n    this.bufferingProgressView.setProgressVisibleInstant(false);",
        "    this.media = media;\n    this.overlayView.setVideoSpeed(100, false);\n    this.bufferingProgressView.setProgressVisibleInstant(false);"
    ),
])


patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "    if (itemChanged) {\n      dotPlaybackSpeed = 100;",
        "    if (itemChanged) {\n      lastResumeWriteMillis = 0L;\n      dotPlaybackSpeed = 100;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "      } else {\n        seekHandler.removeMessages(0);\n      }\n      if (player != null) {",
        "      } else {\n        seekHandler.removeMessages(0);\n        saveResumePosition(true);\n      }\n      if (player != null) {"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "      player.seekTo((long) ((double) player.getDuration() * (double) progress));\n      // player.setPlayWhenReady(false);",
        "      player.seekTo((long) ((double) player.getDuration() * (double) progress));\n      saveResumePosition(true);\n      // player.setPlayWhenReady(false);"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "      player.seekTo((long) ((double) player.getDuration() * (double) progress));\n      if (playNeeded) {",
        "      player.seekTo((long) ((double) player.getDuration() * (double) progress));\n      saveResumePosition(true);\n      if (playNeeded) {"
    ),
])


patches.extend([
])


patches.extend([
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/VideoPlayerView.java",
        "        player.seekTo(target);\n        updateTimes();",
        "        player.seekTo(target);\n        saveResumePosition(true);\n        updateTimes();"
    ),
])


# Keep chat-list text safely separated from the counter column in every density.
patches.append((
    "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
    "  private static int getTimePadding () {\n    return Screen.dp(15f);\n  }",
    "  private static int getTimePadding () {\n    return Screen.dp(24f);\n  }"
))

# The old custom marker represented unread state, not online presence. Replace it
# with the actual private-user online state and draw it in Dot red at native bounds.
patches.append((
    "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
    "    avatarReceiver.forceAllowOnline(!isSelected.getValue(), 1f - isSelected.getFloatValue());",
    "    avatarReceiver.forceAllowOnline(false, 0f);"
))
patches.append((
    "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java",
    "    avatarReceiver.draw(c);\n\n    DrawAlgorithms.drawIcon(c, avatarReceiver, 315f, chat.getScheduleAnimator().getFloatValue(),",
    "    avatarReceiver.draw(c);\n    if (chat.isOnline() && !isSelected.getValue()) {\n      DrawAlgorithms.drawOnline(c, avatarReceiver, 1f, Theme.backgroundColor(), Theme.getColor(ColorId.textNegative));\n    }\n\n    DrawAlgorithms.drawIcon(c, avatarReceiver, 315f, chat.getScheduleAnimator().getFloatValue(),"
))

# Dot Dark/Light are built-in theme IDs; preserve them instead of falling back
# to Night Blue when Telegram X serializes the selected theme on restart/update.
patches.append((
    "app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
    "      case ThemeId.WHITE_BLACK:\n      case ThemeId.CLASSIC:\n        return themeId;",
    "      case ThemeId.WHITE_BLACK:\n      case ThemeId.CLASSIC:\n      case ThemeId.DOT_DARK:\n      case ThemeId.DOT_LIGHT:\n        return themeId;"
))

patched_sources = {}

patches.extend([
    (
        "app/src/main/res/values/ids.xml",
        '  <item type="id" name="menu_btn_pictureInPicture" />',
        '  <item type="id" name="menu_btn_pictureInPicture" />\\n  <item type="id" name="menu_btn_dot_speed" />'
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaCellView.java",
        "  @Override\\n  public void onClick (float x, float y) {",
        """  public int cycleDotPlaybackSpeed () {
    int speed = playerView != null && media != null && media.isVideo() && !media.isGifType()
      ? playerView.cycleDotPlaybackSpeed() : 100;
    overlayView.setVideoSpeed(speed, true);
    return speed;
  }

  public int getDotPlaybackSpeed () {
    return playerView != null ? playerView.getDotPlaybackSpeed() : 100;
  }

  @Override
  public void onClick (float x, float y) {"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "import org.thunderdog.challegram.navigation.HeaderView;",
        "import org.thunderdog.challegram.navigation.HeaderView;\\nimport org.thunderdog.challegram.navigation.PlaybackSpeedLayout;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "import org.thunderdog.challegram.util.HapticMenuHelper;",
        "import org.thunderdog.challegram.util.HapticMenuHelper;\\nimport org.thunderdog.challegram.util.CounterPlaybackSpeedDrawableSet;\\nimport org.thunderdog.challegram.util.text.Counter;"
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "  private static final long REVEAL_ANIMATION_DURATION =",
        """  private DotPlaybackSpeedHeaderButton dotPlaybackSpeedButton;

  private final class DotPlaybackSpeedHeaderButton extends HeaderButton {
    private final Counter speedCounter;

    DotPlaybackSpeedHeaderButton (Context context) {
      super(context);
      speedCounter = new Counter.Builder()
        .noBackground()
        .allBold(true)
        .drawable(Drawables.get(R.drawable.baseline_playback_speed_x_5), 0, Gravity.LEFT)
        .setCustomTextPartBuilder(new CounterPlaybackSpeedDrawableSet())
        .textSize(13f)
        .colorSet(() -> Theme.getColor(ColorId.white))
        .callback((a, b) -> invalidate())
        .build();
      setSpeed(100, false);
    }

    void setSpeed (int speed, boolean animated) {
      String text = PlaybackSpeedLayout.getSpeedText(speed);
      speedCounter.setCount(speed, false, text, animated);
      setContentDescription("Playback speed " + text);
      invalidate();
    }

    @Override
    protected void onDraw (Canvas c) {
      super.onDraw(c);
      speedCounter.draw(c, getMeasuredWidth() / 2, getMeasuredHeight() / 2, Gravity.CENTER, 1f);
    }
  }

  private static final long REVEAL_ANIMATION_DURATION ="""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "    menu.addView(pipButton);\\n\\n    HeaderButton shareButton",
        """    menu.addView(pipButton);

    dotPlaybackSpeedButton = new DotPlaybackSpeedHeaderButton(header.getContext());
    dotPlaybackSpeedButton.setId(R.id.menu_btn_dot_speed);
    dotPlaybackSpeedButton.setButtonBackground(R.drawable.bg_btn_header_light);
    dotPlaybackSpeedButton.setVisibility(canGoPip() ? View.VISIBLE : View.GONE);
    dotPlaybackSpeedButton.setOnClickListener(v -> onMenuItemPressed(R.id.menu_btn_dot_speed, v));
    dotPlaybackSpeedButton.setOnLongClickListener(header);
    dotPlaybackSpeedButton.setLayoutParams(new ViewGroup.LayoutParams(Screen.dp(49f), ViewGroup.LayoutParams.MATCH_PARENT));
    menu.addView(dotPlaybackSpeedButton);

    HeaderButton shareButton"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "  private void setVideoVisible (boolean isVisible, boolean isLoaded, long duration, TimeUnit unit, boolean animated) {\\n    if (videoSliderView != null) {",
        """  private void setVideoVisible (boolean isVisible, boolean isLoaded, long duration, TimeUnit unit, boolean animated) {
    if (dotPlaybackSpeedButton != null) {
      MediaItem current = stack.getCurrent();
      MediaCellView cellView = mediaView != null && current != null ? mediaView.findCellForItem(current) : null;
      dotPlaybackSpeedButton.setSpeed(cellView != null ? cellView.getDotPlaybackSpeed() : 100, false);
      dotPlaybackSpeedButton.setVisibility(isVisible && current != null && current.isVideo() && !current.isGifType() ? View.VISIBLE : View.GONE);
    }
    if (videoSliderView != null) {"""
    ),
    (
        "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
        "  public void onMenuItemPressed (int id, View view) {\\n    if (id == R.id.menu_btn_pictureInPicture) {",
        """  public void onMenuItemPressed (int id, View view) {
    if (id == R.id.menu_btn_dot_speed) {
      MediaItem current = stack.getCurrent();
      MediaCellView cellView = mediaView != null && current != null ? mediaView.findCellForItem(current) : null;
      if (cellView != null) {
        int speed = cellView.cycleDotPlaybackSpeed();
        if (dotPlaybackSpeedButton != null) dotPlaybackSpeedButton.setSpeed(speed, true);
      }
    } else if (id == R.id.menu_btn_pictureInPicture) {"""
    )
]);

for patch_index, (filename, old, new) in enumerate(patches, 1):
    current = patched_sources.get(filename)
    if current is None:
        path = Path(filename)
        if not path.is_file():
            raise SystemExit(f"ERROR: patch #{patch_index} target file is missing: {filename}")
        current = path.read_text(encoding="utf-8")
    replacement_count = current.count(new)
    if replacement_count == 1:
        # A replacement includes its anchor in several patches; recognize the
        # complete replacement before considering the still-present anchor.
        # Cache unchanged files too: later post-processing requires this entry.
        patched_sources[filename] = current
        continue
    if replacement_count > 1:
        raise SystemExit(
            f"ERROR: patch #{patch_index} replacement is duplicated in {filename}: "
            f"{replacement_count} matches"
        )
    count = current.count(old)
    if count != 1:
        preview = old[:180]
        context_lines = []
        for marker in ("final Paint paint", "sourceAlpha", "ColorUtils.fromToArgb",
                       "final int activeColor", "final int color =", "final int inactiveColor"):
            at = current.find(marker)
            if at >= 0:
                context_lines.append(f"{marker}: {current[max(0, at - 180):at + 360]!r}")
        raise SystemExit(
            f"ERROR: patch #{patch_index} expected exactly 1 anchor in {filename}, "
            f"found {count}; replacement matches: {current.count(new)}; "
            f"cwd: {Path.cwd()}; file length: {len(current)}; "
            f"anchor starts with: {preview!r}; source context: {context_lines!r}"
        )
    patched_sources[filename] = current.replace(old, new, 1)

# Validate every anchor before writing any file, then commit each changed file once.
for filename, content in patched_sources.items():
    Path(filename).write_text(content, encoding="utf-8")

# Install the native Telegram X message row from the private overlay. Keeping
# this copy here avoids a second workflow-only copy list and lets Preflight
# exercise the exact same installation path in its isolated TGX clone.
overlay_renderer = (
    Path(__file__).resolve().parents[1]
    / "overlay/app/src/main/java/org/thunderdog/challegram/component/timeline/DotTimelineNativeMessageRow.java"
)
if not overlay_renderer.is_file():
    raise SystemExit(f"ERROR: native Timeline renderer is missing: {overlay_renderer}")
renderer_destination = Path(
    "app/src/main/java/org/thunderdog/challegram/component/timeline/DotTimelineNativeMessageRow.java"
)
renderer_destination.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(overlay_renderer, renderer_destination)

overlay_jalali_formatter = (
    Path(__file__).resolve().parents[1]
    / "overlay/app/src/main/java/org/thunderdog/challegram/util/DotJalaliDate.java"
)
if not overlay_jalali_formatter.is_file():
    raise SystemExit(f"ERROR: Persian date formatter is missing: {overlay_jalali_formatter}")
jalali_destination = Path(
    "app/src/main/java/org/thunderdog/challegram/util/DotJalaliDate.java"
)
jalali_destination.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(overlay_jalali_formatter, jalali_destination)


# Install the native-player waveform renderer and background PCM analyzer.
player_overlay_dir = (
    Path(__file__).resolve().parents[1]
    / "overlay/app/src/main/java/org/thunderdog/challegram/player"
)
for player_file in ("DotAudioWaveform.java", "DotAudioWaveformAnalyzer.java"):
    player_source = player_overlay_dir / player_file
    if not player_source.is_file():
        raise SystemExit(f"ERROR: Dot player waveform source is missing: {player_source}")
    player_destination = Path("app/src/main/java/org/thunderdog/challegram/player") / player_file
    player_destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(player_source, player_destination)

# Install the per-video resume-position store used by VideoPlayerView.
resume_store_source = (
    Path(__file__).resolve().parents[1]
    / "overlay/app/src/main/java/org/thunderdog/challegram/player/DotVideoResumeStore.java"
)
if not resume_store_source.is_file():
    raise SystemExit(f"ERROR: video resume store is missing: {resume_store_source}")
resume_store_destination = Path(
    "app/src/main/java/org/thunderdog/challegram/player/DotVideoResumeStore.java"
)
resume_store_destination.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(resume_store_source, resume_store_destination)

print(f"Applied {len(patches)} scoped Telegram Dot patches across {len(patched_sources)} files and installed the native Timeline renderer, Persian date formatter, and video resume store.")
