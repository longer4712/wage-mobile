package com.frontop.wage;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** 与桌面版 DEFAULT_CONFIG 字段一一对应；存储用 SharedPreferences。 */
public class Config {

    public static final String PREF = "wage";

    public double salary = 5000.0;
    public String restMode = "double";       // double | single
    public int singleRest = 5;               // 0=周一 … 6=周日
    public String workStart = "09:00";
    public String workEnd = "18:30";
    public String lunchStart = "12:30";
    public int lunchMinutes = 90;
    public String period = "day";            // day | week | month（只影响小字）
    public boolean onboarded = false;
    public boolean netHoliday = true;        // 是否允许联网更新节假日（关掉后不发任何请求）

    private final SharedPreferences sp;

    public Config(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
        load();
    }

    public void load() {
        salary = Double.longBitsToDouble(sp.getLong("salary_bits", Double.doubleToLongBits(5000.0)));
        restMode = sp.getString("rest_mode", "double");
        singleRest = sp.getInt("single_rest", 5);
        workStart = sp.getString("work_start", "09:00");
        workEnd = sp.getString("work_end", "18:30");
        lunchStart = sp.getString("lunch_start", "12:30");
        lunchMinutes = sp.getInt("lunch_minutes", 90);
        period = sp.getString("period", "day");
        onboarded = sp.getBoolean("onboarded", false);
        netHoliday = sp.getBoolean("net_holiday", true);
        if (!"week".equals(period) && !"month".equals(period) && !"day".equals(period)) period = "day";
        if (lunchMinutes < 0) lunchMinutes = 0;
        if (lunchMinutes > 300) lunchMinutes = 300;
        if (singleRest < 0 || singleRest > 6) singleRest = 5;
    }

    public void save() {
        sp.edit()
                .putLong("salary_bits", Double.doubleToLongBits(salary))
                .putString("rest_mode", restMode)
                .putInt("single_rest", singleRest)
                .putString("work_start", workStart)
                .putString("work_end", workEnd)
                .putString("lunch_start", lunchStart)
                .putInt("lunch_minutes", lunchMinutes)
                .putString("period", period)
                .putBoolean("onboarded", onboarded)
                .putBoolean("net_holiday", netHoliday)
                .apply();
    }

    public int startSecs() {
        return DateUtil.hhmmToSecs(workStart, 9 * 3600);
    }

    public int endSecs() {
        return DateUtil.hhmmToSecs(workEnd, 18 * 3600);
    }

    public int lunchStartSecs() {
        return DateUtil.hhmmToSecs(lunchStart, 12 * 3600);
    }

    public int lunchSecs() {
        return Math.max(0, Math.min(300, lunchMinutes)) * 60;
    }

    public String periodTitle() {
        if ("week".equals(period)) return "本周";
        if ("month".equals(period)) return "本月";
        return "今日";
    }

    /** 有效工作时段 [a,b]，单位秒 */
    public List<int[]> segments() {
        List<int[]> out = new ArrayList<int[]>();
        int a = startSecs(), b = endSecs();
        if (a >= b) return out;
        int lm = lunchSecs();
        if (lm <= 0) {
            out.add(new int[]{a, b});
            return out;
        }
        int ls = Math.max(lunchStartSecs(), a);
        int le = Math.min(lunchStartSecs() + lm, b);
        if (ls >= le) {
            out.add(new int[]{a, b});
            return out;
        }
        if (a < ls) out.add(new int[]{a, ls});
        if (le < b) out.add(new int[]{le, b});
        return out;
    }

    public int workSeconds() {
        int s = 0;
        for (int[] seg : segments()) s += seg[1] - seg[0];
        return s;
    }
}
