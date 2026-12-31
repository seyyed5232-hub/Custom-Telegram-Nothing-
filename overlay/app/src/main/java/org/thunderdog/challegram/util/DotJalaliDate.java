package org.thunderdog.challegram.util;

import android.os.Build;

import android.icu.text.SimpleDateFormat;
import android.icu.util.PersianCalendar;
import android.icu.util.ULocale;


import java.util.Date;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Formats Telegram X chat date separators with the Persian calendar.
 *
 * This is a display-only adapter: the original TDLib Unix timestamp is never
 * changed. The output is always English text with Latin digits, regardless of app/device language.
 */
public final class DotJalaliDate {
  private DotJalaliDate () { }

  public static String format (long unixSeconds, String fallback) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
      return fallback;
    }

    try {
      long timestamp = TimeUnit.SECONDS.toMillis(unixSeconds);
      TimeZone timeZone = TimeZone.getDefault();
      // English month names + Persian calendar + Western (Latin) digits.
      ULocale locale = new ULocale("en_US@calendar=persian");

      PersianCalendar messageDate = new PersianCalendar(timeZone, locale);
      messageDate.setTimeInMillis(timestamp);

      SimpleDateFormat formatter = new SimpleDateFormat("d MMMM yyyy", locale);
      formatter.setCalendar(messageDate);
      formatter.setTimeZone(timeZone);
      return formatter.format(new Date(timestamp));
    } catch (Throwable ignored) {
      // Never let a calendar/locale issue affect message rendering.
      return fallback;
    }
  }
}
