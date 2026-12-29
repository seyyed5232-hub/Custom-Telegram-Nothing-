package org.thunderdog.challegram.component.timeline;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.Tdlib;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import tgx.td.ChatPosition;

/**
 * Resolves the enabled TDLib chat lists that contribute chats to Dot Timeline.
 *
 * A chat can belong to more than one folder, so callers must still deduplicate
 * chats by chat id before fetching message history. This class deliberately
 * does not load chats, fetch messages, or mark anything as read.
 */
public final class DotTimelineChatListSource {
  private DotTimelineChatListSource() { }

  public static List<TdApi.ChatList> getEnabledChatLists(Tdlib tdlib) {
    if (tdlib == null) {
      throw new IllegalArgumentException("tdlib is required");
    }

    ArrayList<TdApi.ChatList> result = new ArrayList<>();
    Set<String> seen = new HashSet<>();

    addIfEnabled(tdlib, result, seen, ChatPosition.CHAT_LIST_MAIN);
    addIfEnabled(tdlib, result, seen, ChatPosition.CHAT_LIST_ARCHIVE);

    TdApi.ChatFolderInfo[] folders = tdlib.chatFolders();
    if (folders != null) {
      for (TdApi.ChatFolderInfo folder : folders) {
        if (folder != null) {
          addIfEnabled(tdlib, result, seen, new TdApi.ChatListFolder(folder.id));
        }
      }
    }

    return Collections.unmodifiableList(result);
  }

  private static void addIfEnabled(Tdlib tdlib, List<TdApi.ChatList> result,
                                   Set<String> seen, TdApi.ChatList chatList) {
    if (!tdlib.settings().isChatListEnabled(chatList)) {
      return;
    }

    String key;
    switch (chatList.getConstructor()) {
      case TdApi.ChatListMain.CONSTRUCTOR:
        key = "main";
        break;
      case TdApi.ChatListArchive.CONSTRUCTOR:
        key = "archive";
        break;
      case TdApi.ChatListFolder.CONSTRUCTOR:
        key = "folder:" + ((TdApi.ChatListFolder) chatList).chatFolderId;
        break;
      default:
        throw new IllegalArgumentException("Unsupported chat list: " + chatList);
    }

    if (seen.add(key)) {
      result.add(chatList);
    }
  }
}
