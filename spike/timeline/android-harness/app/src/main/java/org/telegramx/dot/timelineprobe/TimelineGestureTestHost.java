package org.telegramx.dot.timelineprobe;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Disposable Android dispatch harness. It has no Telegram/TDLib dependencies and
 * deliberately emits only visible probe events; it cannot mark a real message read.
 */
public final class TimelineGestureTestHost extends FrameLayout {
  private final TimelineGestureArbiter arbiter;
  private final TextView card;
  private final TextView status;
  private final Button mediaControl;
  private final Button directionToggle;
  private final Rect childBounds = new Rect();
  private final Rect directionBounds = new Rect();
  private final Rect statusBounds = new Rect();
  private boolean rtl;

  public TimelineGestureTestHost(Context context) {
    super(context);
    float density = getResources().getDisplayMetrics().density;
    float slopDp = ViewConfiguration.get(context).getScaledTouchSlop() / density;
    arbiter = new TimelineGestureArbiter(new TimelineGestureArbiter.Config(
        density, 24f, Math.max(1f, slopDp), 64f, 1.25f,
        TimelineGestureArbiter.Edge.START, true
    ));

    setBackgroundColor(Color.BLACK);
    setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

    card = new TextView(context);
    card.setTextColor(Color.WHITE);
    card.setTextSize(20f);
    card.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    card.setGravity(Gravity.CENTER);
    card.setText("TIMELINE GESTURE PROBE\n\nSwipe ← / →\nVertical drag = scroll\nLong press = native-preview placeholder\n\nScroll this card vertically. Vertical movement must never commit a read/remove action.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.\n\nVertical scroll test content.");
    card.setBackgroundColor(0xFF171717);
    card.setClickable(true);
    card.setLongClickable(true);
    card.setOnClickListener(v -> show("Tap preserved — no action"));
    card.setOnLongClickListener(v -> {
      TimelineGestureArbiter.Update update = arbiter.onNativeLongPress();
      show("Long press owner: " + update.state + "\nNo read action");
      return true;
    });
    ScrollView scrollView = new ScrollView(context);
    scrollView.setFillViewport(true);
    scrollView.addView(card, new ScrollView.LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT
    ));
    addView(scrollView, new FrameLayout.LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT
    ));

    status = new TextView(context);
    status.setTextColor(0xFFE0E0E0);
    status.setTextSize(12f);
    status.setPadding(dp(12), dp(8), dp(12), dp(8));
    status.setBackgroundColor(0xCC000000);
    status.setText("Ready · LTR · no Telegram data");
    status.setClickable(true);
    FrameLayout.LayoutParams statusParams = new FrameLayout.LayoutParams(
        LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START
    );
    addView(status, statusParams);

    mediaControl = new Button(context);
    mediaControl.setText("MEDIA CONTROL");
    mediaControl.setTextSize(10f);
    mediaControl.setOnClickListener(v -> show("Media control clicked — gesture excluded"));
    FrameLayout.LayoutParams mediaParams = new FrameLayout.LayoutParams(
        dp(144), dp(52), Gravity.BOTTOM | Gravity.END
    );
    mediaParams.setMargins(dp(12), dp(12), dp(12), dp(72));
    addView(mediaControl, mediaParams);

    directionToggle = new Button(context);
    directionToggle.setText("Switch RTL");
    directionToggle.setTextSize(10f);
    directionToggle.setOnClickListener(v -> {
      rtl = !rtl;
      setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
      directionToggle.setText(rtl ? "Switch LTR" : "Switch RTL");
      show("Layout direction: " + (rtl ? "RTL" : "LTR"));
    });
    FrameLayout.LayoutParams directionParams = new FrameLayout.LayoutParams(
        dp(120), dp(48), Gravity.BOTTOM | Gravity.END
    );
    directionParams.setMargins(dp(12), dp(12), dp(12), dp(12));
    addView(directionToggle, directionParams);
  }

  @Override
  public boolean onInterceptTouchEvent(MotionEvent event) {
    int action = event.getActionMasked();
    switch (action) {
      case MotionEvent.ACTION_DOWN: {
        boolean interactive = isOverInteractiveChild(event.getX(), event.getY());
        TimelineGestureArbiter.Update update = arbiter.begin(
            event.getX(), event.getY(), getWidth(), rtl, interactive
        );
        if (interactive) show("Interactive child owns pointer — no card gesture");
        return false;
      }
      case MotionEvent.ACTION_MOVE: {
        TimelineGestureArbiter.Update update = arbiter.move(event.getX(), event.getY());
        if (update.state == TimelineGestureArbiter.State.VERTICAL_SCROLL) {
          show("Vertical scroll — no action");
        } else if (update.interceptParent) {
          show("Gesture locked: " + update.state);
          return true;
        }
        return false;
      }
      case MotionEvent.ACTION_POINTER_DOWN:
      case MotionEvent.ACTION_CANCEL:
        arbiter.cancel();
        return false;
      default:
        return false;
    }
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_MOVE: {
        TimelineGestureArbiter.Update update = arbiter.move(event.getX(), event.getY());
        show("Gesture locked: " + update.state);
        return true;
      }
      case MotionEvent.ACTION_UP: {
        TimelineGestureArbiter.Action action = arbiter.finish(event.getX(), event.getY());
        show(actionLabel(action));
        performClick();
        return true;
      }
      case MotionEvent.ACTION_CANCEL:
      case MotionEvent.ACTION_POINTER_DOWN:
        arbiter.cancel();
        show("Cancelled — no action");
        return true;
      default:
        return true;
    }
  }

  @Override
  public boolean performClick() {
    super.performClick();
    return true;
  }

  @Override
  protected void onDetachedFromWindow() {
    arbiter.cancel();
    super.onDetachedFromWindow();
  }

  private boolean isOverInteractiveChild(float x, float y) {
    mediaControl.getHitRect(childBounds);
    directionToggle.getHitRect(directionBounds);
    status.getHitRect(statusBounds);
    int px = (int) x, py = (int) y;
    return childBounds.contains(px, py) || directionBounds.contains(px, py)
        || statusBounds.contains(px, py);
  }

  private String actionLabel(TimelineGestureArbiter.Action action) {
    switch (action) {
      case MARK_READ:
        return "PROBE ONLY: MARK_READ\nNo TDLib/read API called";
      case REMOVE_FROM_TIMELINE:
        return "PROBE ONLY: REMOVE_FROM_TIMELINE\nNo unread state changed";
      case OPEN_DRAWER:
        return "PROBE ONLY: DRAWER EDGE\nNo real drawer opened";
      default:
        return "No action committed";
    }
  }

  private void show(String message) {
    status.setText(message);
  }

  private int dp(float value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
