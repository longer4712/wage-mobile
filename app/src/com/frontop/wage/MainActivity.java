package com.frontop.wage;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {

    private Config cfg;
    private HolidayCal cal;
    private Checkins checks;
    private PayModel model;

    private TextView tvInt, tvDec, tvCur, tvSub, tvPill, tvPhase, tvStatDay, tvStatSec, tvStatDays, tvHint;
    private ProgressBar bar;
    private View card;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private String lastDayKey = "";
    private boolean running = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            try {
                render();
            } catch (Throwable ignored) {
            }
            if (running) handler.postDelayed(this, 200);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cfg = new Config(this);
        cal = new HolidayCal(this);
        cal.setOnline(cfg.netHoliday);
        checks = new Checkins(this);
        model = new PayModel(cfg, cal, checks);

        tvInt = (TextView) findViewById(R.id.tvInt);
        tvDec = (TextView) findViewById(R.id.tvDec);
        tvCur = (TextView) findViewById(R.id.tvCur);
        tvSub = (TextView) findViewById(R.id.tvSub);
        tvPill = (TextView) findViewById(R.id.tvPill);
        tvPhase = (TextView) findViewById(R.id.tvPhase);
        tvStatDay = (TextView) findViewById(R.id.tvStatDay);
        tvStatSec = (TextView) findViewById(R.id.tvStatSec);
        tvStatDays = (TextView) findViewById(R.id.tvStatDays);
        tvHint = (TextView) findViewById(R.id.tvHint);
        bar = (ProgressBar) findViewById(R.id.bar);
        card = findViewById(R.id.card);

        Typeface mono = Typeface.MONOSPACE;
        tvInt.setTypeface(mono, Typeface.BOLD);
        tvDec.setTypeface(mono, Typeface.BOLD);

        applySystemBars();

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doCheckin();
            }
        });
        tvPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doCheckin();
            }
        });
        tvSub.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cyclePeriod();
            }
        });
        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        findViewById(R.id.btnBackfill).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, SettingsActivity.class);
                i.putExtra("focus", "backfill");
                startActivity(i);
            }
        });
        findViewById(R.id.btnHelp).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHelp();
            }
        });

        lastDayKey = DateUtil.key(model.today);
        tvHint.setText("点卡片签到 · 点小字切换 今日 / 本周 / 本月");

        if (!cfg.onboarded) {
            cfg.onboarded = true;
            cfg.save();
            showWelcome();
        }

        final int year = model.today[0];
        cal.refreshAsync(year, new Runnable() {
            @Override
            public void run() {
                model.refresh();
                render();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        cfg.load();
        cal.setOnline(cfg.netHoliday);
        String todayKey = DateUtil.key(DateUtil.today());
        if (!todayKey.equals(lastDayKey)) {
            lastDayKey = todayKey;
            model.refresh();
        }
        model.refresh();
        running = true;
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        running = false;
        handler.removeCallbacks(ticker);
    }

    private void applySystemBars() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(getResources().getColor(R.color.paper));
        w.setNavigationBarColor(getResources().getColor(R.color.paper));
        if (Build.VERSION.SDK_INT >= 23) {
            View decor = w.getDecorView();
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    private void render() {
        int nowSecs = DateUtil.nowSecs();
        String todayKey = DateUtil.key(DateUtil.today());
        if (!todayKey.equals(lastDayKey)) {
            lastDayKey = todayKey;
            model.refresh();
        }

        double amount = model.earned(nowSecs);
        setAmount(amount);

        boolean checked = checks.isChecked(model.today);
        boolean rest = !model.isWorkday;

        int amountColor = checked ? R.color.ink : R.color.muted;
        tvInt.setTextColor(getResources().getColor(amountColor));
        tvDec.setTextColor(getResources().getColor(amountColor));

        if (rest) {
            tvPill.setText("休息日");
            tvPill.setBackgroundResource(R.drawable.pill_off);
            tvPill.setTextColor(getResources().getColor(R.color.muted));
        } else if (checked) {
            tvPill.setText("已签到");
            tvPill.setBackgroundResource(R.drawable.pill_on);
            tvPill.setTextColor(getResources().getColor(R.color.white));
        } else {
            tvPill.setText("签到");
            tvPill.setBackgroundResource(R.drawable.pill_off);
            tvPill.setTextColor(getResources().getColor(R.color.accent));
        }

        tvSub.setText(buildSubtitle(nowSecs));

        int total = Math.max(1, cfg.workSeconds());
        int elapsed = model.elapsedSeconds(nowSecs);
        bar.setProgress(rest ? 0 : Math.min(1000, elapsed * 1000 / total));
        tvPhase.setText(model.phaseCn(nowSecs));

        tvStatDay.setText("¥" + DateUtil.money(model.dayWage));
        tvStatSec.setText("¥" + String.format(Locale.US, "%.4f", model.perSecond));
        tvStatDays.setText(model.monthWorkdays + " 天");
    }

    private void setAmount(double v) {
        long cents = DateUtil.centsOf(v);
        long whole = cents / 100;
        long frac = cents % 100;
        tvInt.setText(String.format(Locale.US, "%,d", whole));
        tvDec.setText(String.format(Locale.US, ".%02d", frac));
    }

    private String buildSubtitle(int nowSecs) {
        String period = cfg.period;
        if ("week".equals(period) || "month".equals(period)) {
            double sum = model.periodEarned(period, nowSecs);
            int done = model.periodCheckedDays(period);
            int wd = model.periodWorkdays(period);
            String label = "week".equals(period) ? "本周" : "本月";
            return label + " ¥" + DateUtil.money(sum) + " · 已签 " + done + "/" + wd + " 天";
        }
        String day = DateUtil.money(model.dayWage);
        String phase = model.phase(nowSecs);
        if ("rest".equals(phase)) return "休息日 · 本月 " + model.monthWorkdays + " 个工作日";
        if ("before".equals(phase)) return "今日 ¥" + day + " · 未到上班时间";
        if ("lunch".equals(phase)) return "今日 ¥" + day + " · 午休中";
        if ("after".equals(phase)) return "今日 ¥" + day + " · 已下班 · 满额";
        return "今日 ¥" + day + " · " + DateUtil.secsToHm(cfg.startSecs())
                + "–" + DateUtil.secsToHm(cfg.endSecs());
    }

    private void cyclePeriod() {
        if ("day".equals(cfg.period)) cfg.period = "week";
        else if ("week".equals(cfg.period)) cfg.period = "month";
        else cfg.period = "day";
        cfg.save();
        render();
        toast("小字显示：" + cfg.periodTitle());
    }

    private void doCheckin() {
        int nowSecs = DateUtil.nowSecs();
        if (!model.isWorkday) {
            toast("今天休息，不用签到");
            return;
        }
        if (checks.isChecked(model.today)) {
            toast("今天已签到 · ¥" + DateUtil.money(model.earned(nowSecs)));
            return;
        }
        double amount = model.earned(nowSecs);
        if (checks.mark(model.today, amount, false)) {
            vibrate();
            toast("已签到 · 今日 ¥" + DateUtil.money(amount));
            render();
        } else {
            toast("签到失败，请重试");
        }
    }

    private void vibrate() {
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) v.vibrate(18);
        } catch (Throwable ignored) {
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void showWelcome() {
        new AlertDialog.Builder(this)
                .setTitle("薪资挂件 · 手机版")
                .setMessage("大字是「今日已赚」，每秒涨一次。\n\n"
                        + "· 点一下卡片 = 签到，签了这一天钱才算数\n"
                        + "· 点下面的小字，在 今日 / 本周 / 本月 之间切换\n"
                        + "· 忘签的日子，用底部的「补签」补上\n\n"
                        + "先去「设置」填一下月薪和上下班时间，默认是 5000、09:00–18:30、午休 90 分钟。")
                .setPositiveButton("去设置", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                    }
                })
                .setNegativeButton("先看看", null)
                .show();
    }

    private void showHelp() {
        new AlertDialog.Builder(this)
                .setTitle("怎么算的")
                .setMessage("本月工作日 N：按国家法定节假日 + 调休补班算，其余按双休/单休。\n\n"
                        + "日工资 = 月薪 ÷ N\n"
                        + "每秒 = 日工资 ÷ 有效工作秒数\n"
                        + "今日已赚 = 已过去的有效工时 × 每秒，向下取整到分。\n\n"
                        + "午休期间金额冻结，下班后锁定满额。\n\n"
                        + "本周 / 本月只累计「已签到」的天：忘签的那天贡献 0，所以会有缺口提示。")
                .setPositiveButton("知道了", null)
                .show();
    }
}
