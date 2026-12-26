/*
 * Telegram Dot — thumb-first unread Focus Tray launcher.
 * It routes to Telegram X's native unread filter; it does not maintain a second chat list.
 */
package org.thunderdog.challegram.navigation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import org.thunderdog.challegram.tool.Fonts;
import org.thunderdog.challegram.tool.Screen;

public final class DotFocusTrayView extends View {
  public interface Listener {
    void onUnreadRequested();
  }

  private static final int SURFACE = 0xFF151515;
  private static final int OUTLINE = 0xFF303030;
  private static final int WHITE = 0xFFF4F4F4;
  private static final int MUTED = 0xFF969696;
  private static final int RED = 0xFFD71920;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final RectF pill = new RectF();
  private final Listener listener;
  private int unreadCount;
  private boolean active;
  private float downX;
  private float downY;

  public DotFocusTrayView(Context context, Listener listener) {
    super(context);
    this.listener = listener;
    setClickable(true);
    setFocusable(true);
    setContentDescription("Focus Tray, open unread conversations");
  }

  public void setUnreadCount(int count) {
    int safeCount = Math.max(0, count);
    if (unreadCount != safeCount) {
      unreadCount = safeCount;
      updateDescription();
      invalidate();
    }
  }

  public void setActive(boolean active) {
    if (this.active != active) {
      this.active = active;
      invalidate();
    }
  }

  private void updateDescription() {
    setContentDescription(unreadCount == 0
      ? "Focus Tray, no unread conversations"
      : "Focus Tray, " + unreadCount + " unread conversations");
  }

  @Override protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    if (getWidth() <= 0 || getHeight() <= 0) return;

    float pillWidth = Math.min(Screen.dp(244f), getWidth() - Screen.dp(32f));
    float left = (getWidth() - pillWidth) / 2f;
    pill.set(left, Screen.dp(3f), left + pillWidth, getHeight() - Screen.dp(3f));

    paint.setStyle(Paint.Style.FILL);
    paint.setColor(active ? 0xFF361216 : SURFACE);
    canvas.drawRoundRect(pill, Screen.dp(17f), Screen.dp(17f), paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Screen.dp(1f));
    paint.setColor(active ? 0xFF6D1A22 : OUTLINE);
    canvas.drawRoundRect(pill, Screen.dp(17f), Screen.dp(17f), paint);
    paint.setStyle(Paint.Style.FILL);

    float dotX = pill.left + Screen.dp(15f);
    float centerY = pill.centerY();
    paint.setColor(unreadCount > 0 ? RED : MUTED);
    canvas.drawCircle(dotX, centerY, Screen.dp(3.2f), paint);

    paint.setTypeface(Fonts.getRobotoMedium());
    paint.setTextSize(Screen.dp(10f));
    paint.setTextAlign(Paint.Align.LEFT);
    paint.setColor(active ? WHITE : 0xFFBEBEBE);
    String label = unreadCount > 0
      ? "FOCUS  ·  " + unreadCount + " UNREAD"
      : "FOCUS  ·  ALL CLEAR";
    Paint.FontMetrics metrics = paint.getFontMetrics();
    canvas.drawText(label, pill.left + Screen.dp(27f),
      centerY - (metrics.ascent + metrics.descent) / 2f, paint);

    // Upward chevron hints that the tray is a bottom-first shortcut.
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Screen.dp(1.6f));
    paint.setStrokeCap(Paint.Cap.ROUND);
    paint.setStrokeJoin(Paint.Join.ROUND);
    paint.setColor(active ? WHITE : MUTED);
    float arrowX = pill.right - Screen.dp(14f);
    canvas.drawLine(arrowX - Screen.dp(4f), centerY + Screen.dp(2f),
      arrowX, centerY - Screen.dp(2f), paint);
    canvas.drawLine(arrowX, centerY - Screen.dp(2f),
      arrowX + Screen.dp(4f), centerY + Screen.dp(2f), paint);
    paint.setStyle(Paint.Style.FILL);
  }

  @Override public boolean onTouchEvent(MotionEvent event) {
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = event.getX();
        downY = event.getY();
        return true;
      case MotionEvent.ACTION_UP:
        float dx = Math.abs(event.getX() - downX);
        float dy = downY - event.getY();
        if (dx <= Screen.dp(48f) && (dy >= Screen.dp(5f) || dy <= Screen.dp(5f))) {
          if (listener != null) listener.onUnreadRequested();
          performClick();
        } else if (listener != null) {
          listener.onUnreadRequested();
          performClick();
        }
        return true;
      case MotionEvent.ACTION_CANCEL:
        return true;
    }
    return true;
  }

  @Override public boolean performClick() {
    super.performClick();
    return true;
  }
}
