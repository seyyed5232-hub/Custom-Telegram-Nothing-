package org.thunderdog.challegram.spike;

/**
 * Platform-neutral gesture arbitration proof for Dot's proposed Timeline.
 *
 * This class deliberately does not mutate Telegram/TDLib state. It only decides
 * which gesture owns a pointer sequence. Production integration must adapt
 * Android MotionEvent, parent interception, drawer progress, and undo UI.
 */
public final class TimelineGestureArbiter {
  public enum State {
    IDLE, UNDECIDED, VERTICAL_SCROLL, CARD_SWIPE, DRAWER,
    EDGE_RESERVED, NATIVE_LONG_PRESS, CANCELLED, FINISHED
  }

  public enum Action {
    NONE, MARK_READ, REMOVE_FROM_TIMELINE, OPEN_DRAWER
  }

  public enum Edge {
    LEFT, RIGHT
  }

  public static final class Config {
    public final float density;
    public final float edgeWidthDp;
    public final float touchSlopDp;
    public final float swipeCommitDp;
    public final float directionRatio;
    public final Edge drawerEdge;
    public final int drawerOpenDirection;
    public final int markReadDirection;

    public Config(float density, float edgeWidthDp, float touchSlopDp,
                  float swipeCommitDp, float directionRatio, Edge drawerEdge,
                  int drawerOpenDirection, int markReadDirection) {
      if (density <= 0f || edgeWidthDp < 0f || touchSlopDp <= 0f
          || swipeCommitDp <= touchSlopDp || directionRatio <= 1f
          || (drawerOpenDirection != -1 && drawerOpenDirection != 1)
          || (markReadDirection != -1 && markReadDirection != 1)) {
        throw new IllegalArgumentException("Invalid gesture configuration");
      }
      this.density = density;
      this.edgeWidthDp = edgeWidthDp;
      this.touchSlopDp = touchSlopDp;
      this.swipeCommitDp = swipeCommitDp;
      this.directionRatio = directionRatio;
      this.drawerEdge = drawerEdge;
      this.drawerOpenDirection = drawerOpenDirection;
      this.markReadDirection = markReadDirection;
    }
  }

  public static final class Update {
    public final State state;
    /** True only after a gesture has conclusively claimed the pointer stream. */
    public final boolean interceptParent;
    /** True when native click/long-press handling must no longer run. */
    public final boolean suppressNativeClick;
    /** True when native long-press preview may still proceed. */
    public final boolean allowNativeLongPress;

    private Update(State state) {
      this.state = state;
      this.interceptParent = state == State.CARD_SWIPE || state == State.DRAWER
          || state == State.EDGE_RESERVED;
      this.suppressNativeClick = interceptParent || state == State.CANCELLED;
      this.allowNativeLongPress = state == State.UNDECIDED || state == State.VERTICAL_SCROLL;
    }
  }

  private final Config config;
  private State state = State.IDLE;
  private float downX, downY, density;
  private float edgeWidthPx, slopPx, commitPx;
  private int markReadDirection;
  private int drawerOpenDirection;
  private boolean startedInDrawerEdge;
  private boolean interactiveChild;

  public TimelineGestureArbiter(Config config) {
    if (config == null) throw new IllegalArgumentException("config == null");
    this.config = config;
  }

  /**
   * Call on ACTION_DOWN. interactiveChild must be true for media controls,
   * links, buttons, or any child that owns horizontal gestures itself.
   */
  public Update begin(float x, float y, float viewWidthPx, boolean rtl,
                      boolean interactiveChild) {
    reset();
    this.density = config.density;
    this.downX = x;
    this.downY = y;
    this.interactiveChild = interactiveChild;
    this.edgeWidthPx = config.edgeWidthDp * density;
    this.slopPx = config.touchSlopDp * density;
    this.commitPx = config.swipeCommitDp * density;
    this.markReadDirection = config.markReadDirection;
    this.drawerOpenDirection = config.drawerOpenDirection;

    if (interactiveChild || viewWidthPx <= 0f) {
      state = State.CANCELLED;
      return new Update(state);
    }

    startedInDrawerEdge = config.drawerEdge == Edge.LEFT
        ? x <= edgeWidthPx
        : x >= viewWidthPx - edgeWidthPx;
    state = State.UNDECIDED;
    return new Update(state);
  }

  /** Call on ACTION_MOVE. Never commits an action. */
  public Update move(float x, float y) {
    if (state != State.UNDECIDED) return new Update(state);
    float dx = x - downX;
    float dy = y - downY;
    float ax = Math.abs(dx);
    float ay = Math.abs(dy);

    if (Math.max(ax, ay) < slopPx) return new Update(state);

    if (ay >= ax * config.directionRatio) {
      state = State.VERTICAL_SCROLL;
      return new Update(state);
    }

    if (ax >= ay * config.directionRatio) {
      int direction = dx > 0f ? 1 : -1;
      if (startedInDrawerEdge) {
        // Reserve the entire edge-origin horizontal gesture. Only the drawer's
        // configured opening direction can open it; the opposite direction
        // is intentionally swallowed rather than becoming a card action.
        state = direction == drawerOpenDirection ? State.DRAWER : State.EDGE_RESERVED;
      } else {
        state = State.CARD_SWIPE;
      }
      return new Update(state);
    }

    // Ambiguous diagonal motion is not allowed to trigger destructive actions.
    // Wait while it is small; once clearly beyond slop, prefer vertical scrolling.
    if (Math.max(ax, ay) >= slopPx * config.directionRatio) {
      state = State.VERTICAL_SCROLL;
    }
    return new Update(state);
  }

  /** Native long-press callback may claim the stream only while undecided. */
  public Update onNativeLongPress() {
    if (state == State.UNDECIDED) state = State.NATIVE_LONG_PRESS;
    return new Update(state);
  }

  /** Call on ACTION_UP. Action is returned only after a complete committed swipe. */
  public Action finish(float x, float y) {
    if (state == State.CARD_SWIPE) {
      float dx = x - downX;
      if (Math.abs(dx) >= commitPx) {
        int direction = dx > 0f ? 1 : -1;
        state = State.FINISHED;
        return direction == markReadDirection
            ? Action.MARK_READ : Action.REMOVE_FROM_TIMELINE;
      }
    } else if (state == State.DRAWER) {
      float dx = x - downX;
      if (Math.abs(dx) >= commitPx
          && (dx > 0f ? 1 : -1) == drawerOpenDirection) {
        state = State.FINISHED;
        return Action.OPEN_DRAWER;
      }
    }
    state = State.FINISHED;
    return Action.NONE;
  }

  /** Call on ACTION_CANCEL, detach, parent takeover, or interrupted pointer stream. */
  public Update cancel() {
    state = State.CANCELLED;
    return new Update(state);
  }

  public State getState() {
    return state;
  }

  private void reset() {
    state = State.IDLE;
    downX = downY = 0f;
    startedInDrawerEdge = false;
    interactiveChild = false;
  }
}
