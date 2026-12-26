package org.thunderdog.challegram.component.dialogs;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import org.thunderdog.challegram.tool.Screen;

/** Dynamic Grid: rounded surfaces behind native chat rows. */
public final class DotFlowChatDecoration extends RecyclerView.ItemDecoration {
  private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();

  public DotFlowChatDecoration () {
    surface.setColor(0xff141414);
  }

  @Override
  public void onDraw (@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
    int save = canvas.save();
    canvas.clipRect(0, parent.getPaddingTop(), parent.getWidth(), parent.getHeight() - parent.getPaddingBottom());
    float inset = Screen.dp(8), gap = Screen.dp(2), radius = Screen.dp(16);
    for (int i = 0; i < parent.getChildCount(); i++) {
      View child = parent.getChildAt(i);
      if (!(child instanceof ChatView) || parent.getChildAdapterPosition(child) == RecyclerView.NO_POSITION) continue;
      float top = child.getTop() + child.getTranslationY();
      rect.set(inset, top + gap, parent.getWidth() - inset, top + child.getHeight() - gap);
      canvas.drawRoundRect(rect, radius, radius, surface);
    }
    canvas.restoreToCount(save);
  }
}
