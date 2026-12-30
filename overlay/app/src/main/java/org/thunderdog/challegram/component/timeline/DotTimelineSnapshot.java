package org.thunderdog.challegram.component.timeline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable, read-only snapshot of unread messages for the Dot Timeline.
 *
 * The collector feeding this class must use GetChatHistory and chat read
 * markers only. It must never attach a RecyclerView viewport or call
 * ViewMessages while collecting, sorting, or displaying these entries.
 */
public final class DotTimelineSnapshot {
  public static final class Key {
    public final long chatId;
    public final long messageId;

    public Key(long chatId, long messageId) {
      if (chatId == 0L || messageId <= 0L) {
        throw new IllegalArgumentException("Invalid Timeline message key");
      }
      this.chatId = chatId;
      this.messageId = messageId;
    }

    @Override
    public boolean equals(Object other) {
      if (this == other) return true;
      if (!(other instanceof Key)) return false;
      Key key = (Key) other;
      return chatId == key.chatId && messageId == key.messageId;
    }

    @Override
    public int hashCode() {
      return 31 * Long.valueOf(chatId).hashCode() + Long.valueOf(messageId).hashCode();
    }
  }

  public static final class Entry {
    public final long chatId;
    public final long messageId;
    public final int date;
    public final Object message;
    /** True when this row represents the latest unread message of a group chat. */
    public final boolean groupSummary;

    public Entry(long chatId, long messageId, int date, Object message) {
      this(chatId, messageId, date, message, false);
    }

    public Entry(long chatId, long messageId, int date, Object message, boolean groupSummary) {
      if (chatId == 0L || messageId <= 0L) {
        throw new IllegalArgumentException("Invalid Timeline entry");
      }
      this.chatId = chatId;
      this.messageId = messageId;
      this.date = date;
      this.message = message;
      this.groupSummary = groupSummary;
    }

    public Key key() {
      return new Key(chatId, messageId);
    }
  }

  private static final Comparator<Entry> TIMELINE_ORDER = (left, right) -> {
    // Group summaries form a pinned section above channel posts. Within that
    // section, the most recently unread group message is shown first.
    if (left.groupSummary != right.groupSummary) {
      return left.groupSummary ? -1 : 1;
    }
    if (left.groupSummary) {
      int byRecentDate = Integer.compare(right.date, left.date);
      if (byRecentDate != 0) return byRecentDate;
      int byRecentMessageId = Long.compare(right.messageId, left.messageId);
      if (byRecentMessageId != 0) return byRecentMessageId;
      return Long.compare(left.chatId, right.chatId);
    }
    int byDate = Integer.compare(left.date, right.date);
    if (byDate != 0) return byDate;
    int byMessageId = Long.compare(left.messageId, right.messageId);
    if (byMessageId != 0) return byMessageId;
    return Long.compare(left.chatId, right.chatId);
  };

  private final List<Entry> entries;

  private DotTimelineSnapshot(List<Entry> entries) {
    this.entries = Collections.unmodifiableList(entries);
  }

  /**
   * Builds a snapshot with one latest-unread summary per group, pinned above
   * channel messages. Channel messages remain oldest-first. Locally dismissed
   * messages are removed before group reduction, allowing the preceding unread
   * message to become that group's summary. Duplicate keys are collapsed.
   */
  public static DotTimelineSnapshot create(List<Entry> source, Set<Key> dismissed) {
    if (source == null) throw new IllegalArgumentException("source is required");
    Set<Key> hidden = dismissed == null ? Collections.<Key>emptySet() : dismissed;
    ArrayList<Entry> ordered = new ArrayList<>(source.size());
    HashSet<Key> seen = new HashSet<>();
    for (Entry entry : source) {
      if (entry == null) continue;
      Key key = entry.key();
      if (!hidden.contains(key) && seen.add(key)) {
        ordered.add(entry);
      }
    }
    // Keep every unread channel post, but collapse each group to its latest
    // non-dismissed unread message.
    java.util.Map<Long, Entry> latestGroupMessage = new java.util.HashMap<>();
    ArrayList<Entry> visible = new ArrayList<>(ordered.size());
    for (Entry entry : ordered) {
      if (!entry.groupSummary) {
        visible.add(entry);
        continue;
      }
      Entry previous = latestGroupMessage.get(entry.chatId);
      if (previous == null || entry.date > previous.date
          || (entry.date == previous.date && entry.messageId > previous.messageId)) {
        latestGroupMessage.put(entry.chatId, entry);
      }
    }
    visible.addAll(latestGroupMessage.values());
    Collections.sort(visible, TIMELINE_ORDER);
    ordered = visible;
    return new DotTimelineSnapshot(ordered);
  }

  public List<Entry> entries() {
    return entries;
  }

  public int size() {
    return entries.size();
  }

  public boolean isEmpty() {
    return entries.isEmpty();
  }
}
