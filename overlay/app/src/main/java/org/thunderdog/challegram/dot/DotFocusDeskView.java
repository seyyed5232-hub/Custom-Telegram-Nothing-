package org.thunderdog.challegram.dot;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.thunderdog.challegram.ui.MainController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.Screen;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * First native Focus Desk surface. It owns no message content; cards are rendered
 * exclusively from user-authored task metadata and safe message references.
 */
public final class DotFocusDeskView extends FrameLayout {
  private static final int BLACK = Color.rgb(0, 0, 0);
  private static final int SURFACE = Color.rgb(23, 23, 23);
  private static final int SURFACE_ACTIVE = Color.rgb(38, 38, 38);
  private static final int WHITE = Color.rgb(245, 245, 245);
  private static final int MUTED = Color.rgb(145, 145, 145);
  private static final int ACCENT = Color.rgb(229, 32, 42);

  private final MainController owner;
  private final Tdlib tdlib;
  private final DotFocusRepository repository;
  private final LinearLayout content;
  private final LinearLayout sections;
  private final LinearLayout taskList;
  private int selectedSection;
  private boolean showCompleted;

  public DotFocusDeskView (Context context, MainController owner, Tdlib tdlib) {
    super(context);
    this.owner = owner;
    this.tdlib = tdlib;
    this.repository = new DotFocusRepository(tdlib.id());
    this.selectedSection = owner.getDotFocusSection();
    setBackgroundColor(BLACK);

    ScrollView scroll = new ScrollView(context);
    scroll.setFillViewport(true);
    scroll.setClipToPadding(false);
    scroll.setPadding(Screen.dp(20), Screen.dp(22), Screen.dp(20), Screen.dp(24));
    addView(scroll, new FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
    ));

    content = new LinearLayout(context);
    content.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(content, new ScrollView.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ));

    TextView eyebrow = text("DOT / PERSONAL WORKFLOW", 11, MUTED, true);
    content.addView(eyebrow, params(WRAP, Screen.dp(20), 0, 0, 0, Screen.dp(10)));

    LinearLayout titleRow = new LinearLayout(context);
    titleRow.setGravity(Gravity.CENTER_VERTICAL);
    TextView title = text("Focus", 34, WHITE, true);
    titleRow.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
    content.addView(titleRow, params(MATCH, WRAP, 0, 0, 0, Screen.dp(4)));

    TextView subtitle = text("Keep the important things moving.", 14, MUTED, false);
    content.addView(subtitle, params(MATCH, WRAP, 0, 0, 0, Screen.dp(22)));

    sections = new LinearLayout(context);
    sections.setOrientation(LinearLayout.HORIZONTAL);
    sections.setPadding(Screen.dp(4), Screen.dp(4), Screen.dp(4), Screen.dp(4));
    sections.setBackground(round(SURFACE, 18));
    content.addView(sections, params(MATCH, Screen.dp(48), 0, 0, 0, Screen.dp(22)));

    taskList = new LinearLayout(context);
    taskList.setOrientation(LinearLayout.VERTICAL);
    content.addView(taskList, params(MATCH, WRAP, 0, 0, 0, 0));
    render();
  }

  private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
  private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

  private LinearLayout.LayoutParams params (int width, int height, int left, int top, int right, int bottom) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
    p.setMargins(left, top, right, bottom);
    return p;
  }

  private TextView text (String value, int size, int color, boolean bold) {
    TextView view = new TextView(getContext());
    view.setText(value);
    view.setTextSize(size);
    view.setTextColor(color);
    view.setGravity(Gravity.CENTER_VERTICAL);
    if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    return view;
  }

  private GradientDrawable round (int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(Screen.dp(radius));
    return d;
  }

  private void render () {
    sections.removeAllViews();
    String[] labels = {"NOW", "NEXT", "LATER"};
    for (int i = 0; i < labels.length; i++) {
      final int section = i;
      TextView tab = text(labels[i], 11, selectedSection == i ? WHITE : MUTED, true);
      tab.setGravity(Gravity.CENTER);
      tab.setBackground(selectedSection == i ? round(SURFACE_ACTIVE, 14) : null);
      tab.setOnClickListener(v -> {
        selectedSection = section;
        owner.setDotFocusSection(section);
        render();
      });
      sections.addView(tab, new LinearLayout.LayoutParams(0, MATCH, 1));
    }

    taskList.removeAllViews();
    List<DotFocusRepository.Task> visible = new ArrayList<>();
    for (DotFocusRepository.Task task : repository.getTasks()) {
      if (task.section == selectedSection && task.isCompleted() == showCompleted) visible.add(task);
    }

    int totalOpen = 0;
    for (DotFocusRepository.Task task : repository.getTasks()) {
      if (!task.isCompleted()) totalOpen++;
    }

    TextView count = text(String.format("%02d  /  %s", visible.size(),
      showCompleted ? "COMPLETED" : "OPEN TASKS"), 11, MUTED, true);
    count.setOnClickListener(v -> {
      showCompleted = !showCompleted;
      render();
    });
    count.setText(count.getText() + (showCompleted ? "   ·   SHOW OPEN" : "   ·   SHOW COMPLETED"));
    taskList.addView(count, params(MATCH, Screen.dp(28), 0, 0, 0, Screen.dp(10)));

    if (visible.isEmpty()) {
      LinearLayout empty = new LinearLayout(getContext());
      empty.setOrientation(LinearLayout.VERTICAL);
      empty.setGravity(Gravity.CENTER);
      empty.setPadding(Screen.dp(20), Screen.dp(28), Screen.dp(20), Screen.dp(28));
      empty.setBackground(round(SURFACE, 18));
      TextView mark = text("—", 28, ACCENT, true);
      mark.setGravity(Gravity.CENTER);
      empty.addView(mark, params(MATCH, Screen.dp(40), 0, 0, 0, Screen.dp(8)));
      TextView heading = text(showCompleted ? "No completed tasks" : "Nothing here yet", 17, WHITE, true);
      heading.setGravity(Gravity.CENTER);
      empty.addView(heading, params(MATCH, WRAP, 0, 0, 0, Screen.dp(5)));
      TextView detail = text(showCompleted ? "Completed tasks will appear here." :
        "Add a message to Focus from its message menu.", 13, MUTED, false);
      detail.setGravity(Gravity.CENTER);
      empty.addView(detail, params(MATCH, WRAP, 0, 0, 0, 0));
      taskList.addView(empty, params(MATCH, WRAP, 0, Screen.dp(8), 0, 0));
      return;
    }

    for (DotFocusRepository.Task task : visible) {
      taskList.addView(buildTaskCard(task), params(MATCH, WRAP, 0, 0, 0, Screen.dp(12)));
    }
  }

  private View buildTaskCard (DotFocusRepository.Task task) {
    LinearLayout card = new LinearLayout(getContext());
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(Screen.dp(16), Screen.dp(15), Screen.dp(16), Screen.dp(13));
    card.setBackground(round(SURFACE, 17));

    LinearLayout top = new LinearLayout(getContext());
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView marker = text("●", 9, ACCENT, true);
    top.addView(marker, params(Screen.dp(18), Screen.dp(22), 0, 0, Screen.dp(8), 0));
    TextView taskTitle = text(task.title, 16, WHITE, true);
    top.addView(taskTitle, new LinearLayout.LayoutParams(0, WRAP, 1));
    card.addView(top, params(MATCH, WRAP, 0, 0, 0, Screen.dp(7)));

    String meta = task.sourceState == DotFocusRepository.SOURCE_MISSING
      ? "Original message unavailable"
      : "ORIGINAL MESSAGE  ·  #" + task.messageId;
    if (task.dueAt > 0) {
      meta += "  ·  " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(task.dueAt));
    }
    TextView source = text(meta, 10, MUTED, false);
    card.addView(source, params(MATCH, WRAP, 0, 0, 0, Screen.dp(14)));

    LinearLayout actions = new LinearLayout(getContext());
    actions.setGravity(Gravity.CENTER_VERTICAL);
    Button done = action(task.isCompleted() ? "Reopen" : "Complete");
    done.setOnClickListener(v -> {
      repository.setCompleted(task.taskId, !task.isCompleted());
      render();
    });
    actions.addView(done, new LinearLayout.LayoutParams(0, Screen.dp(38), 1));

    Button move = action("Move");
    move.setOnClickListener(v -> {
      int next = task.section == DotFocusRepository.SECTION_LATER
        ? DotFocusRepository.SECTION_NOW : task.section + 1;
      repository.save(task.withSection(next, 0));
      render();
    });
    LinearLayout.LayoutParams moveParams = new LinearLayout.LayoutParams(0, Screen.dp(38), 1);
    moveParams.leftMargin = Screen.dp(5);
    actions.addView(move, moveParams);

    Button edit = action("Edit");
    edit.setOnClickListener(v -> editTask(task));
    LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(0, Screen.dp(38), 1);
    editParams.leftMargin = Screen.dp(5);
    actions.addView(edit, editParams);

    Button open = action("Open ↗");
    open.setEnabled(task.sourceState != DotFocusRepository.SOURCE_MISSING);
    open.setAlpha(open.isEnabled() ? 1f : .45f);
    open.setOnClickListener(v -> owner.openDotFocusSource(task.chatId, task.messageId));
    LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(0, Screen.dp(38), 1);
    openParams.leftMargin = Screen.dp(5);
    actions.addView(open, openParams);

    card.addView(actions, params(MATCH, WRAP, 0, 0, 0, 0));
    card.setOnLongClickListener(v -> {
      new AlertDialog.Builder(getContext())
        .setTitle("Remove from Focus?")
        .setMessage("The original Telegram message will not be deleted.")
        .setNegativeButton("Cancel", null)
        .setPositiveButton("Remove", (dialog, which) -> {
          repository.remove(task.taskId);
          render();
        })
        .show();
      return true;
    });
    return card;
  }

  private Button action (String label) {
    Button button = new Button(getContext());
    button.setAllCaps(false);
    button.setText(label);
    button.setTextSize(12);
    button.setTextColor(WHITE);
    button.setBackground(round(SURFACE_ACTIVE, 10));
    button.setPadding(Screen.dp(4), 0, Screen.dp(4), 0);
    return button;
  }

  private void editTask (DotFocusRepository.Task task) {
    EditText input = new EditText(getContext());
    input.setSingleLine(true);
    input.setText(task.title);
    input.setSelection(input.length());
    input.setTextColor(WHITE);
    input.setHintTextColor(MUTED);
    input.setHint("Task title");
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    new AlertDialog.Builder(getContext())
      .setTitle("Edit task")
      .setView(input)
      .setNegativeButton("Cancel", null)
      .setPositiveButton("Save", (dialog, which) -> {
        try {
          if (repository.save(task.withTitle(input.getText().toString()))) render();
        } catch (IllegalArgumentException ignored) {
          input.setError("Enter a task title");
        }
      })
      .show();
  }

  public void refresh () {
    render();
  }
}
