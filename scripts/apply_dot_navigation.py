from pathlib import Path

def replace_once(path, old, new, label):
    p = Path(path)
    source = p.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected exactly one anchor, found {count}")
    p.write_text(source.replace(old, new, 1), encoding="utf-8")

main = "app/src/main/java/org/thunderdog/challegram/ui/MainController.java"
chats = "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java"

replace_once(main,
'''  public MainController (Context context, Tdlib tdlib) {
    super(context, tdlib);
  }
''',
'''  private final org.thunderdog.challegram.dot.DotNavigationRepository dotNavigationRepository;
  private org.thunderdog.challegram.dot.DotNavigationRepository.State dotNavigationState;
  private boolean dotNavigationRestored;

  public MainController (Context context, Tdlib tdlib) {
    super(context, tdlib);
    dotNavigationRepository = new org.thunderdog.challegram.dot.DotNavigationRepository(tdlib.id());
    dotNavigationState = dotNavigationRepository.load();
  }
''', "MainController repository initialization")

methods = '''
  private void saveDotNavigationSnapshot () {
    if (getViewPager() == null) {
      return;
    }
    java.util.Map<Long, Integer> filters = new java.util.HashMap<>();
    for (int i = 0; i < pagerChatListFilters.size(); i++) {
      filters.put(pagerChatListFilters.keyAt(i), pagerChatListFilters.valueAt(i));
    }

    java.util.Map<Long, org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor> scroll = new java.util.HashMap<>();
    for (int position = 0; position < getPagerItemCount(); position++) {
      ViewController<?> controller = getCachedControllerForPosition(position);
      if (controller instanceof ChatsController) {
        ChatsController chats = (ChatsController) controller;
        org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor anchor = chats.captureDotScrollAnchor();
        if (anchor != null) {
          scroll.put(getPagerItemId(chats.chatList()), anchor);
        }
      }
    }

    long selectedChatListId = hasFolders() ? getCurrentPagerItemId() : MAIN_PAGER_ITEM_ID;
    int focusSection = dotNavigationState != null ? dotNavigationState.focusSectionId : org.thunderdog.challegram.dot.DotFocusRepository.SECTION_LATER;
    String selectedTaskId = dotNavigationState != null ? dotNavigationState.selectedTaskId : "";
    String scrollAnchorTaskId = dotNavigationState != null ? dotNavigationState.scrollAnchorTaskId : "";
    dotNavigationState = new org.thunderdog.challegram.dot.DotNavigationRepository.State(
      tdlib.id(),
      dotActiveDestination,
      selectedChatListId,
      filters,
      scroll,
      focusSection,
      selectedTaskId,
      scrollAnchorTaskId
    );
    dotNavigationRepository.save(dotNavigationState);
  }

  private void restoreDotNavigationSnapshot () {
    if (dotNavigationRestored || getViewPager() == null) {
      return;
    }
    dotNavigationRestored = true;
    dotNavigationState = dotNavigationRepository.load();
    pagerChatListFilters.clear();

    for (int i = 0; i < getPagerItemCount(); i++) {
      long itemId = getPagerItemId(i);
      Integer filter = dotNavigationState.filtersByChatListId.get(itemId);
      if (filter != null && filter != FILTER_ARCHIVE &&
          (filter == FILTER_NONE || filter == FILTER_PRIVATE || filter == FILTER_GROUPS ||
           filter == FILTER_CHANNELS || filter == FILTER_BOTS || filter == FILTER_UNREAD)) {
        pagerChatListFilters.put(itemId, filter);
      }
    }

    long selectedId = dotNavigationState.selectedChatListId;
    int selectedPosition = NO_POSITION;
    for (int i = 0; i < getPagerItemCount(); i++) {
      if (getPagerItemId(i) == selectedId) {
        selectedPosition = i;
        break;
      }
    }
    if (selectedPosition == NO_POSITION) {
      for (int i = 0; i < getPagerItemCount(); i++) {
        if (getPagerItemId(i) == MAIN_PAGER_ITEM_ID) {
          selectedPosition = i;
          break;
        }
      }
    }
    for (int i = 0; i < getPagerItemCount(); i++) {
      long itemId = getPagerItemId(i);
      Integer filter = dotNavigationState.filtersByChatListId.get(itemId);
      if (filter == null || filter == FILTER_NONE || filter == FILTER_ARCHIVE) {
        continue;
      }
      TdApi.ChatList chatList = hasFolders() ? pagerChatLists.get(i) :
        (i == POSITION_CHATS ? ChatPosition.CHAT_LIST_MAIN : null);
      ViewController<?> cached = getCachedControllerForPosition(i);
      if (chatList != null && cached != null) {
        ChatsController replacement = newChatsController(chatList, filter);
        org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor anchor =
          dotNavigationState.scrollByChatListId.get(itemId);
        if (anchor != null) {
          replacement.restoreDotScrollAnchor(anchor);
        }
        replaceController(itemId, replacement);
      }
    }

    if (selectedPosition != NO_POSITION && getCurrentPagerItemPosition() != selectedPosition) {
      setCurrentPagerPosition(selectedPosition, false);
    }
    if (hasFolders()) {
      updatePagerSections(true);
    }
  }

  public void onDotChatsScrollSettled () {
    saveDotNavigationSnapshot();
  }

  public void flushDotNavigationSnapshot () {
    saveDotNavigationSnapshot();
  }

'''
replace_once(main,
'''  private boolean useGlobalFilter () {
    return displayTabsAtBottom();
  }
''',
methods+'''  private boolean useGlobalFilter () {
    return displayTabsAtBottom();
  }
''', "MainController snapshot methods")

replace_once(main,
'''  public void onDotChatsScrollSettled () {
    saveDotNavigationSnapshot();
  }
''',
'''  public int getDotFocusSection () {
    return dotNavigationState != null ? dotNavigationState.focusSectionId :
      org.thunderdog.challegram.dot.DotFocusRepository.SECTION_LATER;
  }

  public void refreshDotDock () {
    renderDotDock();
  }

  public void setDotFocusSection (int section) {
    setDotFocusViewport(section,
      dotNavigationState != null ? dotNavigationState.selectedTaskId : "",
      dotNavigationState != null ? dotNavigationState.scrollAnchorTaskId : "");
  }

  public String getDotFocusScrollAnchorTaskId () {
    return dotNavigationState != null ? dotNavigationState.scrollAnchorTaskId : "";
  }

  public void setDotFocusViewport (int section, String selectedTaskId, String scrollAnchorTaskId) {
    if (section < org.thunderdog.challegram.dot.DotFocusRepository.SECTION_NOW ||
        section > org.thunderdog.challegram.dot.DotFocusRepository.SECTION_LATER) {
      return;
    }
    org.thunderdog.challegram.dot.DotNavigationRepository.State old = dotNavigationState;
    if (old == null) return;
    dotNavigationState = new org.thunderdog.challegram.dot.DotNavigationRepository.State(
      tdlib.id(), dotActiveDestination, old.selectedChatListId,
      old.filtersByChatListId, old.scrollByChatListId,
      section, selectedTaskId, scrollAnchorTaskId
    );
    dotNavigationRepository.save(dotNavigationState);
  }

  public void onDotChatsScrollSettled () {
    saveDotNavigationSnapshot();
  }
''', "persist Focus section selection")

replace_once(main,
'''  private boolean useGlobalFilter () {
    return displayTabsAtBottom();
  }
''',
'''  private boolean useGlobalFilter () {
    return false;
  }
''', "keep filters scoped to individual chat folders")

replace_once(main,
'''  private void showGlobalFilter () {
    if (headerView == null) return;
''',
'''  private void showGlobalFilter () {
    if (!useGlobalFilter() || headerView == null) return;
''', "disable global filter popup for independent folders")

replace_once(main,
'''  private boolean applyGlobalFilter (@Filter int filterToApply) {
    if ((!useGlobalFilter() && filterToApply != FILTER_NONE) || (globalFilter == filterToApply && !menuNeedArchive && !hasSelectedFilters())) {
''',
'''  private boolean applyGlobalFilter (@Filter int filterToApply) {
    if (!useGlobalFilter() || (globalFilter == filterToApply && !menuNeedArchive && !hasSelectedFilters())) {
''', "prevent global filter from clearing per-folder state")

replace_once(main,
'''  private void setSelectedFilter (long pagerItemId, @Filter int filter) {
    if (filter != FILTER_NONE) {
      pagerChatListFilters.put(pagerItemId, filter);
    } else {
      pagerChatListFilters.delete(pagerItemId);
    }
  }
''',
'''  private void setSelectedFilter (long pagerItemId, @Filter int filter) {
    if (filter != FILTER_NONE) {
      pagerChatListFilters.put(pagerItemId, filter);
    } else {
      pagerChatListFilters.delete(pagerItemId);
    }
    saveDotNavigationSnapshot();
  }
''', "persist filter changes")

replace_once(main,
'''  public void onPageSelected (int position, int actualPosition) {
    if (!inSearchMode()) {
''',
'''  public void onPageSelected (int position, int actualPosition) {
    saveDotNavigationSnapshot();
    if (!inSearchMode()) {
''', "persist selected folder")

replace_once(main,
'''  public void onPrepareToShow () {
    super.onPrepareToShow();
''',
'''  public void onPrepareToShow () {
    super.onPrepareToShow();
''', "restore after folder sections")

replace_once(main,
'''    if (needUpdatePagerSections) {
      needUpdatePagerSections = false;
      updatePagerSections(true);
      if (headerCell != null) {
        ViewUtils.runJustBeforeBeingDrawn(headerCell.getView(), () ->
          headerCell.getTopView().updateAnchorPosition(false)
        );
      }
    }
    if (headerView != null) {
''',
'''    if (needUpdatePagerSections) {
      needUpdatePagerSections = false;
      updatePagerSections(true);
      if (headerCell != null) {
        ViewUtils.runJustBeforeBeingDrawn(headerCell.getView(), () ->
          headerCell.getTopView().updateAnchorPosition(false)
        );
      }
    }
    restoreDotNavigationSnapshot();
    if (headerView != null) {
''', "restore after folder pager is up to date")

replace_once(main,
'''    if (chatFilter != null) {
      chats.setArguments(new ChatsController.Arguments(chatFilter).setTag(filter).setChatList(chatList).setIsBase(true));
    } else if (chatList != null) {
      chats.setArguments(new ChatsController.Arguments(chatList).setTag(filter).setIsBase(true));
    }
    return chats;
''',
'''    if (chatFilter != null) {
      chats.setArguments(new ChatsController.Arguments(chatFilter).setTag(filter).setChatList(chatList).setIsBase(true));
    } else if (chatList != null) {
      chats.setArguments(new ChatsController.Arguments(chatList).setTag(filter).setIsBase(true));
    }
    if (dotNavigationState != null && chatList != null) {
      org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor anchor =
        dotNavigationState.scrollByChatListId.get(getPagerItemId(chatList));
      if (anchor != null) {
        chats.restoreDotScrollAnchor(anchor);
      }
    }
    return chats;
''', "restore semantic chat anchor on controller creation")

replace_once(main,
'''  public void destroy () {
    super.destroy();
''',
'''  public void destroy () {
    saveDotNavigationSnapshot();
    super.destroy();
''', "flush navigation state on destroy")

# Flush the old account snapshot before MainActivity switches its active TDLib/account.
activity = "app/src/main/java/org/thunderdog/challegram/MainActivity.java"
replace_once(activity,
'''    this.account = newAccount;
    setTdlib(newAccount.tdlib());
''',
'''    if (oldAccount != null && !navigation.isEmpty()) {
      org.thunderdog.challegram.navigation.NavigationStack stack = navigation.getStack();
      for (int i = stack.size() - 1; i >= 0; i--) {
        ViewController<?> controller = stack.get(i);
        if (controller instanceof MainController && controller.tdlib() != null &&
            controller.tdlib().id() == oldAccount.id) {
          ((MainController) controller).flushDotNavigationSnapshot();
          break;
        }
      }
    }

    this.account = newAccount;
    setTdlib(newAccount.tdlib());
''', "flush previous account navigation before switch")

# ChatsController: semantic anchor capture/restore, with deferred restore until the source chat is present.
replace_once(chats,
'''  private TdApi.ChatList chatList;

  public @NonNull TdApi.ChatList chatList () {
''',
'''  private TdApi.ChatList chatList;
  private org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor dotPendingScrollAnchor;

  public @Nullable org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor captureDotScrollAnchor () {
    if (chatsView == null || adapter == null || !(chatsView.getLayoutManager() instanceof LinearLayoutManager)) {
      return null;
    }
    LinearLayoutManager manager = (LinearLayoutManager) chatsView.getLayoutManager();
    int first = manager.findFirstVisibleItemPosition();
    int last = manager.findLastVisibleItemPosition();
    for (int position = first; position != RecyclerView.NO_POSITION && position <= last; position++) {
      TGChat chat = adapter.getChatByItemPosition(position);
      View child = manager.findViewByPosition(position);
      if (chat != null && child != null && chat.getChatId() != 0) {
        return new org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor(
          chat.getChatId(), manager.getDecoratedTop(child)
        );
      }
    }
    return null;
  }

  public void restoreDotScrollAnchor (@Nullable org.thunderdog.challegram.dot.DotNavigationRepository.ScrollAnchor anchor) {
    dotPendingScrollAnchor = anchor;
    applyDotPendingScrollAnchor();
  }

  private void applyDotPendingScrollAnchor () {
    if (dotPendingScrollAnchor == null || chatsView == null || adapter == null ||
        !(chatsView.getLayoutManager() instanceof LinearLayoutManager)) {
      return;
    }
    int position = adapter.findChatItemPosition(dotPendingScrollAnchor.topChatId);
    if (position != RecyclerView.NO_POSITION && position >= 0) {
      ((LinearLayoutManager) chatsView.getLayoutManager()).scrollToPositionWithOffset(
        position, dotPendingScrollAnchor.offsetPx
      );
      dotPendingScrollAnchor = null;
    }
  }

  public @NonNull TdApi.ChatList chatList () {
''', "ChatsController semantic scroll methods")

replace_once(chats,
'''    chatsView = (ChatsRecyclerView) Views.inflate(context(), R.layout.recycler_chats, contentView);
    chatsView.setMeasureListener''',
'''    chatsView = (ChatsRecyclerView) Views.inflate(context(), R.layout.recycler_chats, contentView);
    chatsView.addOnScrollListener(new RecyclerView.OnScrollListener() {
      @Override
      public void onScrollStateChanged (@NonNull RecyclerView recyclerView, int newState) {
        if (newState == RecyclerView.SCROLL_STATE_IDLE && parentController != null && isBaseController()) {
          parentController.onDotChatsScrollSettled();
        }
      }
    });
    chatsView.setMeasureListener''', "persist scroll anchor when list settles")

replace_once(chats,
'''  public void onChatListChanged (TdlibChatList chatList, @ChangeFlags int changeFlags) {
    runOnUiThreadOptional(() -> {
      if (BitwiseUtils.hasFlag(changeFlags, ChangeFlags.ITEM_MOVED | ChangeFlags.ITEM_ADDED)) {
        checkListState();
      }
    });
  }
''',
'''  public void onChatListChanged (TdlibChatList chatList, @ChangeFlags int changeFlags) {
    runOnUiThreadOptional(() -> {
      if (BitwiseUtils.hasFlag(changeFlags, ChangeFlags.ITEM_MOVED | ChangeFlags.ITEM_ADDED)) {
        checkListState();
      }
      applyDotPendingScrollAnchor();
    });
  }
''', "retry semantic anchor after list changes")

replace_once(chats,
'''  public void onChatAdded (TdlibChatList chatList, TdApi.Chat chat, int atIndex, Tdlib.ChatChange changeInfo) {
    runOnUiThreadOptional(() ->
      chatsView.processChatUpdate(
        adapter.addChat(chat, atIndex, changeInfo)
      )
    );
  }
''',
'''  public void onChatAdded (TdlibChatList chatList, TdApi.Chat chat, int atIndex, Tdlib.ChatChange changeInfo) {
    runOnUiThreadOptional(() -> {
      chatsView.processChatUpdate(adapter.addChat(chat, atIndex, changeInfo));
      applyDotPendingScrollAnchor();
    });
  }
''', "apply anchor after chat add")

replace_once(chats,
'''  public void onChatMoved (TdlibChatList chatList, TdApi.Chat chat, int fromIndex, int toIndex, Tdlib.ChatChange changeInfo) {
    runOnUiThreadOptional(() ->
      chatsView.processChatUpdate(
        adapter.moveChat(chat, fromIndex, toIndex, changeInfo)
      )
    );
  }
''',
'''  public void onChatMoved (TdlibChatList chatList, TdApi.Chat chat, int fromIndex, int toIndex, Tdlib.ChatChange changeInfo) {
    runOnUiThreadOptional(() -> {
      chatsView.processChatUpdate(adapter.moveChat(chat, fromIndex, toIndex, changeInfo));
      applyDotPendingScrollAnchor();
    });
  }
''', "apply anchor after chat move")

replace_once(chats,
'''    initializationTime = SystemClock.uptimeMillis();

    return contentView;
''',
'''    applyDotPendingScrollAnchor();
    initializationTime = SystemClock.uptimeMillis();

    return contentView;
''', "apply restored anchor after chat view creation")


# Native message-menu entry: one standalone, savable message only. Albums and protected
# messages are intentionally excluded until canonical source identity is implemented.
message_view = "app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java"
replace_once(message_view,
'''    if (!isMore && msg.messagesController().inOnlyFoundMode()) {
      ids.append(R.id.btn_messageShowInChatSearch);
      strings.append(R.string.MessageShowInChat);
      icons.append(R.drawable.baseline_visibility_24);
    }

    if (!isMore) {
''',
'''    if (!isMore && msg.messagesController().inOnlyFoundMode()) {
      ids.append(R.id.btn_messageShowInChatSearch);
      strings.append(R.string.MessageShowInChat);
      icons.append(R.drawable.baseline_visibility_24);
    }

    if (!isMore && messageCount == 1 && msg.canBeSaved() && !msg.isScheduled() && !msg.isNotSent()) {
      ids.append(R.id.btn_messageAddToFocus);
      strings.append(R.string.DotFocusAddTitle);
      icons.append(R.drawable.baseline_bookmark_24);
    }

    if (!isMore) {
''', "add native Add to Focus message option")

# Route the action to the native edit controller; only IDs and the user-authored title
# are persisted. No message text or media is copied into local storage.
messages = "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java"
replace_once(messages,
'''      if (selectedMessage == null) {
        return false;
      }
      if (id == R.id.btn_emojiPackInfoButton) {
''',
'''      if (selectedMessage == null) {
        return false;
      }
      if (id == R.id.btn_messageAddToFocus) {
        TdApi.Message sourceMessage = selectedMessage.getMessage();
        if (selectedMessage.getMessageCount() != 1 || sourceMessage == null ||
            sourceMessage.id <= 0 || !selectedMessage.canBeSaved() ||
            selectedMessage.isScheduled() || selectedMessage.isNotSent()) {
          UI.showToast(R.string.DotFocusSourceUnavailable, android.widget.Toast.LENGTH_SHORT);
          return true;
        }

        EditTextController<Void> editor = new EditTextController<>(context(), tdlib());
        editor.setDelegate(new EditTextController.Delegate() {
          @Override
          public int getId () {
            return R.id.controller_dotFocusAdd;
          }

          @Override
          public CharSequence getName () {
            return Lang.getString(R.string.DotFocusAddTitle);
          }

          @Override
          public CharSequence getHint () {
            return Lang.getString(R.string.DotFocusTaskTitleHint);
          }

          @Override
          public CharSequence getDescription () {
            return Lang.getString(R.string.DotFocusLocalOnlyDescription);
          }

          @Override
          public int getMaxLength () {
            return 120;
          }

          @Override
          public boolean allowEmptyValue () {
            return false;
          }

          @Override
          public boolean onDonePressed (EditTextController<?> controller, org.thunderdog.challegram.widget.DoneButton button, CharSequence value) {
            if (value == null || value.toString().trim().isEmpty()) {
              return false;
            }
            try {
              new org.thunderdog.challegram.dot.DotFocusRepository(tdlib().id()).add(
                sourceMessage.chatId, sourceMessage.id, value.toString(), 0,
                org.thunderdog.challegram.dot.DotFocusRepository.SECTION_LATER, 0
              );
              UI.showToast(R.string.DotFocusTaskAdded, android.widget.Toast.LENGTH_SHORT);
              controller.navigateBack();
              return true;
            } catch (IllegalArgumentException error) {
              UI.showToast(R.string.DotFocusSourceUnavailable, android.widget.Toast.LENGTH_SHORT);
              return false;
            }
          }
        });
        navigateTo(editor);
        return true;
      } else if (id == R.id.btn_emojiPackInfoButton) {
''', "dispatch native Add to Focus action")

ids_path = "app/src/main/res/values/ids.xml"
replace_once(ids_path,
'''  <item type="id" name="btn_messageMore" />
  <item type="id" name="btn_messageCopy" />
''',
'''  <item type="id" name="btn_messageMore" />
  <item type="id" name="btn_messageAddToFocus" />
  <item type="id" name="btn_messageCopy" />
''', "add Add to Focus menu id")
replace_once(ids_path,
'''  <item type="id" name="controller_simplePager" />
''',
'''  <item type="id" name="controller_simplePager" />
  <item type="id" name="controller_dotFocusAdd" />
''', "add Focus editor controller id")

strings_path = "app/src/main/res/values/strings.xml"
replace_once(strings_path,
'''  <string name="SavedMessages">Saved Messages</string>
''',
'''  <string name="SavedMessages">Saved Messages</string>
  <string name="DotFocusAddTitle">Add to Focus</string>
  <string name="DotFocusTaskTitleHint">What needs your attention?</string>
  <string name="DotFocusLocalOnlyDescription">Only this task title and a reference to the original message are stored locally. Message content and media are not copied. Local tasks may be lost if app data is cleared or the app is uninstalled.</string>
  <string name="DotFocusTaskAdded">Added to Focus</string>
  <string name="DotFocusSourceUnavailable">This message cannot be added to Focus.</string>
''', "add Focus task strings")


# Independent Focus destination and persistent bottom dock. The native chat pager stays
# alive (hidden, not recreated) while Focus is active, preserving folders and scroll state.
replace_once(main,
'''  private FrameLayoutFix mainWrap;
  private FrameLayoutFix pagerWrap;
  private OverlayButtonWrap composeWrap;
''',
'''  private FrameLayoutFix mainWrap;
  private FrameLayoutFix pagerWrap;
  private OverlayButtonWrap composeWrap;
  private org.thunderdog.challegram.dot.DotFocusDeskView dotFocusView;
  private android.widget.LinearLayout dotDock;
  private int dotActiveDestination = org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_CHATS;
  private float dotDockPlayerOffset;
  private static final int DOT_DOCK_HEIGHT_DP = 64;
  private static final int DOT_DOCK_GAP_DP = 8;
''', "MainController Focus destination fields")

replace_once(main,
'''    dotNavigationRepository = new org.thunderdog.challegram.dot.DotNavigationRepository(tdlib.id());
    dotNavigationState = dotNavigationRepository.load();
''',
'''    dotNavigationRepository = new org.thunderdog.challegram.dot.DotNavigationRepository(tdlib.id());
    dotNavigationState = dotNavigationRepository.load();
    dotActiveDestination = dotNavigationState.activeDestination;
''', "restore active main destination")

replace_once(main,
'''    mainWrap.addView(pagerWrap);
    generateChatSearchView(mainWrap);

    contentView.addView(mainWrap);
''',
'''    mainWrap.addView(pagerWrap);
    generateChatSearchView(mainWrap);

    dotFocusView = new org.thunderdog.challegram.dot.DotFocusDeskView(context, this, tdlib);
    android.widget.FrameLayout.LayoutParams focusParams = new android.widget.FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
    );
    focusParams.bottomMargin = Screen.dp(DOT_DOCK_HEIGHT_DP + DOT_DOCK_GAP_DP) + extraBottomInsetWithoutIme;
    mainWrap.addView(dotFocusView, focusParams);
    dotFocusView.setVisibility(View.GONE);

    dotDock = new android.widget.LinearLayout(context);
    dotDock.setOrientation(android.widget.LinearLayout.HORIZONTAL);
    dotDock.setGravity(android.view.Gravity.CENTER);
    dotDock.setPadding(Screen.dp(5), Screen.dp(5), Screen.dp(5), Screen.dp(5));
    android.graphics.drawable.GradientDrawable dockBackground = new android.graphics.drawable.GradientDrawable();
    dockBackground.setColor(android.graphics.Color.rgb(17, 17, 17));
    dockBackground.setCornerRadius(Screen.dp(24));
    dockBackground.setStroke(Screen.dp(1), android.graphics.Color.rgb(42, 42, 42));
    dotDock.setBackground(dockBackground);
    android.widget.FrameLayout.LayoutParams dockParams = new android.widget.FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, Screen.dp(DOT_DOCK_HEIGHT_DP),
      android.view.Gravity.BOTTOM
    );
    dockParams.leftMargin = Screen.dp(16);
    dockParams.rightMargin = Screen.dp(16);
    dockParams.bottomMargin = extraBottomInsetWithoutIme + Screen.dp(DOT_DOCK_GAP_DP);
    mainWrap.addView(dotDock, dockParams);
    renderDotDock();

    contentView.addView(mainWrap);
''', "add independent Focus surface and bottom dock")

replace_once(main,
'''  private boolean displayTabsAtBottom () {
    return hasFolders() && !tdlib.settings().displayFoldersAtTop();
  }
''',
'''  private boolean displayTabsAtBottom () {
    return false;
  }
''', "keep folder selector at top above Chats")

replace_once(main,
'''            updateSnackBar = null;
          }
''',
'''            updateSnackBar = null;
            checkPagerMargins();
          }
''', "restore Dot dock content inset after update snackbar closes")

replace_once(main,
'''  protected boolean applyPlayerOffset (float factor, float top) {
    boolean result = super.applyPlayerOffset(factor, top);
    if (result) {
      bottomBarOffsetByPlayer = factor < 1f ? -top : 0;
      invalidateBottomBarOffset();
    }
    return result;
  }
''',
'''  protected boolean applyPlayerOffset (float factor, float top) {
    boolean result = super.applyPlayerOffset(factor, top);
    if (result) {
      bottomBarOffsetByPlayer = factor < 1f ? -top : 0;
      dotDockPlayerOffset = factor < 1f ? top : 0;
      if (dotDock != null) dotDock.setTranslationY(-dotDockPlayerOffset);
      if (dotFocusView != null) {
        Views.setBottomMargin(dotFocusView, Screen.dp(DOT_DOCK_HEIGHT_DP + DOT_DOCK_GAP_DP) + extraBottomInsetWithoutIme + Math.round(dotDockPlayerOffset));
      }
      checkPagerMargins();
      invalidateBottomBarOffset();
    }
    return result;
  }
''', "reserve space for player above Dot dock")

replace_once(main,
'''  public boolean performOnBackPressed (boolean fromTop, boolean commit) {
    if (composeWrap != null && composeWrap.isShowing()) {
''',
'''  public boolean performOnBackPressed (boolean fromTop, boolean commit) {
    if (dotActiveDestination == org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_FOCUS) {
      if (commit) setDotDestination(org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_CHATS, true);
      return true;
    }
    if (composeWrap != null && composeWrap.isShowing()) {
''', "return to Chats when backing out of Focus")

replace_once(main,
'''    checkTabs();
    checkMenu();
    checkMargins();
''',
'''    checkTabs();
    checkMenu();
    setDotDestination(dotActiveDestination, false);
    renderDotDock();
    if (dotFocusView != null) dotFocusView.refresh();
    checkMargins();
''', "apply Focus visibility after native tab layout refresh")

replace_once(main,
'''  private void updateBottomBarMargins () {
    if (bottomBar != null) {
''',
'''  private void updateDotDockInsets () {
    if (dotDock != null) {
      Views.setBottomMargin(dotDock, extraBottomInsetWithoutIme + Screen.dp(DOT_DOCK_GAP_DP));
    }
    if (dotFocusView != null) {
      Views.setBottomMargin(dotFocusView, Screen.dp(DOT_DOCK_HEIGHT_DP + DOT_DOCK_GAP_DP) + extraBottomInsetWithoutIme + Math.round(dotDockPlayerOffset));
    }
  }

  private void renderDotDock () {
    if (dotDock == null) return;
    dotDock.removeAllViews();
    int openCount = 0;
    for (org.thunderdog.challegram.dot.DotFocusRepository.Task task :
        new org.thunderdog.challegram.dot.DotFocusRepository(tdlib.id()).getTasks()) {
      if (!task.isCompleted()) openCount++;
    }
    addDotDockItem("CHATS", org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_CHATS, "");
    addDotDockItem("FOCUS", org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_FOCUS,
      openCount > 0 ? String.valueOf(openCount) : "");
  }

  private void addDotDockItem (String label, int destination, String count) {
    android.widget.TextView item = new android.widget.TextView(context);
    item.setText(count.isEmpty() ? label : label + "   " + count);
    item.setTextSize(12);
    item.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
    item.setGravity(android.view.Gravity.CENTER);
    item.setTextColor(dotActiveDestination == destination ?
      android.graphics.Color.WHITE : android.graphics.Color.rgb(145, 145, 145));
    android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
    background.setColor(dotActiveDestination == destination ?
      android.graphics.Color.rgb(43, 43, 43) : android.graphics.Color.TRANSPARENT);
    background.setCornerRadius(Screen.dp(14));
    item.setBackground(background);
    item.setOnClickListener(v -> setDotDestination(destination, true));
    android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.MATCH_PARENT, 1f);
    params.setMargins(Screen.dp(3), 0, Screen.dp(3), 0);
    dotDock.addView(item, params);
  }

  private void setDotDestination (int destination, boolean persist) {
    if (destination != org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_CHATS &&
        destination != org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_FOCUS) {
      return;
    }
    dotActiveDestination = destination;
    boolean focus = destination == org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_FOCUS;
    if (pagerWrap != null) pagerWrap.setVisibility(focus ? View.GONE : View.VISIBLE);
    if (dotFocusView != null) {
      dotFocusView.setVisibility(focus ? View.VISIBLE : View.GONE);
      if (focus) dotFocusView.refresh();
    }
    if (headerCell != null && headerCell.getView() != null) {
      headerCell.getView().setVisibility(focus ? View.GONE : View.VISIBLE);
    }
    if (composeWrap != null) {
      if (focus) composeWrap.forceHide(); else composeWrap.showIfWasHidden();
    }
    renderDotDock();
    checkMargins();
    if (persist) saveDotNavigationSnapshot();
    context.notifyBackPressAvailabilityChanged();
  }

  public void openDotFocusSource (long chatId, long messageId) {
    if (chatId == 0 || messageId <= 0) return;
    tdlib.send(new TdApi.GetMessage(chatId, messageId), (message, error) ->
      tdlib.uiExecute(() -> {
        if (message != null) {
          tdlib.ui().openChat(this, chatId,
            new org.thunderdog.challegram.telegram.TdlibUi.ChatOpenParameters()
              .highlightMessage(message));
        } else {
          new org.thunderdog.challegram.dot.DotFocusRepository(tdlib.id())
            .markSourceMissing(chatId, messageId);
          if (dotFocusView != null) dotFocusView.refresh();
          UI.showToast(R.string.DotFocusSourceUnavailable, android.widget.Toast.LENGTH_SHORT);
        }
      })
    );
  }

  private void updateBottomBarMargins () {
    if (bottomBar != null) {
''', "add dock rendering, switching and source navigation")

replace_once(main,
'''    Views.setPaddingBottom(updateSnackBar, extraBottomInsetWithoutIme);
    updateBottomBarMargins();
    checkMargins();
''',
'''    Views.setPaddingBottom(updateSnackBar, extraBottomInsetWithoutIme);
    updateBottomBarMargins();
    updateDotDockInsets();
    checkMargins();
''', "keep dock above system navigation inset")

replace_once(main,
'''    long selectedChatListId = hasFolders() ? getCurrentPagerItemId() : MAIN_PAGER_ITEM_ID;
    int focusSection = dotNavigationState != null ? dotNavigationState.focusSectionId : org.thunderdog.challegram.dot.DotFocusRepository.SECTION_LATER;
''',
'''    long selectedChatListId = hasFolders() ? getCurrentPagerItemId() : MAIN_PAGER_ITEM_ID;
    int focusSection = dotNavigationState != null ? dotNavigationState.focusSectionId : org.thunderdog.challegram.dot.DotFocusRepository.SECTION_LATER;
''', "keep selected folder while Focus is active")

replace_once(main,
'''  private void checkComposeWrapPaddings () {
    if (composeWrap != null) {
      int paddingBottom = (displayTabsAtBottom() ? getHeaderHeight() : 0) + extraBottomInsetWithoutIme;
''',
'''  private void checkComposeWrapPaddings () {
    if (composeWrap != null) {
      int paddingBottom = (displayTabsAtBottom() ? getHeaderHeight() : 0) +
        Screen.dp(DOT_DOCK_HEIGHT_DP + DOT_DOCK_GAP_DP) + extraBottomInsetWithoutIme;
''', "reserve space for persistent dock above compose button")

replace_once(main,
'''  private void checkPagerMargins () {
    if (!Config.CHAT_FOLDERS_HIDE_BOTTOM_BAR_ON_SCROLL && displayTabsAtBottom()) {
      Views.setBottomMargin(getViewPager(), getHeaderHeight());
      Views.setBottomMargin(pagerWrap, updateSnackBar != null ? Math.round(updateSnackBar.getHeight() * updateSnackBar.getVisibilityFactor()) : 0); // FIXME
    } else {
      Views.setBottomMargin(getViewPager(), 0);
      Views.setBottomMargin(pagerWrap, 0);
    }
  }
''',
'''  private void checkPagerMargins () {
    int dockAndSnack = Screen.dp(DOT_DOCK_HEIGHT_DP + DOT_DOCK_GAP_DP) + extraBottomInsetWithoutIme + Math.round(dotDockPlayerOffset) +
      (updateSnackBar != null ? Math.round(updateSnackBar.getHeight() * updateSnackBar.getVisibilityFactor()) : 0);
    if (!Config.CHAT_FOLDERS_HIDE_BOTTOM_BAR_ON_SCROLL && displayTabsAtBottom()) {
      Views.setBottomMargin(getViewPager(), getHeaderHeight());
      Views.setBottomMargin(pagerWrap, dockAndSnack);
    } else {
      Views.setBottomMargin(getViewPager(), 0);
      Views.setBottomMargin(pagerWrap, dockAndSnack);
    }
  }
''', "reserve dock space without destroying folder pager")

replace_once(main,
'''  public void onPageSelected (int position, int actualPosition) {
    saveDotNavigationSnapshot();
    if (!inSearchMode()) {
''',
'''  public void onPageSelected (int position, int actualPosition) {
    if (dotActiveDestination != org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_FOCUS) {
      dotActiveDestination = org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_CHATS;
      renderDotDock();
    }
    saveDotNavigationSnapshot();
    if (!inSearchMode()) {
''', "keep dock selection aligned with chat pager")

replace_once(main,
'''    if (!inSearchMode()) {
      composeWrap.show();
    }
''',
'''    if (dotActiveDestination != org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_FOCUS &&
        !inSearchMode()) {
      composeWrap.show();
    }
''', "prevent chat compose button appearing over Focus")

print("Dot navigation snapshot integration applied to MainController and ChatsController.")
