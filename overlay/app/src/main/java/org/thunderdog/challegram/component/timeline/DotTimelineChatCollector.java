package org.thunderdog.challegram.component.timeline;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.ChatFoldersListener;
import org.thunderdog.challegram.telegram.ChatListListener;
import org.thunderdog.challegram.telegram.ChatListener;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibChatList;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import me.vkryl.core.lambda.RunnableBool;
import me.vkryl.core.lambda.RunnableData;
import org.thunderdog.challegram.data.TD;

/**
 * Collects the active account's chats without opening a chat or marking messages read.
 *
 * The callback is invoked on TDLib's thread. A consumer that updates Android views
 * must marshal the immutable result to the UI thread. Swipe-Read must remain disabled
 * until complete is true.
 */
public final class DotTimelineChatCollector
    implements ChatListListener, ChatFoldersListener, ChatListener {

  public interface Listener {
    void onChatsChanged(List<TdApi.Chat> chats, boolean complete);
    default void onChatNoLongerUnread(long chatId) { }
  }

  private static final class ListState {
    final TdlibChatList source;
    final Set<Long> chatIds = new HashSet<>();
    int expectedCount;
    boolean endReached;

    ListState(TdlibChatList source) {
      this.source = source;
      this.expectedCount = source.totalCount();
    }

    boolean isComplete(Tdlib tdlib) {
      return endReached
          && chatIds.size() >= expectedCount
          && (expectedCount > 0 || !tdlib.hasUnreadChats(source.chatList()));
    }
  }

  private final Tdlib tdlib;
  private final Map<String, ListState> lists = new LinkedHashMap<>();
  private final Map<Long, TdApi.Chat> chats = new LinkedHashMap<>();
  private final Map<Long, Set<String>> memberships = new HashMap<>();
  private final Set<Long> subscribedChatIds = new HashSet<>();

  private Listener listener;
  private long generation;
  private boolean closed = true;

  public DotTimelineChatCollector(Tdlib tdlib) {
    if (tdlib == null) {
      throw new IllegalArgumentException("tdlib is required");
    }
    this.tdlib = tdlib;
  }

  public void start(Listener listener) {
    if (listener == null) {
      throw new IllegalArgumentException("listener is required");
    }
    tdlib.runOnTdlibThread(() -> startOnTdlibThread(listener));
  }

  public void close() {
    tdlib.runOnTdlibThread(this::closeOnTdlibThread);
  }

  private void startOnTdlibThread(Listener newListener) {
    closeOnTdlibThread();
    closed = false;
    listener = newListener;
    final long run = ++generation;

    tdlib.listeners().subscribeToChatFoldersUpdates(this);

    List<TdApi.ChatList> enabledLists = DotTimelineChatListSource.getEnabledChatLists(tdlib);
    if (enabledLists.isEmpty()) {
      publish(run);
      return;
    }

    for (TdApi.ChatList chatList : enabledLists) {
      final String key = TD.makeChatListKey(chatList);
      final TdlibChatList source = tdlib.chatList(chatList);
      final ListState state = new ListState(source);
      lists.put(key, state);
      source.subscribeToUpdates(this);

      WeakReference<DotTimelineChatCollector> owner = new WeakReference<>(this);
      RunnableData<TdApi.Chat> onChat = chat -> {
        DotTimelineChatCollector collector = owner.get();
        if (collector != null && collector.isActive(run)) {
          collector.addChat(key, chat);
        }
      };
      RunnableBool onBatchFinished = endReached -> {
        DotTimelineChatCollector collector = owner.get();
        if (collector == null || !collector.isActive(run)) {
          return;
        }
        state.expectedCount = source.totalCount();
        if (endReached) {
          state.endReached = true;
        }
        collector.publish(run);
      };
      source.loadAll(onChat, onBatchFinished);
    }
  }

  private void closeOnTdlibThread() {
    generation++;
    closed = true;
    tdlib.listeners().unsubscribeFromChatFoldersUpdates(this);

    for (ListState state : lists.values()) {
      state.source.unsubscribeFromUpdates(this);
    }
    lists.clear();

    for (Long chatId : new ArrayList<>(subscribedChatIds)) {
      tdlib.listeners().unsubscribeFromChatUpdates(chatId, this);
    }
    subscribedChatIds.clear();
    memberships.clear();
    chats.clear();
    listener = null;
  }

  private boolean isActive(long run) {
    return !closed && generation == run;
  }

  private void addChat(String listKey, TdApi.Chat chat) {
    if (chat == null) {
      return;
    }
    ListState state = lists.get(listKey);
    if (state == null) {
      return;
    }
    state.chatIds.add(chat.id);
    state.expectedCount = state.source.totalCount();
    chats.put(chat.id, chat);
    Set<String> chatMemberships = memberships.get(chat.id);
    if (chatMemberships == null) {
      chatMemberships = new LinkedHashSet<>();
      memberships.put(chat.id, chatMemberships);
    }
    chatMemberships.add(listKey);
    if (subscribedChatIds.add(chat.id)) {
      tdlib.listeners().subscribeToChatUpdates(chat.id, this);
    }
    if (chat.unreadCount <= 0 && listener != null) {
      listener.onChatNoLongerUnread(chat.id);
    }
  }

  private void removeChat(String listKey, long chatId) {
    ListState state = lists.get(listKey);
    if (state == null) {
      return;
    }
    state.chatIds.remove(chatId);
    state.expectedCount = state.source.totalCount();

    Set<String> chatMemberships = memberships.get(chatId);
    if (chatMemberships != null) {
      chatMemberships.remove(listKey);
      if (chatMemberships.isEmpty()) {
        memberships.remove(chatId);
        chats.remove(chatId);
        if (subscribedChatIds.remove(chatId)) {
          tdlib.listeners().unsubscribeFromChatUpdates(chatId, this);
        }
      }
    }
  }

  private void refreshChat(long chatId) {
    TdApi.Chat chat = tdlib.chat(chatId);
    if (chat != null && memberships.containsKey(chatId)) {
      chats.put(chatId, chat);
      if (chat.unreadCount <= 0 && listener != null) {
        listener.onChatNoLongerUnread(chatId);
      }
      publish(generation);
    }
  }

  /**
   * Archived channels are intentionally excluded from DotLine, even if the
   * same chat is also surfaced through another enabled chat list or folder.
   * This is a presentation-only filter: TDLib chat lists and archive state
   * are never changed.
   */
  private static boolean isArchivedChannel(TdApi.Chat chat) {
    if (!(chat.type instanceof TdApi.ChatTypeSupergroup)
        || !((TdApi.ChatTypeSupergroup) chat.type).isChannel
        || chat.positions == null) {
      return false;
    }
    for (TdApi.ChatPosition position : chat.positions) {
      if (position != null && position.list != null
          && position.list.getConstructor() == TdApi.ChatListArchive.CONSTRUCTOR) {
        return true;
      }
    }
    return false;
  }

  private void publish(long run) {
    if (!isActive(run) || listener == null) {
      return;
    }
    boolean complete = true;
    for (ListState state : lists.values()) {
      state.expectedCount = state.source.totalCount();
      if (!state.isComplete(tdlib)) {
        complete = false;
      }
    }

    ArrayList<TdApi.Chat> unread = new ArrayList<>();
    for (TdApi.Chat chat : chats.values()) {
      if (chat.unreadCount > 0 && !isArchivedChannel(chat)) {
        unread.add(chat);
      }
    }
    listener.onChatsChanged(Collections.unmodifiableList(unread), complete);
  }

  @Override
  public void onChatAdded(TdlibChatList chatList, TdApi.Chat chat, int atIndex,
                          Tdlib.ChatChange changeInfo) {
    addChat(TD.makeChatListKey(chatList.chatList()), chat);
    publish(generation);
  }

  @Override
  public void onChatChanged(TdlibChatList chatList, TdApi.Chat chat, int index,
                            Tdlib.ChatChange changeInfo) {
    addChat(TD.makeChatListKey(chatList.chatList()), chat);
    publish(generation);
  }

  @Override
  public void onChatRemoved(TdlibChatList chatList, TdApi.Chat chat, int fromIndex,
                            Tdlib.ChatChange changeInfo) {
    removeChat(TD.makeChatListKey(chatList.chatList()), chat.id);
    publish(generation);
  }

  @Override
  public void onChatMoved(TdlibChatList chatList, TdApi.Chat chat, int fromIndex,
                          int toIndex, Tdlib.ChatChange changeInfo) {
    addChat(TD.makeChatListKey(chatList.chatList()), chat);
    publish(generation);
  }

  @Override
  public void onChatListItemChanged(TdlibChatList chatList, TdApi.Chat chat, int changeType) {
    refreshChat(chat.id);
  }

  @Override
  public void onChatTopMessageChanged(long chatId, TdApi.Message topMessage) {
    refreshChat(chatId);
  }

  @Override
  public void onChatReadInbox(long chatId, long lastReadInboxMessageId, int unreadCount,
                              boolean availabilityChanged) {
    refreshChat(chatId);
  }

  @Override
  public void onChatFoldersChanged(TdApi.ChatFolderInfo[] chatFolders, int mainChatListPosition) {
    final Listener currentListener = listener;
    if (!closed && currentListener != null) {
      tdlib.runOnTdlibThread(() -> {
        if (!closed && listener == currentListener) {
          startOnTdlibThread(currentListener);
        }
      });
    }
  }
}
