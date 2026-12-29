#!/usr/bin/env python3
"""Correct Focus source navigation to preserve the live MainController stack."""
from pathlib import Path

path = Path("app/src/main/java/org/thunderdog/challegram/ui/MainController.java")
source = path.read_text(encoding="utf-8")
old = '''          tdlib.ui().openChat(this, chatId,
            new org.thunderdog.challegram.telegram.TdlibUi.ChatOpenParameters()
              .highlightMessage(message));'''
new = '''          // openMessage uses keepStack() and ensureHighlightAvailable(), so returning
          // from the source message reveals the same live MainController/Focus state.
          tdlib.ui().openMessage(this, message, null);'''
count = source.count(old)
if count != 1:
    raise SystemExit("Focus source-navigation anchor mismatch: expected 1, found %d" % count)
path.write_text(source.replace(old, new, 1), encoding="utf-8")
print("Focus source navigation now uses TdlibUi.openMessage(keepStack).")
