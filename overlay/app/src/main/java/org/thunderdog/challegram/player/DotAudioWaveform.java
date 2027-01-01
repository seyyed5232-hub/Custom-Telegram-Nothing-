package org.thunderdog.challegram.player;
import android.graphics.Canvas;
import android.graphics.Paint;
import org.thunderdog.challegram.tool.Screen;

/** Crisp square-cell renderer for the analyzed Dot music waveform. */
public final class DotAudioWaveform {
  private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
  private DotAudioWaveform () { }

  /** Fixed-height progress dots for the compact header player; no waveform or cursor. */
  public static void drawProgressDots (Canvas canvas, int startX, int centerY, int width,
                                       float progress, int playedColor, int idleColor) {
    if (width <= 0) return;
    final int count = 96;
    final float slot = (float) width / count;
    final float cell = Math.min(Screen.dp(2.5f), slot * 0.68f);
    final float clampedProgress = Math.max(0f, Math.min(1f, progress));
    for (int i = 0; i < count; i++) {
      float position = (float) i / count;
      PAINT.setColor(position < clampedProgress ? playedColor : idleColor);
      float x = startX + i * slot + (slot - cell) * 0.5f;
      canvas.drawRect(x, centerY - cell * 0.5f, x + cell, centerY + cell * 0.5f, PAINT);
    }
  }

  public static void draw (Canvas canvas, int startX, int centerY, int width, byte[] samples,
                           float played, float cursorProgress, float readyStart, float readyEnd,
                           int playedColor, int readyColor, int idleColor) {
    if (width <= 0) return;
    final int count = samples != null && samples.length > 0 ? samples.length : 96;
    final float slot = (float) width / count;
    final float cell = Math.min(Screen.dp(2.5f), slot * 0.68f);
    final float cellGap = Screen.dp(0.9f);
    final float stepY = cell + cellGap;
    final int maxRows = 7;
    for (int i = 0; i < count; i++) {
      float position = count <= 1 ? 0f : (float) i / (count - 1);
      int color = position <= played ? playedColor
        : (position >= readyStart && position <= readyEnd ? readyColor : idleColor);
      int amplitude = samples != null && i < samples.length ? samples[i] & 0xff : 0;
      int rows = samples == null ? 1 : 1 + Math.round((amplitude / 255f) * (maxRows - 1));
      float x = startX + i * slot + (slot - cell) * 0.5f;
      float firstY = centerY - ((rows - 1) * stepY + cell) * 0.5f;
      PAINT.setColor(color);
      for (int row = 0; row < rows; row++) {
        float y = firstY + row * stepY;
        canvas.drawRect(x, y, x + cell, y + cell, PAINT);
      }
    }
    float markerX = startX + width * Math.max(0f, Math.min(1f, cursorProgress));
    float markerWidth = Screen.dp(2f);
    float markerHeight = Screen.dp(27f);
    PAINT.setColor(playedColor);
    canvas.drawRect(markerX - markerWidth * 0.5f, centerY - markerHeight * 0.5f,
      markerX + markerWidth * 0.5f, centerY + markerHeight * 0.5f, PAINT);
  }
}