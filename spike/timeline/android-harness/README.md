# Dot Timeline Gesture Harness

This is a disposable Android app, separate from Telegram Dot.

## Requirements

- Android Studio with Android SDK Platform 35 installed.
- Android Gradle Plugin 8.6.1 (declared in the root `build.gradle`).
- Gradle 8.7 or a compatible Android Studio-managed Gradle installation.
- An emulator or physical Android device for touch testing.

## Run

1. Open this directory itself in Android Studio (do not open the Telegram Dot repository root).
2. Let Gradle sync.
3. Select the `app` run configuration.
4. Launch on an emulator/device.
5. Test swipe directions, the logical START drawer edge, vertical scrolling, long press, tap, media-control taps, RTL/LTR switching, short swipes and multi-touch cancellation.

## Safety and scope

The app ID is `org.telegramx.dot.timelineprobe`; it is not the Telegram Dot package. It has no Telegram/TDLib dependencies and requests no network or message permissions. All read/remove/drawer outcomes are visual labels only. No real chat or unread state can be changed.

The long press is a platform placeholder, not TGX Force Touch preview. The edge result is a gesture classification, not the actual Telegram X drawer. Device success here is necessary but not sufficient for production integration.

No APK has been built or installed. This directory is not included in the Telegram Dot build workflow.
