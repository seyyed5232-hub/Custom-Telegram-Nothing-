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
      org.thunderdog.challegram.dot.DotNavigationRepository.DESTINATION_CHATS,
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
      if (chatList != null && cached != null && !sameChatsController(cached, chatList, filter)) {
        replaceController(itemId, newChatsController(chatList, filter));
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
    restoreDotNavigationSnapshot();
''', "restore after folder sections")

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
      if (chat != null && child != null) {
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

print("Dot navigation snapshot integration applied to MainController and ChatsController.")
