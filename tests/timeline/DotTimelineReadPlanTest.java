package org.thunderdog.challegram.component.timeline;

public final class DotTimelineReadPlanTest {
  private static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
  }

  public static void main(String[] args) {
    DotTimelineReadPlan first = DotTimelineReadPlan.evaluate(1, 10, 9, 1, new long[] {10}, true, false);
    check(first.feedback == DotTimelineReadPlan.Feedback.FIRST_MESSAGE_IN_CHAT, "first message state");
    check(first.getMessagesMarkedReadCount() == 1, "first message count");

    DotTimelineReadPlan only = DotTimelineReadPlan.evaluate(1, 10, 9, 2, new long[] {10, 12}, true, true);
    check(only.feedback == DotTimelineReadPlan.Feedback.ONLY_THIS_MESSAGE, "single message state");
    check(only.getMessagesMarkedReadCount() == 1, "single message count");
    check(only.hasNewerUnreadMessages(), "newer unread remains");

    DotTimelineReadPlan cascade = DotTimelineReadPlan.evaluate(1, 10, 6, 4, new long[] {7, 9, 10, 12}, true, true);
    check(cascade.feedback == DotTimelineReadPlan.Feedback.THIS_AND_OLDER_MESSAGES, "cascade state");
    check(cascade.getMessagesMarkedReadCount() == 3, "cascade count");
    check(cascade.hasNewerUnreadMessages(), "newer unread remains after cascade");

    DotTimelineReadPlan last = DotTimelineReadPlan.evaluate(1, 10, 6, 3, new long[] {7, 9, 10}, true, true);
    check(last.isLastUnreadMessage(), "last unread state");

    boolean rejectedReadMessage = false;
    try {
      DotTimelineReadPlan.evaluate(1, 8, 9, 1, new long[] {10}, true, true);
    } catch (IllegalArgumentException expected) {
      rejectedReadMessage = true;
    }
    check(rejectedReadMessage, "already-read target must be rejected");

    boolean rejectedMissingTarget = false;
    try {
      DotTimelineReadPlan.evaluate(1, 8, 6, 2, new long[] {7, 9}, true, true);
    } catch (IllegalArgumentException expected) {
      rejectedMissingTarget = true;
    }
    check(rejectedMissingTarget, "target outside unread range must be rejected");


    boolean rejectedPartialRange = false;
    try {
      DotTimelineReadPlan.evaluate(1, 10, 6, 4, new long[] {7, 9, 10}, false, true);
    } catch (IllegalArgumentException expected) {
      rejectedPartialRange = true;
    }
    check(rejectedPartialRange, "partial unread range must be rejected");

    boolean rejectedCountMismatch = false;
    try {
      DotTimelineReadPlan.evaluate(1, 10, 6, 4, new long[] {7, 9, 10}, true, true);
    } catch (IllegalArgumentException expected) {
      rejectedCountMismatch = true;
    }
    check(rejectedCountMismatch, "TDLib unreadCount mismatch must be rejected");


    boolean rejectedDuplicateId = false;
    try {
      DotTimelineReadPlan.evaluate(1, 10, 6, 3, new long[] {7, 7, 10}, true, true);
    } catch (IllegalArgumentException expected) {
      rejectedDuplicateId = true;
    }
    check(rejectedDuplicateId, "duplicate unread ids must be rejected");

    // Exhaustively exercise selection boundaries across varying unread ranges.
    // Reverse the input order to prove the planner is independent of page ordering.
    int exhaustiveCases = 0;
    for (int count = 1; count <= 20; count++) {
      long[] ids = new long[count];
      for (int i = 0; i < count; i++) {
        ids[i] = 100L + i * 3L;
      }
      long[] reversed = new long[count];
      for (int i = 0; i < count; i++) {
        reversed[i] = ids[count - i - 1];
      }
      for (int selectedIndex = 0; selectedIndex < count; selectedIndex++) {
        DotTimelineReadPlan plan = DotTimelineReadPlan.evaluate(
          77L, ids[selectedIndex], 99L, count, reversed, true, true);
        check(plan.olderUnreadCount == selectedIndex, "exhaustive older unread count");
        check(plan.newerUnreadCount == count - selectedIndex - 1, "exhaustive newer unread count");
        check(plan.getMessagesMarkedReadCount() == selectedIndex + 1, "exhaustive read-through count");
        check(plan.hasNewerUnreadMessages() == (selectedIndex < count - 1), "exhaustive newer unread state");
        check(plan.isLastUnreadMessage() == (selectedIndex == count - 1), "exhaustive last unread state");
        check(plan.feedback == (selectedIndex == 0
          ? DotTimelineReadPlan.Feedback.ONLY_THIS_MESSAGE
          : DotTimelineReadPlan.Feedback.THIS_AND_OLDER_MESSAGES), "exhaustive feedback state");
        exhaustiveCases++;
      }
    }
    check(exhaustiveCases == 210, "all exhaustive unread-range cases executed");

    DotTimelineReadPlan firstEver = DotTimelineReadPlan.evaluate(
      77L, 100L, 99L, 1, new long[] {100L}, true, false);
    check(firstEver.feedback == DotTimelineReadPlan.Feedback.FIRST_MESSAGE_IN_CHAT,
      "first-ever message classification");

    boolean rejectedMissingOlderHistory = false;
    try {
      DotTimelineReadPlan.evaluate(77L, 103L, 99L, 2,
        new long[] {100L, 103L}, true, false);
    } catch (IllegalArgumentException expected) {
      rejectedMissingOlderHistory = true;
    }
    check(rejectedMissingOlderHistory, "older unread range cannot exist without older history evidence");

    System.out.println("DotTimelineReadPlan: 9 scenarios passed");
  }
}
