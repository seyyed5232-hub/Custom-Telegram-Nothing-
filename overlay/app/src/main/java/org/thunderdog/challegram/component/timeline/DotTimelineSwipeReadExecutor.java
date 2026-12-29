package org.thunderdog.challegram.component.timeline;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.Tdlib;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Executes the native TDLib read action for one Timeline message.
 *
 * The complete unread history is required so the caller can explain exactly
 * how many older messages Telegram will also mark as read. No action is sent
 * when the snapshot is incomplete or the chat state changed after collection.
 */
public final class DotTimelineSwipeReadExecutor {
  public enum Failure {
    NONE,
    INVALID_CHAT,
    SECRET_CHAT_UNSUPPORTED,
    INCOMPLETE_UNREAD_RANGE,
    CHAT_STATE_CHANGED,
    SELECTED_MESSAGE_NOT_UNREAD,
    INVALID_UNREAD_RANGE,
    TD_API_ERROR
  }

  public interface Callback {
    void onResult(DotTimelineReadPlan plan, boolean success, Failure failure);
  }

  private final Tdlib tdlib;

  public DotTimelineSwipeReadExecutor(Tdlib tdlib) {
    if (tdlib == null) {
      throw new IllegalArgumentException("tdlib is required");
    }
    this.tdlib = tdlib;
  }

  public void execute(TdApi.Chat expectedChat, List<TdApi.Message> unreadMessages,
                      boolean unreadRangeComplete, boolean hasOlderHistory, long selectedMessageId, Callback callback) {
    if (callback == null) {
      throw new IllegalArgumentException("callback is required");
    }
    tdlib.runOnTdlibThread(() -> executeOnTdlibThread(expectedChat, unreadMessages,
        unreadRangeComplete, hasOlderHistory, selectedMessageId, callback));
  }

  private void executeOnTdlibThread(TdApi.Chat expectedChat, List<TdApi.Message> unreadMessages,
                                    boolean unreadRangeComplete, boolean hasOlderHistory, long selectedMessageId,
                                    Callback callback) {
    if (expectedChat == null || expectedChat.id == 0L || expectedChat.type == null) {
      callback.onResult(null, false, Failure.INVALID_CHAT);
      return;
    }
    if (expectedChat.type.getConstructor() == TdApi.ChatTypeSecret.CONSTRUCTOR) {
      callback.onResult(null, false, Failure.SECRET_CHAT_UNSUPPORTED);
      return;
    }
    if (!unreadRangeComplete || unreadMessages == null) {
      callback.onResult(null, false, Failure.INCOMPLETE_UNREAD_RANGE);
      return;
    }

    TdApi.Chat currentChat = tdlib.chat(expectedChat.id);
    if (currentChat == null
        || currentChat.unreadCount != expectedChat.unreadCount
        || currentChat.lastReadInboxMessageId != expectedChat.lastReadInboxMessageId
        || messageId(currentChat.lastMessage) != messageId(expectedChat.lastMessage)) {
      callback.onResult(null, false, Failure.CHAT_STATE_CHANGED);
      return;
    }

    ArrayList<Long> allUnreadIds = new ArrayList<>(unreadMessages.size());
    Set<Long> uniqueIds = new HashSet<>();
    boolean selectedFound = false;
    for (TdApi.Message message : unreadMessages) {
      if (message == null || message.chatId != expectedChat.id || message.id <= 0L
          || message.isOutgoing || !uniqueIds.add(message.id)
          || message.id <= expectedChat.lastReadInboxMessageId) {
        callback.onResult(null, false, Failure.INVALID_UNREAD_RANGE);
        return;
      }
      allUnreadIds.add(message.id);
      if (message.id == selectedMessageId) {
        selectedFound = true;
      }
    }
    if (!selectedFound) {
      callback.onResult(null, false, Failure.SELECTED_MESSAGE_NOT_UNREAD);
      return;
    }

    long[] ids = new long[allUnreadIds.size()];
    for (int i = 0; i < allUnreadIds.size(); i++) {
      ids[i] = allUnreadIds.get(i);
    }

    final DotTimelineReadPlan plan;
    try {
      plan = DotTimelineReadPlan.evaluate(expectedChat.id, selectedMessageId,
          expectedChat.lastReadInboxMessageId, expectedChat.unreadCount, ids,
          true, hasOlderHistory);
    } catch (IllegalArgumentException error) {
      callback.onResult(null, false, Failure.INVALID_UNREAD_RANGE);
      return;
    }

    ArrayList<Long> messagesToRead = new ArrayList<>(plan.getMessagesMarkedReadCount());
    for (long id : ids) {
      if (id <= selectedMessageId) {
        messagesToRead.add(id);
      }
    }
    long[] idsToRead = new long[messagesToRead.size()];
    for (int i = 0; i < messagesToRead.size(); i++) {
      idsToRead[i] = messagesToRead.get(i);
    }

    tdlib.send(new TdApi.ViewMessages(expectedChat.id, idsToRead,
        new TdApi.MessageSourceChatList(), false), (TdApi.Ok ok, TdApi.Error error) -> {
      if (error != null) {
        callback.onResult(plan, false, Failure.TD_API_ERROR);
      } else {
        callback.onResult(plan, true, Failure.NONE);
      }
    });
  }

  private static long messageId(TdApi.Message message) {
    return message == null ? 0L : message.id;
  }
}
