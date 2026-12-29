package org.thunderdog.challegram.component.timeline;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
    check(sorted.entries().get(0).chatId == 2 && sorted.entries().get(0).messageId == 201,
      "newest date must appear first");
    check(sorted.entries().get(1).chatId == 1 && sorted.entries().get(1).messageId == 102,
      "same-date messages must use descending message id");
    check(sorted.entries().get(2).messageId == 101, "oldest message must appear last");

    Set<DotTimelineSnapshot.Key> dismissed = new HashSet<>();
    dismissed.add(new DotTimelineSnapshot.Key(1, 102));
    DotTimelineSnapshot hidden = DotTimelineSnapshot.create(source, dismissed);
    check(hidden.size() == 2, "dismissed message must be filtered");
    check(hidden.entries().get(0).messageId == 201, "dismissal must not reorder remaining entries");

    boolean immutable = false;
    try {
      sorted.entries().clear();
    } catch (UnsupportedOperationException expected) {
      immutable = true;
    }
    check(immutable, "snapshot entries must be immutable");

    System.out.println("DotTimelineSnapshot: 4 scenarios passed");
  }
}
