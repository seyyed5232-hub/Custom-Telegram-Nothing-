package org.thunderdog.challegram.component.timeline;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.component.chat.MessageView;
import org.thunderdog.challegram.component.chat.MessageViewGroup;
import org.thunderdog.challegram.component.chat.MessagesHolder;
import org.thunderdog.challegram.component.chat.MessagesManager;
import org.thunderdog.challegram.data.TGMessage;
import org.thunderdog.challegram.data.TGMessageMedia;
import org.thunderdog.challegram.data.TGMessagePoll;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.ui.MessagesController;
import org.thunderdog.challegram.widget.BaseView;

import tgx.td.MessageId;

/**
 * A single Timeline row rendered by Telegram X's own TGMessage/MessageView pipeline.
 * It deliberately uses a read-only MessagesManager context: no chat is opened and
 * no viewport is attached to the live message viewer.
 */
public final class DotTimelineNativeMessageRow extends FrameLayout {
  public interface ClickListener {
    void onMessageClick(TdApi.Message message);
  }

  private final Tdlib tdlib;
  private final ViewController<?> themeProvider;
  private boolean themeListenersRegistered;
  private final LinearLayout content;
  private final View sectionDivider;
  private final TextView dateHeader;
  private final TextView groupTitle;
  private final FrameLayout messageHost;
  private final TimelineTouchLayer touchLayer;

  private MessagesController renderController;
  private MessagesManager renderManager;
  private long configuredChatId;
  private int configuredChatType = -1;
  private boolean configuredIsChannel;
  private TGMessage boundMessage;
  private View nativeMessageView;
  private boolean rowAttached;
  private boolean nativeAttached;

  public DotTimelineNativeMessageRow(@NonNull Context context, @NonNull Tdlib tdlib,
                                     @NonNull ViewController<?> themeProvider) {
    super(context);
    this.tdlib = tdlib;
    this.themeProvider = themeProvider;
    setBackgroundColor(Theme.getColor(ColorId.background));
    setClipChildren(false);
    setClipToPadding(false);

    FrameLayout surface = new FrameLayout(context);
    addView(surface, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    content = new LinearLayout(context);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setClipChildren(false);
    content.setClipToPadding(false);
    surface.addView(content, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    sectionDivider = new View(context);
    sectionDivider.setBackgroundColor(Theme.getColor(ColorId.separator));
    LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, 1);
    dividerParams.bottomMargin = dp(6);
    content.addView(sectionDivider, dividerParams);
    sectionDivider.setVisibility(GONE);

    dateHeader = new TextView(context);
    dateHeader.setTextColor(Theme.getColor(ColorId.textLight));
    dateHeader.setTextSize(11f);
    dateHeader.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
    dateHeader.setGravity(Gravity.CENTER_VERTICAL);
    dateHeader.setPadding(dp(16), dp(12), dp(16), dp(4));
    content.addView(dateHeader, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    dateHeader.setVisibility(GONE);

    groupTitle = new TextView(context);
    groupTitle.setTextColor(Theme.getColor(ColorId.textLight));
    dateHeader.setTextColor(Theme.getColor(ColorId.textLight));
    groupTitle.setTextSize(12f);
    groupTitle.setGravity(Gravity.CENTER_VERTICAL);
    groupTitle.setPadding(dp(16), dp(7), dp(16), dp(3));
    content.addView(groupTitle, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    groupTitle.setVisibility(GONE);

    messageHost = new FrameLayout(context);
    messageHost.setClipChildren(false);
    messageHost.setClipToPadding(false);
    content.addView(messageHost, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    touchLayer = new TimelineTouchLayer(context, tdlib);
    surface.addView(touchLayer, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

    setLayoutParams(new ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    applyThemeColors();
    if (!themeListenersRegistered) {
      themeProvider.addThemeBackgroundColorListener(this, ColorId.background);
      themeProvider.addThemeBackgroundColorListener(sectionDivider, ColorId.separator);
      themeProvider.addThemeTextColorListener(groupTitle, ColorId.textLight);
      themeProvider.addThemeTextColorListener(dateHeader, ColorId.textLight);
      themeListenersRegistered = true;
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    if (themeListenersRegistered) {
      themeProvider.removeThemeListenerByTarget(this);
      themeProvider.removeThemeListenerByTarget(sectionDivider);
      themeProvider.removeThemeListenerByTarget(groupTitle);
      themeProvider.removeThemeListenerByTarget(dateHeader);
      themeListenersRegistered = false;
    }
    super.onDetachedFromWindow();
  }

  private void applyThemeColors() {
    setBackgroundColor(Theme.getColor(ColorId.background));
    sectionDivider.setBackgroundColor(Theme.getColor(ColorId.separator));
    groupTitle.setTextColor(Theme.getColor(ColorId.textLight));
  }

  public void bind(@NonNull DotTimelineSnapshot.Entry entry, @NonNull TdApi.Chat chat,
                   @NonNull TdApi.Message message, int availableWidth,
                   @Nullable ClickListener clickListener) {
    if (renderController == null) {
      renderController = new MessagesController(getContext(), tdlib);
      renderManager = renderController.getManager();
    }
    int chatType = chat.type.getConstructor();
    boolean isChannel = chat.type.getConstructor() == TdApi.ChatTypeSupergroup.CONSTRUCTOR
        && ((TdApi.ChatTypeSupergroup) chat.type).isChannel;
    if (configuredChatId != chat.id || configuredChatType != chatType
        || configuredIsChannel != isChannel) {
      destroyNativeMessageView();
      renderController.setArguments(new MessagesController.Arguments(
          null, chat, null, null, null, MessagesManager.HIGHLIGHT_MODE_NONE, null));
      renderManager.configureForTimelineRendering(chat);
      configuredChatId = chat.id;
      configuredChatType = chatType;
      configuredIsChannel = isChannel;
    }

    groupTitle.setVisibility(entry.groupSummary ? VISIBLE : GONE);
    if (entry.groupSummary) {
      groupTitle.setText("GROUP  /  " + chat.title);
    }


    TGMessage parsed = TGMessage.valueOf(renderManager, message, chat, null,
        (androidx.collection.LongSparseArray<TdApi.ChatAdministrator>) null);
    // Telegram X builds an album by starting from its newest message and
    // combining each older member into the same TGMessage, exactly as the
    // native channel history loader does.
    for (int i = 1; i < entry.albumMessages.size(); i++) {
      Object member = entry.albumMessages.get(i);
      if (member instanceof TdApi.Message) {
        parsed.combineWith((TdApi.Message) member, true);
      }
    }
    int width = availableWidth > 0 ? availableWidth
        : getResources().getDisplayMetrics().widthPixels;
    parsed.mergeWith(null, true);
    parsed.clearTimelineDateBadge();
    parsed.buildLayout(width);

    boolean needsGroup = parsed.needViewGroup();
    boolean existingGroup = nativeMessageView instanceof MessageViewGroup;
    boolean existingSingle = nativeMessageView instanceof MessageView;
    if (nativeMessageView == null || needsGroup != existingGroup
        || (!needsGroup && !existingSingle)) {
      destroyNativeMessageView();
      createNativeMessageView(parsed, needsGroup);
    } else {
      TGMessage previous = boundMessage;
      if (needsGroup) {
        ((MessageViewGroup) nativeMessageView).setMessage(parsed);
      } else {
        ((MessageView) nativeMessageView).setMessage(parsed);
      }
      if (previous != null) {
        previous.onDestroy();
      }
    }
    boundMessage = parsed;

    touchLayer.setPreviewChatId(null, entry.chatId, null,
        new MessageId(entry.chatId, entry.messageId), null);
    touchLayer.setNativeTarget(nativeMessageView);
    touchLayer.setTimelineClickListener(() -> {
      if (clickListener != null) {
        clickListener.onMessageClick(message);
      }
    });
    // MessageView distinguishes media touches from ordinary message taps:
    // media keeps its native viewer behavior, while a caption/background tap
    // reaches this click listener and opens the source message in its channel.
    View clickTarget = nativeMessageView instanceof MessageViewGroup
        ? ((MessageViewGroup) nativeMessageView).getMessageView()
        : nativeMessageView;
    if (clickTarget != null) {
      clickTarget.setOnClickListener(v -> {
        if (clickListener != null) clickListener.onMessageClick(message);
      });
    }
    touchLayer.setContentDescription("Open message; hold to preview");
    requestLayout();
  }

  public void clear() {
    View clickTarget = nativeMessageView instanceof MessageViewGroup
        ? ((MessageViewGroup) nativeMessageView).getMessageView() : nativeMessageView;
    if (clickTarget != null) clickTarget.setOnClickListener(null);
    destroyNativeMessageView();
    destroyRenderContext();
    groupTitle.setVisibility(GONE);
    dateHeader.setVisibility(GONE);
    sectionDivider.setVisibility(GONE);
    touchLayer.setNativeTarget(null);
    touchLayer.setTimelineClickListener(null);
    touchLayer.clearPreviewChat();
  }

  private void createNativeMessageView(TGMessage message, boolean needsGroup) {
    int viewType;
    if (message.needComplexReceiver() || message instanceof TGMessageMedia
        || (message instanceof TGMessagePoll && !((TGMessagePoll) message).isAnonymous())) {
      viewType = MessagesHolder.TYPE_MESSAGE_COMPLEX_MEDIA;
    } else {
      boolean isMedia = message.needGifReceiver() || message.needImageReceiver();
      viewType = isMedia ? MessagesHolder.TYPE_MESSAGE_MEDIA : MessagesHolder.TYPE_MESSAGE;
    }
    if (needsGroup) {
      viewType += MessagesHolder.TYPE_MESSAGE_VIEW_GROUP;
    }
    MessagesHolder nativeHolder = MessagesHolder.create(
        getContext(), renderManager, viewType, themeProvider);
    View nativeView = nativeHolder.itemView;
    if (needsGroup) {
      MessageViewGroup group = (MessageViewGroup) nativeView;
      if (!rowAttached) group.detach();
      group.setMessage(message);
      nativeMessageView = group;
    } else {
      MessageView messageView = (MessageView) nativeView;
      if (!rowAttached) messageView.onDetachedFromRecyclerView();
      messageView.setMessage(message);
      nativeMessageView = messageView;
    }
    messageHost.addView(nativeMessageView, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    if (rowAttached) attachNativeView();
    touchLayer.setNativeTarget(nativeMessageView);
  }

  private void destroyNativeMessageView() {
    touchLayer.setNativeTarget(null);
    if (nativeMessageView == null) {
      boundMessage = null;
      return;
    }
    if (nativeAttached) {
      detachNativeView();
    }
    if (nativeMessageView instanceof MessageViewGroup) {
      MessageViewGroup group = (MessageViewGroup) nativeMessageView;
      themeProvider.removeThemeListenerByTarget(group.getMessageView());
      themeProvider.removeThemeListenerByTarget(group.getOverlayView());
      group.performDestroy();
    } else if (nativeMessageView instanceof MessageView) {
      themeProvider.removeThemeListenerByTarget(nativeMessageView);
      ((MessageView) nativeMessageView).performDestroy();
    }
    messageHost.removeView(nativeMessageView);
    nativeMessageView = null;
    boundMessage = null;
  }

  public void attachNativeMessageView() {
    rowAttached = true;
    if (nativeMessageView != null && !nativeAttached) attachNativeView();
  }

  public void detachNativeMessageView() {
    rowAttached = false;
    if (nativeMessageView != null && nativeAttached) detachNativeView();
  }

  private void attachNativeView() {
    if (nativeMessageView == null || nativeAttached) return;
    nativeAttached = true;
    if (nativeMessageView instanceof MessageViewGroup) {
      ((MessageViewGroup) nativeMessageView).attach();
    } else if (nativeMessageView instanceof MessageView) {
      ((MessageView) nativeMessageView).onAttachedToRecyclerView();
    }
  }

  private void detachNativeView() {
    if (nativeMessageView == null || !nativeAttached) return;
    nativeAttached = false;
    if (nativeMessageView instanceof MessageViewGroup) {
      ((MessageViewGroup) nativeMessageView).detach();
    } else if (nativeMessageView instanceof MessageView) {
      ((MessageView) nativeMessageView).onDetachedFromRecyclerView();
    }
  }

  public void setDateHeader(@Nullable String label) {
    dateHeader.setText(label == null ? "" : label);
    dateHeader.setVisibility(label == null || label.isEmpty() ? GONE : VISIBLE);
  }

  public void setSectionDividerBefore(boolean visible) {
    sectionDivider.setVisibility(visible ? VISIBLE : GONE);
  }

  private void destroyRenderContext() {
    if (renderManager != null) {
      renderManager.destroyForTimelineRendering();
      renderManager = null;
    }
    renderController = null;
    configuredChatId = 0;
    configuredChatType = -1;
    configuredIsChannel = false;
  }

  public void dispose() {
    destroyNativeMessageView();
    destroyRenderContext();
  }

  private int dp(float value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  /**
   * Keeps Telegram X's own message touch pipeline alive underneath the Timeline
   * preview gesture. Media/reaction controls get first refusal; only an unhandled
   * message tap falls back to opening the Timeline message.
   */
  private static final class TimelineTouchLayer extends BaseView {
    private View nativeTarget;
    private Runnable clickListener;
    private boolean nativeHandledOnUp;

    TimelineTouchLayer(Context context, Tdlib tdlib) {
      super(context, tdlib);
      setBackgroundColor(Color.TRANSPARENT);
    }

    void setNativeTarget(@Nullable View target) {
      nativeTarget = target;
      nativeHandledOnUp = false;
    }

    void setTimelineClickListener(@Nullable Runnable listener) {
      clickListener = listener;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
      int action = event.getActionMasked();
      boolean nativeHandled = false;
      View target = nativeTarget;
      if (target != null && target.getVisibility() == VISIBLE) {
        int[] layerLocation = new int[2];
        int[] targetLocation = new int[2];
        getLocationOnScreen(layerLocation);
        target.getLocationOnScreen(targetLocation);
        MotionEvent forwarded = MotionEvent.obtain(event);
        forwarded.offsetLocation(
            layerLocation[0] - targetLocation[0],
            layerLocation[1] - targetLocation[1]);
        nativeHandled = target.dispatchTouchEvent(forwarded);
        forwarded.recycle();
      }
      if (action == MotionEvent.ACTION_UP) {
        nativeHandledOnUp = nativeHandled;
      } else if (action == MotionEvent.ACTION_DOWN) {
        nativeHandledOnUp = false;
      } else if (action == MotionEvent.ACTION_CANCEL) {
        nativeHandledOnUp = true;
      }
      return super.dispatchTouchEvent(event);
    }

    @Override
    public boolean needClickAt(View view, float x, float y) {
      return isEnabled() && clickListener != null;
    }

    @Override
    public void onClickAt(View view, float x, float y) {
      if (!nativeHandledOnUp && clickListener != null) {
        clickListener.run();
      }
      nativeHandledOnUp = false;
    }

    @Override
    public long getLongPressDuration() {
      return 350L;
    }
  }
}
