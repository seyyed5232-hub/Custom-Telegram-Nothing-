package org.thunderdog.challegram.dot;

import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;
import org.thunderdog.challegram.unsorted.Settings;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import me.vkryl.leveldb.LevelDB;

/** Versioned, account-scoped navigation snapshot for Dot's independent destinations. */
public final class DotNavigationRepository {
  public static final int DESTINATION_CHATS = 0;
  public static final int DESTINATION_FOCUS = 1;

  public static final long CHAT_LIST_MAIN = Long.MIN_VALUE;
  public static final long CHAT_LIST_ARCHIVE = Long.MIN_VALUE + 1;

  private static final int SCHEMA_VERSION = 1;
  private static final String PREFIX = "dot_nav_v1_";
  private static final String SNAPSHOT_KEY = "snapshot";

  private final int accountId;
  private final String key;

  public DotNavigationRepository (int accountId) {
    if (accountId < 0) {
      throw new IllegalArgumentException("Invalid Telegram account id");
    }
    this.accountId = accountId;
    this.key = PREFIX + accountId + "_" + SNAPSHOT_KEY;
  }

  public static String accountPrefix (int accountId) {
    if (accountId < 0) {
      throw new IllegalArgumentException("Invalid Telegram account id");
    }
    return PREFIX + accountId + "_";
  }

  public State load () {
    String value = Settings.instance().getString(key, null);
    State state = decode(value, accountId);
    return state != null ? state : State.defaults(accountId);
  }

  public void save (State state) {
    if (state == null || state.accountId != accountId) {
      throw new IllegalArgumentException("Navigation state belongs to another account");
    }
    LevelDB editor = Settings.instance().edit();
    editor.putString(key, encode(state));
    editor.apply();
  }

  public void clear () {
    LevelDB editor = Settings.instance().edit();
    editor.remove(key);
    editor.apply();
  }

  @Nullable
  private static State decode (@Nullable String value, int expectedAccountId) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    try {
      JSONObject json = new JSONObject(value);
      if (json.optInt("schemaVersion", -1) != SCHEMA_VERSION ||
          json.optInt("accountId", -1) != expectedAccountId) {
        return null;
      }

      int destination = json.optInt("activeDestination", DESTINATION_CHATS);
      if (destination != DESTINATION_CHATS && destination != DESTINATION_FOCUS) {
        destination = DESTINATION_CHATS;
      }

      long selectedChatListId = json.optLong("selectedChatListId", CHAT_LIST_MAIN);
      Map<Long, Integer> filters = new HashMap<>();
      JSONObject filterJson = json.optJSONObject("filtersByChatListId");
      if (filterJson != null) {
        Iterator<String> keys = filterJson.keys();
        while (keys.hasNext()) {
          String rawKey = keys.next();
          try {
            long chatListId = Long.parseLong(rawKey);
            int filter = filterJson.optInt(rawKey, 0);
            if (filter >= 0 && filter <= 6) {
              filters.put(chatListId, filter);
            }
          } catch (NumberFormatException ignored) {
            // Ignore one invalid folder key without discarding the snapshot.
          }
        }
      }

      Map<Long, ScrollAnchor> scroll = new HashMap<>();
      JSONObject scrollJson = json.optJSONObject("scrollByChatListId");
      if (scrollJson != null) {
        Iterator<String> keys = scrollJson.keys();
        while (keys.hasNext()) {
          String rawKey = keys.next();
          try {
            long chatListId = Long.parseLong(rawKey);
            JSONObject anchor = scrollJson.optJSONObject(rawKey);
            if (anchor != null) {
              long chatId = anchor.optLong("topChatId", 0);
              int offset = anchor.optInt("offsetPx", 0);
              if (chatId != 0) {
                scroll.put(chatListId, new ScrollAnchor(chatId, offset));
              }
            }
          } catch (NumberFormatException ignored) {
            // Ignore malformed per-folder scroll state.
          }
        }
      }

      int focusSection = json.optInt("focusSectionId", DotFocusRepository.SECTION_LATER);
      if (focusSection < DotFocusRepository.SECTION_NOW || focusSection > DotFocusRepository.SECTION_LATER) {
        focusSection = DotFocusRepository.SECTION_LATER;
      }

      return new State(
        expectedAccountId, destination, selectedChatListId, filters, scroll,
        focusSection, json.optString("selectedTaskId", ""),
        json.optString("scrollAnchorTaskId", "")
      );
    } catch (JSONException ignored) {
      return null;
    }
  }

  private static String encode (State state) {
    JSONObject json = new JSONObject();
    try {
      json.put("schemaVersion", SCHEMA_VERSION);
      json.put("accountId", state.accountId);
      json.put("activeDestination", state.activeDestination);
      json.put("selectedChatListId", state.selectedChatListId);

      JSONObject filters = new JSONObject();
      for (Map.Entry<Long, Integer> entry : state.filtersByChatListId.entrySet()) {
        filters.put(Long.toString(entry.getKey()), entry.getValue());
      }
      json.put("filtersByChatListId", filters);

      JSONObject scroll = new JSONObject();
      for (Map.Entry<Long, ScrollAnchor> entry : state.scrollByChatListId.entrySet()) {
        JSONObject anchor = new JSONObject();
        anchor.put("topChatId", entry.getValue().topChatId);
        anchor.put("offsetPx", entry.getValue().offsetPx);
        scroll.put(Long.toString(entry.getKey()), anchor);
      }
      json.put("scrollByChatListId", scroll);

      json.put("focusSectionId", state.focusSectionId);
      json.put("selectedTaskId", state.selectedTaskId);
      json.put("scrollAnchorTaskId", state.scrollAnchorTaskId);
      return json.toString();
    } catch (JSONException e) {
      throw new IllegalStateException("Unable to serialize Dot navigation state", e);
    }
  }

  public static final class ScrollAnchor {
    public final long topChatId;
    public final int offsetPx;

    public ScrollAnchor (long topChatId, int offsetPx) {
      if (topChatId == 0) {
        throw new IllegalArgumentException("A chat anchor must use a non-zero chat id");
      }
      this.topChatId = topChatId;
      this.offsetPx = offsetPx;
    }
  }

  public static final class State {
    public final int accountId;
    public final int activeDestination;
    public final long selectedChatListId;
    public final Map<Long, Integer> filtersByChatListId;
    public final Map<Long, ScrollAnchor> scrollByChatListId;
    public final int focusSectionId;
    public final String selectedTaskId;
    public final String scrollAnchorTaskId;

    public State (int accountId, int activeDestination, long selectedChatListId,
                  Map<Long, Integer> filtersByChatListId,
                  Map<Long, ScrollAnchor> scrollByChatListId,
                  int focusSectionId, String selectedTaskId, String scrollAnchorTaskId) {
      if (accountId < 0) {
        throw new IllegalArgumentException("Invalid Telegram account id");
      }
      if (activeDestination != DESTINATION_CHATS && activeDestination != DESTINATION_FOCUS) {
        throw new IllegalArgumentException("Invalid main destination");
      }
      this.accountId = accountId;
      this.activeDestination = activeDestination;
      this.selectedChatListId = selectedChatListId;
      this.filtersByChatListId = new HashMap<>(filtersByChatListId);
      this.scrollByChatListId = new HashMap<>(scrollByChatListId);
      this.focusSectionId = focusSectionId >= DotFocusRepository.SECTION_NOW &&
        focusSectionId <= DotFocusRepository.SECTION_LATER
        ? focusSectionId : DotFocusRepository.SECTION_LATER;
      this.selectedTaskId = selectedTaskId != null ? selectedTaskId : "";
      this.scrollAnchorTaskId = scrollAnchorTaskId != null ? scrollAnchorTaskId : "";
    }

    public static State defaults (int accountId) {
      return new State(accountId, DESTINATION_CHATS, CHAT_LIST_MAIN,
        new HashMap<>(), new HashMap<>(),
        DotFocusRepository.SECTION_LATER, "", "");
    }
  }
}
