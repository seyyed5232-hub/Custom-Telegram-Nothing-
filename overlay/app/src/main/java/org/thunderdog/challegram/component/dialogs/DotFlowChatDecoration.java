package org.thunderdog.challegram.component.dialogs;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.thunderdog.challegram.tool.Screen;

/**
 * Telegram Dot conversation surface.
 * Keeps Telegram X's ChatView hierarchy and touch handling intact while giving
 * each conversation a quiet, layered surface rather than a generic flat card.
 */
public final class DotFlowChatDecoration extends RecyclerView.ItemDecoration {
  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint highlight = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();

  public DotFlowChatDecoration() {
    outline.setStyle(Paint.Style.STROKE);
    outline.setStrokeWidth(Screen.dp(1f));
    outline.setColor(0xFF242424);
    highlight.setStyle(Paint.Style.STROKE);
    highlight.setStrokeWidth(Screen.dp(1f));
    highlight.setColor(0x12FFFFFF);
  }

  @Override public void getItemOffsets(@NonNull Rect outRect, @NonNull View view,
                                       @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
    if (view instanceof ChatView) {
      outRect.top = Screen.dp(4f);
      outRect.bottom = Screen.dp(4f);
    }
  }

  @Override public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
    int save = canvas.save();
    canvas.clipRect(0, parent.getPaddingTop(), parent.getWidth(),
      parent.getHeight() - parent.getPaddingBottom());
    float inset = Screen.dp(10f);
    float radius = Screen.dp(16f);
    float edge = Screen.dp(1f);
    for (int i = 0; i < parent.getChildCount(); i++) {
      View child = parent.getChildAt(i);
      if (!(child instanceof ChatView) ||
          parent.getChildAdapterPosition(child) == RecyclerView.NO_POSITION) continue;

      float top = child.getTop() + child.getTranslationY();
      rect.set(inset, top + edge, parent.getWidth() - inset,
        top + child.getHeight() - edge);

      int position = parent.getChildAdapterPosition(child);
      int base = (position & 1) == 0 ? 0xFF141414 : 0xFF111111;
      fill.setShader(new LinearGradient(0f, rect.top, 0f, rect.bottom,
        new int[] { base + 0x00000000, base, 0xFF101010 },
        null, Shader.TileMode.CLAMP));
      canvas.drawRoundRect(rect, radius, radius, fill);
      fill.setShader(null);

      canvas.drawRoundRect(rect, radius, radius, outline);

      // A restrained inner edge gives the surface depth without a visible divider.
      rect.inset(Screen.dp(1f), Screen.dp(1f));
      rect.top += Screen.dp(1f);
      canvas.drawLine(rect.left + Screen.dp(15f), rect.top,
        rect.right - Screen.dp(15f), rect.top, highlight);
    }
    canvas.restoreToCount(save);
  }
}
