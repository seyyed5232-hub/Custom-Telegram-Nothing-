/*
 * Telegram Dot video resume persistence.
 * Stores resume positions per stable message/file identity.
 */
package org.thunderdog.challegram.player;

import android.content.Context;
import android.content.SharedPreferences;

import org.thunderdog.challegram.mediaview.data.MediaItem;
import org.thunderdog.challegram.loader.ImageGalleryFile;

public final class DotVideoResumeStore {
  private static final String PREFS = "telegram_dot_video_resume";

  private DotVideoResumeStore () { }

  private static SharedPreferences prefs (Context context) {
    return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  private static String key (MediaItem item) {
    if (item == null || !item.isVideo() || item.isGifType() || item.isSecret() || item.isViewOnce() || item.getSelfDestructType() != null) {
      return null;
    }
    long chatId = item.getSourceChatId();
    long messageId = item.getSourceMessageId();
    int fileId = item.getFileId();
    if (chatId != 0 && messageId != 0) {
      return "message:" + chatId + ":" + messageId + ":" + fileId;
    }
    ImageGalleryFile galleryFile = item.getSourceGalleryFile();
    if (galleryFile != null) {
      String path = galleryFile.getFilePath();
      if (path != null && !path.isEmpty()) {
        return "gallery:" + path;
      }
    }
    return fileId != 0 ? "file:" + fileId : null;
  }

  public static long read (Context context, MediaItem item) {
    String key = key(item);
    return key == null ? 0L : prefs(context).getLong(key, 0L);
  }

  public static void write (Context context, MediaItem item, long position, long duration) {
    String key = key(item);
    if (key == null) return;
    SharedPreferences.Editor editor = prefs(context).edit();
    if (duration <= 0L || position < 1500L || position >= duration - 1500L) {
      editor.remove(key);
    } else {
      editor.putLong(key, position);
    }
    editor.apply();
  }

  public static void clear (Context context, MediaItem item) {
    String key = key(item);
    if (key != null) prefs(context).edit().remove(key).apply();
  }
}
