package com.frontop.wage;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** 签到记录：{"days": {"2026-12-11": {"at": "...", "amount": 217.39, "backfill": true}}} */
public class Checkins {

    private final SharedPreferences sp;
    private JSONObject days = new JSONObject();

    public Checkins(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(Config.PREF, Context.MODE_PRIVATE);
        load();
        seedIfFirstRun(ctx.getApplicationContext());
    }

    /** 首次安装时导入电脑版已有的签到记录，保证两端本月数目一致。 */
    private void seedIfFirstRun(Context ctx) {
        if (sp.getBoolean("seeded", false)) return;
        if (days.length() > 0) {
            sp.edit().putBoolean("seeded", true).apply();
            return;
        }
        java.io.InputStream in = null;
        try {
            in = ctx.getAssets().open("checkins-seed.json");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject root = new JSONObject(new String(bos.toByteArray(), "UTF-8"));
            JSONObject d = root.optJSONObject("days");
            if (d != null) {
                // 只搬「今天之前」的补签记录：今天留给用户在手机上自己点一次
                JSONObject kept = new JSONObject();
                int[] td = DateUtil.today();
                Iterator<String> it = d.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    int[] kd = DateUtil.parseKey(k);
                    if (kd == null) continue;
                    if (DateUtil.compare(kd, td) < 0) kept.put(k, d.get(k));
                }
                days = kept;
                save();
            }
        } catch (Exception ignored) {
        } finally {
            if (in != null) try {
                in.close();
            } catch (Exception ignored) {
            }
            sp.edit().putBoolean("seeded", true).apply();
        }
    }

    private void load() {
        try {
            JSONObject root = new JSONObject(sp.getString("checkins", "{}"));
            JSONObject d = root.optJSONObject("days");
            days = d != null ? d : new JSONObject();
        } catch (Exception e) {
            days = new JSONObject();
        }
    }

    private void save() {
        try {
            JSONObject root = new JSONObject();
            root.put("days", days);
            sp.edit().putString("checkins", root.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public boolean isChecked(int[] d) {
        return days.has(DateUtil.key(d));
    }

    public boolean isChecked(int y, int m, int day) {
        return days.has(DateUtil.key(y, m, day));
    }

    public boolean mark(int[] d, double amount, boolean backfill) {
        String k = DateUtil.key(d);
        if (days.has(k)) return false;
        try {
            JSONObject rec = new JSONObject();
            rec.put("at", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
            rec.put("amount", Math.round(amount * 100.0) / 100.0);
            if (backfill) rec.put("backfill", true);
            days.put(k, rec);
            save();
            trim();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean unmark(int[] d) {
        String k = DateUtil.key(d);
        if (!days.has(k)) return false;
        days.remove(k);
        save();
        return true;
    }

    private void trim() {
        try {
            List<String> keys = new ArrayList<String>();
            Iterator<String> it = days.keys();
            while (it.hasNext()) keys.add(it.next());
            if (keys.size() <= 400) return;
            Collections.sort(keys);
            for (int i = 0; i < keys.size() - 400; i++) days.remove(keys.get(i));
            save();
        } catch (Exception ignored) {
        }
    }

    public int countAll() {
        return days.length();
    }
}
