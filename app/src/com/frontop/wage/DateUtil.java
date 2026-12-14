package com.frontop.wage;

import java.util.Calendar;
import java.util.Locale;

/** 纯整数日期工具，避免依赖 java.time（minSdk 21 上没有）。 */
public final class DateUtil {

    private DateUtil() {}

    public static int[] today() {
        Calendar c = Calendar.getInstance();
        return new int[]{c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)};
    }

    public static String key(int y, int m, int d) {
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d);
    }

    public static String key(int[] ymd) {
        return key(ymd[0], ymd[1], ymd[2]);
    }

    /** 0=周一 … 6=周日，与桌面版 Python 的 weekday() 一致 */
    public static int pyWeekday(int y, int m, int d) {
        Calendar c = Calendar.getInstance();
        c.set(y, m - 1, d, 12, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    public static int daysInMonth(int y, int m) {
        Calendar c = Calendar.getInstance();
        c.set(y, m - 1, 1, 12, 0, 0);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    public static int[] addDays(int y, int m, int d, int delta) {
        Calendar c = Calendar.getInstance();
        c.set(y, m - 1, d, 12, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_MONTH, delta);
        return new int[]{c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)};
    }

    public static int compare(int[] a, int[] b) {
        if (a[0] != b[0]) return a[0] < b[0] ? -1 : 1;
        if (a[1] != b[1]) return a[1] < b[1] ? -1 : 1;
        if (a[2] != b[2]) return a[2] < b[2] ? -1 : 1;
        return 0;
    }

    public static int[] parseKey(String s) {
        try {
            String[] p = s.split("-");
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前时间在当天的秒数 */
    public static int nowSecs() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) * 3600 + c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND);
    }

    public static int hhmmToSecs(String hhmm, int fallback) {
        try {
            String[] p = hhmm.split(":");
            int h = Integer.parseInt(p[0].trim());
            int mi = Integer.parseInt(p[1].trim());
            if (h < 0 || h > 23 || mi < 0 || mi > 59) return fallback;
            return h * 3600 + mi * 60;
        } catch (Exception e) {
            return fallback;
        }
    }

    public static String secsToHm(int secs) {
        int h = secs / 3600, m = (secs % 3600) / 60;
        return String.format(Locale.US, "%02d:%02d", h, m);
    }

    public static String weekdayCn(int y, int m, int d) {
        String[] w = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        return w[pyWeekday(y, m, d)];
    }

    /** 千分位金额，向下取整到分 */
    public static String money(double v) {
        long cents = (long) Math.floor(Math.max(0, v) * 100 + 1e-9);
        return String.format(Locale.US, "%,d.%02d", cents / 100, cents % 100);
    }

    public static long centsOf(double v) {
        return (long) Math.floor(Math.max(0, v) * 100 + 1e-9);
    }
}
