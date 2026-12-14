package com.frontop.wage;

import java.util.List;

/** 与桌面版 PayModel 完全同口径：月薪 ÷ 当月工作日 ÷ 有效工作秒。 */
public class PayModel {

    public final Config cfg;
    public final HolidayCal cal;
    public final Checkins checks;

    public int[] today;
    public int monthWorkdays;
    public double dayWage;
    public double perSecond;
    public int workSecs;
    public boolean isWorkday;

    public PayModel(Config cfg, HolidayCal cal, Checkins checks) {
        this.cfg = cfg;
        this.cal = cal;
        this.checks = checks;
        refresh();
    }

    public void refresh() {
        today = DateUtil.today();
        workSecs = cfg.workSeconds();
        monthWorkdays = cal.workdaysInMonth(today[0], today[1], cfg);
        dayWage = (monthWorkdays > 0 && cfg.salary > 0) ? cfg.salary / monthWorkdays : 0.0;
        perSecond = workSecs > 0 ? dayWage / workSecs : 0.0;
        isWorkday = cal.isWorkday(today[0], today[1], today[2], cfg);
    }

    public int elapsedSeconds(int nowSecs) {
        int total = 0;
        List<int[]> segs = cfg.segments();
        for (int i = 0; i < segs.size(); i++) {
            int a = segs.get(i)[0], b = segs.get(i)[1];
            if (nowSecs >= b) total += b - a;
            else if (nowSecs > a) total += nowSecs - a;
        }
        return total;
    }

    public double earned(int nowSecs) {
        if (!isWorkday) return 0.0;
        return elapsedSeconds(nowSecs) * perSecond;
    }

    public double dayWageFor(int y, int m) {
        if (cfg.salary <= 0) return 0.0;
        int n = cal.workdaysInMonth(y, m, cfg);
        return n > 0 ? cfg.salary / n : 0.0;
    }

    public int[] periodStart(String period) {
        if ("week".equals(period)) {
            int wd = DateUtil.pyWeekday(today[0], today[1], today[2]);
            return DateUtil.addDays(today[0], today[1], today[2], -wd);
        }
        if ("month".equals(period)) return new int[]{today[0], today[1], 1};
        return new int[]{today[0], today[1], today[2]};
    }

    /** 签到才算数：已签工作日按整日工资计，今天按已过有效工时计 */
    public double periodEarned(String period, int nowSecs) {
        if ("day".equals(period) || period == null) return earned(nowSecs);
        double total = 0.0;
        int[] d = periodStart(period);
        while (DateUtil.compare(d, today) <= 0) {
            if (cal.isWorkday(d[0], d[1], d[2], cfg)) {
                if (DateUtil.compare(d, today) == 0) {
                    if (checks.isChecked(d)) total += earned(nowSecs);
                } else if (checks.isChecked(d)) {
                    total += dayWageFor(d[0], d[1]);
                }
            }
            d = DateUtil.addDays(d[0], d[1], d[2], 1);
        }
        return total;
    }

    public int periodCheckedDays(String period) {
        int[] start = periodStart(period);
        int n = 0;
        int[] d = start;
        while (DateUtil.compare(d, today) <= 0) {
            if (checks.isChecked(d)) n++;
            d = DateUtil.addDays(d[0], d[1], d[2], 1);
        }
        return n;
    }

    public int periodWorkdays(String period) {
        int[] start = periodStart(period);
        int n = 0;
        int[] d = start;
        while (DateUtil.compare(d, today) <= 0) {
            if (cal.isWorkday(d[0], d[1], d[2], cfg)) n++;
            d = DateUtil.addDays(d[0], d[1], d[2], 1);
        }
        return n;
    }

    /** 'before' | 'working' | 'lunch' | 'after' | 'rest' */
    public String phase(int nowSecs) {
        if (!isWorkday) return "rest";
        int a = cfg.startSecs(), b = cfg.endSecs();
        if (nowSecs < a) return "before";
        if (nowSecs >= b) return "after";
        List<int[]> segs = cfg.segments();
        for (int i = 0; i < segs.size(); i++) {
            if (nowSecs >= segs.get(i)[0] && nowSecs < segs.get(i)[1]) return "working";
        }
        return "lunch";
    }

    public String phaseCn(int nowSecs) {
        String p = phase(nowSecs);
        if ("rest".equals(p)) return "休息日";
        if ("before".equals(p)) return "未到上班";
        if ("after".equals(p)) return "已下班";
        if ("lunch".equals(p)) return "午休中";
        return "上班中";
    }
}
