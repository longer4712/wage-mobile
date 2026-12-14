package com.frontop.wage;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 节假日日历：内置 assets（2025-2030，其中 2028 起为推算），
 * 运行时按需联网刷新（受设置开关控制），网络失败就用缓存/内置，再失败退回星期规则。
 * 逻辑与桌面版一致。
 */
public class HolidayCal {

    /** 单次刷新后，多久内不再自动联网（天）。 */
    private static final int REFRESH_DAYS = 30;
    /** 联网失败后，多久内不再重试（天），避免天天打 404。 */
    private static final int RETRY_DAYS = 7;
    /** 缓存有效期（天）：官方数据一旦发布就不会变，几乎永久有效。 */
    private static final long CACHE_DAYS = 3650L;

    private static final String URL_TMPL = "https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/%d.json";

    private final Context ctx;
    private final Map<Integer, Set<String>> offDays = new HashMap<Integer, Set<String>>();
    private final Map<Integer, Set<String>> workDays = new HashMap<Integer, Set<String>>();
    private final Set<Integer> loaded = new HashSet<Integer>();

    /** 是否允许联网（由设置开关同步过来；false 时一个请求都不发）。 */
    private boolean online = true;

    public HolidayCal(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public void setOnline(boolean b) {
        online = b;
    }

    private File cacheFile(int year) {
        return new File(ctx.getFilesDir(), "holidays-" + year + ".json");
    }

    private File stampFile(int year) {
        return new File(ctx.getFilesDir(), "holidays-" + year + ".try");
    }

    private static long ageDays(File f) {
        if (!f.isFile()) return Long.MAX_VALUE;
        return (System.currentTimeMillis() - f.lastModified()) / 86400000L;
    }

    public synchronized void ensure(int year) {
        if (loaded.contains(year)) return;
        loaded.add(year);

        JSONObject payload = readCache(cacheFile(year));
        if (payload == null) payload = readAsset(year);
        if (payload != null) apply(payload);
    }

    /** 按需刷新当年数据；离线/刚刷过/刚失败过都直接回调，不发请求。 */
    public void refreshAsync(final int year, final Runnable onDone) {
        if (!online || ageDays(cacheFile(year)) < REFRESH_DAYS
                || ageDays(stampFile(year)) < RETRY_DAYS) {
            if (onDone != null) onDone.run();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject fresh = fetch(year);
                    JSONArray days = fresh == null ? null : fresh.optJSONArray("days");
                    if (days != null && days.length() > 0) {
                        writeCache(cacheFile(year), fresh.toString());
                        apply(fresh);
                    }
                } catch (Throwable ignored) {
                } finally {
                    touch(stampFile(year));
                }
                if (onDone != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(onDone);
                }
            }
        }, "holiday-refresh").start();
    }

    private void touch(File f) {
        try {
            new FileOutputStream(f).close();
        } catch (Exception ignored) {
        }
    }

    private JSONObject readAsset(int year) {
        InputStream in = null;
        try {
            in = ctx.getAssets().open("holidays-" + year + ".json");
            return new JSONObject(readAll(in));
        } catch (Exception e) {
            return null;
        } finally {
            close(in);
        }
    }

    private JSONObject readCache(File f) {
        if (ageDays(f) > CACHE_DAYS) return null;
        InputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            return new JSONObject(readAll(in));
        } catch (Exception e) {
            return null;
        } finally {
            close(in);
        }
    }

    private JSONObject fetch(int year) {
        HttpURLConnection c = null;
        InputStream in = null;
        try {
            URL u = new URL(String.format(URL_TMPL, year));
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(6000);
            c.setRequestProperty("User-Agent", "WageMobile/1.0.2");
            if (c.getResponseCode() != 200) return null;
            in = c.getInputStream();
            return new JSONObject(readAll(in));
        } catch (Exception e) {
            return null;
        } finally {
            close(in);
            if (c != null) c.disconnect();
        }
    }

    private synchronized void apply(JSONObject payload) {
        JSONArray days = payload.optJSONArray("days");
        if (days == null) return;
        int year = payload.optInt("year", -1);
        if (year <= 0) return;
        Set<String> off = new HashSet<String>();
        Set<String> work = new HashSet<String>();
        for (int i = 0; i < days.length(); i++) {
            JSONObject it = days.optJSONObject(i);
            if (it == null) continue;
            String ds = it.optString("date", "");
            if (ds.length() != 10) continue;
            if (it.optBoolean("isOffDay", false)) off.add(ds);
            else work.add(ds);
        }
        offDays.put(year, off);
        workDays.put(year, work);
        loaded.add(year);
    }

    private void writeCache(File f, String text) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f);
            out.write(text.getBytes("UTF-8"));
            out.flush();
        } catch (Exception ignored) {
        } finally {
            close(out);
        }
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return new String(bos.toByteArray(), "UTF-8");
    }

    private static void close(java.io.Closeable c) {
        if (c != null) try {
            c.close();
        } catch (Exception ignored) {
        }
    }

    public boolean isWorkday(int y, int m, int d, Config cfg) {
        ensure(y);
        String key = DateUtil.key(y, m, d);
        Set<String> off = offDays.get(y);
        Set<String> work = workDays.get(y);
        if (off != null && off.contains(key)) return false;
        if (work != null && work.contains(key)) return true;
        int wd = DateUtil.pyWeekday(y, m, d);
        if ("single".equals(cfg.restMode)) {
            return wd != cfg.singleRest;
        }
        return wd <= 4;
    }

    public int workdaysInMonth(int y, int m, Config cfg) {
        ensure(y);
        int n = DateUtil.daysInMonth(y, m);
        int cnt = 0;
        for (int d = 1; d <= n; d++) {
            if (isWorkday(y, m, d, cfg)) cnt++;
        }
        return cnt;
    }
}
