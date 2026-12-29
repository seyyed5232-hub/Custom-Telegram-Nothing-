package org.thunderdog.challegram.component.timeline;

import java.util.HashSet;

/**
 * Computes the exact read-side effect of a Timeline Swipe-Read action.
 *
 * unreadMessageIds must contain only actual incoming unread messages from the
 * complete unread range, and its size must match TDLib's unreadCount. A partial
 * page must never be used to infer a cascade. Secret chats require their
 * separate date-based semantics.
 */
public final class DotTimelineReadPlan {
  public enum Feedback {
    FIRST_MESSAGE_IN_CHAT,
    ONLY_THIS_MESSAGE,
    THIS_AND_OLDER_MESSAGES
  }

  public final long chatId;
  public final long messageId;
  public final int olderUnreadCount;
  public final int newerUnreadCount;
  public final boolean hasOlderHistory;
  public final Feedback feedback;

  private DotTimelineReadPlan(long chatId, long messageId, int olderUnreadCount,
                              int newerUnreadCount, boolean hasOlderHistory) {
    this.chatId = chatId;
    this.messageId = messageId;
    this.olderUnreadCount = olderUnreadCount;
    this.newerUnreadCount = newerUnreadCount;
    this.hasOlderHistory = hasOlderHistory;
    this.feedback = !hasOlderHistory
      ? Feedback.FIRST_MESSAGE_IN_CHAT
      : olderUnreadCount > 0
        ? Feedback.THIS_AND_OLDER_MESSAGES
        : Feedback.ONLY_THIS_MESSAGE;
  }

  public static DotTimelineReadPlan evaluate(long chatId, long messageId,
                                             long lastReadInboxMessageId,
                                             int expectedUnreadCount,
                                             long[] unreadMessageIds,
                                             boolean unreadRangeComplete,
                                             boolean hasOlderHistory) {
    if (chatId == 0L) {
      throw new IllegalArgumentException("chatId must be non-zero");
    }
    if (messageId <= lastReadInboxMessageId) {
      throw new IllegalArgumentException("Selected message is already read");
    }
    if (!unreadRangeComplete) {
      throw new IllegalArgumentException("Unread range is incomplete");
    }
    if (expectedUnreadCount <= 0 || unreadMessageIds == null || unreadMessageIds.length == 0) {
      throw new IllegalArgumentException("Unread message ids are required");
    }

    boolean selectedFound = false;
    int actualUnreadCount = 0;
    int olderUnread = 0;
    int newerUnread = 0;
    HashSet<Long> uniqueIds = new HashSet<>();
    for (long unreadId : unreadMessageIds) {
      if (!uniqueIds.add(unreadId)) {
        throw new IllegalArgumentException("Duplicate unread message id");
      }
      if (unreadId <= lastReadInboxMessageId) {
        continue;
      }
      actualUnreadCount++;
      if (unreadId == messageId) {
        if (selectedFound) {
          throw new IllegalArgumentException("Duplicate selected message id");
        }
        selectedFound = true;
      } else if (unreadId < messageId) {
        olderUnread++;
      } else {
        newerUnread++;
      }
    }

    if (actualUnreadCount != expectedUnreadCount) {
      throw new IllegalArgumentException("Unread range does not match TDLib unreadCount");
    }
    if (!selectedFound) {
      throw new IllegalArgumentException("Selected message is not in the unread range");
    }
    if (!hasOlderHistory && olderUnread > 0) {
      throw new IllegalArgumentException("Older unread messages require older history");
    }

    return new DotTimelineReadPlan(chatId, messageId, olderUnread, newerUnread, hasOlderHistory);
  }

  /** Number of unread messages Telegram will mark read through this message. */
  public int getMessagesMarkedReadCount() {
    return 1 + olderUnreadCount;
  }

  /** Newer unread messages remain unread after this action. */
  public boolean hasNewerUnreadMessages() {
    return newerUnreadCount > 0;
  }

  /** True when this action consumes the newest unread message in the chat. */
  public boolean isLastUnreadMessage() {
    return newerUnreadCount == 0;
  }
}
