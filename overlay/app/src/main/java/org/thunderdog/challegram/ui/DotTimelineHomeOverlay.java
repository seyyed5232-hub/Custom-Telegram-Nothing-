package org.thunderdog.challegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Screen;
import me.vkryl.android.widget.FrameLayoutFix;

/**
 * Adds tap-only outer Timeline / All Chats tabs around the native MainController.
 * The native folder pager remains untouched and keeps its original implementation.
 */
public final class DotTimelineHomeOverlay extends FrameLayout {
  private static final int DOCK_HEIGHT_DP = 52;
  private static DotTimelineHomeOverlay activeInstance;

  private final MainController host;
  private final View nativeMainWrap;
  private final View composeWrap;
  private final View nativeHeader;
  private final DotTimelineController timelineController;
  private final View timelineView;
  private final FrameLayout dock;
  private final GradientDrawable dockBackground;
  private final View activeIndicator;
  private final GradientDrawable activeBackground;
  private final View lightDot;
  private final GradientDrawable lightDotBackground;
  private final TextView timelineTab;
  private final TextView chatsTab;
  private boolean timelineSelected;
  private int playerInset;
  private boolean destroyed;
  private boolean dockMeasured;
  private boolean homeVisible = true;
  private boolean mediaViewerVisible;
  private boolean dockShown = true;

  public static void setMediaViewerVisible(boolean visible) {
    DotTimelineHomeOverlay current = activeInstance;
    if (current != null && !current.destroyed) {
      current.mediaViewerVisible = visible;
      current.updateDockVisibility();
    }
  }

  public static void openNativeSearch() {
    DotTimelineHomeOverlay current = activeInstance;
    if (current == null || current.destroyed) return;
    current.selectTimeline(false);
    current.host.onMenuItemPressed(org.thunderdog.challegram.R.id.menu_btn_search, current);
  }

  // This overlay is a sibling of the native chat list. Keep both home surfaces
  // synchronized with the compact player, including when the user switches tabs.
  public void setPlayerInset(float top) {
    if (destroyed) return;
    playerInset = Math.max(0, Math.round(top));
    if (timelineView != null) {
      ViewGroup.LayoutParams raw = timelineView.getLayoutParams();
      if (raw instanceof ViewGroup.MarginLayoutParams) {
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) raw;
        if (params.topMargin != playerInset) {
          params.topMargin = playerInset;
          timelineView.setLayoutParams(params);
        }
      }
    }
    applyNativePlayerInset();
  }

  private void applyNativePlayerInset() {
    if (nativeMainWrap == null) return;
    ViewGroup.LayoutParams raw = nativeMainWrap.getLayoutParams();
    if (raw instanceof ViewGroup.MarginLayoutParams) {
      ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) raw;
      int inset = timelineSelected ? 0 : playerInset;
      if (params.topMargin != inset || params.bottomMargin != 0) {
        params.topMargin = inset;
        params.bottomMargin = 0;
        nativeMainWrap.setLayoutParams(params);
      }
    }
    nativeMainWrap.setTranslationY(0f);
  }

  public void setHomeVisible(boolean visible) {
    if (destroyed) return;
    homeVisible = visible;
    updateDockVisibility();
  }

  private void updateDockVisibility() {
    if (dock == null || destroyed) return;
    boolean shouldShow = homeVisible && !mediaViewerVisible;
    if (dockShown == shouldShow) return;
    dockShown = shouldShow;
    timelineTab.setClickable(shouldShow);
    chatsTab.setClickable(shouldShow);
    dock.animate().cancel();
    if (shouldShow) {
      dock.setVisibility(VISIBLE);
      dock.setAlpha(0f);
      dock.setTranslationY(Screen.dp(12));
      dock.animate().alpha(1f).translationY(0f).setDuration(190L)
          .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
    } else {
      dock.setClickable(false);
      dock.setAlpha(1f);
      dock.animate().alpha(0f).translationY(Screen.dp(10)).setDuration(150L)
          .withEndAction(() -> {
            if (!dockShown && !destroyed) dock.setVisibility(GONE);
            dock.setAlpha(1f);
            dock.setTranslationY(0f);
          }).start();
    }
    if (shouldShow) dock.setClickable(true);
  }

  public static DotTimelineHomeOverlay install(MainController host, FrameLayoutFix root,
                                                View nativeMainWrap, View composeWrap) {
    DotTimelineHomeOverlay overlay = new DotTimelineHomeOverlay(
        host, root, nativeMainWrap, composeWrap);
    root.addView(overlay, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    return overlay;
  }

  private DotTimelineHomeOverlay(MainController host, FrameLayoutFix root,
                                 View nativeMainWrap, View composeWrap) {
    super(host.context());
    this.host = host;
    activeInstance = this;
    this.nativeMainWrap = nativeMainWrap;
    this.composeWrap = composeWrap;
    this.nativeHeader = host.getCustomHeaderCell();
    setClipChildren(false);
    setClipToPadding(false);
    setClickable(false);

    timelineController = new DotTimelineController(host.context(), host.tdlib());
    timelineController.setParentWrapper(host);
    timelineController.bindThemeListeners(host);
    timelineView = timelineController.getValue();
    FrameLayout.LayoutParams timelineParams = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    addView(timelineView, timelineParams);
    timelineView.setVisibility(GONE);

    // Floating two-way dock. Physical order is deliberately LTR:
    // DotLine stays on the left and All Chats stays on the right.
    dock = new FrameLayout(host.context());
    dock.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    dock.setClipChildren(false);
    dock.setClipToPadding(false);
    dockBackground = new GradientDrawable();
    dockBackground.setColor(Theme.getColor(ColorId.filling));
    // Squared-off outer silhouette, matching the chat-list unread counter.
    dockBackground.setCornerRadius(Screen.dp(26));
    dockBackground.setStroke(Screen.dp(1), Theme.getColor(ColorId.separator));
    dock.setBackground(dockBackground);
    dock.setElevation(Screen.dp(12));

    activeIndicator = new View(host.context());
    activeBackground = new GradientDrawable();
    activeBackground.setColor(Theme.getColor(ColorId.fillingPressed));
    activeBackground.setCornerRadius(Screen.dp(22));
    activeBackground.setStroke(Screen.dp(1), Theme.getColor(ColorId.separator));
    activeIndicator.setBackground(activeBackground);
    FrameLayout.LayoutParams activeParams = new FrameLayout.LayoutParams(
        Screen.dp(120), Screen.dp(44), Gravity.LEFT | Gravity.CENTER_VERTICAL);
    activeParams.leftMargin = Screen.dp(4);
    dock.addView(activeIndicator, activeParams);

    lightDot = new View(host.context());
    lightDotBackground = new GradientDrawable();
    lightDotBackground.setShape(GradientDrawable.OVAL);
    lightDotBackground.setColor(Theme.getColor(ColorId.text));
    lightDot.setBackground(lightDotBackground);
    lightDot.setElevation(Screen.dp(2));
    FrameLayout.LayoutParams dotParams = new FrameLayout.LayoutParams(
        Screen.dp(5), Screen.dp(5), Gravity.LEFT | Gravity.CENTER_VERTICAL);
    dotParams.leftMargin = Screen.dp(15);
    dock.addView(lightDot, dotParams);

    timelineTab = createTab("DotLine");
    chatsTab = createTab("All Chats");
    FrameLayout.LayoutParams leftTabParams = new FrameLayout.LayoutParams(
        Screen.dp(122), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT | Gravity.CENTER_VERTICAL);
    FrameLayout.LayoutParams rightTabParams = new FrameLayout.LayoutParams(
        Screen.dp(122), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
    dock.addView(timelineTab, leftTabParams);
    dock.addView(chatsTab, rightTabParams);
    timelineTab.setOnClickListener(v -> selectTimeline(true));
    chatsTab.setOnClickListener(v -> selectTimeline(false));

    FrameLayout.LayoutParams dockParams = new FrameLayout.LayoutParams(
        Screen.dp(248), Screen.dp(DOCK_HEIGHT_DP), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    dockParams.bottomMargin = Screen.dp(24);
    addView(dock, dockParams);

    dock.post(() -> {
      if (destroyed || dock.getWidth() == 0) return;
      dockMeasured = true;
      updateDockSelection(false);
    });

    // Dot opens directly on DotLine on every fresh app launch.
    setPlayerInset(nativeMainWrap != null ? nativeMainWrap.getTranslationY() : 0f);
    selectTimeline(true);
    timelineController.setThemeRefreshListener(this::refreshThemeColors);
    refreshThemeColors();
  }

  private TextView createTab(String label) {
    TextView tab = new TextView(host.context());
    tab.setText(label);
    tab.setTextSize(13f);
    tab.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    tab.setGravity(Gravity.CENTER);
    tab.setTextColor(Theme.getColor(ColorId.text));
    tab.setFocusable(true);
    tab.setClickable(true);
    tab.setIncludeFontPadding(false);
    tab.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    return tab;
  }

  private void updateDockSelection(boolean animate) {
    if (dock == null || activeIndicator == null) return;
    float targetX = Screen.dp(timelineSelected ? 0 : 132);
    if (animate && dockMeasured) {
      activeIndicator.animate().cancel();
      activeIndicator.animate().translationX(targetX).setDuration(360L)
          .setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f)).start();
      // The tiny white marker rides with the active capsule and softly brightens.
      View dot = dock.getChildAt(1);
      if (dot != null) {
        dot.animate().cancel();
        dot.animate().translationX(targetX).alpha(0.55f).setDuration(180L)
            .withEndAction(() -> dot.animate().alpha(1f).setDuration(260L).start()).start();
      }
    } else {
      activeIndicator.setTranslationX(targetX);
      View dot = dock.getChildAt(1);
      if (dot != null) dot.setTranslationX(targetX);
    }
    int activeText = Theme.getColor(ColorId.text);
    int inactiveText = Theme.getColor(ColorId.textLight);
    timelineTab.setTextColor(timelineSelected ? activeText : inactiveText);
    chatsTab.setTextColor(timelineSelected ? inactiveText : activeText);
  }

  private void selectTimeline(boolean selected) {
    if (destroyed) return;
    boolean changed = timelineSelected != selected;
    timelineSelected = selected;
    host.setDotTimelineSelected(selected);
    timelineController.setTimelineActive(selected);

    if (nativeMainWrap != null) {
      nativeMainWrap.setVisibility(selected ? GONE : VISIBLE);
      ViewGroup.LayoutParams raw = nativeMainWrap.getLayoutParams();
      if (raw instanceof ViewGroup.MarginLayoutParams) {
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) raw;
        params.topMargin = selected ? 0 : playerInset;
        params.bottomMargin = 0;
        nativeMainWrap.setLayoutParams(params);
      }
      nativeMainWrap.setTranslationY(0f);
    }
    if (composeWrap != null) composeWrap.setVisibility(selected ? GONE : VISIBLE);
    if (nativeHeader != null) nativeHeader.setVisibility(selected ? GONE : VISIBLE);

    setBackgroundColor(selected ? Theme.getColor(ColorId.background) : Color.TRANSPARENT);
    if (changed) {
      if (selected) {
        timelineView.setVisibility(VISIBLE);
        timelineView.setAlpha(0f);
        timelineView.setTranslationY(Screen.dp(8));
        timelineView.animate().cancel();
        timelineView.animate().alpha(1f).translationY(0f).setDuration(260L)
            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
      } else {
        timelineView.animate().cancel();
        timelineView.animate().alpha(0f).translationY(Screen.dp(5)).setDuration(150L)
            .withEndAction(() -> {
              if (!timelineSelected) timelineView.setVisibility(GONE);
              timelineView.setAlpha(1f);
              timelineView.setTranslationY(0f);
            }).start();
      }
      View nativeContent = nativeMainWrap;
      if (!selected && nativeContent != null) {
        nativeContent.setAlpha(0f);
        nativeContent.setTranslationY(Screen.dp(5));
        nativeContent.animate().alpha(1f).translationY(0f).setDuration(230L)
            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
      }
    } else {
      timelineView.setVisibility(selected ? VISIBLE : GONE);
    }
    updateDockSelection(changed);
  }

  private void refreshThemeColors() {
    int filling = Theme.getColor(ColorId.filling);
    int separator = Theme.getColor(ColorId.separator);
    int primary = Theme.getColor(ColorId.text);
    dockBackground.setColor(filling);
    dockBackground.setStroke(Screen.dp(1), separator);
    activeBackground.setColor(Theme.getColor(ColorId.fillingPressed));
    activeBackground.setStroke(Screen.dp(1), separator);
    lightDotBackground.setColor(primary);
    timelineTab.setTextColor(timelineSelected ? primary : Theme.getColor(ColorId.textLight));
    chatsTab.setTextColor(timelineSelected ? Theme.getColor(ColorId.textLight) : primary);
    if (timelineSelected) setBackgroundColor(Theme.getColor(ColorId.background));
  }

  public void destroy() {
    if (destroyed) {
      return;
    }
    destroyed = true;
    if (activeInstance == this) activeInstance = null;
    dock.animate().cancel();
    timelineController.destroy();
  }
}
