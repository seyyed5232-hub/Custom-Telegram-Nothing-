package org.thunderdog.challegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.tool.Screen;
import me.vkryl.android.widget.FrameLayoutFix;

/**
 * Adds tap-only outer Timeline / All Chats tabs around the native MainController.
 * The native folder pager remains untouched and keeps its original implementation.
 */
public final class DotTimelineHomeOverlay extends FrameLayout {
  private static final int TAB_HEIGHT_DP = 48;
  private static final int HEADER_RESERVED_DP = 56;
  private static final int COLOR_BACKGROUND = Color.BLACK;
  private static final int COLOR_TAB = 0xff151515;
  private static final int COLOR_TEXT = 0xff8d8d8d;
  private static final int COLOR_SELECTED = 0xffe7ff50;

  private final MainController host;
  private final View nativeMainWrap;
  private final View composeWrap;
  private final View nativeHeader;
  private final DotTimelineController timelineController;
  private final View timelineView;
  private final LinearLayout tabs;
  private final TextView timelineTab;
  private final TextView chatsTab;
  private boolean timelineSelected;
  private boolean destroyed;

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
    timelineParams.topMargin = Screen.dp(TAB_HEIGHT_DP);
    addView(timelineView, timelineParams);
    timelineView.setVisibility(GONE);

    tabs = new LinearLayout(host.context());
    tabs.setOrientation(LinearLayout.HORIZONTAL);
    tabs.setGravity(Gravity.CENTER);
    tabs.setBackgroundColor(COLOR_TAB);
    FrameLayout.LayoutParams tabsParams = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, Screen.dp(TAB_HEIGHT_DP), Gravity.TOP);
    addView(tabs, tabsParams);

    timelineTab = createTab("Timeline");
    chatsTab = createTab("All Chats");
    tabs.addView(timelineTab, new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    tabs.addView(chatsTab, new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.MATCH_PARENT, 1f));

    timelineTab.setOnClickListener(v -> selectTimeline(true));
    chatsTab.setOnClickListener(v -> selectTimeline(false));
    // Dot opens directly on Timeline on every fresh app launch.
    selectTimeline(true);
  }

  private TextView createTab(String label) {
    TextView tab = new TextView(host.context());
    tab.setText(label);
    tab.setTextSize(13f);
    tab.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    tab.setGravity(Gravity.CENTER);
    tab.setTextColor(COLOR_TEXT);
    tab.setFocusable(true);
    tab.setClickable(true);
    return tab;
  }

  private void selectTimeline(boolean selected) {
    if (destroyed) {
      return;
    }
    timelineSelected = selected;
    host.setDotTimelineSelected(selected);
    timelineController.setTimelineActive(selected);

    if (nativeMainWrap != null) {
      nativeMainWrap.setVisibility(selected ? GONE : VISIBLE);
      ViewGroup.LayoutParams raw = nativeMainWrap.getLayoutParams();
      if (raw instanceof ViewGroup.MarginLayoutParams) {
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) raw;
        params.topMargin = selected ? 0 : Screen.dp(TAB_HEIGHT_DP);
        nativeMainWrap.setLayoutParams(params);
      }
    }
    if (composeWrap != null) {
      composeWrap.setVisibility(selected ? GONE : VISIBLE);
    }
    if (nativeHeader != null) {
      nativeHeader.setVisibility(selected ? GONE : VISIBLE);
    }

    setBackgroundColor(selected ? COLOR_BACKGROUND : Color.TRANSPARENT);
    timelineView.setVisibility(selected ? VISIBLE : GONE);

    FrameLayout.LayoutParams tabsParams = (FrameLayout.LayoutParams) tabs.getLayoutParams();
    tabsParams.topMargin = selected ? 0 : Screen.dp(HEADER_RESERVED_DP);
    tabs.setLayoutParams(tabsParams);

    FrameLayout.LayoutParams timelineParams = (FrameLayout.LayoutParams) timelineView.getLayoutParams();
    timelineParams.topMargin = Screen.dp(TAB_HEIGHT_DP);
    timelineView.setLayoutParams(timelineParams);

    timelineTab.setTextColor(selected ? COLOR_SELECTED : COLOR_TEXT);
    chatsTab.setTextColor(selected ? COLOR_TEXT : COLOR_SELECTED);
    timelineTab.setBackgroundColor(selected ? 0xff222222 : COLOR_TAB);
    chatsTab.setBackgroundColor(selected ? COLOR_TAB : 0xff222222);
  }

  public void destroy() {
    if (destroyed) {
      return;
    }
    destroyed = true;
    timelineController.destroy();
  }
}
