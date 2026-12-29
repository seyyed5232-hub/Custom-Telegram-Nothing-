package org.telegramx.dot.timelineprobe;

/** Platform-neutral gesture ownership model. It never calls Telegram or TDLib. */
public final class TimelineGestureArbiter {
  public enum State {
    IDLE, UNDECIDED, VERTICAL_SCROLL, CARD_SWIPE, DRAWER,
    EDGE_RESERVED, NATIVE_LONG_PRESS, CANCELLED, FINISHED
  }
  public enum Action { NONE, MARK_READ, REMOVE_FROM_TIMELINE, OPEN_DRAWER }
  public enum Edge { START, END }

  public static final class Config {
    public final float density, edgeWidthDp, touchSlopDp, swipeCommitDp, directionRatio;
    public final Edge drawerEdge;
    public final boolean markReadTowardStart;

    public Config(float density, float edgeWidthDp, float touchSlopDp,
                  float swipeCommitDp, float directionRatio, Edge drawerEdge,
                  boolean markReadTowardStart) {
      if (density <= 0f || edgeWidthDp < 0f || touchSlopDp <= 0f
          || swipeCommitDp <= touchSlopDp || directionRatio <= 1f || drawerEdge == null) {
        throw new IllegalArgumentException("Invalid gesture configuration");
      }
      this.density = density;
      this.edgeWidthDp = edgeWidthDp;
      this.touchSlopDp = touchSlopDp;
      this.swipeCommitDp = swipeCommitDp;
      this.directionRatio = directionRatio;
      this.drawerEdge = drawerEdge;
      this.markReadTowardStart = markReadTowardStart;
    }
  }

  public static final class Update {
    public final State state;
    public final boolean interceptParent;
    public final boolean suppressNativeClick;
    public final boolean allowNativeLongPress;

    private Update(State state) {
      this.state = state;
      this.interceptParent = state == State.CARD_SWIPE || state == State.DRAWER
          || state == State.EDGE_RESERVED;
      this.suppressNativeClick = interceptParent || state == State.VERTICAL_SCROLL
          || state == State.CANCELLED;
      this.allowNativeLongPress = state == State.UNDECIDED;
    }
  }

  private final Config config;
  private State state = State.IDLE;
  private float downX, downY, edgeWidthPx, slopPx, commitPx;
  private int markReadDirection, drawerOpenDirection;
  private boolean startedInDrawerEdge;

  public TimelineGestureArbiter(Config config) {
    if (config == null) throw new IllegalArgumentException("config == null");
    this.config = config;
  }

  public Update begin(float x, float y, float widthPx, boolean rtl, boolean interactiveChild) {
    reset();
    downX = x;
    downY = y;
    edgeWidthPx = config.edgeWidthDp * config.density;
    slopPx = config.touchSlopDp * config.density;
    commitPx = config.swipeCommitDp * config.density;

    boolean startIsLeft = !rtl;
    boolean drawerIsLeft = config.drawerEdge == Edge.START ? startIsLeft : !startIsLeft;
    startedInDrawerEdge = drawerIsLeft ? x <= edgeWidthPx : x >= widthPx - edgeWidthPx;
    drawerOpenDirection = drawerIsLeft ? 1 : -1;
    int towardStart = rtl ? 1 : -1;
    markReadDirection = config.markReadTowardStart ? towardStart : -towardStart;

    state = interactiveChild || widthPx <= 0f ? State.CANCELLED : State.UNDECIDED;
    return new Update(state);
  }

  public Update move(float x, float y) {
    if (state != State.UNDECIDED) return new Update(state);
    float dx = x - downX, dy = y - downY;
    float ax = Math.abs(dx), ay = Math.abs(dy);
    if (Math.max(ax, ay) < slopPx) return new Update(state);

    if (ay >= ax * config.directionRatio) {
      state = State.VERTICAL_SCROLL;
    } else if (ax >= ay * config.directionRatio) {
      int direction = dx > 0f ? 1 : -1;
      if (startedInDrawerEdge) {
        state = direction == drawerOpenDirection ? State.DRAWER : State.EDGE_RESERVED;
      } else {
        state = State.CARD_SWIPE;
      }
    } else if (Math.max(ax, ay) >= slopPx * config.directionRatio) {
      state = State.VERTICAL_SCROLL;
    }
    return new Update(state);
  }

  public Update onNativeLongPress() {
    if (state == State.UNDECIDED) state = State.NATIVE_LONG_PRESS;
    return new Update(state);
  }

  public Action finish(float x, float y) {
    if (state == State.CARD_SWIPE) {
      float dx = x - downX;
      if (Math.abs(dx) >= commitPx) {
        int direction = dx > 0f ? 1 : -1;
        state = State.FINISHED;
        return direction == markReadDirection ? Action.MARK_READ : Action.REMOVE_FROM_TIMELINE;
      }
    } else if (state == State.DRAWER) {
      float dx = x - downX;
      if (Math.abs(dx) >= commitPx && (dx > 0f ? 1 : -1) == drawerOpenDirection) {
        state = State.FINISHED;
        return Action.OPEN_DRAWER;
      }
    }
    state = State.FINISHED;
    return Action.NONE;
  }

  public Update cancel() {
    state = State.CANCELLED;
    return new Update(state);
  }

  public State getState() { return state; }

  private void reset() {
    state = State.IDLE;
    downX = downY = 0f;
    startedInDrawerEdge = false;
  }
}
