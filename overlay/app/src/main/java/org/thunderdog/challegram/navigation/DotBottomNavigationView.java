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
import org.thunderdog.challegram.tool.Fonts;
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
    float pillWidth = Math.min(Screen.dp(292f), getWidth() - Screen.dp(24f));
    float inset = (getWidth() - pillWidth) / 2f;
    pill.set(inset, Screen.dp(3f), inset + pillWidth, getHeight() - Screen.dp(3f));
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(SURFACE);
    canvas.drawRoundRect(pill, Screen.dp(19f), Screen.dp(19f), paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Screen.dp(1f));
    paint.setColor(OUTLINE);
    canvas.drawRoundRect(pill, Screen.dp(19f), Screen.dp(19f), paint);
    paint.setStyle(Paint.Style.FILL);

    float slotWidth = pill.width() / ICONS.length;
    String[] labels = {"CHATS", "CALLS", "PEOPLE", "SETTINGS"};
    for (int i = 0; i < ICONS.length; i++) {
      int slot = Lang.rtl() ? ICONS.length - 1 - i : i;
      float cx = pill.left + slotWidth * (slot + .5f);
      int tint = i == selectedIndex ? ACTIVE : INACTIVE;
      if (i == selectedIndex) {
        paint.setColor(0xFF292929);
        canvas.drawRoundRect(cx - Screen.dp(19f), Screen.dp(5f),
          cx + Screen.dp(19f), getHeight() - Screen.dp(5f), Screen.dp(13f), Screen.dp(13f), paint);
      }
      int size = Screen.dp(19f);
      Drawable icon = getResources().getDrawable(ICONS[i]).mutate();
      icon.setTint(tint);
      icon.setBounds(Math.round(cx-size/2f), Screen.dp(7f),
        Math.round(cx+size/2f), Screen.dp(7f)+size);
      icon.draw(canvas);
      paint.setTypeface(Fonts.getRobotoMedium());
      paint.setTextSize(Screen.dp(7f));
      paint.setTextAlign(Paint.Align.CENTER);
      paint.setColor(tint);
      canvas.drawText(labels[i], cx, getHeight()-Screen.dp(10f), paint);
    }
  }

  @Override public boolean onTouchEvent(MotionEvent event) {
    if (event.getAction() == MotionEvent.ACTION_UP) {
      float pillWidth = Math.min(Screen.dp(292f), getWidth() - Screen.dp(24f));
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
