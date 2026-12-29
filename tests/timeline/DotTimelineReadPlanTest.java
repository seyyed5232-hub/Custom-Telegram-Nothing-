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

    System.out.println("DotTimelineReadPlan: 9 scenarios passed");
  }
}
