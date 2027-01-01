package org.thunderdog.challegram.util;

public final class DotJalaliDateTest {
  private static void expect(int gy, int gm, int gd, int jy, int jm, int jd) {
    int[] actual = DotJalaliDate.gregorianToJalali(gy, gm, gd);
    if (actual[0] != jy || actual[1] != jm || actual[2] != jd) {
      throw new AssertionError(
        gy + "-" + gm + "-" + gd + " expected " + jy + "/" + jm + "/" + jd
        + " but got " + actual[0] + "/" + actual[1] + "/" + actual[2]
      );
    }
  }

  public static void main(String[] args) {
    expect(2024, 3, 20, 1403, 1, 1);
    expect(2025, 3, 20, 1404, 1, 1);
    expect(2023, 3, 21, 1402, 1, 1);
    expect(2024, 3, 19, 1402, 12, 29);
    expect(2024, 9, 22, 1403, 7, 1);
    System.out.println("Jalali conversion tests passed (5 known Gregorian dates).");
  }
}
