#!/usr/bin/env python3
# Trigger consolidated no-build preflight for Telegram Dot video, audio and chat-list changes.
# Retry after correcting the ChatView online-indicator patch anchor.
"""Static preflight for Telegram Dot. Never invokes Gradle or builds an APK."""
# Includes static checks for the native Dot square-cell PCM waveform integration.
# Regression guard: MainController's player-inset patch uses real newline anchors.
from __future__ import annotations

import ast
import colorsys
import hashlib
import json
import re
import struct
import subprocess
import sys
import tempfile
import shutil
import textwrap
import zipfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TGX = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "TGX"
WORKFLOW = ROOT / ".github/workflows/build.yml"
errors: list[str] = []
warnings: list[str] = []
checks = 0


def check(condition: bool, message: str) -> None:
    global checks
    checks += 1
    if not condition:
        errors.append(message)


def source(path: str) -> str:
    file = TGX / path
    if not file.is_file():
        errors.append(f"Missing upstream source: {path}")
        return ""
    return file.read_text(encoding="utf-8")


def replace_once(text: str, old: str, new: str, label: str) -> str:
    replacement_count = text.count(new)
    if replacement_count == 1:
        return text
    count = text.count(old)
    check(count == 1 and replacement_count == 0,
          f"{label}: expected one anchor and no existing replacement, found {count} anchors and {replacement_count} replacements")
    return text.replace(old, new, 1) if count == 1 and replacement_count == 0 else text


build = WORKFLOW.read_text(encoding="utf-8")
check("v0.28.3.1785" in build, "Pinned Telegram X tag missing")
check("app.id=org.telegramx.nothing" in build, "Telegram Dot package id changed")
check("assembleLatestUniversalDebug" in build, "Expected APK task missing")
check(bool(re.search(r"(?m)^  workflow_dispatch:\s*$", build)), "Build workflow must retain manual dispatch")
push_match = re.search(r"(?ms)^  push:\s*\n(.*?)(?=^  [A-Za-z_][A-Za-z0-9_-]*:\s*$|\Z)", build)
manual_only = bool(re.search(r"(?m)^  workflow_dispatch:\s*$", build)) and push_match is None
check(push_match is not None or manual_only,
      "Build workflow must retain manual dispatch or a controlled final-build trigger")
if push_match:
    push_block = push_match.group(1)
    check("feat/telegram-dot-rebrand" in push_block
          and "paths:" in push_block
          and ".github/workflows/build.yml" in push_block,
          "Automatic APK build must be restricted to the private feature branch and build-workflow edits")
check(not re.search(r"(?m)^  (pull_request|schedule):\s*$", build),
      "Build workflow contains an unintended automatic trigger")

# Dot's two independent appearance profiles must be valid TGX theme inputs and
# must be copied into the pinned Android source tree by the build workflow.
dot_theme_dir = ROOT / "overlay/app/src/main/other/themes"
dot_dark_theme = dot_theme_dir / "Dot Dark.tgx-theme"
dot_light_theme = dot_theme_dir / "Dot Light.tgx-theme"
check(dot_dark_theme.is_file(), "Dot Dark theme profile is missing")
check(dot_light_theme.is_file(), "Dot Light theme profile is missing")
check("Dot Dark.tgx-theme" in build and "Dot Light.tgx-theme" in build
      and "overlay/app/src/main/other/themes/*.tgx-theme" in build,
      "Build workflow must install both Dot theme profiles into Telegram X")
theme_schema = TGX / "app/src/main/other/themes/colors-and-properties.xml"
if theme_schema.is_file():
    try:
        theme_root = ET.parse(theme_schema).getroot()
        valid_theme_colors = {
            item.attrib["name"]
            for item in theme_root.findall(".//colors/item")
            if "name" in item.attrib
        }
    except ET.ParseError as exc:
        valid_theme_colors = set()
        check(False, f"Telegram X theme color schema is invalid: {exc}")
else:
    valid_theme_colors = set()
    check(False, "Pinned Telegram X theme color schema is missing")
upstream_theme_dir = TGX / "app/src/main/other/themes"
theme_ids = {}
for theme_path in list(upstream_theme_dir.glob("*.tgx-theme")) + [dot_dark_theme, dot_light_theme]:
    if not theme_path.is_file():
        continue
    theme_text_for_ids = theme_path.read_text(encoding="utf-8")
    id_match = re.search(r"(?m)^id:\s*(\d+)\s*$", theme_text_for_ids)
    if id_match:
        theme_ids.setdefault(int(id_match.group(1)), []).append(theme_path.name)
check(sorted(theme_ids) == list(range(1, 14)),
      f"TGX theme ids must remain unique and consecutive from 1 to 13; found {sorted(theme_ids)}")
check(all(len(names) == 1 for names in theme_ids.values()),
      f"Duplicate TGX theme ids found: {theme_ids}")
for theme_path, expected_id, expected_parent, should_be_dark in (
    (dot_dark_theme, 12, 2, True),
    (dot_light_theme, 13, 11, False),
):
    if not theme_path.is_file():
        continue
    theme_text = theme_path.read_text(encoding="utf-8")
    check(bool(re.search(rf"(?m)^id:\s*{expected_id}\s*$", theme_text)),
          f"{theme_path.name}: expected unique theme id {expected_id}")
    check(bool(re.search(rf"(?m)^parentTheme:\s*{expected_parent}\s*$", theme_text)),
          f"{theme_path.name}: expected parent theme {expected_parent}")
    dark_property = bool(re.search(r"(?m)^dark,\s*wallpaperUsageId:\s*1$", theme_text))
    check(dark_property == should_be_dark,
          f"{theme_path.name}: dark/light mode metadata is incorrect")
    check("#E7FF50" not in theme_text.upper(),
          f"{theme_path.name}: prohibited lime accent was reintroduced")
    if theme_path.name == "Dot Light.tgx-theme":
        inactive = re.search(r"(?m)^headerTabInactiveText:\s*#([0-9A-Fa-f]{6})$", theme_text)
        active = re.search(r"(?m)^headerTabActiveText:\s*#([0-9A-Fa-f]{6})$", theme_text)
        check(inactive is not None and active is not None
              and inactive.group(1).upper() == "353535"
              and active.group(1).upper() == "353535",
              "Dot Light folder labels must use the same high-contrast charcoal in active and inactive states")
    color_section = theme_text.split("#", 1)[-1]
    for color_match in re.finditer(r":\s*#([0-9A-Fa-f]{6})(?:\s|$)", color_section):
        rgb = tuple(int(color_match.group(1)[i:i + 2], 16) / 255.0 for i in (0, 2, 4))
        hue, saturation, brightness = colorsys.rgb_to_hsv(*rgb)
        check(not (0.18 <= hue <= 0.43 and saturation >= 0.50 and brightness >= 0.65),
              f"{theme_path.name}: vivid lime/green color is prohibited")
    seen_theme_keys = set()
    for line in color_section.splitlines():
        line = line.strip()
        if not line or line.startswith("#") or ":" not in line:
            continue
        key_group = line.split(":", 1)[0]
        for key in (part.strip() for part in key_group.split(",")):
            if not key:
                continue
            check(key not in seen_theme_keys,
                  f"{theme_path.name}: duplicate theme color key {key}")
            seen_theme_keys.add(key)
            check(key in valid_theme_colors,
                  f"{theme_path.name}: unknown Telegram X theme color {key}")

# Compile and execute isolated Timeline core tests. These are Java unit-level
# checks only; they do not compile Telegram X or produce an APK.
timeline_dir = ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/component/timeline"
timeline_planner = timeline_dir / "DotTimelineReadPlan.java"
timeline_snapshot = timeline_dir / "DotTimelineSnapshot.java"
timeline_chat_lists = timeline_dir / "DotTimelineChatListSource.java"
timeline_chat_collector = timeline_dir / "DotTimelineChatCollector.java"
timeline_history_loader = timeline_dir / "DotTimelineUnreadHistoryLoader.java"
timeline_repository = timeline_dir / "DotTimelineRepository.java"
timeline_swipe_executor = timeline_dir / "DotTimelineSwipeReadExecutor.java"
timeline_dismiss_store = timeline_dir / "DotTimelineDismissStore.java"
timeline_native_row = timeline_dir / "DotTimelineNativeMessageRow.java"
timeline_controller = ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/ui/DotTimelineController.java"
timeline_home_overlay = ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/ui/DotTimelineHomeOverlay.java"
timeline_read_test = ROOT / "tests/timeline/DotTimelineReadPlanTest.java"
timeline_snapshot_test = ROOT / "tests/timeline/DotTimelineSnapshotTest.java"
for required in (timeline_planner, timeline_snapshot, timeline_chat_lists, timeline_chat_collector, timeline_history_loader, timeline_repository, timeline_swipe_executor, timeline_dismiss_store, timeline_native_row, timeline_controller, timeline_home_overlay, timeline_read_test, timeline_snapshot_test):
    check(required.is_file(), f"Required Timeline core source/test is missing: {required.name}")

# Chat-level DotLine exclusion is separate from per-message swipe dismissal.
dismiss_store_source = (timeline_dir / "DotTimelineDismissStore.java").read_text(encoding="utf-8")
repository_source = timeline_repository.read_text(encoding="utf-8")
patch_engine_source = (ROOT / "scripts/apply_patches.py").read_text(encoding="utf-8")

player_waveform_dir = ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/player"
player_waveform = player_waveform_dir / "DotAudioWaveform.java"
player_analyzer = player_waveform_dir / "DotAudioWaveformAnalyzer.java"
check(player_waveform.is_file(), "Dot square-cell music waveform renderer is missing")
check(player_analyzer.is_file(), "PCM music waveform analyzer is missing")
if player_waveform.is_file():
    waveform_source = player_waveform.read_text(encoding="utf-8")
    compact_renderer = waveform_source.split("public static void draw (", 1)[0]
    check("drawProgressDots" in compact_renderer
          and "final int count = 96" in compact_renderer
          and "canvas.drawRect" in compact_renderer
          and "samples" not in compact_renderer
          and "cursorProgress" not in compact_renderer,
          "Compact player progress renderer must draw 96 equal square dots without PCM waveform samples or cursor")
    check("canvas.drawRect" in waveform_source and "canvas.drawCircle" not in waveform_source,
          "Music waveform must use crisp rectangular geometry, not circular dots")
    check("canvas.drawRect(x, centerY - height * 0.5f" in waveform_source
          and "for (int row = 0; row < rows" not in waveform_source
          and "maxHeight - minHeight" in waveform_source,
          "Music waveform must use one amplitude-scaled vertical bar per sample, matching voice waveform language")
    check("cursorProgress" in waveform_source and "readyStart" in waveform_source,
          "Music waveform must preserve seek cursor and downloaded-range visualization")
if player_analyzer.is_file():
    analyzer_source = player_analyzer.read_text(encoding="utf-8")
    for token in ("MediaExtractor", "MediaCodec", "ENCODING_PCM_16BIT", "Math.sqrt(energy[i] / framesInBin[i])",
                  "dot-audio-waveforms", "Thread.currentThread().isInterrupted()"):
        check(token in analyzer_source, f"PCM waveform analyzer is missing required behavior: {token}")
    check("MediaCodec.createDecoderByType(mime)" in analyzer_source
          and "decoder.configure(inputFormat, null, null, 0)" in analyzer_source
          and "decoder.queueInputBuffer" in analyzer_source
          and "decoder.releaseOutputBuffer(outputIndex, false)" in analyzer_source,
          "PCM analyzer must configure, feed, drain and release the audio decoder")
    check("availablePrefixBytes" in analyzer_source
          and "extractor.setDataSource(sourceStream.getFD(), 0L, boundedLength)" in analyzer_source
          and "PARTIAL_DECODE_TIMEOUT_MS" in analyzer_source
          and "COMPLETE_DECODE_TIMEOUT_MS" in analyzer_source
          and "dequeueInputBuffer(1000L)" in analyzer_source
          and "dequeueOutputBuffer(info, 1000L)" in analyzer_source,
          "Waveform analyzer must decode contiguous downloaded prefixes with bounded waits and a deadline")
    check("attempt < 4" not in analyzer_source and "Thread.sleep(350L)" not in analyzer_source,
          "Waveform analysis must not repeat full-file timeout retries")
    check("info.offset" in analyzer_source and "info.size" in analyzer_source
          and "framesInBin[bin]++" in analyzer_source
          and "maxRms <= 0.000001" in analyzer_source,
          "PCM analyzer must respect codec buffer bounds, aggregate real frames and reject silent input")
    check("samples != null && samples.length == 96" in patch_engine_source
          and "dotWaveformAvailableBytes" in patch_engine_source
          and "dotWaveformComplete" in patch_engine_source,
          "Waveform result must be guarded by track identity and downloaded-prefix revision")
    check("file.local.downloadedPrefixSize" in patch_engine_source
          and "item.getTrackFile().local.downloadedPrefixSize" in patch_engine_source
          and "readableBytes <= dotWaveformAvailableBytes + 262144L" in patch_engine_source
          and "Keep the last valid waveform visible" in patch_engine_source,
          "Waveform must progressively analyze available download prefixes without blanking the last result")
    check("dotWaveformTask = null;" in patch_engine_source
          and "dotWaveformPath = null;" in patch_engine_source,
          "Waveform task lifecycle must release completed tasks and clear track state")
    check("requestId == dotWaveformRequestId && path.equals(dotWaveformPath)" in patch_engine_source,
          "Late waveform results must be rejected after track changes or newer requests")
    check("menu_btn_dot_speed" in patch_engine_source
          and "menu.addView(pipButton);" in patch_engine_source
          and "menu.addView(dotPlaybackSpeedButton);" in patch_engine_source
          and "dotPlaybackSpeedButton.setBackgroundResource(R.drawable.bg_btn_header_light)" in patch_engine_source
          and "Screen.dp(49f)" in patch_engine_source
          and "cellView.cycleDotPlaybackSpeed()" in patch_engine_source,
          "Video speed control must sit in the native header beside PiP with matching button dimensions and background")
    check("drawVideoSpeed(c, getMeasuredWidth())" not in patch_engine_source,
          "Video speed control must no longer float over the video surface")
    check("shouldApplyPlayerMargin ()" in patch_engine_source
          and "params.topMargin = inset;" in patch_engine_source
          and "mainWrap.setTranslationY(0f);" in patch_engine_source,
          "All Chats must reserve the mini-player's full top inset through layout rather than a covering translation")
    home_overlay_source = (ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/ui/DotTimelineHomeOverlay.java").read_text(encoding="utf-8")
    check("private int playerInset;" in home_overlay_source
          and "params.topMargin = selected ? 0 : playerInset;" in home_overlay_source
          and "applyNativePlayerInset();" in home_overlay_source
          and "nativeMainWrap.setTranslationY(0f);" in home_overlay_source,
          "All Chats must restore the saved player inset after switching away from DotLine")
header_filling_source = source("app/src/main/java/org/thunderdog/challegram/navigation/HeaderFilling.java")
for header_anchor, description in (
    ("    if (seekFactor != 0f) {", "compact player legacy progress bar"),
    ("    drawOngoingAudio(c, playerTop, rectWidth, playerBottom);", "compact player audio drawing path")
):
    check(header_filling_source.count(header_anchor) == 1,
          f"Pinned HeaderFilling anchor changed or is ambiguous: {description}")
check("DotAudioWaveform.drawProgressDots(" in patch_engine_source
      and "ColorId.seekDone" in patch_engine_source,
      "Compact player must use the same fixed Dot progress cells with the red played color")
player_controller_source = source("app/src/main/java/org/thunderdog/challegram/ui/PlaybackController.java")
for player_anchor, description in (
    ("    requestFiles(false);\n    }\n\n    private void requestFiles", "current-track waveform request"),
    ("    private float bufferingFactor;\n    private BoolAnimator bufferAnimator;", "CoverView waveform state insertion"),
    ("      final int seekStroke = Screen.dp(2f);", "native seekbar drawing replacement"),
    ("      c.drawCircle(seekCenterX, seekY, Screen.dp(6f) + Screen.dp(4f) * seekDesireFactor", "native circular seek thumb replacement"),
    ("    if (currentItem != null && file.id == currentItem.getTrackFile().id) {\n      coverView.setFileProgress(TD.getFileOffsetProgress(file), TD.getFilePrefixProgress(file), true);\n    }", "download-completion waveform request")
):
    check(player_controller_source.count(player_anchor) == 1,
          f"Pinned PlaybackController anchor changed or is ambiguous: {description}")
check("DotAudioWaveformAnalyzer.request" in patch_engine_source
      and "DotAudioWaveform.draw(" in patch_engine_source
      and "DotAudioWaveformAnalyzer.java" in patch_engine_source,
      "Native music player must request real PCM analysis and install the Dot renderer")

jalali_formatter_source = (ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/util/DotJalaliDate.java").read_text(encoding="utf-8")
check("DotJalaliDate.format(getComparingDate()" in patch_engine_source
      and "DotJalaliDate.format(unit.toSeconds(unixTime)" in patch_engine_source
      and "getDateRange (long timeStart" in patch_engine_source
      and "getUntilDate (long unixTime" in patch_engine_source
      and "formatMonthYear" in patch_engine_source
      and "ThemeId.DOT_DARK" in patch_engine_source
      and "ThemeId.DOT_LIGHT" in patch_engine_source,
      "Jalali display coverage and Dot theme preview mapping must be present in the patch engine")
check("gregorianToJalali" in jalali_formatter_source
      and "GregorianCalendar(TimeZone.getDefault())" in jalali_formatter_source
      and '"Farvardin"' in jalali_formatter_source
      and "android.icu" not in jalali_formatter_source
      and "PersianCalendar" not in jalali_formatter_source
      and "formatMonthYear" in jalali_formatter_source
      and "return fallback;" in jalali_formatter_source,
      "Jalali formatter must use standalone API-independent arithmetic, English transliterated month names, local timezone, and safe fallback")
jalali_test = ROOT / "tests/jalali/DotJalaliDateTest.java"
check(jalali_test.is_file(), "Standalone Jalali conversion test is missing")
if jalali_test.is_file():
    try:
        with tempfile.TemporaryDirectory(prefix="dot-jalali-test-") as output_dir:
            subprocess.run(
                ["javac", "-d", output_dir,
                 str(ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/util/DotJalaliDate.java"),
                 str(jalali_test)],
                check=True, capture_output=True, text=True
            )
            result = subprocess.run(
                ["java", "-cp", output_dir, "org.thunderdog.challegram.util.DotJalaliDateTest"],
                check=True, capture_output=True, text=True
            )
            print(result.stdout.strip())
    except (OSError, subprocess.CalledProcessError) as exc:
        detail = f"Standalone Jalali conversion test failed: {exc}"
        if isinstance(exc, subprocess.CalledProcessError):
            detail += f"; stdout={exc.stdout!r}; stderr={exc.stderr!r}"
        errors.append(detail)
check("TimeUnit.SECONDS.toMillis(unixSeconds)" in jalali_formatter_source
      and "msg.date" not in jalali_formatter_source,
      "Persian date formatter must convert a display timestamp without mutating TDLib message data")
check("loadHiddenChats()" in dismiss_store_source and "setChatHidden(long chatId, boolean hidden)" in dismiss_store_source,
      "Per-chat DotLine exclusion must be persisted locally")
check("hiddenChatIds.contains(chat.id)" in repository_source
      and "setChatDismissedForAccount" in repository_source,
      "Repository must filter excluded chats and update the active account immediately")
for token in ("more_btn_dotLineToggle", "Delete from DotLine", "Add to DotLine",
              "toggleDotLineExclusion", "DotTimelineRepository.setChatDismissedForAccount"):
    check(token in patch_engine_source, f"Profile menu integration patch missing: {token}")
check("tdlib.accountId()" in patch_engine_source and "tdlib.id()" not in patch_engine_source,
      "Profile menu must use the pinned Telegram X accountId() API")
check("repository.tdlib.accountId() == accountId" in repository_source
      and "repository.tdlib.id()" not in repository_source,
      "Active Timeline repositories must match the correct Telegram account API")
check(r"case Mode.SUPERGROUP:\n      case Mode.CHANNEL:\n      case Mode.GROUP:" in patch_engine_source,
      "Profile menu patch must target the pinned group/channel switch order")
# All user-facing DotLine copy must be English, and the section divider must stay subtle.
timeline_text_sources = list(timeline_dir.glob("*.java")) + [timeline_controller, timeline_home_overlay]
for text_source in timeline_text_sources:
    if text_source.is_file():
        check(not re.search(r"[\u0600-\u06FF]", text_source.read_text(encoding="utf-8")),
              f"Persian text remains in DotLine source: {text_source.name}")
if timeline_native_row.is_file():
    native_row_copy = timeline_native_row.read_text(encoding="utf-8")
    check('groupTitle.setText("GROUP  /  " + chat.title);' in native_row_copy,
          "Group section label must be English")
    check('setContentDescription("Open message; hold to preview");' in native_row_copy,
          "Timeline message accessibility text must be English")
    check("sectionDivider.setBackgroundColor(Theme.getColor(ColorId.separator));" in native_row_copy
          and "themeProvider.addThemeBackgroundColorListener(this, ColorId.background);" in native_row_copy
          and "themeProvider.addThemeBackgroundColorListener(sectionDivider, ColorId.separator);" in native_row_copy
          and "themeProvider.removeThemeListenerByTarget(this);" in native_row_copy
          and "themeProvider.removeThemeListenerByTarget(sectionDivider);" in native_row_copy
          and "themeProvider.removeThemeListenerByTarget(groupTitle);" in native_row_copy
          and "protected void onAttachedToWindow()" in native_row_copy
          and "protected void onDetachedFromWindow()" in native_row_copy
          and "ViewGroup.LayoutParams.MATCH_PARENT, 1);" in native_row_copy,
          "Timeline section divider must remain a one-pixel, theme-aware hairline with bounded listeners")

if timeline_controller.is_file() and timeline_home_overlay.is_file():
    controller_theme_source = timeline_controller.read_text(encoding="utf-8")
    home_theme_source = timeline_home_overlay.read_text(encoding="utf-8")
    for token in (
        "Theme.getColor(ColorId.background)",
        "Theme.getColor(ColorId.text)",
        "Theme.getColor(ColorId.textLight)",
        "Theme.getColor(ColorId.textNegative)",
        "onThemeColorsChanged",
        "setThemeRefreshListener",
    ):
        check(token in controller_theme_source,
              f"DotLine screen theme binding is missing: {token}")
    for token in (
        "Theme.getColor(ColorId.filling)",
        "Theme.getColor(ColorId.fillingPressed)",
        "Theme.getColor(ColorId.separator)",
        "Theme.getColor(ColorId.textLight)",
        "refreshThemeColors",
    ):
        check(token in home_theme_source,
              f"DotLine Dock theme binding is missing: {token}")
    for source_text, label in (
        (controller_theme_source, "DotTimelineController"),
        (home_theme_source, "DotTimelineHomeOverlay"),
        (native_row_copy if timeline_native_row.is_file() else "", "DotTimelineNativeMessageRow"),
    ):
        check(not re.search(r"0x[0-9a-fA-F]{6,8}|Color\.(BLACK|WHITE)", source_text),
              f"{label} still contains fixed appearance colors")

# Timeline message rows must use Telegram X's native TGMessage/MessageView renderer,
# while the Timeline host remains outside chat open/read tracking.
if timeline_controller.is_file() and timeline_native_row.is_file():
    controller_source = timeline_controller.read_text(encoding="utf-8")
    native_row_source = timeline_native_row.read_text(encoding="utf-8")
    check('newMessagesIndicator.setText("[" + pendingNewMessageCount + "] new message"' in controller_source,
          "DotLine floating new-message count must use bracket typography")
    for token in (
        "new DotTimelineNativeMessageRow(",
        "holder.row.bind(entry, chat, message, availableWidth",
        "holder.row.attachNativeMessageView()",
        "holder.row.detachNativeMessageView()",
        "holder.row.dispose()",
        "DiffUtil.calculateDiff",
        "tdlib.ui().openMessage(DotTimelineController.this, clickedMessage, null)",
    ):
        check(token in controller_source, f"Timeline native row host contract missing: {token}")
    for token in (
        "TGMessage.valueOf(renderManager, message, chat, null",
        "parsed.mergeWith(null, true)",
        "parsed.clearTimelineDateBadge()",
        "parsed.buildLayout(width)",
        "MessagesHolder.create(",
        "MessagesHolder.TYPE_MESSAGE_COMPLEX_MEDIA",
        "MessagesHolder.TYPE_MESSAGE_VIEW_GROUP",
        "MessagesHolder.TYPE_MESSAGE_MEDIA",
        "message.needComplexReceiver()",
        "message instanceof TGMessageMedia",
        "message.needImageReceiver()",
        "MessageViewGroup",
        "MessageView",
        "configureForTimelineRendering(chat)",
        "configuredChatType != chatType",
        "configuredIsChannel != isChannel",
        "TdApi.ChatTypeSupergroup.CONSTRUCTOR",
        "destroyForTimelineRendering()",
        "setPreviewChatId(null, entry.chatId, null",
        "return 350L",
        "setSectionDividerBefore",
        "removeThemeListenerByTarget(group.getMessageView())",
        "removeThemeListenerByTarget(group.getOverlayView())",
        "touchLayer.setNativeTarget(nativeMessageView)",
        "target.dispatchTouchEvent(forwarded)",
        "layerLocation[0] - targetLocation[0]",
        "nativeHandledOnUp = nativeHandled",
        "if (!nativeHandledOnUp && clickListener != null)",
        "setNativeTarget(null)",
    ):
        check(token in native_row_source, f"Native Telegram X message renderer contract missing: {token}")
    check("attachViewportToRecyclerView" not in controller_source
          and "new TdApi.ViewMessages" not in controller_source,
          "Timeline host must not attach native chat viewport read tracking")
    check("tdlib.openChat(" not in native_row_source
          and "attachViewportToRecyclerView" not in native_row_source
          and "new TdApi.ViewMessages" not in native_row_source,
          "Native Timeline rendering context must not open a chat or attach a read viewport")
    check("getThumbImageFile(" not in native_row_source
          and "downloadAutomatically(" not in native_row_source,
          "Native Timeline renderer must not bypass TGX media receiver download policy")

    media_view_source = source("app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java")
    media_item_source = source("app/src/main/java/org/thunderdog/challegram/mediaview/data/MediaItem.java")
    loader_source = source("app/src/main/java/org/thunderdog/challegram/component/chat/MessagesLoader.java")
    check("public static void openWithStack (ViewController<?> context, MediaStack stack, String caption, MediaCollectorDelegate delegate, boolean forceThumbs)" in media_view_source,
          "Pinned TGX native fullscreen media API changed")
    check("public static MediaItem valueOf (BaseActivity context, Tdlib tdlib, TdApi.Message msg)" in media_item_source,
          "Pinned TGX message-to-MediaItem factory changed")
    check("public boolean isViewOnce ()" in media_item_source
          and "TdApi.MessageSelfDestructTypeImmediately.CONSTRUCTOR" in media_item_source
          and "new TdApi.OpenMessageContent(msg.chatId, msg.id)" in media_item_source,
          "Pinned TGX view-once media consumption lifecycle changed")
    check("item.viewContent(true)" in media_view_source
          and "public void onActivityPause ()" in media_view_source
          and "public void destroy ()" in media_view_source,
          "Pinned TGX fullscreen viewer must retain view-once consumption on pause and close")
    check("if (manager.readMessagesDisabled())" in loader_source
          and "return new TdApi.MessageSourceHistoryPreview();" in loader_source,
          "Pinned TGX history-preview source for read-disabled rendering changed")
if all(path.is_file() for path in (timeline_planner, timeline_snapshot, timeline_read_test, timeline_snapshot_test)):
    try:
        with tempfile.TemporaryDirectory(prefix="dot-timeline-core-") as output_dir:
            # DotTimelineSnapshot reads the TDLib mediaAlbumId field. Supply a
            # tiny test-only API stub so these pure Java tests stay independent
            # of Gradle and the generated TDLib Java sources.
            stub_dir = Path(output_dir) / "stubs/org/drinkless/tdlib"
            stub_dir.mkdir(parents=True, exist_ok=True)
            tdlib_stub = stub_dir / "TdApi.java"
            tdlib_stub.write_text(
                "package org.drinkless.tdlib; "
                "public final class TdApi { "
                "public static final class Message { public long mediaAlbumId; } }",
                encoding="utf-8",
            )
            subprocess.run(
                ["javac", "-d", output_dir, str(tdlib_stub), str(timeline_planner),
                 str(timeline_read_test), str(timeline_snapshot), str(timeline_snapshot_test)],
                check=True, capture_output=True, text=True
            )
            for test_class, expected in (
                ("DotTimelineReadPlanTest", "9 scenarios passed"),
                ("DotTimelineSnapshotTest", "6 scenarios passed"),
            ):
                result = subprocess.run(
                    ["java", "-cp", output_dir,
                     f"org.thunderdog.challegram.component.timeline.{test_class}"],
                    check=True, capture_output=True, text=True
                )
                check(expected in result.stdout, f"{test_class} scenarios did not all pass")
    except (OSError, subprocess.CalledProcessError) as exc:
        errors.append(f"Dot Timeline core test failed: {exc}; stdout={getattr(exc, 'stdout', '')}; stderr={getattr(exc, 'stderr', '')}")
check("if: github.event_name == 'workflow_dispatch'" in build
      and re.search(r"(?m)^  workflow_dispatch:\s*$", build) is not None
      and not re.search(r"(?m)^  (push|pull_request|schedule):\s*$", build),
      "APK build workflow must be manual-only; repository pushes must never start a build")
check("Run Timeline source and core preflight before build" in build
      and "python3 -m compileall -q scripts" in build
      and "scripts/preflight.py TGX" in build,
      "APK job must rerun the complete preflight before any build steps")
check("contents: write" in build and "gh release create" in build
      and "upload/Telegram-Dot.apk.sha256" in build,
      "Build must create a private direct-download APK release with a verifiable checksum")
check("inputs.publish_release == true" in build
      and "default: false" in build,
      "Manual workflow must default to a non-publishing test build; release publication requires explicit opt-in")

# The final APK must be structurally validated before it can be published.
for token in (
    "find app/build/outputs/apk/latestUniversal/debug",
    "Expected exactly one Telegram Dot universal debug APK",
    "unzip -t",
    '$ZIPALIGN" -c -v 4',
    '$AAPT" dump badging',
    "org.telegramx.nothing",
    "EXPECTED_VERSION_CODE",
    "targetSdkVersion:",
    "AndroidManifest.xml",
    "resources.arsc",
    "grep -q '^classes'",
    "grep -q '^lib/'",
):
    check(token in build, f"APK validation workflow is missing required check: {token}")
check("find app/build/outputs -name '*.apk' | head -n 1" not in build,
      "APK selection must not choose an arbitrary first APK")

check("scripts/install_assets.py" in build, "Dot icon installer is not called by build workflow")
check("scripts/apply_patches.py" in build, "Scoped TGX patch script is not called by build workflow")
check("scripts/install_sounds.py" in build, "Dot sound installer is not called by build workflow")
motion_spec = ROOT / "assets/motion/MOTION_LANGUAGE.md"
check(motion_spec.is_file(), "Dot Motion Language specification is missing")
motion_text = motion_spec.read_text(encoding="utf-8") if motion_spec.is_file() else ""
for token in ("## Timing tokens", "## Easing and movement", "## Interaction rules",
              "## Accessibility and performance", "## Haptics", "Pinned-source audit",
              "SendButton", "No Dot-specific haptic was added"):
    check(token in motion_text, f"Dot Motion Language is missing required motion/haptic rule: {token}")
motion_patches = (ROOT / "scripts/apply_patches.py").read_text(encoding="utf-8")
for token in ("MotionEvent.ACTION_DOWN", "MotionEvent.ACTION_UP", "MotionEvent.ACTION_CANCEL",
              "scaleX(0.96f)", "scaleY(0.96f)", "scaleX(1f)", "scaleY(1f)",
              "setDuration(100L)", "setDuration(120L)", "animate().cancel()",
              "DecelerateInterpolator"):
    check(token in motion_patches, f"SendButton Dot press motion patch is missing: {token}")
for token in ("VoiceVideoButtonView.java", "scaleX(0.96f)", "scaleY(0.96f)",
              "scaleX(1f)", "scaleY(1f)", "MotionEvent.ACTION_DOWN",
              "MotionEvent.ACTION_UP", "MotionEvent.ACTION_CANCEL"):
    check(token in motion_patches, f"Voice/video control Dot press feedback patch is missing: {token}")
check("DotTimelineReadPlan.java" in build, "Dot Timeline read planner is not installed by build workflow")
check("DotTimelineSnapshot.java" in build, "Dot Timeline snapshot model is not installed by build workflow")
check("DotTimelineChatListSource.java" in build, "Dot Timeline chat-list source is not installed by build workflow")
check("DotTimelineChatCollector.java" in build, "Dot Timeline chat collector is not installed by build workflow")
check("DotTimelineUnreadHistoryLoader.java" in build, "Dot Timeline unread history loader is not installed by build workflow")
check("DotTimelineRepository.java" in build, "Dot Timeline repository is not installed by build workflow")
check("DotTimelineSwipeReadExecutor.java" in build, "Dot Timeline Swipe-Read executor is not installed by build workflow")
check("DotTimelineDismissStore.java" in build, "Dot Timeline persistent Dismiss store is not installed by build workflow")
check("DotTimelineController.java" in build, "Dot Timeline independent screen is not installed by build workflow")
check("DotTimelineHomeOverlay.java" in build, "Dot Timeline home overlay is not installed by build workflow")
check("overlay_renderer" in (ROOT / "scripts/apply_patches.py").read_text(encoding="utf-8")
      and "shutil.copy2(overlay_renderer, renderer_destination)" in (ROOT / "scripts/apply_patches.py").read_text(encoding="utf-8"),
      "Native Timeline row must be installed by the scoped patch script")

home_overlay_source = timeline_home_overlay.read_text(encoding="utf-8") if timeline_home_overlay.is_file() else ""
check("Timeline" in home_overlay_source and "All Chats" in home_overlay_source
      and "setDotTimelineSelected(selected)" in home_overlay_source,
      "Timeline home overlay must expose tap-only Timeline and All Chats tabs")
check("host.getCustomHeaderCell()" in home_overlay_source
      and "timelineController.getValue()" in home_overlay_source,
      "Timeline home overlay must host the independent screen and manage native header visibility")
timeline_controller_source = timeline_controller.read_text(encoding="utf-8") if timeline_controller.is_file() else ""
patch_source = (ROOT / "scripts/apply_patches.py").read_text(encoding="utf-8")
check("if (dotTimelineReadOnlyRendering || manager == null) return;" in patch_source
      and "if (manager == null) return controller.makeGuessAboutHeight();" in patch_source,
      "Timeline read-only renderer must bypass chat RecyclerView height callbacks and guard a missing layout manager")
check("if (dx > 0f) {\n              performDismiss(swiped, entry);" in timeline_controller_source
      and "else {\n              performSwipeRead(swiped, entry);" in timeline_controller_source,
      "Timeline right swipe must dismiss locally and left swipe must perform native Swipe-Read")
check("private void applySnapshot(List<DotTimelineSnapshot.Entry> nextEntries, boolean complete)" in timeline_controller_source
      and "recyclerView.scrollToPosition(0);" in timeline_controller_source
      and "Keep the repository, snapshot and RecyclerView layout state alive" in timeline_controller_source
      and "layout.scrollToPositionWithOffset(targetPosition, savedAnchorTop);" in timeline_controller_source
      and "if (wasAtBottom)" not in timeline_controller_source
      and 'scrollToTopButton.setText("↓")' in timeline_controller_source
      and 'scrollToTopButton.setContentDescription("Scroll down to the newest messages in DotLine")' in timeline_controller_source
      and "scrollToTopButton.setOnClickListener" in timeline_controller_source
      and "smoothScrollToPosition(adapter.getItemCount() - 1)" in timeline_controller_source
      and "newMessagesAvatar = new FrameLayout(context);" in timeline_controller_source
      and "AvatarView avatar = new AvatarView(context());" in timeline_controller_source
      and "avatar.setChat(tdlib, tdlib.chat(chatId));" in timeline_controller_source
      and "background.setStroke(dp(1), Theme.getColor(ColorId.separator));" in timeline_controller_source
      and "0xffd9ff43" not in timeline_controller_source
      and "0x99d9ff43" not in timeline_controller_source,
      "Timeline must start at the oldest item and show a monochrome new-message jump indicator with the source channel avatar")
check("return maxRadius * 0.5f * (1f - fullScreen);" in patch_source,
      "All Telegram X avatars must share the same rounded-square display radius")
check("DotTimelineHomeOverlay.install(this" in patch_source
      and "setDotTimelineSelected (boolean selected)" in patch_source
      and "if (!selected)" in patch_source
      and "public void onAttachStateChanged" not in patch_source
      and "dotTimelineNavigationAttached" not in patch_source,
      "Pinned TGX MainController patch must use supported focus hooks without overriding final attach-state API")
check("ensureDotTimelineCurrentPageFocused ()" in patch_source
      and "ensureDotTimelineCurrentPageFocused();\\n    if (dotTimelineHomeOverlay != null) dotTimelineHomeOverlay.setHomeVisible(true);" in patch_source,
      "Native All Chats page focus must be restored after returning from Timeline")

check("if (dotTimelineSelected)" in patch_source
      and "View root = getWrapUnchecked();" in patch_source
      and "root.getWidth() > 0" in patch_source
      and "Lang.rtl() ? x >= width - edge : x <= edge" in patch_source,
      "Timeline drawer gesture must use the actual root width and remain limited to the RTL-aware screen edge")



timeline_controller_source = timeline_controller.read_text(encoding="utf-8") if timeline_controller.is_file() else ""
timeline_home_overlay_source = timeline_home_overlay.read_text(encoding="utf-8") if timeline_home_overlay.is_file() else ""
check("extends ViewController<Void>" in timeline_controller_source
      and "new DotTimelineRepository(tdlib" in timeline_controller_source
      and "public int getId()" in timeline_controller_source
      and "return R.id.controller_main;" in timeline_controller_source,
      "Timeline screen must be a native TGX ViewController with its required host identity")
controller_create_start = timeline_controller_source.find("protected View onCreateView")
controller_lazy_start = timeline_controller_source.find("public void setTimelineActive")
check(controller_create_start >= 0 and controller_lazy_start > controller_create_start
      and "repository.start(" not in timeline_controller_source[controller_create_start:controller_lazy_start],
      "Timeline unread collection must not start before the Timeline tab is selected")
check("timelineController.setTimelineActive(selected)" in timeline_home_overlay_source
      and "repositoryGeneration != generation" in timeline_controller_source
      and "repository.close()" in timeline_controller_source,
      "Timeline collection must follow tab visibility and reject stale callbacks")
check("dotTimelineHomeOverlay.destroy();" in patch_source
      and "dotTimelineHomeOverlay = null;" in patch_source,
      "MainController must dispose the Timeline overlay before its own destruction")
check("setPreviewChatId(null, entry.chatId, null" in timeline_native_row.read_text(encoding="utf-8")
      and "getLongPressDuration()" in timeline_native_row.read_text(encoding="utf-8")
      and "return 350L" in timeline_native_row.read_text(encoding="utf-8"),
      "Timeline rows must retain native Telegram X chat preview with shortened long-press")
check("tdlib.ui().openMessage(DotTimelineController.this, clickedMessage, null)" in timeline_controller_source,
      "Timeline tap must open the exact native Telegram message")
check("if (dx > 0f) {\n              performDismiss(swiped, entry);\n            } else {\n              performSwipeRead(swiped, entry);" in timeline_controller_source,
      "Timeline must map right swipe to local Dismiss and left swipe to native Swipe-Read")
check("nextEntryKeys.contains(candidate.chatId + \":\" + candidate.messageId)" in timeline_controller_source
      and "findLastVisibleItemPosition()" in timeline_controller_source
      and "Anchor to the first still-visible message that survives" in timeline_controller_source,
      "Swipe-Read must preserve the viewport using a surviving visible message anchor")
check("currentRepository.dismiss(entry.chatId, entry.messageId)" in timeline_controller_source
      and "withEndAction" not in timeline_controller_source.split("private void performDismiss", 1)[-1].split("private boolean isRowStillBoundTo", 1)[0],
      "Dismiss must be queued before its animation so a fast tab switch cannot lose the action")
check("isRowStillBoundTo(row, entry)" in timeline_controller_source
      and "current.chatId == entry.chatId && current.messageId == entry.messageId" in timeline_controller_source,
      "Late Swipe-Read failures must not animate a recycled row now showing another message")
check("case FIRST_MESSAGE_IN_CHAT:" in timeline_controller_source
      and "case ONLY_THIS_MESSAGE:" in timeline_controller_source
      and "case THIS_AND_OLDER_MESSAGES:" in timeline_controller_source,
      "Swipe-Read must distinguish first-message, single-message and read-through outcomes")
check("boolean drawerEdge = Lang.rtl()" in timeline_controller_source
      and "downX >= rv.getWidth() - edge" in timeline_controller_source
      and "downX <= edge" in timeline_controller_source,
      "Timeline row swipes must not conflict with the native drawer edge")
check("Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.25f" in timeline_controller_source,
      "Timeline must distinguish horizontal swipes from vertical scrolling")
check("case MotionEvent.ACTION_UP:" in timeline_controller_source
      and "case MotionEvent.ACTION_CANCEL:" in timeline_controller_source
      and "if (!horizontal) {\n            target = null;" in timeline_controller_source,
      "Timeline gesture target must be cleared after cancelled or completed non-swipe touches")
check("case MotionEvent.ACTION_POINTER_DOWN:" in timeline_controller_source
      and "rv.getParent() != null" in timeline_controller_source,
      "Timeline must safely handle multi-touch and detached parent edge cases")
check("new RecyclerView" in timeline_controller_source
      and "attachViewportToRecyclerView" not in timeline_controller_source
      and "new TdApi.ViewMessages" not in timeline_controller_source,
      "Timeline UI must not attach native viewport read tracking")
check("DiffUtil.calculateDiff" in timeline_controller_source
      and "diff.dispatchUpdatesTo(this)" in timeline_controller_source,
      "Timeline updates must use stable item diffs instead of resetting the whole list")
check("createdHolders = new HashSet<>()" in timeline_controller_source
      and "createdHolders.add(holder)" in timeline_controller_source,
      "Timeline adapter must track every created native row holder, including pooled holders")
check("void dispose()" in timeline_controller_source
      and "holder.row.dispose()" in timeline_controller_source
      and "createdHolders.clear()" in timeline_controller_source,
      "Timeline adapter must permanently destroy native message rows and their render contexts")
check("recyclerView.setAdapter(null)" in timeline_controller_source
      and "recyclerView.getRecycledViewPool().clear()" in timeline_controller_source
      and "adapter.dispose()" in timeline_controller_source,
      "Timeline controller must detach and clear RecyclerView before disposing native rows")
check("holder.row.detachNativeMessageView()" in timeline_controller_source.split("public void onViewRecycled", 1)[-1].split("@Override", 1)[0],
      "Recycled Timeline rows must detach native media receivers without destroying reusable holders")
check("if (!rowAttached) group.detach();" in timeline_native_row.read_text(encoding="utf-8")
      and "if (!rowAttached) messageView.onDetachedFromRecyclerView();" in timeline_native_row.read_text(encoding="utf-8"),
      "Offscreen native Timeline holders must detach receivers before binding media content")
check("adapter.setActive(active)" in timeline_controller_source
      and "private boolean active;" in timeline_controller_source
      and "notifyItemRangeChanged(0, entries.size())" in timeline_controller_source
      and "holder.itemView.isAttachedToWindow()" in timeline_controller_source
      and "holder.row.attachNativeMessageView();" in timeline_controller_source
      and "holder.row.detachNativeMessageView();" in timeline_controller_source,
      "Native media receivers must pause while Timeline is hidden and native rows must rebind when shown again")
active_lifecycle = timeline_controller_source.split("void setActive(boolean active)", 1)[-1].split("void dispose()", 1)[0]
check("if (!active)" in active_lifecycle and "holder.row.dispose();" in active_lifecycle,
      "Inactive Timeline tab must release native message views and per-row render contexts")
check('groupTitle.setText("GROUP  /  " + chat.title)' in timeline_native_row.read_text(encoding="utf-8")
      and "sectionDivider.setVisibility(visible ? VISIBLE : GONE)" in timeline_native_row.read_text(encoding="utf-8"),
      "Group summary rows must identify their group and separate the channel section subtly")
check("public void clear()" in timeline_native_row.read_text(encoding="utf-8")
      and "touchLayer.clearPreviewChat()" in timeline_native_row.read_text(encoding="utf-8")
      and "destroyRenderContext();" in timeline_native_row.read_text(encoding="utf-8"),
      "Empty recycled rows must clear their old message and preview target")
check("dotTimelineReadOnlyRendering" in patch_source
      and "if (dotTimelineReadOnlyRendering) return false;" in patch_source
      and "dotTimelineReadOnlyRendering || controller.isInForceTouchMode()" in patch_source
      and "loader.setChatForTimelineRendering(chat);" in patch_source
      and "new TdApi.MessageSourceHistoryPreview()" in patch_source
      and "isDotTimelineReadOnlyRendering ()" in patch_source
      and "msg.manager().isDotTimelineReadOnlyRendering()" in patch_source,
      "MessagesManager must force Flat rendering, history-preview mode and Timeline-only long-press behavior")
check("clearTimelineDateBadge ()" in patch_source
      and "flags &= ~FLAG_SHOW_DATE;" in patch_source,
      "Native TGMessage standalone rows must retain their header but suppress repeated date separators")
loader_timeline_patch = patch_source.split("public void setChatForTimelineRendering", 1)[-1].split('}"', 1)[0]
check("new TdApi.MessageSourceHistoryPreview()" in loader_timeline_patch
      and "createViewport(" not in loader_timeline_patch,
      "Timeline loader context must use HistoryPreview without creating any viewport")
loader_cleanup_patch = patch_source.split("public void destroyForTimelineRendering () {\\n    reuse();", 1)[-1].split('}"', 1)[0]
check("recycleMessageViewer();" in loader_cleanup_patch
      and "this.chat = null;" in loader_cleanup_patch
      and "this.messageSource = null;" in loader_cleanup_patch
      and "createViewport(" not in loader_cleanup_patch,
      "Timeline Loader cleanup must release only local state and never create or attach a viewport")
check("destroyForTimelineRendering ()" in patch_source
      and "tdlib.settings().removePinnedMessageDismissListener(this);" in patch_source
      and "loader.destroyForTimelineRendering();" in patch_source
      and "controller.context().removePasscodeListener(this);" in patch_source
      and "tdlib.closeChat(" not in patch_source,
      "Read-only Timeline manager must release listeners and loader state without opening or closing a live chat")
repository_source = timeline_repository.read_text(encoding="utf-8") if timeline_repository.is_file() else ""
check("dismissed.retainAll(stillUnread)" in repository_source
      and "dismissStore.save(dismissed)" in repository_source,
      "Timeline must prune persisted dismissals after a fully complete unread refresh")
check("TdApi.ChatTypeSecret.CONSTRUCTOR" in repository_source
      and "incompleteChatIds.remove(chat.id)" in repository_source
      and "Secret chats use date-based read semantics" in repository_source,
      "Secret chats must be excluded without blocking completeness for supported Timeline chats")

dismiss_store_source = timeline_dismiss_store.read_text(encoding="utf-8") if timeline_dismiss_store.is_file() else ""
check("SharedPreferences" in dismiss_store_source and "KEY_PREFIX" in dismiss_store_source,
      "Timeline Dismiss store must persist locally in SharedPreferences")
check("accountId" in dismiss_store_source and "KEY_PREFIX + accountId" in dismiss_store_source,
      "Timeline Dismiss storage must be isolated by Telegram account")
check("dismissStore.save(dismissed)" in repository_source
      and "dismissed.addAll(dismissStore.load())" in repository_source,
      "Timeline repository must restore and persist local Dismiss entries")


swipe_executor_source = timeline_swipe_executor.read_text(encoding="utf-8") if timeline_swipe_executor.is_file() else ""
check("new TdApi.ViewMessages" in swipe_executor_source
      and "new TdApi.MessageSourceChatList()" in swipe_executor_source,
      "Timeline Swipe-Read must use TDLib's native ViewMessages API with chat-list source")
check("new TdApi.MessageSourceChatList(), true)" in swipe_executor_source,
      "Timeline Swipe-Read must force the explicit user action even when the chat is closed")
check("unreadRangeComplete" in swipe_executor_source and "currentChat.lastReadInboxMessageId" in swipe_executor_source,
      "Timeline Swipe-Read must require a complete range and revalidate the read marker")
check("DotTimelineReadPlan.evaluate" in swipe_executor_source
      and "id <= selectedMessageId" in swipe_executor_source,
      "Timeline Swipe-Read must calculate and send only the selected and older unread messages")
check("public void swipeRead(" in repository_source
      and "swipeReadExecutor.execute(" in repository_source,
      "Timeline repository must expose guarded Swipe-Read for a complete chat history")
check("chatTypeConstructor" in repository_source
      and "chatTypeConstructor == other.chatTypeConstructor" in repository_source,
      "Timeline repository must invalidate cached history when a chat changes type")
check("List<DotTimelineSnapshot.Entry> latestEntries = messagesByChat.get(chatId)" in repository_source
      and "for (DotTimelineSnapshot.Entry entry : latestEntries)" in repository_source,
      "Swipe-Read completion must preserve newer collector updates that arrived while TDLib processed the read")
check("if (!active) {" in repository_source.split("swipeReadExecutor.execute(", 2)[-1],
      "Late Swipe-Read callbacks must be ignored after the Timeline repository closes")
check("if (complete) {" in repository_source
      and "partial chat-list emission is not authoritative" in repository_source,
      "Timeline repository must not prune cached chats from an incomplete chat-list snapshot")
check("tdlib.chat(chatId)" in repository_source
      and "currentChats.add(current)" in repository_source,
      "Timeline repository refresh must re-read current TDLib chat snapshots")



check("new DotTimelineChatCollector(tdlib)" in repository_source
      and "new DotTimelineUnreadHistoryLoader(tdlib)" in repository_source,
      "Timeline repository must compose the chat collector and unread history loader")
check("DotTimelineSnapshot.create(entries, dismissed)" in repository_source,
      "Timeline repository must apply local Dismiss filtering to its merged snapshot")
check("public void dismiss(long chatId, long messageId)" in repository_source,
      "Timeline repository must expose local per-message Dismiss")
check("new TdApi.ViewMessages" not in repository_source
      and "attachViewportToRecyclerView" not in repository_source,
      "Timeline repository must not mark messages read while collecting")


history_loader_source = timeline_history_loader.read_text(encoding="utf-8") if timeline_history_loader.is_file() else ""
td_api_source = source("tdlib/src/main/java/org/drinkless/tdlib/TdApi.java")
check("Specify 0 to get results from exactly the message fromMessageId" in td_api_source
      and "messages are returned in reverse chronological order" in td_api_source,
      "Pinned TDLib GetChatHistory cursor and ordering semantics changed")
check("public GetChatHistory(long chatId, long fromMessageId, int offset, int limit, boolean onlyLocal)" in td_api_source,
      "Pinned TDLib GetChatHistory constructor changed")
check("Pass true to mark as read the specified messages even if the chat is closed." in td_api_source
      and "public ViewMessages(long chatId, long[] messageIds, MessageSource source, boolean forceRead)" in td_api_source,
      "Pinned TDLib ViewMessages forceRead contract changed")

message_list_manager_source = source("app/src/main/java/org/thunderdog/challegram/telegram/MessageListManager.java")
check("new TdApi.GetChatHistory" in message_list_manager_source,
      "Pinned TGX GetChatHistory usage changed")
check("new TdApi.GetChatHistory" in history_loader_source and "lastReadInboxMessageId" in history_loader_source,
      "Timeline unread loader must page history against the inbox read marker")
check("message.isOutgoing" in history_loader_source and "unreadCount" in history_loader_source,
      "Timeline unread loader must validate incoming unread messages against TDLib unreadCount")
check("ChatTypeSecret.CONSTRUCTOR" in history_loader_source,
      "Timeline unread loader must keep unsupported secret chats out of message-id read planning")
check("new TdApi.ViewMessages" not in history_loader_source and "attachViewportToRecyclerView" not in history_loader_source,
      "Timeline history loading must never mark messages read")
check("validateCurrentChatState()" in history_loader_source,
      "Timeline unread loader must reject stale chat read markers/counts")
check("probeOlderHistory()" in history_loader_source
      and "new TdApi.GetChatHistory(chatId, oldestUnreadMessageId, 0, 2, false)" in history_loader_source,
      "Timeline unread loader must determine whether history exists before the unread range")
check("error != null || page == null || page.messages == null" in history_loader_source,
      "A failed or malformed older-history probe must conservatively report that older history may exist")
check("a positive marker alone is not proof that an older message still exists" in history_loader_source
      and "if (readMarker > 0L)" not in history_loader_source,
      "Older-history feedback must be based on actual history, not merely a positive read marker")
check("boolean hasOlderHistory, Failure failure" in history_loader_source
      and "olderHistoryByChat.put(chatId, hasOlderHistory)" in repository_source,
      "Timeline repository must retain the older-history classification for accurate swipe feedback")

check("latestMessageId" in history_loader_source and "current.lastMessage" in history_loader_source,
      "Timeline unread loader must reject snapshots if a newer message arrives mid-fetch")
check("CancellationSignal" in history_loader_source and "cancellationSignal.isCanceled()" in history_loader_source,
      "Timeline unread loader must stop paging when its request is cancelled")
check("requestSignals" in repository_source and "signal.cancel()" in repository_source
      and "historyLoader.load(chat, signal" in repository_source,
      "Timeline repository must cancel obsolete per-chat history requests")



# Validate collector calls against the pinned TGX APIs before any build is allowed.
collector_source = timeline_chat_collector.read_text(encoding="utf-8") if timeline_chat_collector.is_file() else ""
tdlib_chat_list_source = source("app/src/main/java/org/thunderdog/challegram/telegram/TdlibChatList.java")
chat_list_listener_source = source("app/src/main/java/org/thunderdog/challegram/telegram/ChatListListener.java")
chat_folders_listener_source = source("app/src/main/java/org/thunderdog/challegram/telegram/ChatFoldersListener.java")
chat_listener_source = source("app/src/main/java/org/thunderdog/challegram/telegram/ChatListener.java")
tdlib_source = source("app/src/main/java/org/thunderdog/challegram/telegram/Tdlib.java")
tdlib_listeners_source = source("app/src/main/java/org/thunderdog/challegram/telegram/TdlibListeners.java")
td_data_source = source("app/src/main/java/org/thunderdog/challegram/data/TD.java")
tdlib_settings_source = source("app/src/main/java/org/thunderdog/challegram/telegram/TdlibSettingsManager.java")
check("loadAll (" in tdlib_chat_list_source, "Pinned TdlibChatList.loadAll API changed")
check("subscribeToUpdates (" in tdlib_chat_list_source, "Pinned TdlibChatList update subscription API changed")
check("onChatAdded (" in chat_list_listener_source and "onChatListItemChanged (" in chat_list_listener_source,
      "Pinned ChatListListener callbacks changed")
check("onChatFoldersChanged (" in chat_folders_listener_source, "Pinned ChatFoldersListener callback changed")
check("onChatReadInbox (" in chat_listener_source and "onChatTopMessageChanged (" in chat_listener_source,
      "Pinned ChatListener callbacks changed")
check("runOnTdlibThread (" in tdlib_source and "chatList (" in tdlib_source and "chat (long chatId)" in tdlib_source,
      "Pinned Tdlib access APIs changed")
check("chatFolders ()" in tdlib_source and "public boolean isChatListEnabled (TdApi.ChatList chatList)" in tdlib_settings_source,
      "Pinned TGX chat-folder and enabled-list APIs changed")
check("subscribeToChatUpdates (" in tdlib_listeners_source and "subscribeToChatFoldersUpdates (" in tdlib_listeners_source,
      "Pinned TdlibListeners subscription APIs changed")
check("makeChatListKey (" in td_data_source, "Pinned TD chat-list key helper changed")
check("import org.thunderdog.challegram.data.TD;" in collector_source,
      "Timeline collector TD utility import is incorrect")
check("source.loadAll(onChat, onBatchFinished)" in collector_source,
      "Timeline collector must use the pinned incremental chat-list loader")
check("chatIds.size() >= expectedCount" in collector_source,
      "Timeline collector completeness must compare loaded chats with TDLib totals")
check("hasUnreadChats(source.chatList())" in collector_source,
      "Timeline collector must not accept an empty total while TDLib reports unread chats")
check("tdlib.runOnTdlibThread(() -> {" in collector_source,
      "Timeline collector must defer folder-list restarts outside update dispatch")
check("subscribeToChatFoldersUpdates(this)" in collector_source,
      "Timeline collector must observe folder-list changes")
check("subscribeToChatUpdates(chat.id, this)" in collector_source,
      "Timeline collector must observe per-chat unread and top-message changes")
check("default void onChatNoLongerUnread(long chatId)" in collector_source
      and "listener.onChatNoLongerUnread(chat.id)" in collector_source
      and "listener.onChatNoLongerUnread(chatId)" in collector_source,
      "Timeline collector must notify explicit zero-unread transitions without copying every loaded chat")
check("removeChatFromTimeline(chatId)" in repository_source
      and "private void removeChatFromTimeline(long chatId)" in repository_source
      and "activeChats.remove(chatId)" in repository_source
      and "messagesByChat.remove(chatId)" in repository_source,
      "Timeline repository must immediately remove stale rows when a loaded chat becomes fully read")
check("new TdApi.ViewMessages" not in collector_source and "attachViewportToRecyclerView" not in collector_source,
      "Timeline chat collection must never mark messages read through a viewport")


check("app.id=org.telegramx.nothing" in build, "Telegram Dot application id missing from local.properties")
check("app.name=Telegram Dot" in build, "Telegram Dot application name missing from local.properties")
check("keystore.file=keystore.properties" in build, "Fixed keystore.properties indirection missing")
check("scripts/setup.sh" in build, "Official TGX setup step missing")
check("Apply Google Services plugin" in build, "Google Services plugin step missing")
check("PINNED_CERT_SHA256=" in build, "APK signer certificate pin missing")
check(not re.search(r"Focus|DotNavigation|apply_dot_navigation|fix_dot_focus_navigation", build),
      "Removed Focus/navigation code is still referenced by build workflow")

# Verify all workflow inputs exist in the overlay repository.
for rel in sorted(set(re.findall(r'"\$GITHUB_WORKSPACE/([^"]+)"', build))):
    if rel == "upload" or rel.startswith("upload/"):
        continue
    check((ROOT / rel).is_file(), f"Missing workflow input: {rel}")

# Parse and simulate the scoped Java/resource patch list from its source script.
patch_script = ROOT / "scripts/apply_patches.py"
patch_source = patch_script.read_text(encoding="utf-8") if patch_script.is_file() else ""
check("getDotSoundOrFallback" in patch_source, "In-app Dot sound routing patch missing")
check("for patch_index, (filename, old, new) in enumerate(patches, 1)" in patch_source
      and "replacement_count = current.count(new)" in patch_source
      and "patched_sources[filename] = current.replace(old, new, 1)" in patch_source
      and "for filename, content in patched_sources.items()" in patch_source,
      "Scoped patches must validate all anchors in memory, accept exact already-applied replacements, then write TGX files")
check("dot_mech_notify" in patch_source, "Dot notification sound routing patch missing")
check("/raw/dot_mech_notify" in patch_source,
      "Dot notification sound must use a stable resource-name URI, not a numeric resource ID")
for resource_name in ("dot_mech_reaction", "dot_mech_voice_start", "dot_mech_voice_stop"):
    check(resource_name in patch_source, f"Dot interaction sound routing patch missing: {resource_name}")
check("playDotUiSound" in patch_source, "Shared Dot in-app sound playback entry point missing")
# Read the patch declarations as Python AST literals. The patch table may
# grow through patches.extend([...]) and patches.append((...)); a single
# regex over the initial list would silently miss those later declarations.
patches = []
try:
    patch_tree = ast.parse(patch_source)
    for node in patch_tree.body:
        if isinstance(node, ast.Assign) and any(
            isinstance(target, ast.Name) and target.id == "patches"
            for target in node.targets
        ):
            initial = ast.literal_eval(node.value)
            if not isinstance(initial, list):
                raise ValueError("initial patches declaration is not a list")
            patches.extend(initial)
        elif isinstance(node, ast.Expr) and isinstance(node.value, ast.Call):
            call = node.value
            if (isinstance(call.func, ast.Attribute)
                    and isinstance(call.func.value, ast.Name)
                    and call.func.value.id == "patches"
                    and call.func.attr in ("extend", "append")
                    and len(call.args) == 1):
                declared = ast.literal_eval(call.args[0])
                if call.func.attr == "extend":
                    if not isinstance(declared, list):
                        raise ValueError("patches.extend argument is not a list")
                    patches.extend(declared)
                else:
                    patches.append(declared)
    check(isinstance(patches, list) and len(patches) >= 28,
          f"Unexpected workflow patch count: {len(patches)}")
except (SyntaxError, ValueError) as exc:
    errors.append(f"Could not parse patch declarations: {exc}")

# Verify the icon installer copies every declared source asset into a unique resource.
installer = ROOT / "scripts/install_assets.py"
installer_source = installer.read_text(encoding="utf-8") if installer.is_file() else ""
asset_match = re.search(r"ASSETS = \{(.*?)\n\}", installer_source, re.S)
check(asset_match is not None, "Could not locate ASSETS mapping in scripts/install_assets.py")
if asset_match:
    try:
        assets = ast.literal_eval("{" + asset_match.group(1) + "}")
        check(len(assets) >= 21, f"Unexpected icon asset count: {len(assets)}")
        check("dot_mark_monochrome.xml" in assets,
              "Nova monochrome mark is not installed as a shared notification/adaptive icon resource")
        check(len(set(assets.values())) == len(assets), "Duplicate drawable target names")
        for source_name in assets:
            check((ROOT / "assets/icons" / source_name).is_file(),
                  f"Missing installed icon asset: {source_name}")
    except (SyntaxError, ValueError) as exc:
        errors.append(f"Could not parse icon asset mapping: {exc}")

patched_sources: dict[str, str] = {}
for filename, old, new in patches:
    current = patched_sources.get(filename)
    if current is None:
        current = source(filename)
    current = replace_once(current, old, new, f"{filename} patch")
    patched_sources[filename] = current

# Validate the separate typing-indicator patch against the pinned source.
draw_path = "app/src/main/java/org/thunderdog/challegram/tool/DrawAlgorithms.java"
draw = source(draw_path)
check("Replace ProgressComponent with dot-matrix version" in build,
      "Dot-matrix ProgressComponent overlay step is missing")

typing_step = re.search(
    r"- name: Nothing-style sequential typing indicator dots(.*?)(?=\n      - name:|\Z)",
    build,
    re.S,
)
check(typing_step is not None, "Typing indicator step missing")
if typing_step:
    pair = re.search(r'old = ("(?:[^"\\]|\\.)*")\s+new = ("(?:[^"\\]|\\.)*")',
                     typing_step.group(1), re.S)
    check(pair is not None, "Could not parse typing indicator replacement")
    if pair:
        old, new = ast.literal_eval(pair.group(1)), ast.literal_eval(pair.group(2))
        draw = replace_once(draw, old, new, "DrawAlgorithms typing patch")

# Validate remaining workflow anchors that are outside the scoped patch table.
extra_anchors = [
    ("app/src/main/java/org/thunderdog/challegram/util/AppUpdater.java",
     "  public void checkForUpdates () {"),
    ("app/src/main/java/org/thunderdog/challegram/telegram/TdlibSettingsManager.java",
     "pmc.putString(key(DEVICE_TDLIB_VERSION2_KEY, accountId), BuildConfig.TDLIB_VERSION);"),
    ("app/src/main/java/org/thunderdog/challegram/telegram/TdlibSettingsManager.java",
     "BuildConfig.TDLIB_VERSION.equals(getRegisteredDeviceTdlibVersion2(accountId)) &&"),
    ("app/src/main/java/org/thunderdog/challegram/telegram/Tdlib.java",
     "if (TdlibSettingsManager.checkRegisteredDeviceToken(id(), myUserId, deviceToken, otherUserIds, false)) {"),
    ("app/src/main/java/org/thunderdog/challegram/telegram/Tdlib.java",
     '    TDLib.Tag.notifications("Registering device token... accountId:%d", accountId);'),
    ("app/src/main/java/org/thunderdog/challegram/telegram/Tdlib.java",
     '        TDLib.Tag.notifications("Successfully registered device token:%s, accountId:%d, otherUserIdsCount:%d", deviceToken, accountId, otherUserIds.length);'),
    ("app/src/main/java/org/thunderdog/challegram/telegram/Tdlib.java",
     "        if (seconds > 60 && isDebugInstance()) {"),
    ("app/src/google/java/org/thunderdog/challegram/service/FirebaseListenerService.java",
     "import org.thunderdog.challegram.TDLib;"),
    ("app/src/google/java/org/thunderdog/challegram/service/FirebaseListenerService.java",
     "  public void onNewToken (@NonNull String newToken) {\n    PushManagerBridge.onNewToken"),
    ("app/src/google/java/org/thunderdog/challegram/service/FirebaseListenerService.java",
     "    final int ttl = remoteMessage.getTtl();\n    PushManagerBridge.onMessageReceived"),
    ("app/build.gradle.kts",
     'buildConfigField("boolean", "EXPERIMENTAL", config.isExperimentalBuild.toString())'),
    ("version.properties", "version.app="),
]
for filename, anchor in extra_anchors:
    check(source(filename).count(anchor) == 1,
          f"{filename}: expected one additional workflow anchor: {anchor[:70]!r}")

fonts = source("app/src/main/java/org/thunderdog/challegram/tool/Fonts.java")
for anchor in [
    "import android.graphics.Typeface;",
    "  public static Typeface getRobotoRegular () {",
    "  public static Typeface getRobotoBold () {",
    "  public static Typeface getRobotoMedium () {",
    "  public static Typeface getRobotoItalic () {",
]:
    check(fonts.count(anchor) == 1, f"Fonts.java anchor mismatch: {anchor.strip()}")

# Check active icon vectors are well-formed and outline-only. Tick resources are
# intentionally filled squares.
outline_icons = [
    "send", "send_schedule", "mic", "paperclip", "camera", "video", "search", "emoji",
    "gif", "sticker", "keyboard", "chevron_down", "arrow_left",
    "reply", "forward", "pin", "pin_undo", "edit", "delete",
]
for name in outline_icons + ["tick_single", "tick_double"]:
    path = ROOT / "assets/icons" / f"{name}.xml"
    try:
        root = ET.parse(path).getroot()
        check(root.tag == "vector", f"{name}.xml: root is not vector")
        paths = root.findall("path")
        check(bool(paths), f"{name}.xml: no vector paths")
        if name in outline_icons:
            check(all(p.get("{http://schemas.android.com/apk/res/android}fillColor")
                      == "@android:color/transparent" for p in paths),
                  f"{name}.xml: an outline path has a non-transparent fill")
            check(all(p.get("{http://schemas.android.com/apk/res/android}strokeWidth") == "1.75"
                      and p.get("{http://schemas.android.com/apk/res/android}strokeLineCap") == "round"
                      and p.get("{http://schemas.android.com/apk/res/android}strokeLineJoin") == "round"
                      for p in paths),
                  f"{name}.xml: outline family must use 1.75dp round caps and joins")
    except (ET.ParseError, OSError) as exc:
        errors.append(f"{name}.xml: invalid vector XML: {exc}")

# Validate non-build inputs before any APK build is authorized.
setup_script = TGX / "scripts/setup.sh"
check(setup_script.is_file(), "Pinned TGX setup.sh is missing")

google_services = ROOT / "google-services.json"
try:
    json.loads(google_services.read_text(encoding="utf-8"))
    check(True, "google-services.json parses")
except (OSError, json.JSONDecodeError) as exc:
    check(False, f"google-services.json is invalid: {exc}")

font_archive = ROOT / "assets/fonts/IRANSharp-Mobile-Dot.zip"
try:
    with zipfile.ZipFile(font_archive) as archive:
        bad_member = archive.testzip()
        names = archive.namelist()
        check(bad_member is None, f"Font ZIP has a corrupt member: {bad_member}")
        for weight in ("Light", "Regular", "Bold"):
            check(any(name.endswith(f"IRANSharpMobile_{weight}.ttf") for name in names),
                  f"Font ZIP is missing IranSharp {weight}")
except (OSError, zipfile.BadZipFile) as exc:
    check(False, f"Font ZIP is unreadable: {exc}")

launcher = ROOT / "assets/icons/dot_launcher.png"
try:
    data = launcher.read_bytes()
    valid_png = data.startswith(b"\x89PNG\r\n\x1a\n") and len(data) >= 24
    check(valid_png, "Nova launcher source is not a valid PNG")
    if valid_png:
        width, height = struct.unpack(">II", data[16:24])
        check((width, height) == (1536, 1536),
              f"Nova launcher source must remain 1536x1536, got {width}x{height}")
except OSError as exc:
    check(False, f"Nova launcher source missing: {exc}")
else:
    nova_blob_sha = hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()
    check(nova_blob_sha == "1403c3bba54f19e3d04ebdb49258646612d57016",
          "Nova reference image changed; preserve the original 1536x1536 source byte-for-byte")


# Validate the shared monochrome Nova mark used by notifications and themed launcher icons.
mono_mark = ROOT / "assets/icons/dot_mark_monochrome.xml"
try:
    mono_root = ET.parse(mono_mark).getroot()
    check(mono_root.tag == "vector", "Nova monochrome mark must be an Android vector")
    mono_paths = mono_root.findall("path")
    check(len(mono_paths) == 2, "Nova monochrome mark must contain a compact two-part glyph")
    check(all(p.get("{http://schemas.android.com/apk/res/android}fillColor") == "#FFFFFFFF"
              for p in mono_paths),
          "Nova monochrome mark must use solid white paths for Android system surfaces")
    check(not any(p.get("{http://schemas.android.com/apk/res/android}strokeColor") for p in mono_paths),
          "Nova monochrome mark must remain a simple filled silhouette")
except (ET.ParseError, OSError) as exc:
    errors.append(f"Nova monochrome mark is invalid: {exc}")

# Notification small icons have their own compact 24dp viewport; do not reuse
# the 108dp adaptive-launcher layer at status-bar scale.
notification_mark = ROOT / "assets/icons/dot_notification_small.xml"
try:
    notification_root = ET.parse(notification_mark).getroot()
    check(notification_root.tag == "vector", "Notification mark must be an Android vector")
    android_ns = "{http://schemas.android.com/apk/res/android}"
    check(notification_root.get(android_ns + "width") == "24dp"
          and notification_root.get(android_ns + "height") == "24dp"
          and notification_root.get(android_ns + "viewportWidth") == "24"
          and notification_root.get(android_ns + "viewportHeight") == "24",
          "Notification mark must use a compact 24dp viewport")
    notification_paths = notification_root.findall("path")
    check(len(notification_paths) == 2
          and all(path.get(android_ns + "fillColor") == "#FFFFFFFF" for path in notification_paths)
          and not any(path.get(android_ns + "strokeColor") for path in notification_paths),
          "Notification mark must remain a two-part white monochrome silhouette")
except (ET.ParseError, OSError) as exc:
    errors.append(f"Notification small mark is invalid: {exc}")

asset_installer_source = (ROOT / "scripts/install_assets.py").read_text(encoding="utf-8")
check('"dot_notification_small.xml": "dot_notification_small.xml"' in asset_installer_source,
      "Dedicated 24dp notification icon is not installed")

check('dot_mark_monochrome' in build and '/<monochrome/d' not in build,
      "Adaptive launcher must retain Android themed-icon support using the Dot monochrome mark")
check('dot_notification_small' in patch_source,
      "Notification small-icon routing must use the dedicated 24dp Dot mark")

# Both pinned adaptive launcher variants must expose the monochrome layer and
# the workflow must replace its upstream asset rather than deleting the layer.
upstream_mono = '<monochrome android:drawable="@drawable/app_adaptive_fg_monochrome" />'
dot_mono = '<monochrome android:drawable="@drawable/dot_mark_monochrome" />'
for launcher_xml in (
    "app/src/main/res/mipmap-anydpi-v26/app_launcher.xml",
    "app/src/main/res/mipmap-anydpi-v26/app_launcher_round.xml",
):
    launcher_source = source(launcher_xml)
    check(launcher_source.count(upstream_mono) == 1,
          f"{launcher_xml}: expected exactly one upstream monochrome layer")
    check(launcher_source.replace(upstream_mono, dot_mono).count(dot_mono) == 1,
          f"{launcher_xml}: Dot monochrome layer replacement is invalid")

# Verify the fixed keystore certificate before a build can be approved.
pin = re.search(r'PINNED_CERT_SHA256="([A-Fa-f0-9]{64})"', build)
check(pin is not None, "Pinned APK signer SHA-256 is missing")
keystore = ROOT / "debug.keystore"
if pin and keystore.is_file():
    try:
        result = subprocess.run(
            ["keytool", "-exportcert", "-alias", "androiddebugkey",
             "-keystore", str(keystore), "-storepass", "android"],
            check=True, capture_output=True,
        )
        actual = hashlib.sha256(result.stdout).hexdigest().upper()
        check(actual == pin.group(1).upper(),
              f"debug.keystore certificate mismatch: {actual}")
    except (OSError, subprocess.CalledProcessError) as exc:
        check(False, f"Could not verify debug.keystore: {exc}")

sound_installer = ROOT / "scripts/install_sounds.py"
sound_installer_source = sound_installer.read_text(encoding="utf-8") if sound_installer.is_file() else ""
check(sound_installer.is_file(), "Approved WAV installer script missing")
check("tools:keep" in sound_installer_source,
      "Dynamic Dot WAV resources are not protected from resource shrinking")
check("TemporaryDirectory" not in sound_installer_source,
      "Sound installer must not synthesize temporary replacement audio")
check("native Telegram X fallback remains active" in sound_installer_source,
      "Missing approved WAV files must preserve native Telegram X fallback")
check("CORE_SOUND_FAMILY" in sound_installer_source and "core_family_ready" in sound_installer_source,
      "Send/receive/notify WAV installation must remain all-or-none until the approved trio exists")
for sound_name in ("dot-mech-send.wav", "dot-mech-receive.wav", "dot-mech-notify.wav",
                   "dot-mech-reaction.wav", "dot-mech-voice-start.wav", "dot-mech-voice-stop.wav"):
    check(sound_name in sound_installer_source, f"Sound installer role missing: {sound_name}")
check("VOICE_ASSET_ALIASES" in sound_installer_source
      and '"dot-mech-voice-start.wav": "dot-mech-send.wav"' in sound_installer_source
      and '"dot-mech-voice-stop.wav": "dot-mech-receive.wav"' in sound_installer_source,
      "Voice recording cues must reuse the coherent approved send/receive mechanical family")
for resource_name in ("dot_mech_send", "dot_mech_receive", "dot_mech_notify",
                      "dot_mech_reaction", "dot_mech_voice_start", "dot_mech_voice_stop"):
    check(resource_name in patch_source, f"Sound routing patch missing: {resource_name}")
for sound_name in ("dot-mech-send.wav", "dot-mech-receive.wav", "dot-mech-notify.wav",
                   "dot-mech-reaction.wav"):
    if not (ROOT / "assets/sounds" / sound_name).is_file():
        warnings.append(f"Approved WAV source is missing; native Telegram X fallback remains active: {sound_name}")

for stale in (
    "scripts/apply_dot_navigation.py",
    "scripts/fix_dot_focus_navigation.py",
    "overlay/app/src/main/java/org/thunderdog/challegram/component/dialogs/DotFocusDeskView.java",
    "overlay/app/src/main/java/org/thunderdog/challegram/component/dialogs/DotFocusRepository.java",
    "overlay/app/src/main/java/org/thunderdog/challegram/component/dialogs/DotNavigationRepository.java",
    "overlay/app/src/main/java/org/thunderdog/challegram/component/dialogs/DotFocusTrayView.java",
    "overlay/app/src/main/java/org/thunderdog/challegram/component/dialogs/DotBottomNavigationView.java",
):
    check(not (ROOT / stale).exists(), f"Removed Focus/navigation file still exists: {stale}")

# Required overlay sources and fixed app identity inputs.
for rel in [
    "overlay/app/src/main/java/org/thunderdog/challegram/widget/ProgressComponent.java",
    "overlay/app/src/main/java/org/thunderdog/challegram/widget/ProgressComponentView.java",
    "overlay/app/src/main/java/org/thunderdog/challegram/component/timeline/DotTimelineNativeMessageRow.java",
    "overlay/app/src/main/java/org/thunderdog/challegram/util/DotJalaliDate.java",
]:
    check((ROOT / rel).is_file(), f"Missing overlay source: {rel}")

# Execute installers and patches in an isolated scratch tree. The real TGX
# checkout must remain pristine for the later build step, which applies each
# patch exactly once. Only files touched by the patch table are copied.
if not errors and patches:
    try:
        with tempfile.TemporaryDirectory(prefix="dot-timeline-patch-test-") as scratch:
            test_tgx = Path(scratch) / "TGX"
            targets = {filename for filename, _, _ in patches}
            targets.add(draw_path)
            for rel in sorted(targets):
                original = TGX / rel
                if not original.is_file():
                    raise FileNotFoundError(f"Missing patch target in pinned TGX: {rel}")
                destination = test_tgx / rel
                destination.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(original, destination)

            for script_name in ("install_assets.py", "install_sounds.py", "apply_patches.py"):
                subprocess.run(
                    [sys.executable, str(ROOT / "scripts" / script_name)],
                    cwd=test_tgx,
                    check=True,
                    capture_output=True,
                    text=True,
                )

            # Apply the separately-authored typing-indicator replacement in scratch only.
            if typing_step:
                pair = re.search(r'old = ("(?:[^"\\]|\\.)*")\s+new = ("(?:[^"\\]|\\.)*")',
                                 typing_step.group(1), re.S)
                if pair:
                    typing_old, typing_new = ast.literal_eval(pair.group(1)), ast.literal_eval(pair.group(2))
                    typing_file = test_tgx / draw_path
                    typing_text = typing_file.read_text(encoding="utf-8")
                    count = typing_text.count(typing_old)
                    check(count == 1, f"Typing patch execution expected one anchor, found {count}")
                    if count == 1:
                        typing_file.write_text(typing_text.replace(typing_old, typing_new, 1), encoding="utf-8")

            voice_button_source = (test_tgx / "app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java").read_text(encoding="utf-8")
            for token in ("animate().scaleX(0.96f).scaleY(0.96f)",
                          "animate().scaleX(1f).scaleY(1f)",
                          "MotionEvent.ACTION_DOWN", "MotionEvent.ACTION_UP",
                          "MotionEvent.ACTION_CANCEL"):
                check(token in voice_button_source,
                      f"Voice/video press motion was not installed correctly: {token}")

            # Apply the ProgressComponent overlay exactly as the build workflow does.
            for rel in (
                "widget/ProgressComponent.java",
                "widget/ProgressComponentView.java",
            ):
                src = ROOT / "overlay/app/src/main/java/org/thunderdog/challegram" / rel
                dst = test_tgx / "app/src/main/java/org/thunderdog/challegram" / rel
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(src, dst)

            # A second pass must be a no-op; this guards against the exact
            # duplicate-injection failure that previously escaped preflight.
            subprocess.run(
                [sys.executable, str(ROOT / "scripts" / "apply_patches.py")],
                cwd=test_tgx,
                check=True,
                capture_output=True,
                text=True,
            )

            expected = [
                ("app/src/main/java/org/thunderdog/challegram/component/timeline/DotTimelineNativeMessageRow.java", "TGMessage.valueOf(renderManager, message, chat, null"),
                ("app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java", "configureForTimelineRendering (TdApi.Chat chat)"),
                ("app/src/main/java/org/thunderdog/challegram/component/chat/MessagesManager.java", "dotTimelineReadOnlyRendering || controller.isInForceTouchMode()"),
                ("app/src/main/java/org/thunderdog/challegram/data/TGMessage.java", "clearTimelineDateBadge ()"),
                ("app/src/main/java/org/thunderdog/challegram/data/TGMessage.java", "DotJalaliDate.format(getComparingDate()"),
                ("app/src/main/java/org/thunderdog/challegram/util/DotJalaliDate.java", "gregorianToJalali"),
                ("app/src/main/java/org/thunderdog/challegram/component/chat/MessagesLoader.java", "setChatForTimelineRendering (@Nullable TdApi.Chat chat)"),
                ("app/src/main/java/org/thunderdog/challegram/component/chat/MessagesLoader.java", "destroyForTimelineRendering ()"),
                ("app/src/main/java/org/thunderdog/challegram/component/chat/VoiceVideoButtonView.java",
                 "dot_baseline_msg_video_24"),
                ("app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
                 "ColorId.fillingPressed"),
                ("app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
                 "PorterDuffPaint.get(ColorId.icon)"),
                ("app/src/main/java/org/thunderdog/challegram/widget/SendButton.java",
                 "final int inactiveColor = ColorUtils.color((int) (255f * editScaleFactor), Theme.getColor(ColorId.icon));"),
                ("app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
                 "dot_baseline_camera_26"),
                ("app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java",
                 "dot_baseline_send_schedule_24"),
                ("app/src/main/java/org/thunderdog/challegram/widget/EmojiLayout.java",
                 "dot_baseline_emoji_24"),
                ("app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java",
                 "dot_baseline_arrow_back_24"),
                ("app/src/main/java/org/thunderdog/challegram/theme/Theme.java",
                 "case ThemeId.DOT_DARK:\n        return ColorId.themeNightBlack"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
                 "DEFAULT_DARK_THEME = ThemeId.DOT_DARK"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
                 "DEFAULT_LIGHT_THEME = ThemeId.DOT_LIGHT"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
                 "case ThemeId.DOT_DARK:\n      case ThemeId.DOT_LIGHT:\n        return themeId;"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
                 "R.string.ThemeDotLight"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
                 "ThemeId.DOT_DARK,"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeManager.java",
                 "ThemeId.DOT_LIGHT"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeSet.java",
                 "return new ThemeDotDark();"),
                ("app/src/main/java/org/thunderdog/challegram/theme/ThemeSet.java",
                 "return new ThemeDotLight();"),
                ("app/src/main/res/values/strings.xml",
                 '<string name="ThemeDotDark">Dot Dark</string>'),
                 ("app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java", "dot_baseline_reply_24"),
                 ("app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java", "dot_baseline_forward_24"),
                 ("app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java", "dot_baseline_pin_24"),
                 ("app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java", "dot_baseline_pin_undo_24"),
                 ("app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java", "dot_baseline_edit_24"),
                 ("app/src/main/java/org/thunderdog/challegram/component/chat/MessageView.java", "dot_baseline_delete_24"),
                 ("app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java", "dot_baseline_reply_24"),
                 ("app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java", "dot_baseline_edit_24"),
                 ("app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java", "dot_baseline_delete_24"),
                 ("app/src/main/java/org/thunderdog/challegram/navigation/HeaderView.java", "dot_baseline_forward_24"),
                ("app/src/main/java/org/thunderdog/challegram/data/TGMessage.java",
                 "ticksColorId"),
                ("app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationManager.java",
                 "getDotSoundOrFallback"),
                ("app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationManager.java",
                 "playDotUiSound"),
                ("app/src/main/java/org/thunderdog/challegram/data/TGReactions.java",
                 "dot_mech_reaction"),
                ("app/src/main/java/org/thunderdog/challegram/player/RecordAudioVideoController.java",
                 "dot_mech_voice_start"),
                ("app/src/main/java/org/thunderdog/challegram/player/RecordAudioVideoController.java",
                 "dot_mech_voice_stop"),
                ("app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationChannelGroup.java",
                 "dot_mech_notify"),
                ("app/src/main/java/org/thunderdog/challegram/tool/DrawAlgorithms.java",
                 "Screen.dp(1.5f)"),
                ("app/src/main/java/org/thunderdog/challegram/ui/MainController.java",
                 "dotTimelineHomeOverlay.destroy();"),
            ]
            for rel, token in expected:
                file = test_tgx / rel
                check(file.is_file() and token in file.read_text(encoding="utf-8"),
                      f"Patched scratch clone missing expected result: {rel} :: {token}")
            notification_style = (test_tgx / "app/src/main/java/org/thunderdog/challegram/telegram/TdlibNotificationStyle.java").read_text(encoding="utf-8")
            check(notification_style.count("setSmallIcon(R.drawable.dot_notification_small)") == 2,
                  "Both notification small-icon call sites must use the dedicated 24dp Dot mark")

            main_controller = (test_tgx / "app/src/main/java/org/thunderdog/challegram/ui/MainController.java").read_text(encoding="utf-8")
            check(main_controller.count("private DotTimelineHomeOverlay dotTimelineHomeOverlay;") == 1,
                  "MainController overlay field was injected more than once")
            check(main_controller.count("public void setDotTimelineSelected (boolean selected)") == 1,
                  "MainController Timeline selection method was injected more than once")
            check(main_controller.count("private void ensureDotTimelineCurrentPageFocused ()") == 1,
                  "MainController focus helper was injected more than once")
            check("public void onAttachStateChanged (NavigationController navigation, boolean isAttached)" not in main_controller,
                  "MainController must not override ViewController's final attach-state method")
            check("dotTimelineHomeOverlay.setHomeVisible(true)" in main_controller
                  and "dotTimelineHomeOverlay.setHomeVisible(false)" in main_controller,
                  "Dock must follow MainController home focus/blur")
            media_controller = (test_tgx / "app/src/main/java/org/thunderdog/challegram/mediaview/MediaViewController.java").read_text(encoding="utf-8")
            check("DotTimelineHomeOverlay.setMediaViewerVisible(finalFactor == 1f)" in media_controller,
                  "Media Viewer must hide and restore the home Dock")
            overlay_source = (ROOT / "overlay/app/src/main/java/org/thunderdog/challegram/ui/DotTimelineHomeOverlay.java").read_text(encoding="utf-8")
            check("private void updateDockVisibility()" in overlay_source
                  and "homeVisible && !mediaViewerVisible" in overlay_source,
                  "Dock visibility state gate is missing")

            send_button_source = (test_tgx / "app/src/main/java/org/thunderdog/challegram/widget/SendButton.java").read_text(encoding="utf-8")
            check("Theme.chatSendButtonColor()" not in send_button_source,
                  "Legacy accent color remains in SendButton")
            check("ColorId.fillingPressed" in send_button_source
                  and "drawRoundRect" in send_button_source
                  and "MotionEvent.ACTION_DOWN" in send_button_source
                  and "MotionEvent.ACTION_UP" in send_button_source
                  and "MotionEvent.ACTION_CANCEL" in send_button_source
                  and "scaleX(0.96f)" in send_button_source
                  and "scaleY(0.96f)" in send_button_source
                  and "scaleX(1f)" in send_button_source
                  and "scaleY(1f)" in send_button_source
                  and "setDuration(100L)" in send_button_source
                  and "setDuration(120L)" in send_button_source
                  and "animate().cancel()" in send_button_source,
                  "Dot send surface or tactile press scale is missing")

            drawable_dir = test_tgx / "app/src/main/res/drawable"
            check((drawable_dir / "dot_baseline_send_24.xml").is_file(),
                  "Dot send drawable was not installed into isolated clone")
            check((drawable_dir / "deproko_baseline_check_double_24.xml").is_file(),
                  "Dot read receipt drawable was not installed into isolated clone")
            check((drawable_dir / "dot_mark_monochrome.xml").is_file(),
                  "Nova adaptive monochrome icon was not installed into isolated clone")
            check((drawable_dir / "dot_notification_small.xml").is_file(),
                  "Dedicated 24dp notification icon was not installed into isolated clone")
            for icon_name in ("reply", "forward", "pin", "pin_undo", "edit", "delete", "gallery", "mute", "folder", "settings"):
                check((drawable_dir / f"dot_baseline_{icon_name}_24.xml").is_file(),
                      f"Dot message action drawable was not installed: {icon_name}")
            media_layout = (test_tgx / "app/src/main/java/org/thunderdog/challegram/component/attach/MediaLayout.java").read_text(encoding="utf-8")
            main_controller = (test_tgx / "app/src/main/java/org/thunderdog/challegram/ui/MainController.java").read_text(encoding="utf-8")
            drawer_controller = (test_tgx / "app/src/main/java/org/thunderdog/challegram/navigation/DrawerController.java").read_text(encoding="utf-8")
            chat_view = (test_tgx / "app/src/main/java/org/thunderdog/challegram/component/dialogs/ChatView.java").read_text(encoding="utf-8")
            draw_algorithms = (test_tgx / "app/src/main/java/org/thunderdog/challegram/tool/DrawAlgorithms.java").read_text(encoding="utf-8")
            chats_controller = (test_tgx / "app/src/main/java/org/thunderdog/challegram/ui/ChatsController.java").read_text(encoding="utf-8")
            check("R.drawable.dot_baseline_gallery_24, R.string.Gallery" in media_layout,
                  "Dot gallery icon is not scoped to the attachment gallery action")
            check("TD.findFolderIcon(chatFolderInfo.icon, R.drawable.dot_baseline_folder_24)" in main_controller,
                  "Dot folder fallback is not scoped to native chat-folder section items")
            check("R.id.btn_settings, R.drawable.dot_baseline_settings_24" in drawer_controller,
                  "Dot settings icon is not scoped to the drawer Settings item")
            check("Icons.getChatMuteDrawable(ColorId.chatListMute)" in chat_view,
                  "Main chat-list mute indicator must retain the native Telegram X icon")
            check("dot_baseline_mute_24" not in chat_view,
                  "Dot custom mute drawable must not replace the native chat-list mute icon")
            check("avatarReceiver.forceAllowOnline(false, 0f);" in patch_engine_source,
                  "Native grey avatar presence marker must be suppressed in the chat list")
            check("if (chat.isOnline() && !isSelected.getValue())" in patch_engine_source
                  and "DrawAlgorithms.drawOnline(c, avatarReceiver, 1f, Theme.backgroundColor(), Theme.getColor(ColorId.textNegative))" in patch_engine_source,
                  "Only actually-online private users must receive the red Dot presence marker")
            check("int unreadCount = chat.getUnreadCount();" not in patch_engine_source,
                  "Unread count must not be used as an avatar presence marker")
            check("return Screen.dp(24f);" in patch_engine_source,
                  "Chat-list counter column must reserve a permanent text gap")

            counter_draw = draw_algorithms.split(
                "if (needBackground && backgroundAlpha > 0f) {", 1
            )[-1].split("float startX = rectF.centerX() - contentWidth / 2f;", 1)[0]
            check("rectF.width() == rectF.height()" not in counter_draw
                  and "drawCircle(" not in counter_draw,
                  "Unread counters must not switch single-digit badges back to circular shapes")
            check(counter_draw.count("c.drawRoundRect(") >= 6,
                  "All unread-counter fill and outline branches must use rounded rectangles")
            check("drawRectHeight * .60f" in counter_draw
                  and "Math.min(fillingRadius, drawRectHeight * .60f)" in counter_draw
                  and "Math.min(outlineRadius, drawRectHeight * .60f)" in counter_draw,
                  "Unread-counter corner radii must stay proportionate for square and multi-digit badges")

            counter_source = (test_tgx / "app/src/main/java/org/thunderdog/challegram/util/text/Counter.java").read_text(encoding="utf-8")
            check("private int flags = FLAG_ALL_BOLD | FLAG_NEED_BACKGROUND | FLAG_OUTLINE_AFFECTS_BACKGROUND_SIZE;" in counter_source,
                  "Native counters outside the chat list must retain Telegram X badge styling")
            check('counter.setCounter(count, dotBracketText ? "[" + displayText + "]" : displayText, animateChanges);' in counter_source,
                  "Bracket text must be independently opt-in from enlarged chat-list counter styling")
            check("return dotBracketStyle ? textSize + 3f : textSize;" in counter_source,
                  "Dot chat-list bracket counters must be enlarged by three density-independent pixels")
            check("private boolean dotBracketStyle;" in counter_source
                  and "private boolean dotBracketText;" in counter_source
                  and "return !dotBracketStyle && BitwiseUtils.hasFlag(flags, FLAG_NEED_BACKGROUND);" in counter_source,
                  "Bracket text and enlarged chat-list styling must remain independently scoped")
            check("return dotBracketStyle ? textSize + 3f : textSize;" in counter_source
                  and "allBold(dotBracketStyle || BitwiseUtils.hasFlag(flags, FLAG_ALL_BOLD))" in counter_source,
                  "Dot chat-list counters must use larger, bold typography")
            check("private int textColorId = ColorId.badgeText;" in counter_source
                  and "private int mutedTextColorId = ColorId.badgeMutedText;" in counter_source,
                  "Native counters outside the chat list must retain their original theme colors")
            check("Theme.getColor(dotSoundEnabled ? ColorId.textNegative : ColorId.textLight)" in counter_source,
                  "Per-chat counters must use Dot red only when chat notifications are enabled")
            counter_badge_source = (test_tgx / "app/src/main/java/org/thunderdog/challegram/component/chat/CounterBadgeView.java").read_text(encoding="utf-8")
            messages_controller_source = (test_tgx / "app/src/main/java/org/thunderdog/challegram/ui/MessagesController.java").read_text(encoding="utf-8")
            tg_message_source = (test_tgx / "app/src/main/java/org/thunderdog/challegram/data/TGMessage.java").read_text(encoding="utf-8")
            check("counter.setDotBracketText(true);" in counter_badge_source
                  and "unreadCountView.setDotBracketText(false);" in messages_controller_source,
                  "Only the unread count on the chat down-arrow must retain native Telegram badge styling")
            check("this.viewCounter.setDotBracketText(true);" in tg_message_source
                  and "this.shareCounter.setDotBracketText(true);" in tg_message_source
                  and "this.replyCounter.setDotBracketText(true);" in tg_message_source
                  and "this.reactionsCounter.setDotBracketText(true);" in tg_message_source
                  and "this.shrinkedReactionsCounter.setDotBracketText(true);" in tg_message_source,
                  "Message views, shares, replies and reaction statistics must retain Dot bracket text")
            tg_chat_source = (test_tgx / "app/src/main/java/org/thunderdog/challegram/data/TGChat.java").read_text(encoding="utf-8")
            check(tg_chat_source.count("this.counter.setDotBracketStyle(true);") == 2
                  and tg_chat_source.count("this.mentionCounter.setDotBracketStyle(true);") == 2
                  and tg_chat_source.count("this.reactionsCounter.setDotBracketStyle(true);") == 2
                  and tg_chat_source.count("this.viewCounter.setDotBracketStyle(true);") == 1,
                  "Every TGChat and archive counter must be configured for brackets at construction, not lazily while drawing")
            first_chat_ctor = tg_chat_source.split("public TGChat (ViewController<?> context, TdApi.ChatList", 1)[1].split("public TGChat (ViewController<?> context, TdlibChatList", 1)[0]
            archive_ctor = tg_chat_source.split("public TGChat (ViewController<?> context, TdlibChatList", 1)[1].split("private int lastCounterAddWidth", 1)[0]
            check(first_chat_ctor.index("this.viewCounter.setDotBracketStyle(true);") < first_chat_ctor.index("setCounter(false);")
                  and archive_ctor.index("this.reactionsCounter.setDotBracketStyle(true);") < archive_ctor.index("setCounter(false);"),
                  "Dot bracket mode must be enabled before initial chat counter values are populated")
            check("public boolean notificationsSoundEnabled ()" in tg_chat_source
                  and "tdlib.notifications().isSoundEnabled(getChatId())" in tg_chat_source
                  and "!isArchive() && notificationsEnabled()" in tg_chat_source,
                  "Per-chat red counters must use the actual sound preference, not only the unmuted state")
            check("chat.getViewCounter().setDotBracketStyle(true);" in chat_view,
                  "Channel view counters in the main chat list must retain Dot bracket text")
            check(chat_view.count("setDotSoundEnabled(chat.notificationsSoundEnabled());") == 3,
                  "Unread, mention and reaction counters must follow the owning chat's actual sound state")
            chat_list_decorator = chats_controller.split("public void onDraw (@NonNull Canvas c, RecyclerView parent", 1)[-1].split("@Override", 1)[0]
            check("Dot uses spacing and contrast instead of per-row divider lines." in chat_list_decorator,
                  "Chat List must replace per-row divider lines with Dot spacing")
            chat_list_code = re.sub(r"//[^\n]*|/\*.*?\*/", "", chat_list_decorator, flags=re.S)
            # Only reject the actual per-row divider path. Section-boundary
            # shadows/background handling may still reference separator paint
            # dimensions and colors without drawing a line between chat rows.
            check(not re.search(r"\bif\s*\(\s*needSeparator\s*\)", chat_list_code)
                  and not re.search(r"\b(?:drawRect|drawLine)\s*\([^;]*\bseparator(?:Top|Left)\b", chat_list_code),
                  "Chat List per-row divider drawing must be removed")
            check("Dot keeps native pinned/archive spacing and shadows without divider lines." in chat_list_decorator,
                  "Pinned/archive section separation must retain native spacing and shadows without divider lines")
    except (OSError, subprocess.CalledProcessError) as exc:
        detail = f"Isolated patch execution failed: {exc}"
        if isinstance(exc, subprocess.CalledProcessError):
            detail += f"; command={exc.cmd!r}; stdout={exc.stdout!r}; stderr={exc.stderr!r}"
        errors.append(detail)

# Parse every inline Python heredoc in build.yml before any future workflow run.
inline_scripts = re.findall(
    r"(?m)^\s*python3 - <<'PYEOF'\s*\n(.*?)^\s*PYEOF\s*$",
    build,
    re.S | re.M,
)
check(len(inline_scripts) >= 3, f"Expected inline Python patch scripts, found {len(inline_scripts)}")
for index, script_text in enumerate(inline_scripts, start=1):
    try:
        ast.parse(textwrap.dedent(script_text))
        check(True, f"Inline Python script {index} parses")
    except SyntaxError as exc:
        check(False, f"Inline Python script {index} syntax error: {exc}")

if errors:
    print(f"Telegram Dot preflight FAILED ({checks} checks)")
    for error in errors:
        print(f" - {error}")
    for warning in warnings:
        print(f" - WARNING: {warning}")
    sys.exit(1)

print(f"Telegram Dot preflight PASSED ({checks} checks); no build was run.")
for warning in warnings:
    print(f"WARNING: {warning}")
