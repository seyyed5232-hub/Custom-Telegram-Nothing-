/*
 * Telegram Dot — Dynamic Grid home header.
 * Native Telegram X folders, filters and search are supplied by MainController.
 */
package org.thunderdog.challegram.navigation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.Fonts;
import org.thunderdog.challegram.tool.Screen;

import java.util.ArrayList;
import java.util.List;

import me.vkryl.android.widget.FrameLayoutFix;

public final class DotFlowHeaderView extends View {
  public interface FilterListener {
    void onFilterSelected(int filter);
    default void onFolderSelected(int pagerPosition) { }
    default void onFolderLongPressed(int pagerPosition) { }
    default void onFolderHubRequested() { }
    default void onSavedMessagesRequested() { }
    default void onMoreFiltersRequested() { }
    default void onSearchRequested() { }
    default void onAdvancedFiltersRequested() { }
  }

  public static final class FolderItem {
    public final String title;
    public final int pagerPosition;
    public final boolean savedMessages;
    public final int unreadCount;

    public FolderItem(String title, int pagerPosition, boolean savedMessages) {
      this(title, pagerPosition, savedMessages, 0);
    }

    public FolderItem(String title, int pagerPosition, boolean savedMessages, int unreadCount) {
      this.title = title == null ? "" : title;
      this.pagerPosition = pagerPosition;
      this.savedMessages = savedMessages;
      this.unreadCount = Math.max(0, unreadCount);
    }
  }

  private static final int WHITE = 0xFFF4F4F4;
  private static final int MUTED = 0xFF858585;
  private static final int RED = 0xFFD71920;
  private static final int CHIP = 0xFF191919;
  private static final int CHIP_ACTIVE = RED;
  private static final float HEADER_HEIGHT_DP = 300f;
  private static final float HUB_CENTER_Y_DP = 49f;
  private static final float FOLDER_LABEL_TOP_DP = 178f;
  private static final float FOLDER_TOP_DP = 186f;
  private static final float FOLDER_BOTTOM_DP = 242f;
  private static final float FILTER_TOP_DP = 252f;
  private static final float FILTER_BOTTOM_DP = 288f;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final Paint spherePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint orbitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path orbit = new Path();
  private final RectF chip = new RectF();
  private final RectF folderHubBounds = new RectF();
  private final ArrayList<FolderItem> folderItems = new ArrayList<>();
  private final ArrayList<RectF> folderBounds = new ArrayList<>();
  private final FilterListener listener;

  private int selectedFilter;
  private int selectedFolderPosition;
  private float folderViewportLeft;
  private float folderViewportRight;
  private float folderScroll;
  private float folderMaxScroll;
  private float lastTouchX;
  private float touchDownX;
  private float touchDownY;
  private long touchDownAt;
  private boolean folderRowPressed;
  private boolean folderRowDragged;

  private final float[] filterLeft = new float[3];
  private final float[] filterRight = new float[3];
  private float searchLeft;
  private float searchRight;

  public DotFlowHeaderView(Context context, FilterListener listener) {
    super(context);
    this.listener = listener;
    setLayoutParams(FrameLayoutFix.newParams(
      ViewGroup.LayoutParams.MATCH_PARENT, Screen.dp(HEADER_HEIGHT_DP), Gravity.TOP
    ));
    setWillNotDraw(false);
    setClickable(true);
    setFocusable(true);
    setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    setContentDescription("Telegram Dot home");
  }

  /** Kept for workflow compatibility; the dedicated Folder Orb now owns folder navigation. */
  public void setMoreFiltersVisible(boolean visible) {
    invalidate();
  }

  public void setFolders(List<FolderItem> items, int selectedPagerPosition) {
    folderItems.clear();
    if (items != null) {
      for (FolderItem item : items) {
        if (item != null && !item.title.isEmpty()) folderItems.add(item);
      }
    }
    selectedFolderPosition = selectedPagerPosition;
    folderScroll = Math.min(folderScroll, folderMaxScroll);
    invalidate();
  }

  public void setSelectedFolderPosition(int position) {
    if (selectedFolderPosition != position) {
      selectedFolderPosition = position;
      invalidate();
    }
  }

  public void setSelectedFilter(int filter) {
    if (selectedFilter != filter) {
      selectedFilter = filter;
      invalidate();
    }
  }

  private void drawFolderOrb(Canvas canvas, boolean rtl, float width) {
    float cx = rtl ? width - Screen.dp(34f) : Screen.dp(34f);
    float cy = Screen.dp(HUB_CENTER_Y_DP);
    float radius = Screen.dp(21f);
    folderHubBounds.set(cx - radius, cy - radius, cx + radius, cy + radius);

    paint.setStyle(Paint.Style.FILL);
    paint.setColor(0xFF111111);
    canvas.drawCircle(cx, cy, radius, paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Screen.dp(1f));
    paint.setColor(0xFF343434);
    canvas.drawCircle(cx, cy, radius, paint);

    // Two offset folder outlines form a compact "space switcher" mark.
    float direction = rtl ? -1f : 1f;
    RectF back = new RectF(cx - Screen.dp(9f), cy - Screen.dp(7f),
      cx + Screen.dp(8f), cy + Screen.dp(6f));
    canvas.drawRoundRect(back, Screen.dp(2f), Screen.dp(2f), paint);
    Path front = new Path();
    front.moveTo(cx - direction * Screen.dp(9f), cy - Screen.dp(3f));
    front.lineTo(cx - direction * Screen.dp(3f), cy - Screen.dp(3f));
    front.lineTo(cx - direction * Screen.dp(1f), cy - Screen.dp(1f));
    front.lineTo(cx + direction * Screen.dp(9f), cy - Screen.dp(1f));
    front.lineTo(cx + direction * Screen.dp(9f), cy + Screen.dp(8f));
    front.quadTo(cx + direction * Screen.dp(9f), cy + Screen.dp(10f),
      cx + direction * Screen.dp(7f), cy + Screen.dp(10f));
    front.lineTo(cx - direction * Screen.dp(7f), cy + Screen.dp(10f));
    front.quadTo(cx - direction * Screen.dp(9f), cy + Screen.dp(10f),
      cx - direction * Screen.dp(9f), cy + Screen.dp(8f));
    front.close();
    paint.setColor(WHITE);
    canvas.drawPath(front, paint);

    paint.setStyle(Paint.Style.FILL);
    paint.setColor(RED);
    canvas.drawCircle(cx + direction * Screen.dp(11f), cy - Screen.dp(12f),
      Screen.dp(3f), paint);
    paint.setStyle(Paint.Style.FILL);
  }

  private void drawFolderRow(Canvas canvas, boolean rtl, float width) {
    paint.setTypeface(Fonts.getRobotoMedium());
    paint.setTextSize(Screen.dp(9f));
    paint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
    paint.setColor(0xFF777777);
    canvas.drawText("YOUR SPACES", rtl ? width - Screen.dp(22f) : Screen.dp(22f),
      Screen.dp(FOLDER_LABEL_TOP_DP), paint);

    folderViewportLeft = Screen.dp(16f);
    folderViewportRight = width - Screen.dp(16f);
    float viewportWidth = Math.max(0f, folderViewportRight - folderViewportLeft);
    float gap = Screen.dp(7f);
    float[] widths = new float[folderItems.size()];
    float contentWidth = 0f;

    paint.setTypeface(Fonts.getRobotoRegular());
    paint.setTextSize(Screen.dp(11f));
    for (int i = 0; i < folderItems.size(); i++) {
      FolderItem item = folderItems.get(i);
      float badgeReserve = item.unreadCount > 0 ? Screen.dp(22f) : 0f;
      widths[i] = Math.max(Screen.dp(116f),
        Math.min(Screen.dp(140f), paint.measureText(item.title) + Screen.dp(52f) + badgeReserve));
      contentWidth += widths[i] + (i == folderItems.size() - 1 ? 0f : gap);
    }
    folderMaxScroll = Math.max(0f, contentWidth - viewportWidth);
    folderScroll = Math.max(0f, Math.min(folderScroll, folderMaxScroll));

    folderBounds.clear();
    int save = canvas.save();
    canvas.clipRect(folderViewportLeft, Screen.dp(FOLDER_TOP_DP - 2f),
      folderViewportRight, Screen.dp(FOLDER_BOTTOM_DP + 2f));
    float cursor = rtl ? folderViewportRight + folderScroll : folderViewportLeft - folderScroll;

    for (int i = 0; i < folderItems.size(); i++) {
      FolderItem item = folderItems.get(i);
      float left;
      float right;
      if (rtl) {
        right = cursor;
        left = right - widths[i];
        cursor = left - gap;
      } else {
        left = cursor;
        right = left + widths[i];
        cursor = right + gap;
      }

      RectF bounds = new RectF(left, Screen.dp(FOLDER_TOP_DP), right, Screen.dp(FOLDER_BOTTOM_DP));
      folderBounds.add(bounds);
      chip.set(bounds);

      boolean selected = !item.savedMessages && item.pagerPosition == selectedFolderPosition;
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(selected ? 0xFF2B1114 : 0xFF151515);
      canvas.drawRoundRect(chip, Screen.dp(13f), Screen.dp(13f), paint);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(Screen.dp(1f));
      paint.setColor(selected ? RED : 0xFF303030);
      canvas.drawRoundRect(chip, Screen.dp(13f), Screen.dp(13f), paint);
      paint.setStyle(Paint.Style.FILL);

      float centerY = chip.centerY();
      float iconCenterX = rtl ? chip.right - Screen.dp(20f) : chip.left + Screen.dp(20f);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(Screen.dp(1.35f));
      paint.setStrokeCap(Paint.Cap.ROUND);
      paint.setStrokeJoin(Paint.Join.ROUND);
      paint.setColor(selected ? RED : 0xFF9A9A9A);

      if (item.savedMessages) {
        Path bookmark = new Path();
        bookmark.moveTo(iconCenterX - Screen.dp(6f), centerY - Screen.dp(8f));
        bookmark.lineTo(iconCenterX + Screen.dp(6f), centerY - Screen.dp(8f));
        bookmark.lineTo(iconCenterX + Screen.dp(6f), centerY + Screen.dp(8f));
        bookmark.lineTo(iconCenterX, centerY + Screen.dp(4f));
        bookmark.lineTo(iconCenterX - Screen.dp(6f), centerY + Screen.dp(8f));
        bookmark.close();
        canvas.drawPath(bookmark, paint);
      } else {
        RectF folderIcon = new RectF(iconCenterX - Screen.dp(8f), centerY - Screen.dp(5f),
          iconCenterX + Screen.dp(8f), centerY + Screen.dp(7f));
        canvas.drawRoundRect(folderIcon, Screen.dp(2f), Screen.dp(2f), paint);
        canvas.drawLine(iconCenterX - Screen.dp(7f), centerY - Screen.dp(5f),
          iconCenterX - Screen.dp(3f), centerY - Screen.dp(8f), paint);
        canvas.drawLine(iconCenterX - Screen.dp(3f), centerY - Screen.dp(8f),
          iconCenterX + Screen.dp(2f), centerY - Screen.dp(8f), paint);
      }

      float textLeft = rtl ? chip.left + Screen.dp(10f) : chip.left + Screen.dp(36f);
      float textRight = rtl ? chip.right - Screen.dp(36f) : chip.right - Screen.dp(10f);
      if (item.unreadCount > 0) {
        String badgeText = item.unreadCount > 99 ? "99+" : String.valueOf(item.unreadCount);
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Fonts.getRobotoMedium());
        paint.setTextSize(Screen.dp(9f));
        float badgeWidth = Math.max(Screen.dp(18f), paint.measureText(badgeText) + Screen.dp(8f));
        float badgeLeft = rtl ? chip.left + Screen.dp(7f) : chip.right - Screen.dp(7f) - badgeWidth;
        float badgeRight = badgeLeft + badgeWidth;
        RectF badge = new RectF(badgeLeft, centerY - Screen.dp(9f), badgeRight, centerY + Screen.dp(9f));
        paint.setColor(selected ? RED : 0xFF302024);
        canvas.drawRoundRect(badge, Screen.dp(9f), Screen.dp(9f), paint);
        paint.setColor(selected ? WHITE : 0xFFE7A7AC);
        paint.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics badgeMetrics = paint.getFontMetrics();
        canvas.drawText(badgeText, badge.centerX(),
          centerY - (badgeMetrics.ascent + badgeMetrics.descent) / 2f, paint);
        if (rtl) textLeft = badge.right + Screen.dp(6f);
        else textRight = badge.left - Screen.dp(6f);
      }

      paint.setStyle(Paint.Style.FILL);
      paint.setTypeface(selected ? Fonts.getRobotoMedium() : Fonts.getRobotoRegular());
      paint.setTextSize(Screen.dp(11f));
      paint.setColor(selected ? WHITE : 0xFFD0D0D0);
      paint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
      float maxTextWidth = Math.max(Screen.dp(12f), textRight - textLeft);
      int chars = paint.breakText(item.title, true, maxTextWidth, null);
      String label = chars < item.title.length()
        ? item.title.substring(0, Math.max(1, chars - 1)) + "…"
        : item.title;
      Paint.FontMetrics metrics = paint.getFontMetrics();
      float labelX = rtl ? textRight : textLeft;
      canvas.drawText(label, labelX,
        centerY - (metrics.ascent + metrics.descent) / 2f, paint);
    }
    canvas.restoreToCount(save);
  }

  private void drawFilterRow(Canvas canvas, boolean rtl, float width) {
    String[] labels = {"All", "Groups", "Channels"};
    int[] filters = {0, 3, 4};
    float x = rtl ? width - Screen.dp(22f) : Screen.dp(22f);
    float gap = Screen.dp(8f);
    float[] widths = {Screen.dp(48f), Screen.dp(70f), Screen.dp(80f)};
    paint.setTypeface(Fonts.getRobotoRegular());
    paint.setTextSize(Screen.dp(11f));

    for (int i = 0; i < labels.length; i++) {
      float left = rtl ? x - widths[i] : x;
      float right = rtl ? x : x + widths[i];
      filterLeft[i] = left;
      filterRight[i] = right;
      chip.set(left, Screen.dp(FILTER_TOP_DP), right, Screen.dp(FILTER_BOTTOM_DP));
      boolean selected = selectedFilter == filters[i];
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(selected ? CHIP_ACTIVE : CHIP);
      canvas.drawRoundRect(chip, Screen.dp(18f), Screen.dp(18f), paint);
      paint.setColor(selected ? WHITE : 0xFFB7B7B7);
      paint.setTypeface(selected ? Fonts.getRobotoMedium() : Fonts.getRobotoRegular());
      paint.setTextAlign(Paint.Align.CENTER);
      Paint.FontMetrics metrics = paint.getFontMetrics();
      canvas.drawText(labels[i], chip.centerX(),
        chip.centerY() - (metrics.ascent + metrics.descent) / 2f, paint);
      x += rtl ? -(widths[i] + gap) : widths[i] + gap;
    }
  }

  @Override protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    final float width = getWidth();
    if (width <= 0f || getHeight() <= 0f) return;
    final boolean rtl = Lang.rtl();
    int save = canvas.save();

    // Deep-black canvas with the existing luminous orbital object.
    float cx = rtl ? -Screen.dp(8f) : width + Screen.dp(8f);
    float cy = Screen.dp(165f);
    float radius = Screen.dp(120f);
    spherePaint.setShader(new RadialGradient(cx, cy, radius * 1.55f,
      new int[] {0x35D71920, 0x18D71920, 0x00000000},
      new float[] {0f, .58f, 1f}, Shader.TileMode.CLAMP));
    canvas.drawCircle(cx, cy, radius * 1.55f, spherePaint);
    spherePaint.setShader(new RadialGradient(cx - radius * .28f, cy - radius * .32f, radius * 1.65f,
      new int[] {0xFF5A5A5A, 0xFF242424, 0xFF090909, 0xFF000000},
      new float[] {0f, .28f, .72f, 1f}, Shader.TileMode.CLAMP));
    canvas.drawCircle(cx, cy, radius, spherePaint);
    spherePaint.setShader(null);

    orbit.reset();
    orbit.addOval(cx - radius - Screen.dp(18f), cy - Screen.dp(17f),
      cx + radius + Screen.dp(18f), cy + Screen.dp(17f), Path.Direction.CW);
    orbitPaint.setStyle(Paint.Style.STROKE);
    orbitPaint.setStrokeWidth(Screen.dp(1.7f));
    orbitPaint.setColor(0xFF8F1820);
    canvas.save();
    canvas.rotate(-27f, cx, cy);
    canvas.drawPath(orbit, orbitPaint);
    canvas.restore();
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(RED);
    canvas.drawCircle(cx + radius + Screen.dp(4f), cy - Screen.dp(4f),
      Screen.dp(3.2f), paint);

    drawFolderOrb(canvas, rtl, width);

    // Wordmark and small red signature dot.
    paint.setColor(WHITE);
    paint.setTypeface(Fonts.getRobotoRegular());
    paint.setTextSize(Screen.dp(25f));
    paint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
    float titleX = rtl ? width - Screen.dp(22f) : Screen.dp(22f);
    canvas.drawText("Telegram", titleX, Screen.dp(101f), paint);

    paint.setColor(WHITE);
    paint.setTypeface(Fonts.getRobotoBold());
    paint.setTextSize(Screen.dp(53f));
    canvas.drawText("Dot", titleX, Screen.dp(155f), paint);
    float dotWidth = paint.measureText("Dot");
    paint.setColor(RED);
    canvas.drawCircle(rtl ? titleX - dotWidth - Screen.dp(7f) : titleX + dotWidth + Screen.dp(7f),
      Screen.dp(147f), Screen.dp(5f), paint);

    // Search remains a real native action.
    searchLeft = rtl ? Screen.dp(12f) : width - Screen.dp(56f);
    searchRight = rtl ? Screen.dp(56f) : width - Screen.dp(12f);
    paint.setColor(WHITE);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Screen.dp(1.8f));
    float searchCx = rtl ? Screen.dp(34f) : width - Screen.dp(34f);
    float searchCy = Screen.dp(HUB_CENTER_Y_DP);
    canvas.drawCircle(searchCx, searchCy, Screen.dp(6f), paint);
    canvas.drawLine(searchCx + (rtl ? -Screen.dp(4f) : Screen.dp(4f)), searchCy + Screen.dp(4f),
      searchCx + (rtl ? -Screen.dp(10f) : Screen.dp(10f)), searchCy + Screen.dp(10f), paint);
    paint.setStyle(Paint.Style.FILL);

    drawFolderRow(canvas, rtl, width);
    drawFilterRow(canvas, rtl, width);
    canvas.restoreToCount(save);
  }

  private void clampFolderScroll() {
    folderScroll = Math.max(0f, Math.min(folderScroll, folderMaxScroll));
  }

  @Override public boolean onTouchEvent(MotionEvent event) {
    final float x = event.getX();
    final float y = event.getY();
    final boolean rtl = Lang.rtl();

    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        touchDownAt = SystemClock.uptimeMillis();
        touchDownX = lastTouchX = x;
        touchDownY = y;
        folderRowPressed = y >= Screen.dp(FOLDER_TOP_DP - 3f) && y <= Screen.dp(FOLDER_BOTTOM_DP + 3f);
        folderRowDragged = false;
        return true;

      case MotionEvent.ACTION_MOVE:
        if (folderRowPressed) {
          float delta = x - lastTouchX;
          if (Math.abs(x - touchDownX) >= Screen.dp(5f)) folderRowDragged = true;
          if (folderRowDragged) {
            folderScroll += rtl ? delta : -delta;
            clampFolderScroll();
            invalidate();
          }
          lastTouchX = x;
          return true;
        }
        return true;

      case MotionEvent.ACTION_UP:
        if (folderRowPressed) {
          if (!folderRowDragged) {
            long holdDuration = SystemClock.uptimeMillis() - touchDownAt;
            for (int i = 0; i < folderBounds.size() && i < folderItems.size(); i++) {
              if (folderBounds.get(i).contains(x, y)) {
                FolderItem item = folderItems.get(i);
                if (listener != null) {
                  if (item.savedMessages) {
                    listener.onSavedMessagesRequested();
                  } else if (holdDuration >= 500L) {
                    listener.onFolderLongPressed(item.pagerPosition);
                  } else {
                    listener.onFolderSelected(item.pagerPosition);
                  }
                }
                performClick();
                folderRowPressed = false;
                return true;
              }
            }
          }
          folderRowPressed = false;
          performClick();
          return true;
        }

        // Hold on All opens Telegram X's advanced native filter controls.
        if (y >= Screen.dp(FILTER_TOP_DP) && y <= Screen.dp(FILTER_BOTTOM_DP)
            && touchDownY >= Screen.dp(FILTER_TOP_DP) && touchDownY <= Screen.dp(FILTER_BOTTOM_DP)
            && SystemClock.uptimeMillis() - touchDownAt >= 500L
            && touchDownX >= filterLeft[0] && touchDownX <= filterRight[0]) {
          if (listener != null) listener.onAdvancedFiltersRequested();
          performClick();
          return true;
        }

        if (folderHubBounds.contains(x, y)) {
          if (listener != null) listener.onFolderHubRequested();
          performClick();
          return true;
        }

        if (y >= Screen.dp(30f) && y <= Screen.dp(78f) && x >= searchLeft && x <= searchRight) {
          if (listener != null) listener.onSearchRequested();
          performClick();
          return true;
        }

        if (y >= Screen.dp(FILTER_TOP_DP) && y <= Screen.dp(FILTER_BOTTOM_DP)) {
          int[] filters = {0, 3, 4};
          for (int i = 0; i < 3; i++) {
            if (x >= filterLeft[i] && x <= filterRight[i]) {
              selectedFilter = filters[i];
              invalidate();
              if (listener != null) listener.onFilterSelected(filters[i]);
              performClick();
              return true;
            }
          }
        }
        return true;

      case MotionEvent.ACTION_CANCEL:
        folderRowPressed = false;
        folderRowDragged = false;
        return true;
    }
    return true;
  }

  @Override public boolean performClick() {
    super.performClick();
    return true;
  }
}
