package org.thunderdog.challegram.component.timeline;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Random;

public final class DotTimelineSnapshotTest {
  private static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
  }

  public static void main(String[] args) {
    Object a = new Object();
    Object b = new Object();
    Object c = new Object();
    List<DotTimelineSnapshot.Entry> source = Arrays.asList(
      new DotTimelineSnapshot.Entry(1, 101, 100, a),
      new DotTimelineSnapshot.Entry(2, 201, 120, b),
      new DotTimelineSnapshot.Entry(1, 102, 120, c),
      new DotTimelineSnapshot.Entry(1, 101, 100, a)
    );

    DotTimelineSnapshot sorted = DotTimelineSnapshot.create(source, Collections.<DotTimelineSnapshot.Key>emptySet());
    check(sorted.size() == 3, "duplicate message key must be collapsed");
    check(sorted.entries().get(0).chatId == 1 && sorted.entries().get(0).messageId == 101,
      "oldest date must appear first");
    check(sorted.entries().get(1).chatId == 1 && sorted.entries().get(1).messageId == 102,
      "same-date messages must use ascending message id");
    check(sorted.entries().get(2).chatId == 2 && sorted.entries().get(2).messageId == 201, "newest message must appear last");

    Set<DotTimelineSnapshot.Key> dismissed = new HashSet<>();
    dismissed.add(new DotTimelineSnapshot.Key(1, 102));
    DotTimelineSnapshot hidden = DotTimelineSnapshot.create(source, dismissed);
    check(hidden.size() == 2, "dismissed message must be filtered");
    check(hidden.entries().get(0).messageId == 101, "dismissal must not reorder remaining entries");

    // Group chats contribute only their latest unread message and stay in a
    // pinned section above channel posts. Dismissing that summary reveals the
    // preceding unread message from the same group.
    List<DotTimelineSnapshot.Entry> mixed = Arrays.asList(
      new DotTimelineSnapshot.Entry(10, 1001, 100, new Object(), true),
      new DotTimelineSnapshot.Entry(10, 1002, 200, new Object(), true),
      new DotTimelineSnapshot.Entry(20, 2001, 150, new Object(), false),
      new DotTimelineSnapshot.Entry(30, 3001, 90, new Object(), true),
      new DotTimelineSnapshot.Entry(30, 3002, 110, new Object(), true),
      new DotTimelineSnapshot.Entry(20, 2002, 250, new Object(), false)
    );
    DotTimelineSnapshot mixedSnapshot = DotTimelineSnapshot.create(
      mixed, Collections.<DotTimelineSnapshot.Key>emptySet());
    check(mixedSnapshot.size() == 4, "group chats collapse to one summary each");
    check(mixedSnapshot.entries().get(0).chatId == 10
        && mixedSnapshot.entries().get(0).messageId == 1002,
      "latest unread message of first group is pinned first");
    check(mixedSnapshot.entries().get(1).chatId == 30
        && mixedSnapshot.entries().get(1).messageId == 3002,
      "latest unread message of second group is pinned in group section");
    check(mixedSnapshot.entries().get(2).messageId == 2001
        && mixedSnapshot.entries().get(3).messageId == 2002,
      "channel posts remain oldest-first below pinned group summaries");
    // Personal conversations must always precede groups, which precede channels.
    List<DotTimelineSnapshot.Entry> prioritySource = Arrays.asList(
      new DotTimelineSnapshot.Entry(40, 4001, 500, new Object(), false, 2),
      new DotTimelineSnapshot.Entry(30, 3001, 600, new Object(), true, 1),
      new DotTimelineSnapshot.Entry(20, 2001, 700, new Object(), false, 0),
      new DotTimelineSnapshot.Entry(21, 2101, 650, new Object(), false, 0),
      new DotTimelineSnapshot.Entry(31, 3101, 550, new Object(), true, 1),
      new DotTimelineSnapshot.Entry(41, 4101, 450, new Object(), false, 2)
    );
    DotTimelineSnapshot prioritySnapshot = DotTimelineSnapshot.create(
      prioritySource, Collections.<DotTimelineSnapshot.Key>emptySet());
    check(prioritySnapshot.entries().get(0).chatId == 20
        && prioritySnapshot.entries().get(1).chatId == 21,
      "personal conversations must be first and newest-first");
    check(prioritySnapshot.entries().get(2).chatId == 30
        && prioritySnapshot.entries().get(3).chatId == 31,
      "groups must follow personal conversations and precede channels");
    check(prioritySnapshot.entries().get(4).chatId == 41
        && prioritySnapshot.entries().get(5).chatId == 40,
      "channel posts must remain in their original oldest-first order");

    Set<DotTimelineSnapshot.Key> dismissLatestGroup = new HashSet<>();
    dismissLatestGroup.add(new DotTimelineSnapshot.Key(10, 1002));
    DotTimelineSnapshot fallbackGroup = DotTimelineSnapshot.create(mixed, dismissLatestGroup);
    check(fallbackGroup.entries().get(1).chatId == 10
        && fallbackGroup.entries().get(1).messageId == 1001,
      "dismissing latest group unread message reveals previous unread message");

    boolean immutable = false;
    try {
      sorted.entries().clear();
    } catch (UnsupportedOperationException expected) {
      immutable = true;
    }
    check(immutable, "snapshot entries must be immutable");

    // Deterministic stress pass: random duplicates, dismissals and sort ties.
    Random random = new Random(0xD07L);
    List<DotTimelineSnapshot.Entry> stressSource = new ArrayList<>();
    Set<DotTimelineSnapshot.Key> stressDismissed = new HashSet<>();
    for (int i = 0; i < 1000; i++) {
      long chatId = 1L + random.nextInt(12);
      long messageId = 1L + random.nextInt(250);
      int date = 1 + random.nextInt(80);
      DotTimelineSnapshot.Key key = new DotTimelineSnapshot.Key(chatId, messageId);
      if (random.nextInt(5) == 0) {
        stressDismissed.add(key);
      }
      stressSource.add(new DotTimelineSnapshot.Entry(chatId, messageId, date, new Object()));
      if (random.nextInt(4) == 0) {
        stressSource.add(new DotTimelineSnapshot.Entry(chatId, messageId, date, new Object()));
      }
    }
    DotTimelineSnapshot stress = DotTimelineSnapshot.create(stressSource, stressDismissed);
    Set<DotTimelineSnapshot.Key> stressKeys = new HashSet<>();
    for (int i = 0; i < stress.size(); i++) {
      DotTimelineSnapshot.Entry current = stress.entries().get(i);
      check(stressKeys.add(current.key()), "stress snapshot contains no duplicate keys");
      check(!stressDismissed.contains(current.key()), "stress snapshot excludes every dismissed key");
      if (i > 0) {
        DotTimelineSnapshot.Entry previous = stress.entries().get(i - 1);
        check(previous.priority <= current.priority, "stress snapshot preserves personal, group, channel section order");
        if (previous.priority == current.priority) {
          if (current.priority == 2) {
            check(previous.date <= current.date, "channel posts remain oldest-first");
            if (previous.date == current.date) {
              check(previous.messageId <= current.messageId, "channel tie-breaks by ascending message id");
              if (previous.messageId == current.messageId) {
                check(previous.chatId <= current.chatId, "channel final tie-breaks by ascending chat id");
              }
            }
          } else {
            check(previous.date >= current.date, "personal and group sections remain newest-first");
            if (previous.date == current.date) {
              check(previous.messageId >= current.messageId, "personal/group tie-breaks by descending message id");
              if (previous.messageId == current.messageId) {
                check(previous.chatId <= current.chatId, "personal/group final tie-breaks by ascending chat id");
              }
            }
          }
        }
      }
    }
    check(stress.size() <= stressSource.size(), "stress snapshot never expands its source");

    System.out.println("DotTimelineSnapshot: 6 scenarios passed");
  }
}
