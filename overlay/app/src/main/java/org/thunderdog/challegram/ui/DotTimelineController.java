package org.thunderdog.challegram.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.util.DotJalaliDate;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.widget.AvatarView;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.widget.BaseView;
import org.thunderdog.challegram.widget.ImageReceiverView;
import org.thunderdog.challegram.loader.ImageFile;

import org.thunderdog.challegram.component.timeline.DotTimelineDismissStore;
import org.thunderdog.challegram.component.timeline.DotTimelineNativeMessageRow;
import org.thunderdog.challegram.component.timeline.DotTimelineRepository;
import org.thunderdog.challegram.component.timeline.DotTimelineSnapshot;
import org.thunderdog.challegram.component.timeline.DotTimelineSwipeReadExecutor;

import tgx.td.MessageId;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Calendar;
import java.util.TimeZone;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Independent read-only Timeline screen. It intentionally has no chat viewport
 * or automatic read tracking; only an explicit left swipe can invoke Swipe-Read.
 */
public final class DotTimelineController extends ViewController<Void> {
  // Root container for the native Timeline screen.
  private LinearLayout rootView;
  private LinearLayout timelineHeaderView;
  private TextView titleView;
  private TextView subtitleView;
  private View brandDot;
  private GradientDrawable brandDotBackground;
  private GradientDrawable personalDotBackground;
  private GradientDrawable allReadDotBackground;
  private GradientDrawable indicatorBackground;
  private GradientDrawable allReadBackground;
  private Runnable themeRefreshListener;

  private DotTimelineRepository repository;
  private RecyclerView recyclerView;
  private TimelineAdapter adapter;
  private TextView emptyView;
  private TextView newMessagesIndicator;
  private FrameLayout newMessagesAvatar;
  private final ArrayList<AvatarView> previewAvatars = new ArrayList<>();
  private final ArrayList<Long> pendingAvatarChats = new ArrayList<>();
  private View personalMessageDot;
  private boolean pendingPersonalMessage;
  private View newMessagesIndicatorContainer;
  private TextView scrollToTopButton;
  private View allReadButton;
  private TextView allReadLabel;
  private boolean markAllReadInProgress;
  private boolean timelineSnapshotComplete;
  private final Set<String> knownEntryKeys = new HashSet<>();
  private boolean initialSnapshotReceived;
  private boolean initialPositionApplied;
  private boolean startAtTopOnNextSnapshot;
  private int pendingNewMessageCount;
  private boolean repositoryStarted;
  private long repositoryGeneration;
  private final ArrayList<String> returnAnchorKeys = new ArrayList<>();
  private final ArrayList<String> returnAnchorFallbackKeys = new ArrayList<>();
  private int returnAnchorTop;
  private boolean returnAnchorPending;
  private boolean returnRestoreRequested;

  public DotTimelineController(Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId() {
    // Timeline is hosted inside MainController rather than pushed onto its stack.
    return R.id.controller_main;
  }

  @Override
  protected View onCreateView(Context context) {
    LinearLayout root = new LinearLayout(context);
    rootView = root;
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Theme.getColor(ColorId.background));

    // Fixed editorial header: anchored to the physical left edge, independent
    // of the app's RTL conversation layout.
    LinearLayout timelineHeader = new LinearLayout(context);
    timelineHeaderView = timelineHeader;
    timelineHeader.setOrientation(LinearLayout.VERTICAL);
    timelineHeader.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
    timelineHeader.setPadding(dp(22), dp(12), dp(22), dp(10));
    timelineHeader.setBackgroundColor(Theme.getColor(ColorId.background));
    timelineHeader.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

    TextView title = new TextView(context);
    titleView = title;
    title.setText("DotLine");
    title.setTextColor(Theme.getColor(ColorId.text));
    title.setTextSize(25f);
    // Android ships Roboto Condensed as a free, offline-ready system family;
    // its compact industrial proportions are a practical DIN-like display fit.
    title.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
    title.setGravity(Gravity.LEFT);
    title.setIncludeFontPadding(false);
    title.setLetterSpacing(0.015f);
    FrameLayout titleRow = new FrameLayout(context);
    LinearLayout titleGroup = new LinearLayout(context);
    titleGroup.setGravity(Gravity.CENTER_VERTICAL);
    titleGroup.addView(title);
    brandDot = new View(context);
    brandDotBackground = new GradientDrawable();
    brandDotBackground.setShape(GradientDrawable.OVAL);
    brandDotBackground.setColor(Theme.getColor(ColorId.textNegative));
    brandDot.setBackground(brandDotBackground);
    LinearLayout.LayoutParams brandDotParams = new LinearLayout.LayoutParams(dp(7), dp(7));
    brandDotParams.leftMargin = dp(7);
    titleGroup.addView(brandDot, brandDotParams);
    titleRow.addView(titleGroup, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL));
    timelineHeader.addView(titleRow, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    TextView subtitle = new TextView(context);
    subtitleView = subtitle;
    subtitle.setText("YOUR MESSAGE FLOW");
    subtitle.setTextColor(Theme.getColor(ColorId.textLight));
    subtitle.setTextSize(9.5f);
    subtitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    subtitle.setGravity(Gravity.LEFT);
    subtitle.setIncludeFontPadding(false);
    subtitle.setLetterSpacing(0.19f);
    LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    subtitleParams.topMargin = dp(5);
    timelineHeader.addView(subtitle, subtitleParams);

    root.addView(timelineHeader, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, dp(76)));

    FrameLayout content = new FrameLayout(context);
    root.addView(content, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

    recyclerView = new RecyclerView(context);
    recyclerView.setLayoutManager(new LinearLayoutManager(context));
    recyclerView.setClipToPadding(false);
    recyclerView.setPadding(0, dp(12), 0, dp(20));
    RecyclerView.ItemAnimator itemAnimator = new androidx.recyclerview.widget.DefaultItemAnimator();
    itemAnimator.setAddDuration(180L);
    itemAnimator.setRemoveDuration(150L);
    itemAnimator.setMoveDuration(160L);
    itemAnimator.setChangeDuration(120L);
    recyclerView.setItemAnimator(itemAnimator);
    adapter = new TimelineAdapter();
    recyclerView.setAdapter(adapter);
    content.addView(recyclerView, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

    emptyView = new TextView(context);
    emptyView.setTextColor(Theme.getColor(ColorId.textLight));
    emptyView.setTextSize(15f);
    emptyView.setGravity(Gravity.CENTER);
    emptyView.setText("No unread messages in Timeline");
    content.addView(emptyView, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    emptyView.setVisibility(View.VISIBLE);

    // One unified bottom-center control: an arrow by default, expanding into
    // the new-message capsule while preserving the arrow as its right-side action.
    LinearLayout indicatorContent = new LinearLayout(context);
    indicatorContent.setOrientation(LinearLayout.HORIZONTAL);
    indicatorContent.setGravity(Gravity.CENTER_VERTICAL);
    indicatorContent.setPadding(dp(6), dp(3), dp(6), dp(3));
    indicatorBackground = createFloatingControlBackground(false);
    indicatorContent.setBackground(indicatorBackground);
    indicatorContent.setElevation(dp(8));

    newMessagesAvatar = new FrameLayout(context);
    newMessagesAvatar.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
    indicatorContent.addView(newMessagesAvatar);
    newMessagesAvatar.setVisibility(View.GONE);

    newMessagesIndicator = new TextView(context);
    newMessagesIndicator.setTextColor(Theme.getColor(ColorId.text));
    newMessagesIndicator.setTextSize(13f);
    newMessagesIndicator.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    newMessagesIndicator.setGravity(Gravity.CENTER_VERTICAL);
    newMessagesIndicator.setPadding(dp(9), 0, dp(10), 0);
    indicatorContent.addView(newMessagesIndicator, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    newMessagesIndicator.setVisibility(View.GONE);

    scrollToTopButton = new TextView(context);
    scrollToTopButton.setText("↓");
    scrollToTopButton.setTextColor(Theme.getColor(ColorId.text));
    scrollToTopButton.setTextSize(22f);
    scrollToTopButton.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
    scrollToTopButton.setGravity(Gravity.CENTER);
    scrollToTopButton.setIncludeFontPadding(false);
    scrollToTopButton.setContentDescription("Scroll down to the newest messages in DotLine");
    scrollToTopButton.setOnClickListener(v -> {
      if (recyclerView != null && adapter != null && adapter.getItemCount() > 0) {
        recyclerView.smoothScrollToPosition(adapter.getItemCount() - 1);
      }
      if (pendingNewMessageCount > 0) clearNewMessagesIndicator();
    });
    indicatorContent.addView(scrollToTopButton, new LinearLayout.LayoutParams(dp(26), dp(26)));

    personalMessageDot = new View(context);
    personalDotBackground = new GradientDrawable();
    personalDotBackground.setShape(GradientDrawable.OVAL);
    personalDotBackground.setColor(Theme.getColor(ColorId.textNegative));
    personalMessageDot.setBackground(personalDotBackground);
    LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(7), dp(7));
    dotParams.leftMargin = dp(3);
    indicatorContent.addView(personalMessageDot, dotParams);
    personalMessageDot.setVisibility(View.GONE);
    newMessagesIndicatorContainer = indicatorContent;
    FrameLayout.LayoutParams indicatorParams = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    indicatorParams.setMargins(dp(16), dp(8), dp(16), dp(88));
    content.addView(indicatorContent, indicatorParams);

    LinearLayout allReadControl = new LinearLayout(context);
    allReadControl.setOrientation(LinearLayout.HORIZONTAL);
    allReadControl.setGravity(Gravity.CENTER);
    allReadControl.setPadding(dp(14), dp(6), dp(14), dp(6));
    allReadBackground = createFloatingControlBackground(true);
    allReadControl.setBackground(allReadBackground);
    allReadControl.setElevation(dp(8));
    View allReadDot = new View(context);
    allReadDotBackground = new GradientDrawable();
    allReadDotBackground.setShape(GradientDrawable.OVAL);
    allReadDotBackground.setColor(Theme.getColor(ColorId.text));
    allReadDot.setBackground(allReadDotBackground);
    allReadControl.addView(allReadDot, new LinearLayout.LayoutParams(dp(6), dp(6)));
    allReadLabel = new TextView(context);
    allReadLabel.setText("All Read");
    allReadLabel.setTextColor(Theme.getColor(ColorId.text));
    allReadLabel.setTextSize(13f);
    allReadLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    allReadLabel.setLetterSpacing(0.035f);
    allReadLabel.setPadding(dp(9), 0, 0, 0);
    allReadControl.addView(allReadLabel);
    allReadButton = allReadControl;
    FrameLayout.LayoutParams allReadParams = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    allReadParams.setMargins(dp(16), dp(8), dp(16), dp(88));
    content.addView(allReadControl, allReadParams);
    allReadControl.setVisibility(View.GONE);
    allReadControl.setAlpha(0f);
    allReadControl.setScaleX(0.94f);
    allReadControl.setScaleY(0.94f);
    allReadControl.setOnClickListener(v -> performMarkAllChannelsRead());

    indicatorContent.setOnClickListener(v -> {
      if (pendingNewMessageCount > 0) {
        if (recyclerView != null && adapter != null && adapter.getItemCount() > 0) {
          recyclerView.smoothScrollToPosition(adapter.getItemCount() - 1);
        }
        clearNewMessagesIndicator();
      }

    });

    recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
      @Override
      public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
        super.onScrolled(rv, dx, dy);
        if (isAtTimelineBottom()) clearNewMessagesIndicator();
        updateScrollToTopButton();
        updateAllReadButton();
      }
    });
    recyclerView.addOnItemTouchListener(new SwipeListener());

    applyThemeColors();
    return root;
  }

  /** Starts unread-history collection only while Timeline is the active home tab. */
  public void setTimelineActive(boolean active) {
    if (isDestroyed() || adapter == null || emptyView == null) {
      return;
    }
    if (!active && !returnAnchorPending) captureTimelineReturnAnchor();
    adapter.setActive(active);
    if (!active) {
      // Keep the repository, snapshot and RecyclerView layout state alive while
      // All Chats (or another screen) is visible. This preserves the user's
      // position and lets background Timeline updates arrive without a reload.
      if (newMessagesIndicatorContainer != null && pendingNewMessageCount <= 0) {
        newMessagesIndicatorContainer.setVisibility(View.GONE);
      }
      return;
    }
    if (repositoryStarted) {
      if (active && returnAnchorPending) {
        returnRestoreRequested = true;
        if (repository != null) repository.refresh();
      }
      return;
    }
    startAtTopOnNextSnapshot = true;
    initialSnapshotReceived = false;
    initialPositionApplied = false;
    knownEntryKeys.clear();
    pendingNewMessageCount = 0;
    if (newMessagesIndicatorContainer != null) newMessagesIndicatorContainer.setVisibility(View.GONE);
    repositoryStarted = true;
    final long generation = ++repositoryGeneration;
    repository = new DotTimelineRepository(tdlib,
        new DotTimelineDismissStore(
            context().getSharedPreferences("telegram_dot_timeline", Context.MODE_PRIVATE),
            tdlib.id()));
    emptyView.setText("Loading your unread messages…");
    emptyView.setVisibility(View.VISIBLE);
    repository.start((snapshot, complete, incompleteChatIds) -> context().runOnUiThread(() -> {
      if (isDestroyed() || adapter == null || !repositoryStarted
          || repositoryGeneration != generation) {
        return;
      }
      applySnapshot(snapshot.entries(), complete);
      emptyView.setVisibility(snapshot.isEmpty() ? View.VISIBLE : View.GONE);
      if (!complete && snapshot.isEmpty()) {
        emptyView.setText("Loading your unread messages…");
      } else {
        emptyView.setText("No unread messages in Timeline");
      }
    }));
  }

  @Override
  public void onFocus() {
    super.onFocus();
    if (returnAnchorPending) {
      returnRestoreRequested = true;
      if (repository != null) repository.refresh();
    }
  }

  @Override
  public void destroy() {
    repositoryGeneration++;
    repositoryStarted = false;
    if (repository != null) {
      repository.close();
      repository = null;
    }
    if (recyclerView != null) {
      if (recyclerView.getItemAnimator() != null) {
        recyclerView.getItemAnimator().endAnimations();
        recyclerView.setItemAnimator(null);
      }
      recyclerView.setAdapter(null);
      recyclerView.getRecycledViewPool().clear();
    }
    if (adapter != null) {
      adapter.dispose();
    }
    recyclerView = null;
    adapter = null;
    emptyView = null;
    newMessagesIndicator = null;
    for (AvatarView avatar : previewAvatars) avatar.performDestroy();
    previewAvatars.clear();
    pendingAvatarChats.clear();
    personalMessageDot = null;
    newMessagesAvatar = null;
    newMessagesIndicatorContainer = null;
    scrollToTopButton = null;
    allReadButton = null;
    allReadLabel = null;
    knownEntryKeys.clear();
    returnAnchorKeys.clear();
    returnAnchorFallbackKeys.clear();
    super.destroy();
  }

  private int dp(float value) {
    return Math.round(value * context().getResources().getDisplayMetrics().density);
  }

  private void applySnapshot(List<DotTimelineSnapshot.Entry> nextEntries, boolean complete) {
    timelineSnapshotComplete = complete;
    if (nextEntries == null) nextEntries = Collections.emptyList();
    boolean firstSnapshot = !initialSnapshotReceived;
    int anchorPosition = RecyclerView.NO_POSITION;
    int anchorTop = 0;
    long anchorChatId = 0L;
    long anchorMessageId = 0L;
    // A swipe-read snapshot can remove the first visible row and one or more
    // older rows. Anchor to the first still-visible message that survives the
    // incoming snapshot, rather than restoring the removed row's old index.
    Set<String> nextEntryKeys = new HashSet<>();
    for (DotTimelineSnapshot.Entry entry : nextEntries) {
      if (entry != null) nextEntryKeys.add(entry.chatId + ":" + entry.messageId);
    }
    if (recyclerView != null && recyclerView.getLayoutManager() instanceof LinearLayoutManager
        && adapter != null) {
      LinearLayoutManager layout = (LinearLayoutManager) recyclerView.getLayoutManager();
      int firstVisible = layout.findFirstVisibleItemPosition();
      int lastVisible = layout.findLastVisibleItemPosition();
      for (int position = firstVisible; position != RecyclerView.NO_POSITION
          && position <= lastVisible; position++) {
        DotTimelineSnapshot.Entry candidate = adapter.getEntry(position);
        if (candidate == null
            || !nextEntryKeys.contains(candidate.chatId + ":" + candidate.messageId)) {
          continue;
        }
        View anchorView = layout.findViewByPosition(position);
        if (anchorView != null) {
          anchorPosition = position;
          anchorChatId = candidate.chatId;
          anchorMessageId = candidate.messageId;
          anchorTop = anchorView.getTop() - recyclerView.getPaddingTop();
          break;
        }
      }
    }
    int addedCount = 0;
    ArrayList<DotTimelineSnapshot.Entry> arrivals = new ArrayList<>();
    for (DotTimelineSnapshot.Entry entry : nextEntries) {
      String key = entry.chatId + ":" + entry.messageId;
      if (knownEntryKeys.add(key) && !firstSnapshot) {
        addedCount++;
        arrivals.add(entry);
        if (entry.priority == 0) pendingPersonalMessage = true;
      }
    }
    if (firstSnapshot && complete) initialSnapshotReceived = true;
    adapter.setEntries(nextEntries);
    if (returnRestoreRequested && returnAnchorPending) {
      final ArrayList<String> savedKeys = new ArrayList<>(returnAnchorKeys);
      final ArrayList<String> savedFallbackKeys = new ArrayList<>(returnAnchorFallbackKeys);
      final int savedTop = returnAnchorTop;
      recyclerView.post(() -> {
        if (recyclerView == null || adapter == null || !(recyclerView.getLayoutManager() instanceof LinearLayoutManager)) return;
        int target = RecyclerView.NO_POSITION;
        for (String key : savedKeys) {
          for (int i = 0; i < adapter.getItemCount(); i++) {
            DotTimelineSnapshot.Entry candidate = adapter.getEntry(i);
            if (candidate != null && key.equals(candidate.chatId + ":" + candidate.messageId)) { target = i; break; }
          }
          if (target != RecyclerView.NO_POSITION) break;
        }
        // If the tapped row and every later row disappeared (for example, the
        // last unread album was opened), fall back to the nearest earlier row.
        if (target == RecyclerView.NO_POSITION) {
          for (String key : savedFallbackKeys) {
            for (int i = 0; i < adapter.getItemCount(); i++) {
              DotTimelineSnapshot.Entry candidate = adapter.getEntry(i);
              if (candidate != null && key.equals(candidate.chatId + ":" + candidate.messageId)) { target = i; break; }
            }
            if (target != RecyclerView.NO_POSITION) break;
          }
        }
        if (target != RecyclerView.NO_POSITION) {
          recyclerView.stopScroll();
          if (recyclerView.getItemAnimator() != null) recyclerView.getItemAnimator().endAnimations();
          ((LinearLayoutManager) recyclerView.getLayoutManager()).scrollToPositionWithOffset(target, savedTop);
          returnAnchorPending = false;
          returnRestoreRequested = false;
          returnAnchorKeys.clear();
          returnAnchorFallbackKeys.clear();
        }
      });
    }
    // Keep the same visible message at the same pixel offset when the snapshot
    // changes (including arrivals while Timeline is hidden).
    final int savedAnchorPosition = anchorPosition;
    final long savedAnchorChatId = anchorChatId;
    final long savedAnchorMessageId = anchorMessageId;
    final int savedAnchorTop = anchorTop;
    // Wait for the repository's complete first snapshot before positioning.
    // Partial pages can still be prepending older entries and otherwise leave
    // the first visible row somewhere in the middle after loading settles.
    if (!initialPositionApplied && !nextEntries.isEmpty()
        && startAtTopOnNextSnapshot && complete && !returnRestoreRequested) {
      recyclerView.post(() -> {
        if (recyclerView != null && adapter != null && adapter.getItemCount() > 0) {
          RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
          if (manager instanceof LinearLayoutManager) {
            ((LinearLayoutManager) manager).scrollToPositionWithOffset(0, 0);
          } else {
            recyclerView.scrollToPosition(0);
          }
        }
        startAtTopOnNextSnapshot = false;
        initialPositionApplied = true;
      });
      return;
    }
    if (firstSnapshot && complete && nextEntries.isEmpty()) {
      startAtTopOnNextSnapshot = false;
    }
    if (savedAnchorPosition != RecyclerView.NO_POSITION && !returnRestoreRequested && !returnAnchorPending) {
      recyclerView.post(() -> {
        if (recyclerView == null || adapter == null || adapter.getItemCount() == 0) return;
        int targetPosition = RecyclerView.NO_POSITION;
        for (int i = 0; i < adapter.getItemCount(); i++) {
          DotTimelineSnapshot.Entry entry = adapter.getEntry(i);
          if (entry != null && entry.chatId == savedAnchorChatId
              && entry.messageId == savedAnchorMessageId) {
            targetPosition = i;
            break;
          }
        }
        if (recyclerView.getLayoutManager() instanceof LinearLayoutManager) {
          LinearLayoutManager layout = (LinearLayoutManager) recyclerView.getLayoutManager();
          if (targetPosition != RecyclerView.NO_POSITION) {
            layout.scrollToPositionWithOffset(targetPosition, savedAnchorTop);
          } else {
            layout.scrollToPositionWithOffset(Math.min(savedAnchorPosition,
                adapter.getItemCount() - 1), savedAnchorTop);
          }
        }
      });
    }
    updateAllReadButton();
    if (addedCount > 0) {
      pendingNewMessageCount += addedCount;
      Collections.sort(arrivals, (a, b) -> Integer.compare(b.date, a.date));
      for (int i = arrivals.size() - 1; i >= 0; i--) {
        Long id = arrivals.get(i).chatId;
        pendingAvatarChats.remove(id);
        pendingAvatarChats.add(0, id);
      }
      while (pendingAvatarChats.size() > 3) pendingAvatarChats.remove(pendingAvatarChats.size() - 1);
      updatePreviewAvatars();
      updateNewMessagesIndicator();
    }
  }

  private void updatePreviewAvatars() {
    if (newMessagesAvatar == null) return;
    for (AvatarView avatar : previewAvatars) avatar.performDestroy();
    previewAvatars.clear();
    newMessagesAvatar.removeAllViews();
    int count = Math.min(3, pendingAvatarChats.size());
    int size = dp(26), overlap = dp(10);
    ViewGroup.LayoutParams params = newMessagesAvatar.getLayoutParams();
    params.width = size + Math.max(0, count - 1) * (size - overlap);
    newMessagesAvatar.setLayoutParams(params);
    for (int i = count - 1; i >= 0; i--) {
      long chatId = pendingAvatarChats.get(i);
      if (tdlib.chat(chatId) == null) continue;
      AvatarView avatar = new AvatarView(context());
      avatar.setChat(tdlib, tdlib.chat(chatId));
      FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(size, size, Gravity.LEFT | Gravity.CENTER_VERTICAL);
      ap.leftMargin = i * (size - overlap);
      newMessagesAvatar.addView(avatar, ap);
      previewAvatars.add(avatar);
    }
    if (personalMessageDot != null) personalMessageDot.setVisibility(pendingPersonalMessage ? View.VISIBLE : View.GONE);
  }

  private GradientDrawable createFloatingControlBackground(boolean expanded) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(Theme.getColor(ColorId.filling));
    // Match Telegram's compact unread-counter badge: a crisp, softly squared shape.
    background.setCornerRadius(dp(expanded ? 24 : 22));
    background.setStroke(dp(1), Theme.getColor(ColorId.separator));
    return background;
  }

  public void setThemeRefreshListener(@Nullable Runnable listener) {
    themeRefreshListener = listener;
  }

  private void applyThemeColors() {
    int background = Theme.getColor(ColorId.background);
    int primary = Theme.getColor(ColorId.text);
    int secondary = Theme.getColor(ColorId.textLight);
    if (rootView != null) rootView.setBackgroundColor(background);
    if (timelineHeaderView != null) timelineHeaderView.setBackgroundColor(background);
    if (titleView != null) titleView.setTextColor(primary);
    if (subtitleView != null) subtitleView.setTextColor(secondary);
    if (emptyView != null) emptyView.setTextColor(secondary);
    if (newMessagesIndicator != null) newMessagesIndicator.setTextColor(primary);
    if (scrollToTopButton != null) scrollToTopButton.setTextColor(primary);
    if (allReadLabel != null) allReadLabel.setTextColor(primary);
    if (brandDotBackground != null) brandDotBackground.setColor(Theme.getColor(ColorId.textNegative));
    if (personalDotBackground != null) personalDotBackground.setColor(Theme.getColor(ColorId.textNegative));
    if (allReadDotBackground != null) allReadDotBackground.setColor(primary);
    updateFloatingBackground(indicatorBackground);
    updateFloatingBackground(allReadBackground);
    if (themeRefreshListener != null) themeRefreshListener.run();
  }

  private void updateFloatingBackground(@Nullable GradientDrawable background) {
    if (background == null) return;
    background.setColor(Theme.getColor(ColorId.filling));
    background.setStroke(dp(1), Theme.getColor(ColorId.separator));
  }

  @Override
  public void onThemeColorsChanged(boolean areTemp, org.thunderdog.challegram.theme.ColorState state) {
    super.onThemeColorsChanged(areTemp, state);
    applyThemeColors();
  }

  private void updateScrollToTopButton() {
    if (scrollToTopButton == null || recyclerView == null
        || pendingNewMessageCount > 0) return;
    RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
    boolean shouldShow = manager instanceof LinearLayoutManager
        && ((LinearLayoutManager) manager).findFirstVisibleItemPosition() > 0;
    scrollToTopButton.animate().cancel();
    scrollToTopButton.setVisibility(View.VISIBLE);
    scrollToTopButton.animate().alpha(shouldShow ? 1f : 0.72f)
        .scaleX(shouldShow ? 1f : 0.94f).scaleY(shouldShow ? 1f : 0.94f)
        .setDuration(180L).start();
  }

  private boolean isAtTimelineBottom() {
    if (recyclerView == null || adapter == null || adapter.getItemCount() == 0) return true;
    RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
    if (!(manager instanceof LinearLayoutManager)) return false;
    return ((LinearLayoutManager) manager).findLastVisibleItemPosition() >= adapter.getItemCount() - 1;
  }

  private void updateAllReadButton() {
    if (allReadButton == null || adapter == null) return;
    boolean hasChannelMessages = false;
    for (int i = 0; i < adapter.getItemCount(); i++) {
      DotTimelineSnapshot.Entry entry = adapter.getEntry(i);
      if (entry != null && entry.priority == 2) {
        hasChannelMessages = true;
        break;
      }
    }
    boolean shouldShow = timelineSnapshotComplete && isAtTimelineBottom() && hasChannelMessages;
    if (markAllReadInProgress) shouldShow = true;
    if (shouldShow) {
      newMessagesIndicatorContainer.setVisibility(View.GONE);
      if (allReadButton.getVisibility() != View.VISIBLE) {
        allReadButton.setVisibility(View.VISIBLE);
        allReadButton.setAlpha(0f);
        allReadButton.setScaleX(0.94f);
        allReadButton.setScaleY(0.94f);
        allReadButton.animate().cancel();
        allReadButton.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(220L).start();
      }
    } else {
      if (allReadButton.getVisibility() != View.VISIBLE) {
        newMessagesIndicatorContainer.setVisibility(View.VISIBLE);
        return;
      }
      allReadButton.animate().cancel();
      allReadButton.animate().alpha(0f).scaleX(0.94f).scaleY(0.94f)
          .setDuration(170L).withEndAction(() -> {
            if (allReadButton == null) return;
            allReadButton.setVisibility(View.GONE);
            newMessagesIndicatorContainer.setVisibility(View.VISIBLE);
          }).start();
    }
  }

  private void performMarkAllChannelsRead() {
    if (markAllReadInProgress || repository == null || allReadButton == null) return;
    markAllReadInProgress = true;
    allReadLabel.setText("Marking Read…");
    allReadButton.animate().cancel();
    allReadButton.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90L)
        .withEndAction(() -> {
          if (allReadButton != null) {
            allReadButton.animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
          }
        }).start();
    repository.markAllChannelMessagesRead((chatsRead, messagesRead, failedChats) ->
        context().runOnUiThread(() -> {
          if (isDestroyed() || allReadButton == null) return;
          markAllReadInProgress = false;
          allReadLabel.setText("All Read");
          updateAllReadButton();
          if (messagesRead > 0) {
            Toast.makeText(context(), messagesRead + " channel messages marked as read",
                Toast.LENGTH_SHORT).show();
          } else if (failedChats > 0) {
            Toast.makeText(context(), "Some channel messages could not be marked as read",
                Toast.LENGTH_SHORT).show();
          }
          if (failedChats > 0 && repository != null) repository.refresh();
        }));
  }

  private void updateNewMessagesIndicator() {
    if (newMessagesIndicator == null || newMessagesIndicatorContainer == null
        || scrollToTopButton == null) return;
    if (pendingNewMessageCount <= 0 || isAtTimelineBottom()) {
      if (isAtTimelineBottom()) {
        pendingNewMessageCount = 0;
        pendingPersonalMessage = false;
        pendingAvatarChats.clear();
        if (personalMessageDot != null) personalMessageDot.setVisibility(View.GONE);
      }
      collapseNewMessagesControl();
      return;
    }
    newMessagesIndicator.setText("[" + pendingNewMessageCount + "] new message"
        + (pendingNewMessageCount == 1 ? "" : "s"));
    expandNewMessagesControl();
  }

  private void expandNewMessagesControl() {
    if (newMessagesIndicatorContainer == null || scrollToTopButton == null) return;
    LinearLayout control = (LinearLayout) newMessagesIndicatorContainer;
    if (newMessagesAvatar.getVisibility() == View.VISIBLE) return;
    android.transition.TransitionManager.beginDelayedTransition(control, new android.transition.ChangeBounds().setDuration(220L));
    newMessagesAvatar.setVisibility(View.VISIBLE);
    newMessagesIndicator.setVisibility(View.VISIBLE);
    newMessagesAvatar.setAlpha(0f);
    newMessagesIndicator.setAlpha(0f);
    newMessagesAvatar.setTranslationX(dp(-5));
    newMessagesIndicator.setTranslationX(dp(-5));
    control.setBackground(createFloatingControlBackground(true));
    control.setScaleX(0.94f);
    control.animate().cancel();
    control.animate().scaleX(1f).setDuration(220L).start();
    newMessagesAvatar.animate().alpha(1f).translationX(0f).setDuration(210L).start();
    newMessagesIndicator.animate().alpha(1f).translationX(0f).setStartDelay(25L)
        .setDuration(200L).start();
    scrollToTopButton.animate().cancel();
    // The arrow travels from the centered collapsed position to the capsule's
    // right edge as the avatar and message count fade into view.
    scrollToTopButton.setScaleX(0.75f);
    scrollToTopButton.setScaleY(0.75f);
    scrollToTopButton.animate().scaleX(1f).scaleY(1f).setDuration(240L).start();
  }

  private void collapseNewMessagesControl() {
    if (newMessagesIndicatorContainer == null || scrollToTopButton == null) return;
    LinearLayout control = (LinearLayout) newMessagesIndicatorContainer;
    if (newMessagesAvatar.getVisibility() != View.VISIBLE) {
      updateScrollToTopButton();
      return;
    }
    newMessagesAvatar.animate().cancel();
    newMessagesIndicator.animate().cancel();
    control.animate().cancel();
    newMessagesAvatar.animate().alpha(0f).translationX(dp(-5)).setDuration(130L).start();
    newMessagesIndicator.animate().alpha(0f).translationX(dp(-5)).setDuration(130L).start();
    scrollToTopButton.animate().scaleX(0.85f).scaleY(0.85f).setDuration(170L).start();
    control.animate().scaleX(0.96f).setDuration(170L).withEndAction(() -> {
      if (newMessagesAvatar == null || newMessagesIndicator == null
          || newMessagesIndicatorContainer == null) return;
      newMessagesAvatar.setVisibility(View.GONE);
      newMessagesIndicator.setVisibility(View.GONE);
      newMessagesAvatar.setAlpha(1f);
      newMessagesIndicator.setAlpha(1f);
      newMessagesAvatar.setTranslationX(0f);
      newMessagesIndicator.setTranslationX(0f);
      control.setBackground(createFloatingControlBackground(false));
      control.setScaleX(1f);
      scrollToTopButton.setTranslationX(0f);
      updateScrollToTopButton();
    }).start();
  }

  private void clearNewMessagesIndicator() {
    pendingNewMessageCount = 0;
    pendingPersonalMessage = false;
    pendingAvatarChats.clear();
    if (personalMessageDot != null) personalMessageDot.setVisibility(View.GONE);
    collapseNewMessagesControl();
  }

  private final class TimelineAdapter extends RecyclerView.Adapter<TimelineHolder> {
    private final ArrayList<DotTimelineSnapshot.Entry> entries = new ArrayList<>();
    private final Set<TimelineHolder> createdHolders = new HashSet<>();
    private boolean disposed;
    private boolean active;

    void setActive(boolean active) {
      if (this.active == active) return;
      this.active = active;
      if (recyclerView == null) return;
      if (!active) {
        for (TimelineHolder holder : createdHolders) {
          holder.row.dispose();
        }
      } else {
        // Rows were disposed while this tab was hidden; force visible holders to
        // bind again so their native TGX MessageViews and render contexts are rebuilt.
        if (!entries.isEmpty()) {
          notifyItemRangeChanged(0, entries.size());
        }
      }
    }

    void dispose() {
      if (disposed) return;
      disposed = true;
      for (TimelineHolder holder : createdHolders) {
        holder.row.dispose();
      }
      createdHolders.clear();
      entries.clear();
    }

    void setEntries(List<DotTimelineSnapshot.Entry> next) {
      ArrayList<DotTimelineSnapshot.Entry> updated = new ArrayList<>();
      if (next != null) updated.addAll(next);
      DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
        @Override
        public int getOldListSize() {
          return entries.size();
        }

        @Override
        public int getNewListSize() {
          return updated.size();
        }

        @Override
        public boolean areItemsTheSame(int oldPosition, int newPosition) {
          DotTimelineSnapshot.Entry oldEntry = entries.get(oldPosition);
          DotTimelineSnapshot.Entry newEntry = updated.get(newPosition);
          return oldEntry.chatId == newEntry.chatId
              && oldEntry.messageId == newEntry.messageId;
        }

        @Override
        public boolean areContentsTheSame(int oldPosition, int newPosition) {
          DotTimelineSnapshot.Entry oldEntry = entries.get(oldPosition);
          DotTimelineSnapshot.Entry newEntry = updated.get(newPosition);
          return oldEntry.date == newEntry.date
              && oldEntry.message == newEntry.message
              && oldEntry.albumMessages.equals(newEntry.albumMessages)
              && oldEntry.sortMessageId == newEntry.sortMessageId
              && oldEntry.groupSummary == newEntry.groupSummary;
        }
      }, true);
      entries.clear();
      entries.addAll(updated);
      diff.dispatchUpdatesTo(this);
    }

    @Override
    public int getItemCount() {
      return entries.size();
    }

    DotTimelineSnapshot.Entry getEntry(int position) {
      return position >= 0 && position < entries.size() ? entries.get(position) : null;
    }

    @NonNull
    @Override
    public TimelineHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
      DotTimelineNativeMessageRow row = new DotTimelineNativeMessageRow(
          parent.getContext(), tdlib, DotTimelineController.this);
      RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      row.setLayoutParams(params);
      TimelineHolder holder = new TimelineHolder(row);
      createdHolders.add(holder);
      return holder;
    }

    @Override
    public void onViewAttachedToWindow(@NonNull TimelineHolder holder) {
      super.onViewAttachedToWindow(holder);
      if (active) holder.row.attachNativeMessageView();
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull TimelineHolder holder) {
      holder.row.detachNativeMessageView();
      super.onViewDetachedFromWindow(holder);
    }

    @Override
    public void onViewRecycled(@NonNull TimelineHolder holder) {
      holder.row.detachNativeMessageView();
      super.onViewRecycled(holder);
    }

    @Override
    public void onBindViewHolder(@NonNull TimelineHolder holder, int position) {
      DotTimelineSnapshot.Entry entry = entries.get(position);
      TdApi.Message message = (TdApi.Message) entry.message;
      TdApi.Chat chat = tdlib.chat(entry.chatId);
      if (chat == null) {
        holder.row.clear();
        holder.itemView.setTranslationX(0f);
        holder.itemView.setAlpha(1f);
        return;
      }

      int availableWidth = recyclerView != null
          ? recyclerView.getWidth() - recyclerView.getPaddingLeft() - recyclerView.getPaddingRight()
          : 0;
      holder.row.bind(entry, chat, message, availableWidth, clickedMessage -> {
        captureTimelineReturnAnchor();
        tdlib.ui().openMessage(DotTimelineController.this, clickedMessage, null);
      });
      if (active && holder.itemView.isAttachedToWindow()) {
        holder.row.attachNativeMessageView();
      }

      DotTimelineSnapshot.Entry previous = position > 0 ? entries.get(position - 1) : null;
      holder.row.setSectionDividerBefore(previous != null
          && previous.groupSummary && !entry.groupSummary);
      boolean newLocalDay = previous == null || !isSameLocalDay(previous.date, entry.date);
      holder.row.setDateHeader(newLocalDay
          ? DotJalaliDate.format(entry.date, formatTimelineFallbackDate(entry.date)) : null);
      holder.itemView.setTranslationX(0f);
      holder.itemView.setAlpha(1f);
    }
  }

  private static boolean isSameLocalDay(int firstUnixSeconds, int secondUnixSeconds) {
    Calendar first = Calendar.getInstance(TimeZone.getDefault());
    Calendar second = Calendar.getInstance(TimeZone.getDefault());
    first.setTimeInMillis(firstUnixSeconds * 1000L);
    second.setTimeInMillis(secondUnixSeconds * 1000L);
    return first.get(Calendar.ERA) == second.get(Calendar.ERA)
        && first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
        && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
  }

  private static String formatTimelineFallbackDate(int unixSeconds) {
    java.text.SimpleDateFormat formatter = new java.text.SimpleDateFormat("d MMM yyyy",
        java.util.Locale.US);
    formatter.setTimeZone(TimeZone.getDefault());
    return formatter.format(new Date(unixSeconds * 1000L));
  }

  private static final class TimelineHolder extends RecyclerView.ViewHolder {
    final DotTimelineNativeMessageRow row;

    TimelineHolder(DotTimelineNativeMessageRow row) {
      super(row);
      this.row = row;
    }
  }

  private void captureTimelineReturnAnchor() {
    if (recyclerView == null || adapter == null || !(recyclerView.getLayoutManager() instanceof LinearLayoutManager)) return;
    LinearLayoutManager layout = (LinearLayoutManager) recyclerView.getLayoutManager();
    int first = layout.findFirstVisibleItemPosition();
    if (first == RecyclerView.NO_POSITION) return;
    View firstView = layout.findViewByPosition(first);
    if (firstView == null) return;
    returnAnchorKeys.clear();
    returnAnchorFallbackKeys.clear();
    for (int i = first; i < adapter.getItemCount(); i++) {
      DotTimelineSnapshot.Entry visible = adapter.getEntry(i);
      if (visible != null) returnAnchorKeys.add(visible.chatId + ":" + visible.messageId);
    }
    for (int i = first - 1; i >= 0; i--) {
      DotTimelineSnapshot.Entry previous = adapter.getEntry(i);
      if (previous != null) returnAnchorFallbackKeys.add(previous.chatId + ":" + previous.messageId);
    }
    returnAnchorTop = firstView.getTop() - recyclerView.getPaddingTop();
    returnAnchorPending = !returnAnchorKeys.isEmpty();
    returnRestoreRequested = false;
  }

  /** Horizontal swipes are intercepted only after the horizontal slop is crossed. */
  private final class SwipeListener implements RecyclerView.OnItemTouchListener {
    private final int slop = ViewConfiguration.get(context()).getScaledTouchSlop();
    private float downX;
    private float downY;
    private View target;
    private boolean horizontal;

    @Override
    public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent event) {
      switch (event.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          downX = event.getX();
          downY = event.getY();
          int edge = dp(24);
          boolean drawerEdge = Lang.rtl()
              ? downX >= rv.getWidth() - edge
              : downX <= edge;
          target = drawerEdge ? null : rv.findChildViewUnder(downX, downY);
          horizontal = false;
          return false;
        case MotionEvent.ACTION_MOVE:
          if (target != null && !horizontal) {
            float dx = event.getX() - downX;
            float dy = event.getY() - downY;
            if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.25f) {
              horizontal = true;
              if (rv.getParent() != null) {
                rv.getParent().requestDisallowInterceptTouchEvent(true);
              }
              return true;
            }
          }
          return horizontal;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
          if (!horizontal) {
            target = null;
          }
          return horizontal;
        case MotionEvent.ACTION_POINTER_DOWN:
          if (!horizontal) {
            target = null;
          }
          return horizontal;
        default:
          return horizontal;
      }
    }

    @Override
    public void onTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent event) {
      if (event.getActionMasked() == MotionEvent.ACTION_MOVE && horizontal && target != null) {
        float dx = event.getX() - downX;
        target.setTranslationX(dx);
        target.setAlpha(Math.max(0.35f, 1f - Math.abs(dx) / Math.max(1f, target.getWidth())));
      } else if ((event.getActionMasked() == MotionEvent.ACTION_UP
          || event.getActionMasked() == MotionEvent.ACTION_CANCEL) && horizontal) {
        float dx = event.getX() - downX;
        View swiped = target;
        horizontal = false;
        target = null;
        if (swiped != null && event.getActionMasked() == MotionEvent.ACTION_UP
            && Math.abs(dx) > Math.max(dp(72), rv.getWidth() * 0.22f)) {
          int position = rv.getChildAdapterPosition(swiped);
          DotTimelineSnapshot.Entry entry = adapter != null ? adapter.getEntry(position) : null;
          if (entry != null) {
            if (dx > 0f) {
              performDismiss(swiped, entry);
            } else {
              performSwipeRead(swiped, entry);
            }
            return;
          }
        }
        if (swiped != null) {
          swiped.animate().translationX(0f).alpha(1f).setDuration(160L).start();
        }
      }
    }

    @Override
    public void onRequestDisallowInterceptTouchEvent(boolean disallowIntercept) { }
  }

  private void performDismiss(View row, DotTimelineSnapshot.Entry entry) {
    // Queue the local suppression immediately so a fast tab switch cannot
    // cancel the user's Dismiss action before the row animation finishes.
    DotTimelineRepository currentRepository = repository;
    if (currentRepository != null) {
      currentRepository.dismiss(entry.chatId, entry.messageId);
    }
    row.animate().translationX(dp(280)).alpha(0f).setDuration(180L).start();
  }

  private boolean isRowStillBoundTo(View row, DotTimelineSnapshot.Entry entry) {
    if (recyclerView == null || adapter == null) {
      return false;
    }
    int position = recyclerView.getChildAdapterPosition(row);
    DotTimelineSnapshot.Entry current = adapter.getEntry(position);
    return current != null && current.chatId == entry.chatId && current.messageId == entry.messageId;
  }

  private void performSwipeRead(View row, DotTimelineSnapshot.Entry entry) {
    if (repository == null) {
      row.animate().translationX(0f).alpha(1f).setDuration(140L).start();
      return;
    }
    repository.swipeRead(entry.chatId, entry.messageId, (plan, success, failure) ->
        context().runOnUiThread(() -> {
          if (isDestroyed()) {
            return;
          }
          if (success) {
            // The repository publishes an optimistic read-through snapshot;
            // RecyclerView removes the selected and older unread entries.
            if (plan != null) {
              final String feedback;
              switch (plan.feedback) {
                case FIRST_MESSAGE_IN_CHAT:
                  feedback = "The first message in this chat was marked as read";
                  break;
                case ONLY_THIS_MESSAGE:
                  feedback = "Only this message was marked as read";
                  break;
                case THIS_AND_OLDER_MESSAGES:
                  feedback = "This message and " +
                      (plan.getMessagesMarkedReadCount() - 1) + " older messages were marked as read";
                  break;
                default:
                  feedback = "Message marked as read";
                  break;
              }
              Toast.makeText(context(), feedback, Toast.LENGTH_SHORT).show();
            }
          } else {
            if (isRowStillBoundTo(row, entry)) {
              row.animate().translationX(0f).alpha(1f).setDuration(160L).start();
            }
            Toast.makeText(context(), "Could not mark message as read. The chat state has changed.", Toast.LENGTH_SHORT).show();
            if (repository != null) {
              repository.refresh();
            }
          }
        }));
  }
}
