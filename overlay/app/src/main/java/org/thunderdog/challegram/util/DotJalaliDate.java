package org.thunderdog.challegram.util;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Display-only Gregorian-to-Jalali date formatter for DotLine.
 * Uses the arithmetic 2820-year Persian calendar; no hidden Android/ICU API.
 * The original TDLib timestamp is never changed.
 */
public final class DotJalaliDate {
  private static final String[] MONTHS = {
    "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
    "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand"
  };

  private DotJalaliDate () { }

  public static String format (long unixSeconds, String fallback) {
    try {
      long timestamp = TimeUnit.SECONDS.toMillis(unixSeconds);
      Calendar gregorian = new GregorianCalendar(TimeZone.getDefault());
      gregorian.setTimeInMillis(timestamp);
      int[] jalali = gregorianToJalali(
        gregorian.get(Calendar.YEAR),
        gregorian.get(Calendar.MONTH) + 1,
        gregorian.get(Calendar.DAY_OF_MONTH)
      );
      return jalali[2] + " " + MONTHS[jalali[1] - 1] + " " + jalali[0];
    } catch (RuntimeException ignored) {
      return fallback;
    }
  }

  public static String formatMonthYear (long unixSeconds, String fallback) {
    try {
      long timestamp = TimeUnit.SECONDS.toMillis(unixSeconds);
      Calendar gregorian = new GregorianCalendar(TimeZone.getDefault());
      gregorian.setTimeInMillis(timestamp);
      int[] jalali = gregorianToJalali(
        gregorian.get(Calendar.YEAR),
        gregorian.get(Calendar.MONTH) + 1,
        gregorian.get(Calendar.DAY_OF_MONTH)
      );
      return MONTHS[jalali[1] - 1] + " " + jalali[0];
    } catch (RuntimeException ignored) {
      return fallback;
    }
  }

  /** Returns {year, month, day}; based on the arithmetic 2820-year Persian cycle. */
  static int[] gregorianToJalali (int gy, int gm, int gd) {
    int jdn = gregorianToJdn(gy, gm, gd);
    int depoch = jdn - 1948320;
    int cycle = Math.floorDiv(depoch, 1029983);
    int cyear = Math.floorMod(depoch, 1029983);
    int ycycle;
    if (cyear == 1029982) {
      ycycle = 2820;
    } else {
      int aux1 = cyear / 366;
      int aux2 = cyear % 366;
      ycycle = (2134 * aux1 + 2816 * aux2 + 2815) / 1028522 + aux1 + 1;
    }
    int jy = ycycle + 2820 * cycle;
    if (jy <= 0) jy--;
    int yearStart = jalaliToJdn(jy, 1, 1);
    int yday = jdn - yearStart + 1;
    if (yday <= 0) {
      jy--;
      yearStart = jalaliToJdn(jy, 1, 1);
      yday = jdn - yearStart + 1;
    }
    int jm = yday <= 186 ? (yday + 30) / 31 : (yday - 187) / 30 + 7;
    int jd = jdn - jalaliToJdn(jy, jm, 1) + 1;
    return new int[] { jy, jm, jd };
  }

  private static int gregorianToJdn (int y, int m, int d) {
    int a = (14 - m) / 12;
    int yy = y + 4800 - a;
    int mm = m + 12 * a - 3;
    return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045;
  }

  private static int jalaliToJdn (int jy, int jm, int jd) {
    int epbase = jy - (jy >= 0 ? 474 : 473);
    int epyear = 474 + Math.floorMod(epbase, 2820);
    int monthDays = jm <= 7 ? (jm - 1) * 31 : (jm - 1) * 30 + 6;
    return jd + monthDays + (epyear - 1) * 365
      + (epyear * 682 - 110) / 2816 + (epbase / 2820) * 1029983 + 1948320;
  }
}
