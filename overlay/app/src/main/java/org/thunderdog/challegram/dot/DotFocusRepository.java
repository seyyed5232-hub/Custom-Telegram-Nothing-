package org.thunderdog.challegram.dot;

import android.text.TextUtils;

import org.json.JSONException;
import org.json.JSONObject;
import org.thunderdog.challegram.unsorted.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import me.vkryl.leveldb.LevelDB;

/**
 * Account-scoped local storage for Dot Focus tasks.
 *
 * Only message references and user-authored task metadata are stored. Message
 * text, media, and other protected content are deliberately not snapshotted.
 */
public final class DotFocusRepository {
  public static final int SECTION_NOW = 0;
  public static final int SECTION_NEXT = 1;
  public static final int SECTION_LATER = 2;

  public static final int SOURCE_AVAILABLE = 0;
  public static final int SOURCE_MISSING = 1;

  private static final int SCHEMA_VERSION = 1;
  private static final String KEY_PREFIX = "dot_focus_task_v1_";

  private final int accountId;
  private final String accountPrefix;

  public DotFocusRepository (int accountId) {
    if (accountId < 0) {
      throw new IllegalArgumentException("Invalid Telegram account id");
    }
    this.accountId = accountId;
    this.accountPrefix = KEY_PREFIX + accountId + "_";
  }

  public static String accountPrefix (int accountId) {
    if (accountId < 0) {
      throw new IllegalArgumentException("Invalid Telegram account id");
    }
    return KEY_PREFIX + accountId + "_";
  }

  public List<Task> getTasks () {
    List<Task> tasks = new ArrayList<>();
    for (LevelDB.Entry entry : Settings.instance().pmc().find(accountPrefix)) {
      try {
        Task task = decode(entry.asString());
        if (task != null && task.accountId == accountId) {
          tasks.add(task);
        }
      } finally {
        entry.release();
      }
    }
    Collections.sort(tasks, Comparator
      .comparingInt((Task task) -> task.section)
      .thenComparingInt(task -> task.position)
      .thenComparingLong(task -> task.createdAt));
    return tasks;
  }

  @androidx.annotation.Nullable
  public Task findBySource (long chatId, long messageId) {
    for (Task task : getTasks()) {
      if (task.chatId == chatId && task.messageId == messageId) {
        return task;
      }
    }
    return null;
  }

  public Task add (long chatId, long messageId, String title, long dueAt, int section, int position) {
    if (chatId == 0 || messageId <= 0) {
      throw new IllegalArgumentException("A valid source message is required");
    }
    String normalizedTitle = normalizeTitle(title);
    if (normalizedTitle == null) {
      throw new IllegalArgumentException("Task title must not be empty");
    }
    if (section < SECTION_NOW || section > SECTION_LATER) {
      throw new IllegalArgumentException("Invalid Focus section");
    }

    Task existing = findBySource(chatId, messageId);
    if (existing != null) {
      return existing;
    }

    long now = System.currentTimeMillis();
    Task task = new Task(
      accountId, UUID.randomUUID().toString(), chatId, messageId,
      normalizedTitle, now, Math.max(0, dueAt), section,
      Math.max(0, position), 0, SOURCE_AVAILABLE
    );
    save(task);
    return task;
  }

  public boolean save (Task task) {
    if (task == null || task.accountId != accountId || TextUtils.isEmpty(task.taskId)) {
      return false;
    }
    String title = normalizeTitle(task.title);
    if (title == null || task.chatId == 0 || task.messageId <= 0 ||
        task.section < SECTION_NOW || task.section > SECTION_LATER) {
      return false;
    }

    Task normalized = new Task(
      accountId, task.taskId, task.chatId, task.messageId, title,
      task.createdAt, Math.max(0, task.dueAt), task.section,
      Math.max(0, task.position), Math.max(0, task.completedAt),
      task.sourceState == SOURCE_MISSING ? SOURCE_MISSING : SOURCE_AVAILABLE
    );

    LevelDB editor = Settings.instance().edit();
    editor.putString(key(normalized.taskId), encode(normalized));
    editor.apply();
    return true;
  }

  public boolean remove (String taskId) {
    if (TextUtils.isEmpty(taskId) || taskId.indexOf('/') >= 0 || taskId.indexOf('\\') >= 0) {
      return false;
    }
    LevelDB editor = Settings.instance().edit();
    editor.remove(key(taskId));
    editor.apply();
    return true;
  }

  public void markSourceMissing (long chatId, long messageId) {
    Task task = findBySource(chatId, messageId);
    if (task != null && task.sourceState != SOURCE_MISSING) {
      save(task.withSourceState(SOURCE_MISSING));
    }
  }

  public void setCompleted (String taskId, boolean completed) {
    if (TextUtils.isEmpty(taskId)) {
      return;
    }
    for (Task task : getTasks()) {
      if (task.taskId.equals(taskId)) {
        save(task.withCompletedAt(completed ? System.currentTimeMillis() : 0));
        return;
      }
    }
  }

  private String key (String taskId) {
    return accountPrefix + taskId;
  }

  @androidx.annotation.Nullable
  private static String normalizeTitle (String title) {
    if (title == null) {
      return null;
    }
    String value = title.trim();
    if (value.length() > 120) {
      value = value.substring(0, 120).trim();
    }
    return value.isEmpty() ? null : value;
  }

  private static String encode (Task task) {
    JSONObject json = new JSONObject();
    try {
      json.put("schemaVersion", SCHEMA_VERSION);
      json.put("accountId", task.accountId);
      json.put("taskId", task.taskId);
      json.put("chatId", task.chatId);
      json.put("messageId", task.messageId);
      json.put("title", task.title);
      json.put("createdAt", task.createdAt);
      json.put("dueAt", task.dueAt);
      json.put("section", task.section);
      json.put("position", task.position);
      json.put("completedAt", task.completedAt);
      json.put("sourceState", task.sourceState);
      return json.toString();
    } catch (JSONException e) {
      throw new IllegalStateException("Unable to serialize Dot Focus task", e);
    }
  }

  @androidx.annotation.Nullable
  private static Task decode (String value) {
    if (TextUtils.isEmpty(value)) {
      return null;
    }
    try {
      JSONObject json = new JSONObject(value);
      if (json.optInt("schemaVersion", -1) != SCHEMA_VERSION) {
        return null;
      }
      int accountId = json.optInt("accountId", -1);
      String taskId = json.optString("taskId", "");
      long chatId = json.optLong("chatId", 0);
      long messageId = json.optLong("messageId", 0);
      String title = normalizeTitle(json.optString("title", ""));
      int section = json.optInt("section", -1);
      if (accountId < 0 || TextUtils.isEmpty(taskId) || chatId == 0 ||
          messageId <= 0 || title == null ||
          section < SECTION_NOW || section > SECTION_LATER) {
        return null;
      }
      return new Task(
        accountId, taskId, chatId, messageId, title,
        Math.max(0, json.optLong("createdAt", 0)),
        Math.max(0, json.optLong("dueAt", 0)),
        section, Math.max(0, json.optInt("position", 0)),
        Math.max(0, json.optLong("completedAt", 0)),
        json.optInt("sourceState", SOURCE_AVAILABLE) == SOURCE_MISSING ? SOURCE_MISSING : SOURCE_AVAILABLE
      );
    } catch (JSONException ignored) {
      return null;
    }
  }

  public static final class Task {
    public final int accountId;
    public final String taskId;
    public final long chatId;
    public final long messageId;
    public final String title;
    public final long createdAt;
    public final long dueAt;
    public final int section;
    public final int position;
    public final long completedAt;
    public final int sourceState;

    private Task (int accountId, String taskId, long chatId, long messageId,
                  String title, long createdAt, long dueAt, int section,
                  int position, long completedAt, int sourceState) {
      this.accountId = accountId;
      this.taskId = taskId;
      this.chatId = chatId;
      this.messageId = messageId;
      this.title = title;
      this.createdAt = createdAt;
      this.dueAt = dueAt;
      this.section = section;
      this.position = position;
      this.completedAt = completedAt;
      this.sourceState = sourceState;
    }

    public boolean isCompleted () {
      return completedAt > 0;
    }

    public Task withTitle (String title) {
      String normalized = normalizeTitle(title);
      if (normalized == null) {
        throw new IllegalArgumentException("Task title must not be empty");
      }
      return new Task(accountId, taskId, chatId, messageId, normalized,
        createdAt, dueAt, section, position, completedAt, sourceState);
    }

    public Task withDueAt (long dueAt) {
      return new Task(accountId, taskId, chatId, messageId, title,
        createdAt, Math.max(0, dueAt), section, position, completedAt, sourceState);
    }

    public Task withSection (int section, int position) {
      if (section < SECTION_NOW || section > SECTION_LATER) {
        throw new IllegalArgumentException("Invalid Focus section");
      }
      return new Task(accountId, taskId, chatId, messageId, title,
        createdAt, dueAt, section, Math.max(0, position), completedAt, sourceState);
    }

    private Task withCompletedAt (long completedAt) {
      return new Task(accountId, taskId, chatId, messageId, title,
        createdAt, dueAt, section, position, Math.max(0, completedAt), sourceState);
    }

    private Task withSourceState (int sourceState) {
      return new Task(accountId, taskId, chatId, messageId, title,
        createdAt, dueAt, section, position, completedAt, sourceState);
    }
  }
}
