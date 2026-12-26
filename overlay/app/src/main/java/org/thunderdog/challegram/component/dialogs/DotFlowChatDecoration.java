package org.thunderdog.challegram.component.dialogs;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.thunderdog.challegram.tool.Screen;

/** Dynamic Grid cards, spaced independently while preserving native row interaction. */
public final class DotFlowChatDecoration extends RecyclerView.ItemDecoration {
  private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();

  public DotFlowChatDecoration() {
    surface.setColor(0xFF151515);
  }

  @Override public void getItemOffsets(@NonNull Rect outRect, @NonNull View view,
                                       @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
    if (view instanceof ChatView) {
      outRect.top = Screen.dp(3f);
      outRect.bottom = Screen.dp(3f);
    }
  }

  @Override public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
    int save = canvas.save();
    canvas.clipRect(0, parent.getPaddingTop(), parent.getWidth(),
      parent.getHeight() - parent.getPaddingBottom());
    float inset = Screen.dp(9f);
    float radius = Screen.dp(17f);
    for (int i = 0; i < parent.getChildCount(); i++) {
      View child = parent.getChildAt(i);
      if (!(child instanceof ChatView) ||
          parent.getChildAdapterPosition(child) == RecyclerView.NO_POSITION) continue;
      float top = child.getTop() + child.getTranslationY();
      rect.set(inset, top + Screen.dp(1f), parent.getWidth() - inset,
        top + child.getHeight() - Screen.dp(1f));
      canvas.drawRoundRect(rect, radius, radius, surface);
    }
    canvas.restoreToCount(save);
  }
}
