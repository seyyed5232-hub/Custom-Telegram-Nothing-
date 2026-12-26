/*
 * Telegram Dot — Dynamic Grid home header.
 * Native Telegram X filters are invoked through the supplied callback.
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

import me.vkryl.android.widget.FrameLayoutFix;

public final class DotFlowHeaderView extends View {
  public interface FilterListener {
    void onFilterSelected(int filter);
    default void onMoreFiltersRequested() { }
    default void onSearchRequested() { }
    default void onAdvancedFiltersRequested() { }
  }

  private static final int WHITE = 0xFFF4F4F4;
  private static final int MUTED = 0xFF858585;
  private static final int RED = 0xFFD71920;
  private static final int CHIP = 0xFF191919;
  private static final int CHIP_ACTIVE = RED;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final Paint spherePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint orbitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path orbit = new Path();
  private final RectF chip = new RectF();
  private final FilterListener listener;
  private int selectedFilter = 0;
  private final float[] chipLeft = new float[3];
  private final float[] chipRight = new float[3];
  private float moreLeft;
  private float moreRight;
  private float searchLeft;
  private float searchRight;
  private boolean moreFiltersVisible;
  private long touchDownAt;
  private float touchDownX;
  private float touchDownY;
  private final float chipTop;
  private final float chipBottom;

  public DotFlowHeaderView(Context context, FilterListener listener) {
    super(context);
    this.listener = listener;
    chipTop = Screen.dp(204f);
    chipBottom = Screen.dp(240f);
    setLayoutParams(FrameLayoutFix.newParams(
      ViewGroup.LayoutParams.MATCH_PARENT, Screen.dp(254f), Gravity.TOP
    ));
    setWillNotDraw(false);
    setClickable(true);
    setFocusable(true);
    setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    setContentDescription("Telegram Dot home");
  }

  public void setMoreFiltersVisible(boolean visible) {
    moreFiltersVisible = visible;
    invalidate();
  }

  public void setSelectedFilter(int filter) {
    selectedFilter = filter;
    invalidate();
  }

  @Override protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    final float w = getWidth(), h = getHeight();
    if (w <= 0 || h <= 0) return;
    final boolean rtl = Lang.rtl();
    int save = canvas.save();
    // Deep-black canvas with a luminous orbital object opposite the wordmark.
    float cx = rtl ? -Screen.dp(8) : w + Screen.dp(8), cy = Screen.dp(178), radius = Screen.dp(120);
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
    orbit.addOval(cx - radius - Screen.dp(18), cy - Screen.dp(17),
      cx + radius + Screen.dp(18), cy + Screen.dp(17), Path.Direction.CW);
    orbitPaint.setStyle(Paint.Style.STROKE);
    orbitPaint.setStrokeWidth(Screen.dp(1.7f));
    orbitPaint.setColor(0xFF8F1820);
    canvas.save();
    canvas.rotate(-27f, cx, cy);
    canvas.drawPath(orbit, orbitPaint);
    canvas.restore();
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(RED);
    canvas.drawCircle(cx + radius + Screen.dp(4), cy - Screen.dp(4), Screen.dp(3.2f), paint);
    paint.setColor(0xFF454545);
    for (int x = 0; x < 5; x++) for (int y = 0; y < 3; y++) {
      float dotX = rtl ? w - Screen.dp(24 + x * 7) : Screen.dp(24 + x * 7);
      canvas.drawCircle(dotX, Screen.dp(64 + y * 7), Screen.dp(1.1f), paint);
    }

    // Wordmark and small red signature dot.
    paint.setColor(WHITE);
    paint.setTypeface(Fonts.getRobotoBold());
    paint.setTextSize(Screen.dp(25));
    paint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
    float titleX = rtl ? w - Screen.dp(22) : Screen.dp(22);
    paint.setTypeface(Fonts.getRobotoRegular());
    paint.setTextSize(Screen.dp(25));
    paint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
    canvas.drawText("Telegram", titleX, Screen.dp(111), paint);

    paint.setColor(WHITE);
    paint.setTypeface(Fonts.getRobotoBold());
    paint.setTextSize(Screen.dp(53));
    canvas.drawText("Dot", titleX, Screen.dp(174), paint);
    float dotWidth = paint.measureText("Dot");
    paint.setColor(RED);
    canvas.drawCircle(rtl ? titleX - dotWidth - Screen.dp(7) : titleX + dotWidth + Screen.dp(7),
      Screen.dp(157), Screen.dp(5), paint);

    // Search remains a real native action, not a decorative glyph.
    searchLeft = rtl ? Screen.dp(12) : w - Screen.dp(56);
    searchRight = rtl ? Screen.dp(56) : w - Screen.dp(12);
    paint.setColor(WHITE);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Screen.dp(1.8f));
    float searchCx = rtl ? Screen.dp(34) : w - Screen.dp(34);
    float searchCy = Screen.dp(53);
    canvas.drawCircle(searchCx, searchCy, Screen.dp(6), paint);
    canvas.drawLine(searchCx + (rtl ? -Screen.dp(4) : Screen.dp(4)), searchCy + Screen.dp(4),
      searchCx + (rtl ? -Screen.dp(10) : Screen.dp(10)), searchCy + Screen.dp(10), paint);
    paint.setStyle(Paint.Style.FILL);

    String[] labels = {"All", "Groups", "Channels"};
    int[] filters = {0, 3, 4};
    float x = rtl ? w - Screen.dp(22) : Screen.dp(22);
    float gap = Screen.dp(8);
    float[] widths = {Screen.dp(48), Screen.dp(70), Screen.dp(80)};
    for (int i = 0; i < labels.length; i++) {
      float left = rtl ? x - widths[i] : x;
      float right = rtl ? x : x + widths[i];
      chipLeft[i] = left;
      chipRight[i] = right;
      chip.set(left, chipTop, right, chipBottom);
      paint.setColor(selectedFilter == filters[i] ? CHIP_ACTIVE : CHIP);
      canvas.drawRoundRect(chip, Screen.dp(17), Screen.dp(17), paint);
      paint.setColor(selectedFilter == filters[i] ? WHITE : 0xFFB7B7B7);
      paint.setTextSize(Screen.dp(11));
      paint.setTypeface(selectedFilter == filters[i] ? Fonts.getRobotoBold() : Fonts.getRobotoRegular());
      paint.setTextAlign(Paint.Align.CENTER);
      Paint.FontMetrics fm = paint.getFontMetrics();
      canvas.drawText(labels[i], chip.centerX(), chip.centerY() - (fm.ascent + fm.descent) / 2, paint);
      x += rtl ? -(widths[i] + gap) : widths[i] + gap;
    }

    if (moreFiltersVisible) {
      float moreWidth = Screen.dp(30);
      moreLeft = rtl ? x - moreWidth : x;
      moreRight = rtl ? x : x + moreWidth;
      chip.set(moreLeft, chipTop, moreRight, chipBottom);
      paint.setColor(selectedFilter != 0 && selectedFilter != 3 && selectedFilter != 4 ? CHIP_ACTIVE : CHIP);
      canvas.drawRoundRect(chip, Screen.dp(15), Screen.dp(15), paint);
      paint.setColor(WHITE);
      float moreCenter = chip.centerX();
      for (int i = -1; i <= 1; i++) {
        canvas.drawCircle(moreCenter + Screen.dp(i * 4), chip.centerY(), Screen.dp(1.35f), paint);
      }
    }
    canvas.restoreToCount(save);
  }

  @Override public boolean onTouchEvent(MotionEvent event) {
    if (event.getAction() == MotionEvent.ACTION_DOWN) {
      touchDownAt = SystemClock.uptimeMillis();
      touchDownX = event.getX();
      touchDownY = event.getY();
      return true;
    }
    if (event.getAction() == MotionEvent.ACTION_UP) {
      float x = event.getX();
      float y = event.getY();
      if (moreFiltersVisible && SystemClock.uptimeMillis() - touchDownAt >= 500L
          && y >= chipTop && y <= chipBottom
          && touchDownX >= chipLeft[0] && touchDownX <= chipRight[0]) {
        if (listener != null) listener.onAdvancedFiltersRequested();
        performClick();
        return true;
      }
      if (y >= Screen.dp(30) && y <= Screen.dp(78) && x >= searchLeft && x <= searchRight) {
        if (listener != null) listener.onSearchRequested();
        performClick();
        return true;
      }
      if (y >= chipTop && y <= chipBottom) {
        int[] filters = {0, 3, 4};
        for (int i = 0; i < 3; i++) {
          if (x >= chipLeft[i] && x <= chipRight[i]) {
            selectedFilter = filters[i];
            invalidate();
            if (listener != null) listener.onFilterSelected(filters[i]);
            performClick();
            return true;
          }
        }
        if (moreFiltersVisible && x >= moreLeft && x <= moreRight) {
          if (listener != null) listener.onMoreFiltersRequested();
          performClick();
          return true;
        }
      }
    }
    return true;
  }

  @Override public boolean performClick() {
    super.performClick();
    return true;
  }
}
