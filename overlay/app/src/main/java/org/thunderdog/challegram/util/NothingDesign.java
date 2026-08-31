/*
 * Telegram X — Nothing Edition
 * Visual layer for the community fork.
 *
 * This file is intentionally isolated from Telegram's data/business logic.
 * It only adds the fork's visual language: monochrome surfaces, a red signal
 * accent and restrained dot-matrix details.
 */
package org.thunderdog.challegram.util;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Paints;
import org.thunderdog.challegram.tool.Screen;

import me.vkryl.core.ColorUtils;

public final class NothingDesign {
  private static final int ACCENT = 0xFFD71920;
  private static final int PAPER = 0xFFF2F2F0;

  private static final Paint DOT_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
  private static final RectF RECT = new RectF();

  private NothingDesign () { }

  public static int accentColor () {
    return ACCENT;
  }

  public static void drawChatRow (Canvas c, int width, int height, boolean unread, float selected) {
    if (selected <= 0f && !unread) {
      return;
    }

    final float inset = Screen.dp(4f);
    final float radius = Screen.dp(18f);

    int color = unread
      ? ColorUtils.alphaColor(.055f, PAPER)
      : ColorUtils.alphaColor(.08f, ACCENT);
    if (selected > 0f) {
      color = ColorUtils.compositeColor(
        ColorUtils.alphaColor(selected, ColorUtils.alphaColor(.12f, ACCENT)),
        color
      );
    }

    RECT.set(inset, Screen.dp(2f), width - inset, height - Screen.dp(2f));
    c.drawRoundRect(RECT, radius, radius, Paints.fillingPaint(color));

    if (unread) {
      final float barWidth = Screen.dp(2f);
      RECT.set(0, Screen.dp(17f), barWidth, height - Screen.dp(17f));
      c.drawRoundRect(RECT, barWidth / 2f, barWidth / 2f, Paints.fillingPaint(ACCENT));
    }
  }

  public static void drawAvatarRing (Canvas c, float cx, float cy, float radius, boolean unread, float selected) {
    if (!unread && selected <= 0f) {
      return;
    }

    DOT_PAINT.setStyle(Paint.Style.STROKE);
    DOT_PAINT.setStrokeWidth(Screen.dp(unread ? 1.5f : 1f));
    DOT_PAINT.setColor(unread
      ? ACCENT
      : ColorUtils.alphaColor(.45f, ACCENT));
    c.drawCircle(cx, cy, radius + Screen.dp(2.5f), DOT_PAINT);
  }

  public static void drawDotMatrix (Canvas c, float right, float top, float dot, int columns, int rows, float alpha) {
    if (alpha <= 0f) {
      return;
    }

    DOT_PAINT.setStyle(Paint.Style.FILL);
    DOT_PAINT.setColor(ColorUtils.alphaColor(.16f * alpha, Theme.headerTextColor()));

    final float gap = Screen.dp(4f);
    final float radius = Screen.dp(.75f);
    final float step = dot + gap;

    for (int row = 0; row < rows; row++) {
      for (int column = 0; column < columns; column++) {
        if (((row + column) & 1) == 1) {
          continue;
        }
        final float x = right - column * step;
        final float y = top + row * step;
        c.drawCircle(x, y, radius, DOT_PAINT);
      }
    }
  }
}
