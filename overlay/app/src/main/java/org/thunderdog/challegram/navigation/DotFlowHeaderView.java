/*
 * Telegram Dot — Abstract Flow home header.
 * Draw-only view: it does not replace Telegram X navigation or menu actions.
 */
package org.thunderdog.challegram.navigation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.Fonts;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.unsorted.Size;

import me.vkryl.android.widget.FrameLayoutFix;

public final class DotFlowHeaderView extends View {
  private static final int TITLE_COLOR = 0xFFFFFFFF;
  private static final int SUBTITLE_COLOR = 0xFF777777;
  private static final int FLOW_COLOR = 0xFF303030;
  private static final int ACCENT_COLOR = 0xFFE5202A;

  private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final Paint subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final Paint flowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path flowPath = new Path();

  private final float titleX = Screen.dp(72f);
  private final float titleBaseline = Screen.dp(30f);
  private final float subtitleBaseline = Screen.dp(43f);
  private final float markerRadius = Screen.dp(2.4f);

  public DotFlowHeaderView (Context context) {
    super(context);

    titlePaint.setColor(TITLE_COLOR);
    titlePaint.setTextSize(Screen.dp(20f));
    titlePaint.setTypeface(Fonts.getRobotoBold());

    subtitlePaint.setColor(SUBTITLE_COLOR);
    subtitlePaint.setTextSize(Screen.dp(8f));
    subtitlePaint.setTypeface(Fonts.getRobotoRegular());

    flowPaint.setColor(FLOW_COLOR);
    flowPaint.setStyle(Paint.Style.STROKE);
    flowPaint.setStrokeWidth(Screen.dp(1f));
    flowPaint.setStrokeCap(Paint.Cap.ROUND);
    flowPaint.setStrokeJoin(Paint.Join.ROUND);

    nodePaint.setStyle(Paint.Style.FILL);

    setLayoutParams(FrameLayoutFix.newParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      Size.getHeaderPortraitSize(),
      Gravity.TOP
    ));
    setWillNotDraw(false);
    setContentDescription("Telegram Dot");
  }

  @Override
  protected void onDraw (Canvas canvas) {
    super.onDraw(canvas);
    final float w = getWidth(), h = getHeight();
    if (w <= 0 || h <= 0) return;
    final boolean rtl = Lang.rtl();
    final int save = canvas.save();
    if (rtl) { canvas.translate(w, 0); canvas.scale(-1, 1); }
    // A clipped orbital graphic, kept clear of the title.
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    float cx = w - Screen.dp(8), cy = h + Screen.dp(22);
    float radius = Screen.dp(64);
    p.setShader(new android.graphics.RadialGradient(cx, cy, radius,
      new int[] {0xff090909, 0xff101010, 0xff777777},
      new float[] {0f, .78f, 1f}, android.graphics.Shader.TileMode.CLAMP));
    canvas.drawCircle(cx, cy, radius, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(Screen.dp(1));
    p.setColor(0xff9b101c);
    canvas.drawCircle(cx, cy, radius + Screen.dp(10), p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xff343434);
    for (int x = 0; x < 5; x++)
      for (int y = 0; y < 3; y++)
        canvas.drawCircle(Screen.dp(14 + x * 7), Screen.dp(10 + y * 7), Screen.dp(1), p);
    canvas.restoreToCount(save);
    titlePaint.setTextSize(Screen.dp(24));
    titlePaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
    float x = rtl ? w - Screen.dp(72) : Screen.dp(72);
    float y = h / 2 + Screen.dp(8);
    canvas.drawText("Telegram Dot", x, y, titlePaint);
    float tw = titlePaint.measureText("Telegram Dot");
    nodePaint.setColor(ACCENT_COLOR);
    canvas.drawCircle(x + (rtl ? -1 : 1) * (tw + Screen.dp(5)), y - Screen.dp(3), Screen.dp(3), nodePaint);
  }
}
