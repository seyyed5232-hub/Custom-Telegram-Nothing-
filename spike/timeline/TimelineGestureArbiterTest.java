package org.thunderdog.challegram.spike;

/** Executable no-dependency regression suite: run with java -ea after javac. */
public final class TimelineGestureArbiterTest {
  private static final TimelineGestureArbiter.Config LTR =
      new TimelineGestureArbiter.Config(1f, 24f, 8f, 64f, 1.25f,
          TimelineGestureArbiter.Edge.LEFT, 1, -1);

  private static void eq(Object expected, Object actual, String label) {
    if (expected != actual) {
      throw new AssertionError(label + ": expected " + expected + ", got " + actual);
    }
  }

  private static TimelineGestureArbiter fresh() {
    return new TimelineGestureArbiter(LTR);
  }

  public static void main(String[] args) {
    TimelineGestureArbiter g;

    // Leftward card swipe is configured as MARK_READ; rightward as REMOVE.
    g = fresh();
    g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.CARD_SWIPE, g.move(40, 100).state, "card left lock");
    eq(TimelineGestureArbiter.Action.MARK_READ, g.finish(20, 100), "card left action");

    g = fresh();
    g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.CARD_SWIPE, g.move(160, 100).state, "card right lock");
    eq(TimelineGestureArbiter.Action.REMOVE_FROM_TIMELINE, g.finish(180, 100), "card right action");

    // A vertical scroll never commits a read/remove action.
    g = fresh();
    g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.VERTICAL_SCROLL, g.move(104, 150).state, "vertical lock");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(104, 180), "vertical no action");

    // Drawer edge is reserved; opening direction opens drawer, reverse is swallowed.
    g = fresh();
    g.begin(8, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.DRAWER, g.move(70, 100).state, "edge drawer lock");
    eq(TimelineGestureArbiter.Action.OPEN_DRAWER, g.finish(90, 100), "edge drawer action");

    g = fresh();
    g.begin(8, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.EDGE_RESERVED, g.move(0, 100).state, "edge reverse reserved");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(-70, 100), "edge reverse no card action");

    // Ambiguous diagonal motion must not trigger a horizontal action.
    g = fresh();
    g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.VERTICAL_SCROLL, g.move(125, 125).state, "diagonal fallback");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(200, 125), "diagonal no action");

    // Native long press retains ownership and is never converted to a swipe.
    g = fresh();
    g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.NATIVE_LONG_PRESS, g.onNativeLongPress().state, "long press");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(200, 100), "long press no action");

    // Interactive media/button children are excluded from parent gesture handling.
    g = fresh();
    eq(TimelineGestureArbiter.State.CANCELLED,
        g.begin(100, 100, 400, false, true).state, "interactive child excluded");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(200, 100), "child no action");

    // A swipe that does not reach commit distance is inert.
    g = fresh();
    g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.CARD_SWIPE, g.move(60, 100).state, "short swipe lock");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(55, 100), "short swipe no action");

    // ACTION_CANCEL always suppresses a pending action.
    g = fresh();
    g.begin(100, 100, 400, false, false);
    g.move(20, 100);
    eq(TimelineGestureArbiter.State.CANCELLED, g.cancel().state, "cancel state");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(0, 100), "cancel no action");

    System.out.println("PASS: 10 gesture arbitration regression groups");
  }
}
