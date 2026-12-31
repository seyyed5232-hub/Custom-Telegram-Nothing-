package org.thunderdog.challegram.util;

import android.os.Build;

import android.icu.text.SimpleDateFormat;
import android.icu.util.Calendar;
import android.icu.util.PersianCalendar;
import android.icu.util.ULocale;

import org.thunderdog.challegram.core.Lang;

import java.util.Date;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Formats Telegram X chat date separators with the Persian calendar.
 *
 * This is a display-only adapter: the original TDLib Unix timestamp is never
 * changed. Persian formatting is enabled only for the Persian app language.
 */
public final class DotJalaliDate {
  private DotJalaliDate () { }

  public static String format (long unixSeconds, String fallback) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N
      || !"fa".equals(Lang.locale().getLanguage())) {
      return fallback;
    }

    try {
      long timestamp = TimeUnit.SECONDS.toMillis(unixSeconds);
      TimeZone timeZone = TimeZone.getDefault();
      ULocale locale = new ULocale("fa_IR@calendar=persian");

      PersianCalendar messageDate = new PersianCalendar(timeZone, locale);
      messageDate.setTimeInMillis(timestamp);

      PersianCalendar currentDate = new PersianCalendar(timeZone, locale);
      currentDate.setTimeInMillis(System.currentTimeMillis());

      String pattern = messageDate.get(Calendar.YEAR) == currentDate.get(Calendar.YEAR)
        ? "d MMMM"
        : "d MMMM yyyy";

      SimpleDateFormat formatter = new SimpleDateFormat(pattern, locale);
      formatter.setCalendar(messageDate);
      formatter.setTimeZone(timeZone);
      return formatter.format(new Date(timestamp));
    } catch (Throwable ignored) {
      // Never let a calendar/locale issue affect message rendering.
      return fallback;
    }
  }
}
