package org.thunderdog.challegram.navigation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.Screen;

public final class DotBottomNavigationView extends View {
  public interface Listener { void onItemSelected(int index); }

  private static final int ACTIVE = 0xFFEAEAEA;
  private static final int INACTIVE = 0xFF777777;
  private static final int SURFACE = 0xFF141414;
  private static final int OUTLINE = 0xFF303030;
  private static final int[] ICONS = {
    R.drawable.baseline_chat_bubble_24,
    R.drawable.baseline_phone_24,
    R.drawable.baseline_group_24,
    R.drawable.baseline_settings_24
  };

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF pill = new RectF();
  private final Listener listener;
  private int selectedIndex;

  public DotBottomNavigationView(Context context, Listener listener) {
    super(context);
    this.listener = listener;
    setClickable(true);
    setFocusable(true);
    setElevation(Screen.dp(10f));
    setContentDescription("Telegram Dot navigation");
  }

  public void setSelectedIndex(int index) {
    if (index >= 0 && index < ICONS.length) {
      selectedIndex = index;
      invalidate();
    }
  }

  @Override protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    float pillWidth = Math.min(Screen.dp(240f), getWidth() - Screen.dp(36f));
    float inset = (getWidth() - pillWidth) / 2f;
    float top = Screen.dp(4f);
    float bottom = getHeight() - Screen.dp(4f);
    pill.set(inset, top, inset + pillWidth, bottom);
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(SURFACE);
    canvas.drawRoundRect(pill, Screen.dp(28f), Screen.dp(28f), paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Screen.dp(1f));
    paint.setColor(OUTLINE);
    canvas.drawRoundRect(pill, Screen.dp(28f), Screen.dp(28f), paint);
    paint.setStyle(Paint.Style.FILL);

    // Small Nothing-style dot matrix balances the floating bar.
    paint.setColor(0xFF414141);
    float matrixStart = Lang.rtl() ? getWidth() - Screen.dp(36f) : Screen.dp(24f);
    for (int row = 0; row < 4; row++) {
      for (int column = 0; column < 3; column++) {
        canvas.drawCircle(matrixStart + (Lang.rtl() ? -1 : 1) * Screen.dp(column * 6f),
          Screen.dp(15f + row * 7f), Screen.dp(1.1f), paint);
      }
    }

    float slotWidth = pill.width() / ICONS.length;
    for (int i = 0; i < ICONS.length; i++) {
      int slot = Lang.rtl() ? ICONS.length - 1 - i : i;
      float cx = pill.left + slotWidth * (slot + .5f);
      int size = Screen.dp(24f);
      Drawable icon = getResources().getDrawable(ICONS[i]).mutate();
      icon.setTint(i == selectedIndex ? ACTIVE : INACTIVE);
      icon.setBounds(Math.round(cx - size / 2f), Math.round(pill.centerY() - size / 2f),
        Math.round(cx + size / 2f), Math.round(pill.centerY() + size / 2f));
      icon.draw(canvas);
    }
  }

  @Override public boolean onTouchEvent(MotionEvent event) {
    if (event.getAction() == MotionEvent.ACTION_UP) {
      float pillWidth = Math.min(Screen.dp(240f), getWidth() - Screen.dp(36f));
      float inset = (getWidth() - pillWidth) / 2f;
      if (event.getY() >= Screen.dp(4f) && event.getY() <= getHeight() - Screen.dp(4f)
          && event.getX() >= inset && event.getX() <= inset + pillWidth) {
        float slotWidth = pillWidth / ICONS.length;
        int slot = Math.min(ICONS.length - 1, (int) ((event.getX() - inset) / slotWidth));
        int index = Lang.rtl() ? ICONS.length - 1 - slot : slot;
        if (index == 0) {
          selectedIndex = 0;
          invalidate();
        }
        if (listener != null) listener.onItemSelected(index);
        performClick();
        return true;
      }
    }
    return true;
  }

  @Override public boolean performClick() {
    super.performClick();
    return true;
  }
}
