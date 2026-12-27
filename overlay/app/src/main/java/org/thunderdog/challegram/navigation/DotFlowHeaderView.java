/*
 * Telegram Dot — independent workspace home.
 * Native Telegram X chat lists and folder data remain the source of truth.
 */
package org.thunderdog.challegram.navigation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.Fonts;
import org.thunderdog.challegram.tool.Screen;

import java.util.ArrayList;
import java.util.List;

import me.vkryl.android.widget.FrameLayoutFix;

public final class DotFlowHeaderView extends View {
  public interface FilterListener {
    void onFilterSelected(int filter);
    default void onHomeAction(int action) { }
    default void onFolderSelected(int pagerPosition) { }
    default void onFolderLongPressed(int pagerPosition) { }
    default void onFolderHubRequested() { }
    default void onSavedMessagesRequested() { }
    default void onMoreFiltersRequested() { }
    default void onSearchRequested() { }
    default void onAdvancedFiltersRequested() { }
  }

  public static final class FolderItem {
    public final String title;
    public final int pagerPosition;
    public final boolean savedMessages;
    public final int unreadCount;
    public FolderItem(String title, int pagerPosition, boolean savedMessages) {
      this(title, pagerPosition, savedMessages, 0);
    }
    public FolderItem(String title, int pagerPosition, boolean savedMessages, int unreadCount) {
      this.title = title == null ? "" : title;
      this.pagerPosition = pagerPosition;
      this.savedMessages = savedMessages;
      this.unreadCount = Math.max(0, unreadCount);
    }
  }

  private static final int WHITE = 0xFFF2F2F2;
  private static final int MUTED = 0xFF858585;
  private static final int SURFACE = 0xFF111111;
  private static final int SURFACE_ALT = 0xFF171717;
  private static final int BORDER = 0xFF292929;
  private static final float HEADER_HEIGHT_DP = 402f;
  private static final float TILE_TOP = 111f;
  private static final float TILE_GAP = 9f;
  private static final float TILE_H = 67f;
  private static final float FOLDER_LABEL_TOP = 354f;
  private static final float FOLDER_TOP = 364f;
  private static final float FOLDER_BOTTOM = 396f;

  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final RectF rect = new RectF();
  private final RectF searchBounds = new RectF();
  private final RectF[] homeBounds = {new RectF(),new RectF(),new RectF(),new RectF(),new RectF()};
  private final ArrayList<FolderItem> folderItems = new ArrayList<>();
  private final ArrayList<RectF> folderBounds = new ArrayList<>();
  private final FilterListener listener;
  private int selectedFilter;
  private int selectedFolderPosition;
  private float folderViewportLeft, folderViewportRight, folderScroll, folderMaxScroll;
  private float downX, downY, lastX;
  private long downAt;
  private boolean folderPressed, folderDragged;

  public DotFlowHeaderView(Context context, FilterListener listener) {
    super(context);
    this.listener = listener;
    setLayoutParams(FrameLayoutFix.newParams(ViewGroup.LayoutParams.MATCH_PARENT,
      Screen.dp(HEADER_HEIGHT_DP), android.view.Gravity.TOP));
    setWillNotDraw(false);
    setClickable(true);
    setFocusable(true);
    setContentDescription("Dot workspace");
  }

  public void setMoreFiltersVisible(boolean visible) { invalidate(); }
  public void setFolders(List<FolderItem> items, int selectedPagerPosition) {
    folderItems.clear();
    if (items != null) for (FolderItem item : items)
      if (item != null && !item.title.isEmpty() && !item.savedMessages) folderItems.add(item);
    selectedFolderPosition = selectedPagerPosition;
    invalidate();
  }
  public void setSelectedFolderPosition(int position) {
    if (selectedFolderPosition != position) { selectedFolderPosition = position; invalidate(); }
  }
  public void setSelectedFilter(int filter) {
    if (selectedFilter != filter) { selectedFilter = filter; invalidate(); }
  }

  private void text(Canvas c, String value, float x, float y, float size, int color, Paint.Align align, boolean bold) {
    p.setStyle(Paint.Style.FILL);
    p.setTypeface(bold ? Fonts.getRobotoBold() : Fonts.getRobotoRegular());
    p.setTextSize(Screen.dp(size));
    p.setTextAlign(align);
    p.setColor(color);
    c.drawText(value, x, y, p);
  }

  private void drawTile(Canvas c, int index, float l, float t, float r, float b,
                        String title, String subtitle, String mark, boolean active) {
    rect.set(l,t,r,b);
    p.setStyle(Paint.Style.FILL);
    p.setColor(active ? 0xFF202020 : (index == 0 ? 0xFF1B1B1B : SURFACE));
    c.drawRoundRect(rect, Screen.dp(index == 0 ? 18f : 15f), Screen.dp(index == 0 ? 18f : 15f), p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(Screen.dp(1f));
    p.setColor(active ? 0xFF555555 : BORDER);
    c.drawRoundRect(rect, Screen.dp(index == 0 ? 18f : 15f), Screen.dp(index == 0 ? 18f : 15f), p);
    p.setStyle(Paint.Style.FILL);

    float pad = Screen.dp(15f);
    float iconX = Lang.rtl() ? r - pad : l + pad;
    float cy = (t+b)/2f;
    p.setColor(index == 0 ? 0xFFBDBDBD : 0xFF777777);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(Screen.dp(1.6f));
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    if (index == 0) {
      c.drawRoundRect(iconX-Screen.dp(7),cy-Screen.dp(7),iconX+Screen.dp(7),cy+Screen.dp(7),Screen.dp(3),Screen.dp(3),p);
      c.drawLine(iconX-Screen.dp(4),cy-Screen.dp(2),iconX+Screen.dp(4),cy-Screen.dp(2),p);
      c.drawLine(iconX-Screen.dp(4),cy+Screen.dp(2),iconX+Screen.dp(2),cy+Screen.dp(2),p);
    } else if (index == 1) {
      Path path = new Path(); path.moveTo(iconX-Screen.dp(6),cy-Screen.dp(8));
      path.lineTo(iconX+Screen.dp(6),cy-Screen.dp(8)); path.lineTo(iconX+Screen.dp(6),cy+Screen.dp(8));
      path.lineTo(iconX,cy+Screen.dp(4)); path.lineTo(iconX-Screen.dp(6),cy+Screen.dp(8)); path.close(); c.drawPath(path,p);
    } else if (index == 2) {
      c.drawLine(iconX+Screen.dp(2),cy-Screen.dp(8),iconX+Screen.dp(2),cy+Screen.dp(5),p);
      c.drawLine(iconX+Screen.dp(2),cy-Screen.dp(8),iconX+Screen.dp(7),cy-Screen.dp(6),p);
      c.drawOval(iconX-Screen.dp(7),cy+Screen.dp(2),iconX+Screen.dp(1),cy+Screen.dp(9),p);
    } else if (index == 3) {
      c.drawRoundRect(iconX-Screen.dp(8),cy-Screen.dp(7),iconX+Screen.dp(8),cy+Screen.dp(7),Screen.dp(3),Screen.dp(3),p);
      c.drawLine(iconX-Screen.dp(8),cy-Screen.dp(2),iconX+Screen.dp(8),cy-Screen.dp(2),p);
    } else {
      c.drawCircle(iconX,cy-Screen.dp(4),Screen.dp(4),p);
      c.drawArc(iconX-Screen.dp(9),cy,iconX+Screen.dp(9),cy+Screen.dp(12),180,180,false,p);
    }
    p.setStyle(Paint.Style.FILL);
    float tx = Lang.rtl() ? r-pad-Screen.dp(28) : l+pad+Screen.dp(28);
    Paint.Align a = Lang.rtl() ? Paint.Align.RIGHT : Paint.Align.LEFT;
    text(c,title,tx,cy-Screen.dp(1),index==0?16:13,WHITE,a,true);
    text(c,subtitle,tx,cy+Screen.dp(15),9,MUTED,a,false);
    float arrowX = Lang.rtl() ? l+pad : r-pad;
    p.setColor(0xFF686868);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Screen.dp(1.4f));
    float d = Lang.rtl() ? -1f : 1f;
    c.drawLine(arrowX-d*Screen.dp(3),cy-Screen.dp(3),arrowX,cy,p);
    c.drawLine(arrowX,cy,arrowX-d*Screen.dp(3),cy+Screen.dp(3),p);
    p.setStyle(Paint.Style.FILL);
  }

  private void drawFolders(Canvas c, boolean rtl, float width) {
    text(c,"YOUR FOLDERS",rtl?width-Screen.dp(20):Screen.dp(20),Screen.dp(FOLDER_LABEL_TOP),
      9,MUTED,rtl?Paint.Align.RIGHT:Paint.Align.LEFT,true);
    folderViewportLeft=Screen.dp(16);
    folderViewportRight=width-Screen.dp(16);
    float gap=Screen.dp(7), x=rtl?folderViewportRight+folderScroll:folderViewportLeft-folderScroll;
    p.setTypeface(Fonts.getRobotoRegular()); p.setTextSize(Screen.dp(10));
    float[] widths=new float[folderItems.size()]; float total=0;
    for(int i=0;i<folderItems.size();i++){widths[i]=Math.max(Screen.dp(68),Math.min(Screen.dp(126),p.measureText(folderItems.get(i).title)+Screen.dp(30)));total+=widths[i]+(i==folderItems.size()-1?0:gap);}
    folderMaxScroll=Math.max(0,total-(folderViewportRight-folderViewportLeft));
    folderScroll=Math.max(0,Math.min(folderScroll,folderMaxScroll));
    folderBounds.clear();
    int save=c.save(); c.clipRect(folderViewportLeft,Screen.dp(FOLDER_TOP-2),folderViewportRight,Screen.dp(FOLDER_BOTTOM+2));
    for(int i=0;i<folderItems.size();i++){
      FolderItem item=folderItems.get(i); float l,r;
      if(rtl){r=x;l=r-widths[i];x=l-gap;}else{l=x;r=l+widths[i];x=r+gap;}
      RectF b=new RectF(l,Screen.dp(FOLDER_TOP),r,Screen.dp(FOLDER_BOTTOM));folderBounds.add(b);
      rect.set(b);boolean active=item.pagerPosition==selectedFolderPosition;
      p.setStyle(Paint.Style.FILL);p.setColor(active?0xFF292929:0xFF121212);c.drawRoundRect(rect,Screen.dp(10),Screen.dp(10),p);
      p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Screen.dp(1));p.setColor(active?0xFF555555:BORDER);c.drawRoundRect(rect,Screen.dp(10),Screen.dp(10),p);
      text(c,item.title,b.centerX(),b.centerY()+Screen.dp(3),10,active?WHITE:0xFFB5B5B5,Paint.Align.CENTER,active);
      if(item.unreadCount>0){p.setStyle(Paint.Style.FILL);p.setColor(0xFFBEBEBE);float dx=rtl?b.left+Screen.dp(8):b.right-Screen.dp(8);c.drawCircle(dx,b.centerY(),Screen.dp(2),p);}
    }
    c.restoreToCount(save);
  }

  @Override protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    float w=getWidth(); if(w<=0||getHeight()<=0)return;
    canvas.drawColor(0xFF000000);
    boolean rtl=Lang.rtl();
    float left=Screen.dp(21), right=w-Screen.dp(21);
    text(canvas,"DOT",rtl?right:left,Screen.dp(48),13,0xFF9A9A9A,rtl?Paint.Align.RIGHT:Paint.Align.LEFT,true);
    text(canvas,"Your conversations,",rtl?right:left,Screen.dp(81),25,WHITE,rtl?Paint.Align.RIGHT:Paint.Align.LEFT,true);
    text(canvas,"without the noise.",rtl?right:left,Screen.dp(108),25,WHITE,rtl?Paint.Align.RIGHT:Paint.Align.LEFT,true);

    float sx=rtl?Screen.dp(15):w-Screen.dp(51), ex=rtl?Screen.dp(51):w-Screen.dp(15);
    searchBounds.set(sx,Screen.dp(16),ex,Screen.dp(58));
    float scx=searchBounds.centerX(),scy=searchBounds.centerY();
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Screen.dp(1.7f));p.setColor(0xFFB8B8B8);
    canvas.drawCircle(scx,scy,Screen.dp(6),p);
    canvas.drawLine(scx+Screen.dp(4),scy+Screen.dp(4),scx+Screen.dp(10),scy+Screen.dp(10),p);
    p.setStyle(Paint.Style.FILL);

    float gap=Screen.dp(TILE_GAP), l=Screen.dp(16), r=w-Screen.dp(16), half=(r-l-gap)/2;
    float t=Screen.dp(TILE_TOP), h=Screen.dp(TILE_H);
    homeBounds[0].set(l,t,r,t+h);
    drawTile(canvas,0,l,t,r,t+h,"Telegram","ALL CONVERSATIONS","",selectedFilter==0);
    float row2=t+h+gap, row3=row2+h*.78f+gap;
    float smallH=h*.78f;
    float l1=rtl?l+half+gap:l, r1=l1+half, l2=rtl?l:l+half+gap, r2=l2+half;
    homeBounds[1].set(l1,row2,r1,row2+smallH);
    homeBounds[2].set(l2,row2,r2,row2+smallH);
    homeBounds[3].set(l1,row3,r1,row3+smallH);
    homeBounds[4].set(l2,row3,r2,row3+smallH);
    drawTile(canvas,1,l1,row2,r1,row2+smallH,"Saved Messages","YOUR PRIVATE SPACE","",false);
    drawTile(canvas,2,l2,row2,r2,row2+smallH,"Music","AUDIO & PLAYBACK","",false);
    drawTile(canvas,3,l1,row3,r1,row3+smallH,"Channels","BROADCASTS","",selectedFilter==4);
    drawTile(canvas,4,l2,row3,r2,row3+smallH,"Groups","COMMUNITIES","",selectedFilter==3);
    drawFolders(canvas,rtl,w);
  }

  @Override public boolean onTouchEvent(MotionEvent event) {
    float x=event.getX(), y=event.getY(); boolean rtl=Lang.rtl();
    switch(event.getActionMasked()){
      case MotionEvent.ACTION_DOWN:
        downX=lastX=x;downY=y;downAt=SystemClock.uptimeMillis();
        folderPressed=y>=Screen.dp(FOLDER_TOP-3)&&y<=Screen.dp(FOLDER_BOTTOM+3);folderDragged=false;
        // Let the parent list own vertical drags so the Workspace header can collapse.
        // Claim only actual controls; folder scrolling is claimed after horizontal intent is clear.
        if (folderPressed) return true;
        if (searchBounds.contains(x,y)) return true;
        for (RectF bounds : homeBounds) if (bounds.contains(x,y)) return true;
        return false;
      case MotionEvent.ACTION_MOVE:
        if(folderPressed){
          float totalX=Math.abs(x-downX), totalY=Math.abs(y-downY);
          if(!folderDragged && totalX>Screen.dp(7f) && totalX>totalY*1.2f){
            folderDragged=true;
            if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
          }
          if(folderDragged){
            float dx=x-lastX;
            folderScroll+=rtl?dx:-dx;
            folderScroll=Math.max(0,Math.min(folderScroll,folderMaxScroll));
            invalidate();
          }
          lastX=x;
        }
        return true;
      case MotionEvent.ACTION_UP:
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
        if(folderPressed){
          if(!folderDragged)for(int i=0;i<folderBounds.size()&&i<folderItems.size();i++)if(folderBounds.get(i).contains(x,y)){
            FolderItem item=folderItems.get(i);if(listener!=null){if(SystemClock.uptimeMillis()-downAt>=500&&item.pagerPosition>=0)listener.onFolderLongPressed(item.pagerPosition);else listener.onFolderSelected(item.pagerPosition);}performClick();folderPressed=false;return true;
          }
          folderPressed=false;performClick();return true;
        }
        if(searchBounds.contains(x,y)){if(listener!=null)listener.onSearchRequested();performClick();return true;}
        for(int i=0;i<homeBounds.length;i++)if(homeBounds[i].contains(x,y)){
          if(listener!=null)listener.onHomeAction(i);performClick();return true;
        }
        return true;
      case MotionEvent.ACTION_CANCEL:
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
        folderPressed=false;folderDragged=false;return true;
    }
    return true;
  }

  @Override public boolean performClick(){super.performClick();return true;}
}
