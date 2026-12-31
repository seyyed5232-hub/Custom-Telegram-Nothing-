package org.thunderdog.challegram.component.timeline;

import org.drinkless.tdlib.TdApi;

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
    /** Priority section: 0 personal, 1 group, 2 channel. */
    public final int priority;
    /** All Telegram media-album members, newest first; singleton for ordinary messages. */
    public final List<Object> albumMessages;
    /** Oldest member id is used for chronological placement; messageId remains newest for read actions. */
    public final long sortMessageId;

    public Entry(long chatId, long messageId, int date, Object message) {
      this(chatId, messageId, date, message, false);
    }

    public Entry(long chatId, long messageId, int date, Object message, boolean groupSummary) {
      this(chatId, messageId, date, message, groupSummary, groupSummary ? 1 : 2);
    }

    public Entry(long chatId, long messageId, int date, Object message,
                 boolean groupSummary, int priority) {
      if (chatId == 0L || messageId <= 0L) {
        throw new IllegalArgumentException("Invalid Timeline entry");
      }
      if (priority < 0 || priority > 2) {
        throw new IllegalArgumentException("Invalid Timeline priority");
      }
      this(chatId, messageId, date, message, groupSummary, priority,
          Collections.<Object>singletonList(message), messageId);
    }

    public Entry(long chatId, long messageId, int date, Object message,
                 boolean groupSummary, int priority, List<Object> albumMessages,
                 long sortMessageId) {
      if (chatId == 0L || messageId <= 0L) {
        throw new IllegalArgumentException("Invalid Timeline entry");
      }
      if (priority < 0 || priority > 2) {
        throw new IllegalArgumentException("Invalid Timeline priority");
      }
      this.chatId = chatId;
      this.messageId = messageId;
      this.date = date;
      this.message = message;
      this.groupSummary = groupSummary;
      this.priority = priority;
      this.albumMessages = Collections.unmodifiableList(new ArrayList<>(albumMessages));
      this.sortMessageId = sortMessageId;
    }

    public Key key() {
      return new Key(chatId, messageId);
    }
  }

  private static final Comparator<Entry> TIMELINE_ORDER = (left, right) -> {
    // Personal conversations always lead, followed by groups, then channels.
    int byPriority = Integer.compare(left.priority, right.priority);
    if (byPriority != 0) return byPriority;
    // Preserve the established oldest-first chronology for channel posts.
    if (left.priority == 2) {
      int byDate = Integer.compare(left.date, right.date);
      if (byDate != 0) return byDate;
      int byMessageId = Long.compare(left.sortMessageId, right.sortMessageId);
      if (byMessageId != 0) return byMessageId;
      return Long.compare(left.chatId, right.chatId);
    }
    // Personal and group sections show the most recent unread message first.
    int byRecentDate = Integer.compare(right.date, left.date);
    if (byRecentDate != 0) return byRecentDate;
    int byRecentMessageId = Long.compare(right.messageId, left.messageId);
    if (byRecentMessageId != 0) return byRecentMessageId;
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
    java.util.Map<String, ArrayList<Entry>> albums = new java.util.LinkedHashMap<>();
    for (Entry entry : source) {
      if (entry == null) continue;
      Key key = entry.key();
      if (!seen.add(key)) continue;
      long albumId = mediaAlbumId(entry.message);
      if (albumId == 0L) {
        if (!hidden.contains(key)) ordered.add(entry);
      } else {
        String albumKey = entry.chatId + ":" + albumId;
        ArrayList<Entry> members = albums.get(albumKey);
        if (members == null) {
          members = new ArrayList<>();
          albums.put(albumKey, members);
        }
        members.add(entry);
      }
    }
    for (ArrayList<Entry> members : albums.values()) {
      boolean albumDismissed = false;
      for (Entry member : members) {
        if (hidden.contains(member.key())) {
          albumDismissed = true;
          break;
        }
      }
      if (albumDismissed || members.isEmpty()) continue;
      Collections.sort(members, (a, b) -> Long.compare(b.messageId, a.messageId));
      Entry newest = members.get(0);
      long oldestId = members.get(members.size() - 1).messageId;
      ArrayList<Object> albumMessages = new ArrayList<>(members.size());
      for (Entry member : members) albumMessages.add(member.message);
      ordered.add(new Entry(newest.chatId, newest.messageId, newest.date, newest.message,
          newest.groupSummary, newest.priority, albumMessages, oldestId));
    }
    // Keep every unread channel post, but collapse each group to its latest
    // non-dismissed unread message.
    java.util.Map<Long, Entry> latestGroupMessage = new java.util.HashMap<>();
    ArrayList<Entry> visible = new ArrayList<>(ordered.size());
    for (Entry entry : ordered) {
      if (entry.priority != 1 || !entry.groupSummary) {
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

  private static long mediaAlbumId(Object message) {
    return message instanceof TdApi.Message ? ((TdApi.Message) message).mediaAlbumId : 0L;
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
