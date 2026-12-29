package org.thunderdog.challegram.component.timeline;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Persists locally dismissed Timeline messages, isolated by Telegram account. */
public final class DotTimelineDismissStore {
  private static final String KEY_PREFIX = "dot_timeline_dismissed_v1_account_";

  private final SharedPreferences preferences;
  private final String storageKey;

  public DotTimelineDismissStore(SharedPreferences preferences, int accountId) {
    if (preferences == null) {
      throw new IllegalArgumentException("preferences is required");
    }
    if (accountId < 0) {
      throw new IllegalArgumentException("accountId must be non-negative");
    }
    this.preferences = preferences;
    this.storageKey = KEY_PREFIX + accountId;
  }

  public Set<DotTimelineSnapshot.Key> load() {
    Set<String> stored = preferences.getStringSet(storageKey, Collections.<String>emptySet());
    HashSet<DotTimelineSnapshot.Key> result = new HashSet<>();
    if (stored == null) {
      return result;
    }
    for (String value : stored) {
      if (value == null) {
        continue;
      }
      int separator = value.indexOf(':');
      if (separator <= 0 || separator == value.length() - 1) {
        continue;
      }
      try {
        long chatId = Long.parseLong(value.substring(0, separator));
        long messageId = Long.parseLong(value.substring(separator + 1));
        if (chatId != 0L && messageId > 0L) {
          result.add(new DotTimelineSnapshot.Key(chatId, messageId));
        }
      } catch (NumberFormatException ignored) {
        // Ignore corrupt local entries and retain the valid dismissals.
      }
    }
    return result;
  }

  public void save(Set<DotTimelineSnapshot.Key> dismissed) {
    ArrayList<String> values = new ArrayList<>();
    if (dismissed != null) {
      for (DotTimelineSnapshot.Key key : dismissed) {
        if (key != null && key.chatId != 0L && key.messageId > 0L) {
          values.add(key.chatId + ":" + key.messageId);
        }
      }
    }
    Collections.sort(values);
    preferences.edit().putStringSet(storageKey, new HashSet<>(values)).apply();
  }
}
