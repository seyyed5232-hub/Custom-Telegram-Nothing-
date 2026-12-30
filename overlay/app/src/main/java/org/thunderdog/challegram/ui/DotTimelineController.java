package org.thunderdog.challegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.mediaview.data.MediaStack;
import org.thunderdog.challegram.mediaview.MediaViewController;
import org.thunderdog.challegram.mediaview.data.MediaItem;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.widget.BaseView;
import org.thunderdog.challegram.widget.ImageReceiverView;
import org.thunderdog.challegram.loader.ImageFile;

import org.thunderdog.challegram.component.timeline.DotTimelineDismissStore;
import org.thunderdog.challegram.component.timeline.DotTimelineRepository;
import org.thunderdog.challegram.component.timeline.DotTimelineSnapshot;
import org.thunderdog.challegram.component.timeline.DotTimelineSwipeReadExecutor;

import tgx.td.MessageId;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Independent read-only Timeline screen. It intentionally has no chat viewport
 * or automatic read tracking; only an explicit left swipe can invoke Swipe-Read.
 */
public final class DotTimelineController extends ViewController<Void> {
  private static final int COLOR_BACKGROUND = Color.BLACK;
  private static final int COLOR_CARD = 0xff191919;
  private static final int COLOR_PRIMARY = 0xfff2f2f2;
  private static final int COLOR_SECONDARY = 0xff929292;
  private static final int COLOR_ACCENT = 0xffd9ff43;

  private DotTimelineRepository repository;
  private RecyclerView recyclerView;
  private TimelineAdapter adapter;
  private TextView emptyView;
  private boolean repositoryStarted;
  private long repositoryGeneration;

  public DotTimelineController(Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId() {
    // Timeline is hosted inside MainController rather than pushed onto its stack.
    return R.id.controller_main;
  }

  @Override
  protected View onCreateView(Context context) {
    LinearLayout root = new LinearLayout(context);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(COLOR_BACKGROUND);

    FrameLayout content = new FrameLayout(context);
    root.addView(content, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

    recyclerView = new RecyclerView(context);
    recyclerView.setLayoutManager(new LinearLayoutManager(context));
    recyclerView.setClipToPadding(false);
    recyclerView.setPadding(dp(16), dp(12), dp(16), dp(20));
    RecyclerView.ItemAnimator itemAnimator = new androidx.recyclerview.widget.DefaultItemAnimator();
    itemAnimator.setAddDuration(180L);
    itemAnimator.setRemoveDuration(150L);
    itemAnimator.setMoveDuration(160L);
    itemAnimator.setChangeDuration(120L);
    recyclerView.setItemAnimator(itemAnimator);
    adapter = new TimelineAdapter();
    recyclerView.setAdapter(adapter);
    content.addView(recyclerView, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

    emptyView = new TextView(context);
    emptyView.setTextColor(COLOR_SECONDARY);
    emptyView.setTextSize(15f);
    emptyView.setGravity(Gravity.CENTER);
    emptyView.setText("پیام ناخوانده‌ای در Timeline نیست");
    content.addView(emptyView, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    emptyView.setVisibility(View.VISIBLE);

    recyclerView.addOnItemTouchListener(new SwipeListener());

    return root;
  }

  /** Starts unread-history collection only while Timeline is the active home tab. */
  public void setTimelineActive(boolean active) {
    if (isDestroyed() || adapter == null || emptyView == null) {
      return;
    }
    if (!active) {
      if (repository != null) {
        repository.close();
        repository = null;
      }
      repositoryStarted = false;
      repositoryGeneration++;
      adapter.setEntries(Collections.emptyList());
      emptyView.setText("پیام ناخوانده‌ای در Timeline نیست");
      emptyView.setVisibility(View.VISIBLE);
      return;
    }
    if (repositoryStarted) {
      return;
    }
    repositoryStarted = true;
    final long generation = ++repositoryGeneration;
    repository = new DotTimelineRepository(tdlib,
        new DotTimelineDismissStore(
            context().getSharedPreferences("telegram_dot_timeline", Context.MODE_PRIVATE),
            tdlib.id()));
    emptyView.setText("در حال دریافت پیام‌های ناخوانده…");
    emptyView.setVisibility(View.VISIBLE);
    repository.start((snapshot, complete, incompleteChatIds) -> context().runOnUiThread(() -> {
      if (isDestroyed() || adapter == null || !repositoryStarted
          || repositoryGeneration != generation) {
        return;
      }
      adapter.setEntries(snapshot.entries());
      emptyView.setVisibility(snapshot.isEmpty() ? View.VISIBLE : View.GONE);
      if (!complete && snapshot.isEmpty()) {
        emptyView.setText("در حال دریافت پیام‌های ناخوانده…");
      } else {
        emptyView.setText("پیام ناخوانده‌ای در Timeline نیست");
      }
    }));
  }

  @Override
  public void destroy() {
    repositoryGeneration++;
    repositoryStarted = false;
    if (repository != null) {
      repository.close();
      repository = null;
    }
    if (recyclerView != null) {
      if (recyclerView.getItemAnimator() != null) {
        recyclerView.getItemAnimator().endAnimations();
        recyclerView.setItemAnimator(null);
      }
      recyclerView.setAdapter(null);
      recyclerView.getRecycledViewPool().clear();
    }
    if (adapter != null) {
      adapter.dispose();
    }
    recyclerView = null;
    adapter = null;
    emptyView = null;
    super.destroy();
  }

  private int dp(float value) {
    return Math.round(value * context().getResources().getDisplayMetrics().density);
  }

  private final class TimelineAdapter extends RecyclerView.Adapter<TimelineHolder> {
    private final ArrayList<DotTimelineSnapshot.Entry> entries = new ArrayList<>();
    // Keep every created holder, including pooled holders, until permanent disposal.
    private final Set<TimelineHolder> createdHolders = new HashSet<>();
    private boolean disposed;

    void dispose() {
      if (disposed) {
        return;
      }
      disposed = true;
      for (TimelineHolder holder : createdHolders) {
        holder.mediaThumb.getReceiver().requestFile(null);
        holder.boundThumbnail = null;
        holder.thumbnailAttached = false;
        holder.mediaThumb.detach();
        holder.mediaThumb.performDestroy();
      }
      createdHolders.clear();
      entries.clear();
    }

    void setEntries(List<DotTimelineSnapshot.Entry> next) {
      ArrayList<DotTimelineSnapshot.Entry> updated = new ArrayList<>();
      if (next != null) {
        updated.addAll(next);
      }
      DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
        @Override
        public int getOldListSize() {
          return entries.size();
        }

        @Override
        public int getNewListSize() {
          return updated.size();
        }

        @Override
        public boolean areItemsTheSame(int oldPosition, int newPosition) {
          DotTimelineSnapshot.Entry oldEntry = entries.get(oldPosition);
          DotTimelineSnapshot.Entry newEntry = updated.get(newPosition);
          return oldEntry.chatId == newEntry.chatId
              && oldEntry.messageId == newEntry.messageId;
        }

        @Override
        public boolean areContentsTheSame(int oldPosition, int newPosition) {
          DotTimelineSnapshot.Entry oldEntry = entries.get(oldPosition);
          DotTimelineSnapshot.Entry newEntry = updated.get(newPosition);
          return oldEntry.date == newEntry.date && oldEntry.message == newEntry.message;
        }
      }, true);
      entries.clear();
      entries.addAll(updated);
      diff.dispatchUpdatesTo(this);
    }

    @Override
    public int getItemCount() {
      return entries.size();
    }

    DotTimelineSnapshot.Entry getEntry(int position) {
      return position >= 0 && position < entries.size() ? entries.get(position) : null;
    }

    @NonNull
    @Override
    public TimelineHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
      Context context = parent.getContext();
      FrameLayout card = new FrameLayout(context);
      GradientDrawable cardBackground = new GradientDrawable();
      cardBackground.setColor(COLOR_CARD);
      cardBackground.setCornerRadius(dp(18));
      cardBackground.setStroke(dp(1), 0xff292929);
      card.setBackground(cardBackground);
      RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      params.bottomMargin = dp(10);
      card.setLayoutParams(params);

      LinearLayout textColumn = new LinearLayout(context);
      textColumn.setOrientation(LinearLayout.VERTICAL);
      textColumn.setPadding(dp(16), dp(13), dp(16), dp(13));
      card.addView(textColumn, new FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

      ImageReceiverView mediaThumb = new ImageReceiverView(context);
      mediaThumb.getReceiver().setRadius(dp(12));
      mediaThumb.getReceiver().setNeedProgress();
      GradientDrawable thumbPlaceholder = new GradientDrawable();
      thumbPlaceholder.setColor(0xff242424);
      thumbPlaceholder.setCornerRadius(dp(12));
      mediaThumb.setBackground(thumbPlaceholder);
      mediaThumb.setContentDescription("پیش‌نمایش رسانه؛ برای بازکردن پیام لمس کنید");
      mediaThumb.setVisibility(View.GONE);
      LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, dp(156));
      thumbParams.bottomMargin = dp(11);
      textColumn.addView(mediaThumb, 0, thumbParams);

      TextView title = new TextView(context);
      title.setTextColor(COLOR_ACCENT);
      title.setTextSize(13f);
      title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
      textColumn.addView(title, new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

      TextView sender = new TextView(context);
      sender.setTextColor(COLOR_SECONDARY);
      sender.setTextSize(12f);
      sender.setMaxLines(1);
      LinearLayout.LayoutParams senderParams = new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      senderParams.topMargin = dp(5);
      textColumn.addView(sender, senderParams);

      TextView mediaType = new TextView(context);
      mediaType.setTextColor(COLOR_ACCENT);
      mediaType.setTextSize(10f);
      mediaType.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
      mediaType.setPadding(dp(8), dp(4), dp(8), dp(4));
      GradientDrawable chipBackground = new GradientDrawable();
      chipBackground.setColor(0xff242a17);
      chipBackground.setCornerRadius(dp(8));
      mediaType.setBackground(chipBackground);
      LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      chipParams.topMargin = dp(8);
      textColumn.addView(mediaType, chipParams);

      TextView preview = new TextView(context);
      preview.setTextColor(COLOR_PRIMARY);
      preview.setTextSize(15f);
      preview.setMaxLines(3);
      LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      previewParams.topMargin = dp(7);
      textColumn.addView(preview, previewParams);

      TextView time = new TextView(context);
      time.setTextColor(COLOR_SECONDARY);
      time.setTextSize(11f);
      LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      timeParams.topMargin = dp(8);
      textColumn.addView(time, timeParams);

      TimelineRow touchLayer = new TimelineRow(context, tdlib);
      card.addView(touchLayer, new FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
      TimelineHolder holder = new TimelineHolder(card, title, sender, mediaType, preview, time, mediaThumb, touchLayer);
      createdHolders.add(holder);
      return holder;
    }

    @Override
    public void onViewAttachedToWindow(@NonNull TimelineHolder holder) {
      super.onViewAttachedToWindow(holder);
      holder.thumbnailAttached = true;
      holder.mediaThumb.attach();
      holder.requestBoundThumbnail();
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull TimelineHolder holder) {
      // Cancel the receiver request as soon as the row leaves the viewport.
      holder.thumbnailAttached = false;
      holder.mediaThumb.getReceiver().requestFile(null);
      holder.mediaThumb.detach();
      super.onViewDetachedFromWindow(holder);
    }

    @Override
    public void onViewRecycled(@NonNull TimelineHolder holder) {
      // Recycled holders remain reusable; permanent receiver destruction happens in dispose().
      holder.thumbnailAttached = false;
      holder.mediaThumb.getReceiver().requestFile(null);
      holder.boundThumbnail = null;
      holder.mediaThumb.setVisibility(View.GONE);
      super.onViewRecycled(holder);
    }

    @Override
    public void onBindViewHolder(@NonNull TimelineHolder holder, int position) {
      DotTimelineSnapshot.Entry entry = entries.get(position);
      TdApi.Message message = (TdApi.Message) entry.message;
      TdApi.Chat chat = tdlib.chat(entry.chatId);
      holder.title.setText(chat != null ? chat.title : "گفتگو");
      holder.sender.setText(tdlib.senderName(message.senderId));
      holder.mediaType.setText(messageTypeLabel(message));
      holder.bindMediaThumb(message);
      holder.preview.setText(previewText(message));
      holder.time.setText(DateFormat.getTimeInstance(DateFormat.SHORT)
          .format(new Date(entry.date * 1000L)));
      holder.touchLayer.setPreviewChatId(null, entry.chatId, null,
          new MessageId(entry.chatId, entry.messageId), null);
      holder.touchLayer.setOnClickListener(v -> {
        if (openMedia(message)) {
          return;
        }
        tdlib.ui().openMessage(DotTimelineController.this, message, null);
      });
      holder.touchLayer.setContentDescription("بازکردن پیام؛ نگه‌داشتن برای پیش‌نمایش");
      holder.itemView.setTranslationX(0f);
      holder.itemView.setAlpha(1f);
    }

    /**
   * Opens supported media in Telegram X's native fullscreen viewer without
   * navigating through a chat viewport. The source message is attached to the
   * MediaItem so view-once content keeps TGX's native consume-on-close rules.
   */
  private boolean openMedia(TdApi.Message message) {
    switch (message.content.getConstructor()) {
      case TdApi.MessagePhoto.CONSTRUCTOR:
      case TdApi.MessageVideo.CONSTRUCTOR:
      case TdApi.MessageAnimation.CONSTRUCTOR:
      case TdApi.MessageDocument.CONSTRUCTOR:
      case TdApi.MessageVideoNote.CONSTRUCTOR: {
        MediaItem item = MediaItem.valueOf(context(), tdlib, message);
        if (item == null || item.isSecret()) {
          return false;
        }
        MediaStack stack = new MediaStack(context(), tdlib);
        stack.set(item);
        MediaViewController.openWithStack(DotTimelineController.this, stack, null, null, true);
        return true;
      }
      default:
        return false;
    }
  }

  private String messageTypeLabel(TdApi.Message message) {
    TdApi.MessageContent content = message.content;
    if (content instanceof TdApi.MessageText) return "TEXT";
    if (content instanceof TdApi.MessagePhoto) return "PHOTO";
    if (content instanceof TdApi.MessageVideo) return "VIDEO";
    if (content instanceof TdApi.MessageAnimation) return "ANIMATION";
    if (content instanceof TdApi.MessageDocument) return "FILE";
    if (content instanceof TdApi.MessageAudio) return "AUDIO";
    if (content instanceof TdApi.MessageVoiceNote) return "VOICE";
    if (content instanceof TdApi.MessageVideoNote) return "VIDEO NOTE";
    if (content instanceof TdApi.MessageSticker) return "STICKER";
    if (content instanceof TdApi.MessageLocation) return "LOCATION";
    if (content instanceof TdApi.MessageContact) return "CONTACT";
    if (content instanceof TdApi.MessagePoll) return "POLL";
    if (content instanceof TdApi.MessageVenue) return "VENUE";
    if (content instanceof TdApi.MessageGame) return "GAME";
    if (content instanceof TdApi.MessageCall) return "CALL";
    if (content instanceof TdApi.MessageDice) return "DICE";
    if (content instanceof TdApi.MessageInvoice) return "INVOICE";
    return "MESSAGE";
  }

  private String previewText(TdApi.Message message) {
    TdApi.MessageContent content = message.content;
    if (content instanceof TdApi.MessageText) {
      return ((TdApi.MessageText) content).text.text;
    } else if (content instanceof TdApi.MessagePhoto) {
      return withCaption("عکس", ((TdApi.MessagePhoto) content).caption.text);
    } else if (content instanceof TdApi.MessageVideo) {
      return withCaption("ویدئو", ((TdApi.MessageVideo) content).caption.text);
    } else if (content instanceof TdApi.MessageDocument) {
      TdApi.MessageDocument document = (TdApi.MessageDocument) content;
      String caption = document.caption.text;
      String fileName = document.document != null ? document.document.fileName : "";
      return !caption.isEmpty() ? "فایل · " + caption
          : !fileName.isEmpty() ? "فایل · " + fileName : "فایل";
    } else if (content instanceof TdApi.MessageAnimation) {
      return withCaption("GIF", ((TdApi.MessageAnimation) content).caption.text);
    } else if (content instanceof TdApi.MessageAudio) {
      TdApi.MessageAudio audio = (TdApi.MessageAudio) content;
      String caption = audio.caption.text;
      String title = audio.audio != null ? audio.audio.title : "";
      String performer = audio.audio != null ? audio.audio.performer : "";
      String track = !title.isEmpty() ? title : performer;
      return !caption.isEmpty() ? "صوت · " + caption
          : !track.isEmpty() ? "صوت · " + track : "پیام صوتی";
    } else if (content instanceof TdApi.MessageVoiceNote) {
      return withCaption("پیام صوتی", ((TdApi.MessageVoiceNote) content).caption.text);
    } else if (content instanceof TdApi.MessageVideoNote) {
      return "ویدئوی گرد";
    } else if (content instanceof TdApi.MessageSticker) {
      TdApi.Sticker sticker = ((TdApi.MessageSticker) content).sticker;
      return sticker != null && sticker.emoji != null && !sticker.emoji.isEmpty()
          ? "استیکر " + sticker.emoji : "استیکر";
    } else if (content instanceof TdApi.MessageLocation) {
      return "موقعیت مکانی";
    } else if (content instanceof TdApi.MessageVenue) {
      TdApi.Venue venue = ((TdApi.MessageVenue) content).venue;
      return venue == null ? "مکان" : joinNonEmpty(venue.title, venue.address);
    } else if (content instanceof TdApi.MessageContact) {
      TdApi.Contact contact = ((TdApi.MessageContact) content).contact;
      return contact == null ? "مخاطب" : joinNonEmpty(contact.firstName, contact.lastName);
    } else if (content instanceof TdApi.MessagePoll) {
      TdApi.Poll poll = ((TdApi.MessagePoll) content).poll;
      return poll == null ? "نظرسنجی" : poll.question.text;
    } else if (content instanceof TdApi.MessageGame) {
      TdApi.Game game = ((TdApi.MessageGame) content).game;
      return game == null ? "بازی" : game.title;
    } else if (content instanceof TdApi.MessageCall) {
      TdApi.MessageCall call = (TdApi.MessageCall) content;
      String callType = call.isVideo ? "تماس تصویری" : "تماس صوتی";
      return call.duration > 0 ? callType + " · " + call.duration + " ثانیه" : callType;
    } else if (content instanceof TdApi.MessageDice) {
      TdApi.MessageDice dice = (TdApi.MessageDice) content;
      return dice.emoji + " · " + dice.value;
    } else if (content instanceof TdApi.MessageInvoice) {
      TdApi.ProductInfo product = ((TdApi.MessageInvoice) content).productInfo;
      return product == null || product.title == null || product.title.isEmpty()
          ? "فاکتور" : product.title;
    }
    return "پیام جدید";
  }

  private String withCaption(String title, String caption) {
    return caption == null || caption.isEmpty() ? title : title + " · " + caption;
  }

  private String joinNonEmpty(String first, String second) {
    if (first == null || first.isEmpty()) return second == null ? "" : second;
    if (second == null || second.isEmpty()) return first;
    return first + " · " + second;
  }

  }

  private final class TimelineHolder extends RecyclerView.ViewHolder {
    final TextView title;
    final TextView sender;
    final TextView mediaType;
    final TextView preview;
    final TextView time;
    final ImageReceiverView mediaThumb;
    final TimelineRow touchLayer;
    @Nullable ImageFile boundThumbnail;
    boolean thumbnailAttached;

    TimelineHolder(View itemView, TextView title, TextView sender, TextView mediaType, TextView preview, TextView time,
                    ImageReceiverView mediaThumb, TimelineRow touchLayer) {
      super(itemView);
      this.title = title;
      this.sender = sender;
      this.mediaType = mediaType;
      this.preview = preview;
      this.time = time;
      this.mediaThumb = mediaThumb;
      this.touchLayer = touchLayer;
    }

    void bindMediaThumb(TdApi.Message message) {
      // Use only TDLib's dedicated thumbnail file; never request the full media payload here.
      ImageFile thumb = timelineThumbnail(message);
      if (thumb == null) {
        mediaThumb.getReceiver().requestFile(null);
        boundThumbnail = null;
        mediaThumb.setVisibility(View.GONE);
        return;
      }
      boundThumbnail = thumb;
      mediaThumb.setVisibility(View.VISIBLE);
      requestBoundThumbnail();
    }

    void requestBoundThumbnail() {
      if (thumbnailAttached && boundThumbnail != null) {
        org.thunderdog.challegram.loader.ImageReceiver receiver = mediaThumb.getReceiver();
        if (receiver.getCurrentFile() != boundThumbnail) {
          receiver.setProgress(0f);
          receiver.requestFile(boundThumbnail);
        }
      }
    }

    @Nullable
    private ImageFile timelineThumbnail(TdApi.Message message) {
      if (message.selfDestructType != null
          && message.selfDestructType.getConstructor() == TdApi.MessageSelfDestructTypeImmediately.CONSTRUCTOR) {
        return null;
      }
      TdApi.File file = null;
      TdApi.MessageContent content = message.content;
      if (content instanceof TdApi.MessagePhoto) {
        TdApi.Photo photo = ((TdApi.MessagePhoto) content).photo;
        TdApi.PhotoSize smallest = null;
        if (photo != null && photo.sizes != null) {
          for (TdApi.PhotoSize size : photo.sizes) {
            if (size != null && size.photo != null
                && (smallest == null || (long) size.width * size.height < (long) smallest.width * smallest.height)) {
              smallest = size;
            }
          }
        }
        file = smallest != null ? smallest.photo : null;
      } else if (content instanceof TdApi.MessageVideo) {
        TdApi.Thumbnail thumb = ((TdApi.MessageVideo) content).video.thumbnail;
        file = thumb != null ? thumb.file : null;
      } else if (content instanceof TdApi.MessageAnimation) {
        TdApi.Thumbnail thumb = ((TdApi.MessageAnimation) content).animation.thumbnail;
        file = thumb != null ? thumb.file : null;
      } else if (content instanceof TdApi.MessageDocument) {
        TdApi.Thumbnail thumb = ((TdApi.MessageDocument) content).document.thumbnail;
        file = thumb != null ? thumb.file : null;
      } else if (content instanceof TdApi.MessageVideoNote) {
        TdApi.Thumbnail thumb = ((TdApi.MessageVideoNote) content).videoNote.thumbnail;
        file = thumb != null ? thumb.file : null;
      }
      if (file == null) {
        return null;
      }
      ImageFile image = new ImageFile(tdlib, file);
      image.setNeedCancellation(true);
      image.setNoBlur();
      image.setScaleType(ImageFile.CENTER_CROP);
      image.setSize(dp(156));
      return image;
    }
  }

  /** BaseView retains Telegram X's native ForceTouch chat preview. */
  private static final class TimelineRow extends BaseView {
    TimelineRow(Context context, Tdlib tdlib) {
      super(context, tdlib);
      setBackgroundColor(Color.TRANSPARENT);
    }

    @Override
    public long getLongPressDuration() {
      return 350L;
    }
  }

  /** Horizontal swipes are intercepted only after the horizontal slop is crossed. */
  private final class SwipeListener implements RecyclerView.OnItemTouchListener {
    private final int slop = ViewConfiguration.get(context()).getScaledTouchSlop();
    private float downX;
    private float downY;
    private View target;
    private boolean horizontal;

    @Override
    public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent event) {
      switch (event.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          downX = event.getX();
          downY = event.getY();
          int edge = dp(24);
          boolean drawerEdge = Lang.rtl()
              ? downX >= rv.getWidth() - edge
              : downX <= edge;
          target = drawerEdge ? null : rv.findChildViewUnder(downX, downY);
          horizontal = false;
          return false;
        case MotionEvent.ACTION_MOVE:
          if (target != null && !horizontal) {
            float dx = event.getX() - downX;
            float dy = event.getY() - downY;
            if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.25f) {
              horizontal = true;
              if (rv.getParent() != null) {
                rv.getParent().requestDisallowInterceptTouchEvent(true);
              }
              return true;
            }
          }
          return horizontal;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
          if (!horizontal) {
            target = null;
          }
          return horizontal;
        case MotionEvent.ACTION_POINTER_DOWN:
          if (!horizontal) {
            target = null;
          }
          return horizontal;
        default:
          return horizontal;
      }
    }

    @Override
    public void onTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent event) {
      if (event.getActionMasked() == MotionEvent.ACTION_MOVE && horizontal && target != null) {
        float dx = event.getX() - downX;
        target.setTranslationX(dx);
        target.setAlpha(Math.max(0.35f, 1f - Math.abs(dx) / Math.max(1f, target.getWidth())));
      } else if ((event.getActionMasked() == MotionEvent.ACTION_UP
          || event.getActionMasked() == MotionEvent.ACTION_CANCEL) && horizontal) {
        float dx = event.getX() - downX;
        View swiped = target;
        horizontal = false;
        target = null;
        if (swiped != null && event.getActionMasked() == MotionEvent.ACTION_UP
            && Math.abs(dx) > Math.max(dp(72), rv.getWidth() * 0.22f)) {
          int position = rv.getChildAdapterPosition(swiped);
          DotTimelineSnapshot.Entry entry = adapter != null ? adapter.getEntry(position) : null;
          if (entry != null) {
            if (dx < 0f) {
              performSwipeRead(swiped, entry);
            } else {
              performDismiss(swiped, entry);
            }
            return;
          }
        }
        if (swiped != null) {
          swiped.animate().translationX(0f).alpha(1f).setDuration(160L).start();
        }
      }
    }

    @Override
    public void onRequestDisallowInterceptTouchEvent(boolean disallowIntercept) { }
  }

  private void performDismiss(View row, DotTimelineSnapshot.Entry entry) {
    // Queue the local suppression immediately so a fast tab switch cannot
    // cancel the user's Dismiss action before the row animation finishes.
    DotTimelineRepository currentRepository = repository;
    if (currentRepository != null) {
      currentRepository.dismiss(entry.chatId, entry.messageId);
    }
    row.animate().translationX(dp(280)).alpha(0f).setDuration(180L).start();
  }

  private boolean isRowStillBoundTo(View row, DotTimelineSnapshot.Entry entry) {
    if (recyclerView == null || adapter == null) {
      return false;
    }
    int position = recyclerView.getChildAdapterPosition(row);
    DotTimelineSnapshot.Entry current = adapter.getEntry(position);
    return current != null && current.chatId == entry.chatId && current.messageId == entry.messageId;
  }

  private void performSwipeRead(View row, DotTimelineSnapshot.Entry entry) {
    if (repository == null) {
      row.animate().translationX(0f).alpha(1f).setDuration(140L).start();
      return;
    }
    repository.swipeRead(entry.chatId, entry.messageId, (plan, success, failure) ->
        context().runOnUiThread(() -> {
          if (isDestroyed()) {
            return;
          }
          if (success) {
            // The repository publishes an optimistic read-through snapshot;
            // RecyclerView removes the selected and older unread entries.
            if (plan != null) {
              final String feedback;
              switch (plan.feedback) {
                case FIRST_MESSAGE_IN_CHAT:
                  feedback = "اولین پیام این گفتگو خوانده شد";
                  break;
                case ONLY_THIS_MESSAGE:
                  feedback = "فقط این پیام خوانده شد";
                  break;
                case THIS_AND_OLDER_MESSAGES:
                  feedback = "این پیام و " +
                      (plan.getMessagesMarkedReadCount() - 1) + " پیام قدیمی‌تر خوانده شدند";
                  break;
                default:
                  feedback = "پیام خوانده شد";
                  break;
              }
              Toast.makeText(context(), feedback, Toast.LENGTH_SHORT).show();
            }
          } else {
            if (isRowStillBoundTo(row, entry)) {
              row.animate().translationX(0f).alpha(1f).setDuration(160L).start();
            }
            Toast.makeText(context(), "خواندن پیام انجام نشد؛ وضعیت گفتگو تغییر کرده است", Toast.LENGTH_SHORT).show();
            if (repository != null) {
              repository.refresh();
            }
          }
        }));
  }
}
