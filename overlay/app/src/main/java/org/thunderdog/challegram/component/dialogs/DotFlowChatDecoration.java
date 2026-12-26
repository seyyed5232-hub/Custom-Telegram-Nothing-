/*
 * Telegram Dot — Abstract Flow chat-list decoration.
 * Keeps Telegram X chat models, holders and gestures unchanged.
 */
package org.thunderdog.challegram.component.dialogs;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TGChat;
import org.thunderdog.challegram.tool.Screen;

public final class DotFlowChatDecoration extends RecyclerView.ItemDecoration {
  private static final int FLOW_COLOR = 0xFF303030;
  private static final int NODE_COLOR = 0xFF555555;
  private static final int ACCENT_COLOR = 0xFFE5202A;

  private final Paint flowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path flowPath = new Path();

  private final float edgeX = Screen.dp(3.5f);
  private final float nodeRadius = Screen.dp(1.8f);
  private final float activeRadius = Screen.dp(2.6f);
  private final float horizontalShift = Screen.dp(.8f);
  private final float centerRadius = Screen.dp(1.1f);

  public DotFlowChatDecoration () {
    flowPaint.setColor(FLOW_COLOR);
    flowPaint.setStyle(Paint.Style.STROKE);
    flowPaint.setStrokeWidth(Screen.dp(1.1f));
    flowPaint.setStrokeCap(Paint.Cap.ROUND);
    flowPaint.setStrokeJoin(Paint.Join.ROUND);
    nodePaint.setStyle(Paint.Style.FILL);
  }

  @Override
  public void onDrawOver (@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
    final int childCount = parent.getChildCount();
    if (childCount == 0) {
      return;
    }

    final boolean rtl = Lang.rtl();
    final float baseX = rtl ? parent.getWidth() - edgeX : edgeX;
    float previousX = 0f;
    float previousY = 0f;
    boolean hasPrevious = false;

    flowPath.reset();

    for (int i = 0; i < childCount; i++) {
      View child = parent.getChildAt(i);
      if (!(child instanceof ChatView)) {
        continue;
      }

      int position = parent.getChildAdapterPosition(child);
      if (position == RecyclerView.NO_POSITION) {
        continue;
      }

      TGChat chat = ((ChatView) child).getChat();
      if (chat == null) {
        continue;
      }

      float shift = (position & 1) == 0 ? 0f : (rtl ? -horizontalShift : horizontalShift);
      float x = baseX + shift;
      float y = child.getTop() + child.getTranslationY() + child.getHeight() / 2f;

      if (!hasPrevious) {
        flowPath.moveTo(x, y);
        hasPrevious = true;
      } else {
        float middleY = (previousY + y) / 2f;
        flowPath.cubicTo(previousX, middleY, x, middleY, x, y);
      }

      previousX = x;
      previousY = y;
    }

    if (!hasPrevious) {
      return;
    }

    int saveCount = canvas.save();
    canvas.clipRect(0, parent.getPaddingTop(), parent.getWidth(), parent.getHeight() - parent.getPaddingBottom());
    canvas.drawPath(flowPath, flowPaint);

    for (int i = 0; i < childCount; i++) {
      View child = parent.getChildAt(i);
      if (!(child instanceof ChatView)) {
        continue;
      }

      int position = parent.getChildAdapterPosition(child);
      if (position == RecyclerView.NO_POSITION) {
        continue;
      }

      TGChat chat = ((ChatView) child).getChat();
      if (chat == null) {
        continue;
      }

      float shift = (position & 1) == 0 ? 0f : (rtl ? -horizontalShift : horizontalShift);
      float x = baseX + shift;
      float y = child.getTop() + child.getTranslationY() + child.getHeight() / 2f;

      if (chat.isUnread() || chat.isPinnedOrSpecial()) {
        nodePaint.setColor(ACCENT_COLOR);
        canvas.drawCircle(x, y, activeRadius, nodePaint);
        nodePaint.setColor(0xFF000000);
        canvas.drawCircle(x, y, centerRadius, nodePaint);
      } else {
        nodePaint.setColor(NODE_COLOR);
        canvas.drawCircle(x, y, nodeRadius, nodePaint);
      }
    }

    canvas.restoreToCount(saveCount);
  }
}
