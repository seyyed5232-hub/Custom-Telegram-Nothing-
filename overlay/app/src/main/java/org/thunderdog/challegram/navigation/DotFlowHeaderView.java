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

    final boolean rtl = Lang.rtl();
    final float width = getMeasuredWidth();

    titlePaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
    subtitlePaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);

    final float textX = rtl ? width - titleX : titleX;
    canvas.drawText("DOT", textX, titleBaseline, titlePaint);
    canvas.drawText("MESSAGES / SIGNAL", textX, subtitleBaseline, subtitlePaint);

    final float titleWidth = titlePaint.measureText("DOT");
    final float markerX = rtl
      ? textX - titleWidth - Screen.dp(7f)
      : textX + titleWidth + Screen.dp(7f);
    nodePaint.setColor(ACCENT_COLOR);
    canvas.drawCircle(markerX, Screen.dp(23f), markerRadius, nodePaint);

    final float startX = rtl ? Screen.dp(110f) : width - Screen.dp(165f);
    final float endX = rtl ? Screen.dp(165f) : width - Screen.dp(110f);
    if (endX <= startX) {
      return;
    }

    flowPath.reset();
    if (rtl) {
      flowPath.moveTo(startX, Screen.dp(36f));
      flowPath.cubicTo(Screen.dp(126f), Screen.dp(10f), Screen.dp(160f), Screen.dp(49f), endX, Screen.dp(19f));
    } else {
      flowPath.moveTo(startX, Screen.dp(19f));
      flowPath.cubicTo(width - Screen.dp(160f), Screen.dp(49f), width - Screen.dp(126f), Screen.dp(10f), endX, Screen.dp(36f));
    }

    canvas.drawPath(flowPath, flowPaint);

    nodePaint.setColor(SUBTITLE_COLOR);
    canvas.drawCircle(startX, rtl ? Screen.dp(36f) : Screen.dp(19f), Screen.dp(1.6f), nodePaint);
    nodePaint.setColor(ACCENT_COLOR);
    canvas.drawCircle((startX + endX) / 2f, Screen.dp(29f), Screen.dp(2.1f), nodePaint);
    nodePaint.setColor(SUBTITLE_COLOR);
    canvas.drawCircle(endX, rtl ? Screen.dp(19f) : Screen.dp(36f), Screen.dp(1.6f), nodePaint);
  }
}
