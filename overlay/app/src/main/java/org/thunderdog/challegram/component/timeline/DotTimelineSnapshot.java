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

    public Entry(long chatId, long messageId, int date, Object message) {
      if (chatId == 0L || messageId <= 0L) {
        throw new IllegalArgumentException("Invalid Timeline entry");
      }
      this.chatId = chatId;
      this.messageId = messageId;
      this.date = date;
      this.message = message;
    }

    public Key key() {
      return new Key(chatId, messageId);
    }
  }

  private static final Comparator<Entry> OLDEST_FIRST = (left, right) -> {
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
   * Builds an oldest-first snapshot, excluding locally dismissed message keys.
   * Duplicate chat/message pairs are collapsed deterministically.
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
    Collections.sort(ordered, OLDEST_FIRST);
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
