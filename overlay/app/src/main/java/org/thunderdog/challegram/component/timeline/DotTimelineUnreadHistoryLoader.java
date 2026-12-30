package org.thunderdog.challegram.component.timeline;

import android.os.CancellationSignal;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.Tdlib;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Fetches one chat's incoming unread history without opening the chat or
 * advancing TDLib's inbox read marker. Secret chats are deliberately rejected
 * until their date-based read semantics have a separate implementation.
 */
public final class DotTimelineUnreadHistoryLoader {
  public enum Failure {
    NONE,
    INVALID_CHAT,
    SECRET_CHAT_UNSUPPORTED,
    CHAT_STATE_CHANGED,
    TD_API_ERROR,
    INVALID_HISTORY_RESPONSE,
    HISTORY_ENDED_BEFORE_UNREAD_RANGE,
    HISTORY_DID_NOT_ADVANCE,
    PAGE_LIMIT_REACHED,
    CANCELLED
  }

  public interface Callback {
    void onResult(long chatId, List<TdApi.Message> messages, boolean complete, boolean hasOlderHistory, Failure failure);
  }

  private static final int PAGE_SIZE = 100;
  private static final int MAX_PAGES = 1000;

  private final Tdlib tdlib;

  public DotTimelineUnreadHistoryLoader(Tdlib tdlib) {
    if (tdlib == null) {
      throw new IllegalArgumentException("tdlib is required");
    }
    this.tdlib = tdlib;
  }

  public void load(TdApi.Chat chat, Callback callback) {
    load(chat, new CancellationSignal(), callback);
  }

  public void load(TdApi.Chat chat, CancellationSignal cancellationSignal, Callback callback) {
    if (cancellationSignal == null) {
      throw new IllegalArgumentException("cancellationSignal is required");
    }
    if (callback == null) {
      throw new IllegalArgumentException("callback is required");
    }
    tdlib.runOnTdlibThread(() -> loadOnTdlibThread(chat, cancellationSignal, callback));
  }

  private void loadOnTdlibThread(TdApi.Chat chat, CancellationSignal cancellationSignal, Callback callback) {
    if (cancellationSignal.isCanceled()) {
      callback.onResult(chat == null ? 0L : chat.id, Collections.emptyList(), false, false, Failure.CANCELLED);
      return;
    }
    if (chat == null || chat.id == 0L) {
      callback.onResult(chat == null ? 0L : chat.id, Collections.emptyList(), false, false, Failure.INVALID_CHAT);
      return;
    }
    if (chat.type == null) {
      callback.onResult(chat.id, Collections.emptyList(), false, false, Failure.INVALID_CHAT);
      return;
    }
    if (chat.type.getConstructor() == TdApi.ChatTypeSecret.CONSTRUCTOR) {
      callback.onResult(chat.id, Collections.emptyList(), false, false, Failure.SECRET_CHAT_UNSUPPORTED);
      return;
    }
    if (chat.unreadCount <= 0) {
      callback.onResult(chat.id, Collections.emptyList(), true, chat.lastReadInboxMessageId > 0L, Failure.NONE);
      return;
    }

    Session session = new Session(chat, cancellationSignal, callback);
    session.fetch(0L);
  }

  private final class Session {
    final long chatId;
    final long readMarker;
    final long latestMessageId;
    final int expectedUnreadCount;
    final Callback callback;
    final CancellationSignal cancellationSignal;
    final ArrayList<TdApi.Message> unreadMessages = new ArrayList<>();
    final Set<Long> seenMessageIds = new HashSet<>();
    int pageCount;
    long previousCursor;

    Session(TdApi.Chat chat, CancellationSignal cancellationSignal, Callback callback) {
      this.chatId = chat.id;
      this.readMarker = chat.lastReadInboxMessageId;
      this.latestMessageId = chat.lastMessage == null ? 0L : chat.lastMessage.id;
      this.expectedUnreadCount = chat.unreadCount;
      this.cancellationSignal = cancellationSignal;
      this.callback = callback;
    }

    void fetch(long fromMessageId) {
      if (cancellationSignal.isCanceled()) {
        finish(false, false, Failure.CANCELLED);
        return;
      }
      if (++pageCount > MAX_PAGES) {
        finish(false, false, Failure.PAGE_LIMIT_REACHED);
        return;
      }

      tdlib.send(new TdApi.GetChatHistory(chatId, fromMessageId, 0, PAGE_SIZE, false),
          (TdApi.Messages page, TdApi.Error error) -> {
            if (cancellationSignal.isCanceled()) {
              finish(false, false, Failure.CANCELLED);
              return;
            }
            if (error != null) {
              finish(false, false, Failure.TD_API_ERROR);
              return;
            }
            if (page == null || page.messages == null) {
              finish(false, false, Failure.INVALID_HISTORY_RESPONSE);
              return;
            }
            if (page.messages.length == 0) {
              finish(false, false, Failure.HISTORY_ENDED_BEFORE_UNREAD_RANGE);
              return;
            }

            long oldestMessageId = Long.MAX_VALUE;
            boolean crossedReadMarker = false;
            for (TdApi.Message message : page.messages) {
              if (message == null || message.chatId != chatId) {
                finish(false, false, Failure.INVALID_HISTORY_RESPONSE);
                return;
              }
              // Locally pending outgoing messages may have non-positive ids;
              // they are not inbox-unread messages and cannot be pagination cursors.
              if (message.id <= 0L) {
                if (!message.isOutgoing) {
                  finish(false, false, Failure.INVALID_HISTORY_RESPONSE);
                  return;
                }
                continue;
              }
              oldestMessageId = Math.min(oldestMessageId, message.id);
              if (message.id <= readMarker) {
                crossedReadMarker = true;
              } else if (!message.isOutgoing && seenMessageIds.add(message.id)) {
                unreadMessages.add(message);
              }
            }

            if (unreadMessages.size() > expectedUnreadCount) {
              finish(false, false, Failure.CHAT_STATE_CHANGED);
              return;
            }
            if (unreadMessages.size() == expectedUnreadCount) {
              probeOlderHistory();
              return;
            }
            if (crossedReadMarker) {
              finish(false, false, Failure.HISTORY_ENDED_BEFORE_UNREAD_RANGE);
              return;
            }
            if (oldestMessageId == Long.MAX_VALUE
                || (fromMessageId != 0L && oldestMessageId >= fromMessageId)
                || oldestMessageId == previousCursor) {
              finish(false, false, Failure.HISTORY_DID_NOT_ADVANCE);
              return;
            }

            previousCursor = oldestMessageId;
            fetch(oldestMessageId);
          });
    }

    boolean validateCurrentChatState() {
      TdApi.Chat current = tdlib.chat(chatId);
      return current != null
          && current.unreadCount == expectedUnreadCount
          && current.lastReadInboxMessageId == readMarker
          && (current.lastMessage == null ? 0L : current.lastMessage.id) == latestMessageId;
    }

    void probeOlderHistory() {
      if (cancellationSignal.isCanceled()) {
        finish(false, false, Failure.CANCELLED);
        return;
      }
      long oldestUnreadId = Long.MAX_VALUE;
      for (TdApi.Message message : unreadMessages) {
        oldestUnreadId = Math.min(oldestUnreadId, message.id);
      }
      final long oldestUnreadMessageId = oldestUnreadId;
      // Probe actual history for every read-marker value; a positive marker alone is not proof that an older message still exists.
      tdlib.send(new TdApi.GetChatHistory(chatId, oldestUnreadMessageId, 0, 2, false),
          (TdApi.Messages page, TdApi.Error error) -> {
            if (cancellationSignal.isCanceled()) {
              finish(false, false, Failure.CANCELLED);
              return;
            }
            // This probe only classifies feedback; a failed probe is treated
            // conservatively as "older history may exist" and does not make
            // an otherwise complete unread range unsafe to read.
            boolean hasOlderHistory = error != null || page == null || page.messages == null;
            if (page != null && page.messages != null) {
              for (TdApi.Message message : page.messages) {
                if (message != null && message.chatId == chatId && message.id > 0L
                    && message.id < oldestUnreadMessageId) {
                  hasOlderHistory = true;
                  break;
                }
              }
            }
            boolean stateIsCurrent = validateCurrentChatState();
            finish(stateIsCurrent, hasOlderHistory,
                stateIsCurrent ? Failure.NONE : Failure.CHAT_STATE_CHANGED);
          });
    }

    void finish(boolean complete, boolean hasOlderHistory, Failure failure) {
      if (complete) {
        unreadMessages.sort((left, right) -> Long.compare(right.id, left.id));
        callback.onResult(chatId, Collections.unmodifiableList(new ArrayList<>(unreadMessages)),
            true, hasOlderHistory, Failure.NONE);
      } else {
        callback.onResult(chatId, Collections.unmodifiableList(new ArrayList<>(unreadMessages)),
            false, hasOlderHistory, failure);
      }
    }
  }
}
