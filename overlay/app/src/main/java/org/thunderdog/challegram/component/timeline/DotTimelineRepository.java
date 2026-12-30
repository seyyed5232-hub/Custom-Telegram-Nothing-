package org.thunderdog.challegram.component.timeline;

import android.os.CancellationSignal;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.Tdlib;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Joins the live unread-chat collector with per-chat unread-history loading.
 * It never opens a chat or attaches a message viewport. Read actions are sent
 * only after an explicit user gesture through the guarded TDLib read executor.
 *
 * Listener callbacks are delivered on TDLib's thread. UI consumers must post
 * rendering work to the main thread. Incomplete chats must not be offered to
 * individual or bulk read actions.
 */
public final class DotTimelineRepository {
  public interface Listener {
    void onSnapshot(DotTimelineSnapshot snapshot, boolean complete, Set<Long> incompleteChatIds);
  }

  private static final Set<DotTimelineRepository> INSTANCES = Collections.newSetFromMap(new IdentityHashMap<DotTimelineRepository, Boolean>());

  private static final class ChatVersion {
    final int unreadCount;
    final long readMarker;
    final long latestMessageId;
    final int chatTypeConstructor;

    ChatVersion(TdApi.Chat chat) {
      unreadCount = chat.unreadCount;
      readMarker = chat.lastReadInboxMessageId;
      latestMessageId = chat.lastMessage == null ? 0L : chat.lastMessage.id;
      chatTypeConstructor = chat.type == null ? 0 : chat.type.getConstructor();
    }

    boolean matches(ChatVersion other) {
      return other != null
          && unreadCount == other.unreadCount
          && readMarker == other.readMarker
          && latestMessageId == other.latestMessageId
          && chatTypeConstructor == other.chatTypeConstructor;
    }
  }

  private final Tdlib tdlib;
  private final DotTimelineChatCollector chatCollector;
  private final DotTimelineUnreadHistoryLoader historyLoader;
  private final DotTimelineSwipeReadExecutor swipeReadExecutor;
  private final DotTimelineDismissStore dismissStore;
  private final Map<Long, TdApi.Chat> activeChats = new HashMap<>();
  private final Map<Long, ChatVersion> chatVersions = new HashMap<>();
  private final Map<Long, Long> requestTokens = new HashMap<>();
  private final Map<Long, CancellationSignal> requestSignals = new HashMap<>();
  private final Map<Long, List<DotTimelineSnapshot.Entry>> messagesByChat = new HashMap<>();
  private final Map<Long, Boolean> olderHistoryByChat = new HashMap<>();
  private final Set<Long> pendingChatIds = new HashSet<>();
  private final Set<Long> incompleteChatIds = new HashSet<>();
  private final Set<DotTimelineSnapshot.Key> dismissed = new HashSet<>();
  private final Set<Long> hiddenChatIds = new HashSet<>();

  private Listener listener;
  private boolean active;
  private boolean chatListsComplete;
  private long nextRequestToken;

  public DotTimelineRepository(Tdlib tdlib) {
    this(tdlib, null);
  }

  public DotTimelineRepository(Tdlib tdlib, DotTimelineDismissStore dismissStore) {
    if (tdlib == null) {
      throw new IllegalArgumentException("tdlib is required");
    }
    this.tdlib = tdlib;
    this.chatCollector = new DotTimelineChatCollector(tdlib);
    this.historyLoader = new DotTimelineUnreadHistoryLoader(tdlib);
    this.swipeReadExecutor = new DotTimelineSwipeReadExecutor(tdlib);
    this.dismissStore = dismissStore;
    if (dismissStore != null) {
      dismissed.addAll(dismissStore.load());
      hiddenChatIds.addAll(dismissStore.loadHiddenChats());
    }
  }

  public void start(Listener listener) {
    if (listener == null) {
      throw new IllegalArgumentException("listener is required");
    }
    tdlib.runOnTdlibThread(() -> {
      closeOnTdlibThread();
      active = true;
      synchronized (INSTANCES) { INSTANCES.add(this); }
      this.listener = listener;
      chatCollector.start(new DotTimelineChatCollector.Listener() {
        @Override
        public void onChatsChanged(List<TdApi.Chat> chats, boolean complete) {
          DotTimelineRepository.this.onChatsChanged(chats, complete);
        }

        @Override
        public void onChatNoLongerUnread(long chatId) {
          removeChatFromTimeline(chatId);
        }
      });
    });
  }

  public static void setChatDismissedForAccount(int accountId, long chatId, boolean dismissed) {
    ArrayList<DotTimelineRepository> targets;
    synchronized (INSTANCES) { targets = new ArrayList<>(INSTANCES); }
    for (DotTimelineRepository repository : targets) {
      if (repository.tdlib.accountId() == accountId) repository.setChatDismissed(chatId, dismissed);
    }
  }

  public void setChatDismissed(long chatId, boolean hide) {
    if (chatId == 0L) return;
    tdlib.runOnTdlibThread(() -> {
      if (dismissStore != null) dismissStore.setChatHidden(chatId, hide);
      if (hide) {
        hiddenChatIds.add(chatId);
        removeChatFromTimeline(chatId);
      } else {
        hiddenChatIds.remove(chatId);
        refresh();
      }
    });
  }

  public void close() {
    tdlib.runOnTdlibThread(this::closeOnTdlibThread);
  }

  /** Locally hides one message from Timeline without invoking any TDLib read API. */
  public void dismiss(long chatId, long messageId) {
    tdlib.runOnTdlibThread(() -> {
      if (!active || chatId == 0L || messageId <= 0L) {
        return;
      }
      dismissed.add(new DotTimelineSnapshot.Key(chatId, messageId));
      if (dismissStore != null) {
        dismissStore.save(dismissed);
      }
      publish();
    });
  }

  public interface MarkAllChannelsCallback {
    void onComplete(int chatsRead, int messagesRead, int failedChats);
  }

  /**
   * Marks every currently collected unread post in broadcast channels as read.
   * Private conversations and group chats are deliberately excluded.
   */
  public void markAllChannelMessagesRead(MarkAllChannelsCallback callback) {
    if (callback == null) {
      throw new IllegalArgumentException("callback is required");
    }
    tdlib.runOnTdlibThread(() -> {
      if (!active) {
        callback.onComplete(0, 0, 1);
        return;
      }
      final class ChannelTarget {
        final long chatId;
        final long lastUnreadMessageId;
        ChannelTarget(long chatId, long lastUnreadMessageId) {
          this.chatId = chatId;
          this.lastUnreadMessageId = lastUnreadMessageId;
        }
      }
      ArrayList<ChannelTarget> targets = new ArrayList<>();
      int failed = 0;
      for (Map.Entry<Long, TdApi.Chat> item : activeChats.entrySet()) {
        TdApi.Chat chat = item.getValue();
        if (chat == null || chat.type == null
            || chat.type.getConstructor() != TdApi.ChatTypeSupergroup.CONSTRUCTOR
            || !((TdApi.ChatTypeSupergroup) chat.type).isChannel) {
          continue;
        }
        long chatId = item.getKey();
        if (pendingChatIds.contains(chatId) || incompleteChatIds.contains(chatId)) {
          failed++;
          continue;
        }
        List<DotTimelineSnapshot.Entry> entries = messagesByChat.get(chatId);
        if (entries == null || entries.isEmpty()) {
          continue;
        }
        long lastUnreadMessageId = 0L;
        for (DotTimelineSnapshot.Entry entry : entries) {
          if (entry != null && entry.priority == 2 && entry.messageId > lastUnreadMessageId) {
            lastUnreadMessageId = entry.messageId;
          }
        }
        if (lastUnreadMessageId > 0L) {
          targets.add(new ChannelTarget(chatId, lastUnreadMessageId));
        }
      }
      if (targets.isEmpty()) {
        callback.onComplete(0, 0, failed);
        return;
      }
      final int[] remaining = {targets.size()};
      final int[] chatsRead = {0};
      final int[] messagesRead = {0};
      final int[] failedChats = {failed};
      for (ChannelTarget target : targets) {
        swipeRead(target.chatId, target.lastUnreadMessageId, (plan, success, failure) -> {
          if (success) {
            chatsRead[0]++;
            if (plan != null) messagesRead[0] += plan.getMessagesMarkedReadCount();
          } else {
            failedChats[0]++;
          }
          remaining[0]--;
          if (remaining[0] == 0) {
            callback.onComplete(chatsRead[0], messagesRead[0], failedChats[0]);
          }
        });
      }
    });
  }

  /**
   * Marks the selected unread message read using TDLib's native per-chat read marker.
   * hasOlderHistory must describe actual history before the oldest unread item; it is
   * used only for the user-facing feedback classification.
   */
  public void swipeRead(long chatId, long messageId,
                        DotTimelineSwipeReadExecutor.Callback callback) {
    if (callback == null) {
      throw new IllegalArgumentException("callback is required");
    }
    tdlib.runOnTdlibThread(() -> {
      if (!active || pendingChatIds.contains(chatId) || incompleteChatIds.contains(chatId)) {
        callback.onResult(null, false, DotTimelineSwipeReadExecutor.Failure.INCOMPLETE_UNREAD_RANGE);
        return;
      }
      TdApi.Chat chat = activeChats.get(chatId);
      List<DotTimelineSnapshot.Entry> entries = messagesByChat.get(chatId);
      Boolean hasOlderHistory = olderHistoryByChat.get(chatId);
      if (chat == null || entries == null || hasOlderHistory == null) {
        callback.onResult(null, false, DotTimelineSwipeReadExecutor.Failure.INVALID_CHAT);
        return;
      }
      ArrayList<TdApi.Message> messages = new ArrayList<>(entries.size());
      for (DotTimelineSnapshot.Entry entry : entries) {
        if (!(entry.message instanceof TdApi.Message)) {
          callback.onResult(null, false, DotTimelineSwipeReadExecutor.Failure.INVALID_UNREAD_RANGE);
          return;
        }
        messages.add((TdApi.Message) entry.message);
      }
      swipeReadExecutor.execute(chat, messages, true, hasOlderHistory, messageId,
          (plan, success, failure) -> {
            if (!active) {
              return;
            }
            if (success) {
              // Use the latest cached list, not the list captured when the
              // swipe began: a newer collector emission may have arrived while
              // TDLib was processing ViewMessages.
              List<DotTimelineSnapshot.Entry> latestEntries = messagesByChat.get(chatId);
              if (latestEntries != null) {
                ArrayList<DotTimelineSnapshot.Entry> remaining = new ArrayList<>();
                for (DotTimelineSnapshot.Entry entry : latestEntries) {
                  if (entry.messageId > messageId) {
                    remaining.add(entry);
                  }
                }
                messagesByChat.put(chatId, remaining);
              }
              publish();
            }
            callback.onResult(plan, success, failure);
          });
    });
  }

  /** Retries chats whose history fetch was incomplete, for example after a network error. */
  public void refresh() {
    tdlib.runOnTdlibThread(() -> {
      if (!active) {
        return;
      }
      ArrayList<TdApi.Chat> currentChats = new ArrayList<>(activeChats.size());
      for (Long chatId : new ArrayList<>(activeChats.keySet())) {
        TdApi.Chat current = tdlib.chat(chatId);
        if (current != null) {
          currentChats.add(current);
        }
      }
      chatVersions.clear();
      onChatsChanged(currentChats, chatListsComplete);
    });
  }

  private void closeOnTdlibThread() {
    active = false;
    synchronized (INSTANCES) { INSTANCES.remove(this); }
    chatCollector.close();
    requestTokens.clear();
    for (CancellationSignal signal : requestSignals.values()) {
      signal.cancel();
    }
    requestSignals.clear();
    activeChats.clear();
    chatVersions.clear();
    messagesByChat.clear();
    olderHistoryByChat.clear();
    pendingChatIds.clear();
    incompleteChatIds.clear();
    chatListsComplete = false;
    listener = null;
  }

  private void removeChatFromTimeline(long chatId) {
    if (!active || chatId == 0L) {
      return;
    }
    boolean changed = activeChats.remove(chatId) != null;
    changed |= chatVersions.remove(chatId) != null;
    changed |= pendingChatIds.remove(chatId);
    changed |= incompleteChatIds.remove(chatId);
    changed |= messagesByChat.remove(chatId) != null;
    changed |= olderHistoryByChat.remove(chatId) != null;
    CancellationSignal signal = requestSignals.remove(chatId);
    if (signal != null) {
      signal.cancel();
      changed = true;
    }
    changed |= requestTokens.remove(chatId) != null;
    if (changed) {
      publish();
    }
  }

  private void onChatsChanged(List<TdApi.Chat> chats, boolean complete) {
    if (!active) {
      return;
    }
    chatListsComplete = complete;
    Set<Long> present = new HashSet<>();

    for (TdApi.Chat chat : chats) {
      if (chat == null || chat.id == 0L) {
        continue;
      }
      TdApi.Chat currentChat = tdlib.chat(chat.id);
      if (currentChat != null) {
        chat = currentChat;
      }
      if (hiddenChatIds.contains(chat.id) || chat.unreadCount <= 0) {
        continue;
      }
      present.add(chat.id);
      activeChats.put(chat.id, chat);

      ChatVersion version = new ChatVersion(chat);
      if (chat.type != null && chat.type.getConstructor() == TdApi.ChatTypeSecret.CONSTRUCTOR) {
        // Secret chats use date-based read semantics and are intentionally excluded
        // from the initial Timeline read planner; they must not block other chats.
        chatVersions.put(chat.id, version);
        CancellationSignal secretSignal = requestSignals.remove(chat.id);
        if (secretSignal != null) {
          secretSignal.cancel();
        }
        requestTokens.remove(chat.id);
        pendingChatIds.remove(chat.id);
        incompleteChatIds.remove(chat.id);
        messagesByChat.remove(chat.id);
        olderHistoryByChat.remove(chat.id);
        continue;
      }
      ChatVersion previous = chatVersions.get(chat.id);
      if (!version.matches(previous)) {
        chatVersions.put(chat.id, version);
        long token = ++nextRequestToken;
        requestTokens.put(chat.id, token);
        CancellationSignal previousSignal = requestSignals.remove(chat.id);
        if (previousSignal != null) {
          previousSignal.cancel();
        }
        CancellationSignal signal = new CancellationSignal();
        requestSignals.put(chat.id, signal);
        pendingChatIds.add(chat.id);
        incompleteChatIds.remove(chat.id);
        messagesByChat.remove(chat.id);
        olderHistoryByChat.remove(chat.id);

        final boolean groupChat = isGroupChat(chat);
        final int timelinePriority = getTimelinePriority(chat);
        historyLoader.load(chat, signal, (chatId, messages, historyComplete, hasOlderHistory, failure) -> {
          Long currentToken = requestTokens.get(chatId);
          if (!active || currentToken == null || currentToken != token) {
            return;
          }
          requestSignals.remove(chatId);
          pendingChatIds.remove(chatId);
          if (historyComplete) {
            ArrayList<DotTimelineSnapshot.Entry> entries = new ArrayList<>(messages.size());
            for (TdApi.Message message : messages) {
              entries.add(new DotTimelineSnapshot.Entry(
                  chatId, message.id, message.date, message, groupChat, timelinePriority));
            }
            messagesByChat.put(chatId, entries);
            olderHistoryByChat.put(chatId, hasOlderHistory);
            incompleteChatIds.remove(chatId);
          } else {
            messagesByChat.remove(chatId);
            olderHistoryByChat.remove(chatId);
            incompleteChatIds.add(chatId);
          }
          publish();
        });
      }
    }

    // A partial chat-list emission is not authoritative: never delete cached
    // unread history merely because a list has not finished loading yet.
    if (complete) {
      for (Long existingChatId : new ArrayList<>(activeChats.keySet())) {
        if (!present.contains(existingChatId)) {
          activeChats.remove(existingChatId);
          chatVersions.remove(existingChatId);
          pendingChatIds.remove(existingChatId);
          incompleteChatIds.remove(existingChatId);
          messagesByChat.remove(existingChatId);
          olderHistoryByChat.remove(existingChatId);
          CancellationSignal signal = requestSignals.remove(existingChatId);
          if (signal != null) {
            signal.cancel();
          }
          requestTokens.remove(existingChatId);
        }
      }
    }
    publish();
  }

  private static int getTimelinePriority(TdApi.Chat chat) {
    if (chat == null || chat.type == null) return 2;
    int type = chat.type.getConstructor();
    if (type == TdApi.ChatTypePrivate.CONSTRUCTOR
        || type == TdApi.ChatTypeSecret.CONSTRUCTOR) {
      return 0;
    }
    if (isGroupChat(chat)) return 1;
    return 2;
  }

  private static boolean isGroupChat(TdApi.Chat chat) {
    if (chat == null || chat.type == null) {
      return false;
    }
    if (chat.type.getConstructor() == TdApi.ChatTypeBasicGroup.CONSTRUCTOR) {
      return true;
    }
    if (chat.type.getConstructor() == TdApi.ChatTypeSupergroup.CONSTRUCTOR) {
      return !((TdApi.ChatTypeSupergroup) chat.type).isChannel;
    }
    return false;
  }

  private void publish() {
    if (!active || listener == null) {
      return;
    }
    ArrayList<DotTimelineSnapshot.Entry> entries = new ArrayList<>();
    for (List<DotTimelineSnapshot.Entry> chatEntries : messagesByChat.values()) {
      entries.addAll(chatEntries);
    }
    boolean complete = chatListsComplete && pendingChatIds.isEmpty() && incompleteChatIds.isEmpty();
    if (complete) {
      // Dismissals are meaningful only while their messages remain unread.
      // Prune old keys after a fully authoritative refresh to keep local storage bounded.
      HashSet<DotTimelineSnapshot.Key> stillUnread = new HashSet<>();
      for (List<DotTimelineSnapshot.Entry> chatEntries : messagesByChat.values()) {
        for (DotTimelineSnapshot.Entry entry : chatEntries) {
          stillUnread.add(new DotTimelineSnapshot.Key(entry.chatId, entry.messageId));
        }
      }
      if (dismissed.retainAll(stillUnread) && dismissStore != null) {
        dismissStore.save(dismissed);
      }
    }
    DotTimelineSnapshot snapshot = DotTimelineSnapshot.create(entries, dismissed);
    listener.onSnapshot(snapshot, complete,
        Collections.unmodifiableSet(new HashSet<>(incompleteChatIds)));
  }
}
