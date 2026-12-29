package org.thunderdog.challegram.spike;

/** Executable no-dependency regression suite: run with java -ea after javac. */
public final class TimelineGestureArbiterTest {
  private static final TimelineGestureArbiter.Config CONFIG =
      new TimelineGestureArbiter.Config(1f, 24f, 8f, 64f, 1.25f,
          TimelineGestureArbiter.Edge.START, true);

  private static void eq(Object expected, Object actual, String label) {
    if (expected != actual) throw new AssertionError(label + ": expected " + expected + ", got " + actual);
  }
  private static TimelineGestureArbiter fresh() { return new TimelineGestureArbiter(CONFIG); }

  public static void main(String[] args) {
    TimelineGestureArbiter g;

    // Logical START swipe marks read; END swipe removes from Timeline in LTR.
    g = fresh(); g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.CARD_SWIPE, g.move(40, 100).state, "LTR card lock");
    eq(TimelineGestureArbiter.Action.MARK_READ, g.finish(20, 100), "LTR mark read");
    g = fresh(); g.begin(100, 100, 400, false, false); g.move(160, 100);
    eq(TimelineGestureArbiter.Action.REMOVE_FROM_TIMELINE, g.finish(180, 100), "LTR remove");

    // RTL mirrors logical START/END actions and moves the drawer edge to the right.
    g = fresh(); g.begin(300, 100, 400, true, false); g.move(360, 100);
    eq(TimelineGestureArbiter.Action.MARK_READ, g.finish(380, 100), "RTL mark read");
    g = fresh(); g.begin(300, 100, 400, true, false); g.move(240, 100);
    eq(TimelineGestureArbiter.Action.REMOVE_FROM_TIMELINE, g.finish(220, 100), "RTL remove");

    // Drawer opens inward from logical START in both layout directions.
    g = fresh(); g.begin(8, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.DRAWER, g.move(70, 100).state, "LTR drawer lock");
    eq(TimelineGestureArbiter.Action.OPEN_DRAWER, g.finish(90, 100), "LTR drawer open");
    g = fresh(); g.begin(392, 100, 400, true, false);
    eq(TimelineGestureArbiter.State.DRAWER, g.move(330, 100).state, "RTL drawer lock");
    eq(TimelineGestureArbiter.Action.OPEN_DRAWER, g.finish(310, 100), "RTL drawer open");

    // Reverse horizontal movement from edge is swallowed, never a card action.
    g = fresh(); g.begin(8, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.EDGE_RESERVED, g.move(0, 100).state, "edge reverse");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(-70, 100), "edge reverse inert");

    // Vertical and ambiguous diagonal motion cannot commit read/remove.
    g = fresh(); g.begin(100, 100, 400, false, false);
    TimelineGestureArbiter.Update vertical = g.move(104, 150);
    eq(TimelineGestureArbiter.State.VERTICAL_SCROLL, vertical.state, "vertical lock");
    if (!vertical.suppressNativeClick || vertical.allowNativeLongPress) {
      throw new AssertionError("vertical lock must suppress click and long press");
    }
    eq(TimelineGestureArbiter.Action.NONE, g.finish(104, 180), "vertical inert");
    g = fresh(); g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.VERTICAL_SCROLL, g.move(125, 125).state, "diagonal fallback");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(200, 125), "diagonal inert");

    // Native preview, interactive children, short swipes, and ACTION_CANCEL are inert.
    g = fresh(); g.begin(100, 100, 400, false, false);
    eq(TimelineGestureArbiter.State.NATIVE_LONG_PRESS, g.onNativeLongPress().state, "native preview");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(200, 100), "preview inert");
    g = fresh();
    eq(TimelineGestureArbiter.State.CANCELLED, g.begin(100, 100, 400, false, true).state, "media child excluded");
    eq(TimelineGestureArbiter.Action.NONE, g.finish(200, 100), "media child inert");
    g = fresh(); g.begin(100, 100, 400, false, false); g.move(60, 100);
    eq(TimelineGestureArbiter.Action.NONE, g.finish(55, 100), "short swipe inert");
    g = fresh(); g.begin(100, 100, 400, false, false); g.move(20, 100); g.cancel();
    eq(TimelineGestureArbiter.Action.NONE, g.finish(0, 100), "cancel inert");

    System.out.println("PASS: 21 gesture arbitration assertions");
  }
}
