package com.frontop.wage;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.util.Locale;

public class SettingsActivity extends Activity {

    private Config cfg;
    private HolidayCal cal;
    private Checkins checks;
    private PayModel model;

    private EditText etSalary, etLunchMin;
    private TextView tvStart, tvEnd, tvLunchStart, tvPreview, tvMonthLabel;
    private RadioGroup rgRest, rgSingle;
    private CheckBox cbNet;
    private LinearLayout gridWrap;
    private ScrollView scroll;
    private View backfillAnchor;

    private int viewYear, viewMonth;
    private final int[] today = DateUtil.today();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = new Config(this);
        cal = new HolidayCal(this);
        cal.setOnline(cfg.netHoliday);
        checks = new Checkins(this);
        model = new PayModel(cfg, cal, checks);

        viewYear = today[0];
        viewMonth = today[1];

        setContentView(buildUi());

        bindValues();
        rebuildGrid();
        updatePreview();

        String focus = getIntent().getStringExtra("focus");
        if ("backfill".equals(focus)) {
            scroll.post(new Runnable() {
                @Override
                public void run() {
                    if (backfillAnchor != null) scroll.smoothScrollTo(0, backfillAnchor.getTop());
                }
            });
        }
    }

    // ---------------------------------------------------------------- UI 构建

    private int dp(float v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private View buildUi() {
        scroll = new ScrollView(this);
        scroll.setBackgroundResource(R.drawable.bg);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(6), dp(20), dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 顶栏
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = new TextView(this);
        back.setText("‹ 返回");
        back.setTextSize(14);
        back.setTextColor(getResources().getColor(R.color.ink3));
        back.setPadding(0, dp(10), dp(10), dp(10));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        top.addView(back);

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextSize(17);
        title.setTextColor(getResources().getColor(R.color.ink));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = dp(6);
        top.addView(title, tp);

        TextView saveTop = new TextView(this);
        saveTop.setText("保存");
        saveTop.setTextSize(14);
        saveTop.setTextColor(getResources().getColor(R.color.accent));
        saveTop.setPadding(dp(12), dp(10), 0, dp(10));
        saveTop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        top.addView(saveTop);
        root.addView(top);

        // ---- 工资
        root.addView(section("工资与工时"));

        LinearLayout card1 = card();
        etSalary = numberInput(String.format(Locale.US, "%.0f", cfg.salary));
        card1.addView(row("月薪（元）", etSalary, null));
        card1.addView(divider());

        tvStart = valueText(DateUtil.secsToHm(cfg.startSecs()));
        card1.addView(row("上班时间", tvStart, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime(tvStart, cfg.startSecs());
            }
        }));
        card1.addView(divider());

        tvEnd = valueText(DateUtil.secsToHm(cfg.endSecs()));
        card1.addView(row("下班时间", tvEnd, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime(tvEnd, cfg.endSecs());
            }
        }));
        card1.addView(divider());

        tvLunchStart = valueText(DateUtil.secsToHm(cfg.lunchStartSecs()));
        card1.addView(row("午休开始", tvLunchStart, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime(tvLunchStart, cfg.lunchStartSecs());
            }
        }));
        card1.addView(divider());

        etLunchMin = numberInput(String.valueOf(cfg.lunchMinutes));
        card1.addView(row("午休时长（分钟）", etLunchMin, null));
        root.addView(card1);

        // ---- 休息制度
        root.addView(section("休息制度"));
        LinearLayout card2 = card();

        rgRest = new RadioGroup(this);
        rgRest.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbDouble = radio("双休", "double");
        RadioButton rbSingle = radio("单休", "single");
        rgRest.addView(rbDouble, new LinearLayout.LayoutParams(0, dp(46), 1f));
        rgRest.addView(rbSingle, new LinearLayout.LayoutParams(0, dp(46), 1f));
        rgRest.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                setSingleEnabled(checkedId == 1002);
                updatePreview();
            }
        });
        // 用固定 id 区分（避免额外 id 资源）
        rbDouble.setId(1001);
        rbSingle.setId(1002);
        card2.addView(rgRest);
        card2.addView(divider());

        rgSingle = new RadioGroup(this);
        rgSingle.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbSat = radio("休周六", "5");
        RadioButton rbSun = radio("休周日", "6");
        rbSat.setId(2001);
        rbSun.setId(2002);
        rgSingle.addView(rbSat, new LinearLayout.LayoutParams(0, dp(46), 1f));
        rgSingle.addView(rbSun, new LinearLayout.LayoutParams(0, dp(46), 1f));
        rgSingle.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                updatePreview();
            }
        });
        card2.addView(rgSingle);
        root.addView(card2);

        // ---- 节假日数据
        root.addView(section("节假日数据"));
        LinearLayout cardNet = card();
        cbNet = new CheckBox(this);
        cbNet.setText("自动联网更新法定节假日");
        cbNet.setTextSize(15);
        cbNet.setTextColor(getResources().getColor(R.color.ink));
        cbNet.setChecked(cfg.netHoliday);
        cbNet.setPadding(dp(10), dp(10), dp(10), dp(6));
        cbNet.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                cfg.netHoliday = isChecked;
                cfg.save();
                cal.setOnline(isChecked);
                toast(isChecked ? "已开启：缺数据时会自动拉取" : "已关闭：将完全离线");
            }
        });
        cardNet.addView(cbNet);

        TextView tvNetHint = new TextView(this);
        tvNetHint.setText("内置 2025–2027 官方数据、2028–2030 推算数据。\n"
                + "联网仅在缺数据或超过 30 天时触发一次，失败自动回退内置数据。");
        tvNetHint.setTextSize(12);
        tvNetHint.setTextColor(getResources().getColor(R.color.ink2));
        tvNetHint.setLineSpacing(dp(3), 1f);
        tvNetHint.setPadding(dp(10), 0, dp(10), dp(12));
        cardNet.addView(tvNetHint);
        root.addView(cardNet);

        // ---- 预览
        LinearLayout card3 = card();
        tvPreview = new TextView(this);
        tvPreview.setTextSize(13);
        tvPreview.setTextColor(getResources().getColor(R.color.ink2));
        tvPreview.setPadding(dp(14), dp(14), dp(14), dp(14));
        tvPreview.setLineSpacing(dp(3), 1f);
        card3.addView(tvPreview);
        root.addView(card3);

        // ---- 补签
        root.addView(section("补签 · 点一天即可补上"));
        LinearLayout card4 = card();
        backfillAnchor = card4;

        LinearLayout monthBar = new LinearLayout(this);
        monthBar.setOrientation(LinearLayout.HORIZONTAL);
        monthBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = arrow("‹");
        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(-1);
            }
        });
        TextView next = arrow("›");
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(1);
            }
        });
        tvMonthLabel = new TextView(this);
        tvMonthLabel.setTextSize(14);
        tvMonthLabel.setTextColor(getResources().getColor(R.color.ink));
        tvMonthLabel.setGravity(Gravity.CENTER);
        tvMonthLabel.setTypeface(Typeface.DEFAULT_BOLD);
        monthBar.addView(prev, new LinearLayout.LayoutParams(dp(40), dp(40)));
        monthBar.addView(tvMonthLabel, new LinearLayout.LayoutParams(0, dp(40), 1f));
        monthBar.addView(next, new LinearLayout.LayoutParams(dp(40), dp(40)));
        card4.addView(monthBar);

        gridWrap = new LinearLayout(this);
        gridWrap.setOrientation(LinearLayout.VERTICAL);
        gridWrap.setPadding(0, dp(4), 0, dp(6));
        card4.addView(gridWrap);

        TextView legend = new TextView(this);
        legend.setText("赭石实心 = 已签 · 圆圈 = 今天 · 浅灰 = 休息日");
        legend.setTextSize(11);
        legend.setTextColor(getResources().getColor(R.color.ink3));
        legend.setPadding(dp(14), dp(2), dp(14), dp(12));
        card4.addView(legend);
        root.addView(card4);

        // ---- 保存按钮
        TextView save = new TextView(this);
        save.setText("保存并生效");
        save.setTextSize(16);
        save.setTextColor(Color.WHITE);
        save.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(getResources().getColor(R.color.accent));
        bg.setCornerRadius(dp(24));
        save.setBackground(bg);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        sp.topMargin = dp(22);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        root.addView(save, sp);

        TextView tip = new TextView(this);
        tip.setText("补签会立刻保存，不用点下面的按钮。");
        tip.setTextSize(11);
        tip.setTextColor(getResources().getColor(R.color.ink3));
        tip.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = dp(10);
        root.addView(tip, tipLp);

        return scroll;
    }

    private TextView section(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(getResources().getColor(R.color.ink3));
        t.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20);
        lp.bottomMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundResource(R.drawable.card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        l.setLayoutParams(lp);
        l.setPadding(0, dp(4), 0, dp(4));
        return l;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(getResources().getColor(R.color.line));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
        lp.leftMargin = dp(14);
        lp.rightMargin = dp(14);
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout row(String label, View right, View.OnClickListener click) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(52));
        l.setPadding(dp(14), dp(4), dp(14), dp(4));

        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(15);
        t.setTextColor(getResources().getColor(R.color.ink));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT));
        l.addView(t);

        if (right != null) {
            l.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        if (click != null) {
            l.setOnClickListener(click);
            l.setClickable(true);
        }
        return l;
    }

    private TextView valueText(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15);
        t.setTextColor(getResources().getColor(R.color.ink2));
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        t.setTypeface(Typeface.MONOSPACE);
        return t;
    }

    private EditText numberInput(String s) {
        EditText e = new EditText(this);
        e.setText(s);
        e.setTextSize(15);
        e.setTextColor(getResources().getColor(R.color.ink2));
        e.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        e.setTypeface(Typeface.MONOSPACE);
        e.setSingleLine(true);
        e.setBackground(null);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setPadding(0, 0, 0, 0);
        return e;
    }

    private RadioButton radio(String text, String value) {
        RadioButton r = new RadioButton(this);
        r.setText(text);
        r.setTextSize(15);
        r.setTag(value);
        r.setTextColor(getResources().getColor(R.color.ink));
        r.setButtonTintList(android.content.res.ColorStateList.valueOf(
                getResources().getColor(R.color.accent)));
        return r;
    }

    private TextView arrow(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(20);
        t.setTextColor(getResources().getColor(R.color.ink2));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void bindValues() {
        ((RadioButton) rgRest.getChildAt(0)).setChecked(!"single".equals(cfg.restMode));
        ((RadioButton) rgRest.getChildAt(1)).setChecked("single".equals(cfg.restMode));
        ((RadioButton) rgSingle.getChildAt(0)).setChecked(cfg.singleRest == 5);
        ((RadioButton) rgSingle.getChildAt(1)).setChecked(cfg.singleRest != 5);
        setSingleEnabled("single".equals(cfg.restMode));
    }

    private void setSingleEnabled(boolean enabled) {
        for (int i = 0; i < rgSingle.getChildCount(); i++) {
            View v = rgSingle.getChildAt(i);
            v.setEnabled(enabled);
            v.setAlpha(enabled ? 1f : 0.35f);
        }
    }

    private void pickTime(final TextView target, int secs) {
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                target.setText(String.format(Locale.US, "%02d:%02d", hourOfDay, minute));
                updatePreview();
            }
        }, secs / 3600, (secs % 3600) / 60, true).show();
    }

    // ---------------------------------------------------------------- 预览与保存

    private Config draft() {
        Config d = new Config(this);
        d.salary = parseDouble(etSalary.getText().toString(), 0);
        d.workStart = tvStart.getText().toString();
        d.workEnd = tvEnd.getText().toString();
        d.lunchStart = tvLunchStart.getText().toString();
        d.lunchMinutes = (int) parseDouble(etLunchMin.getText().toString(), 0);
        d.restMode = rgRest.getCheckedRadioButtonId() == 1002 ? "single" : "double";
        d.singleRest = rgSingle.getCheckedRadioButtonId() == 2002 ? 6 : 5;
        return d;
    }

    private void updatePreview() {
        Config d = draft();
        int n = cal.workdaysInMonth(today[0], today[1], d);
        double dayWage = (n > 0 && d.salary > 0) ? d.salary / n : 0;
        double perSec = d.workSeconds() > 0 ? dayWage / d.workSeconds() : 0;
        int hours = d.workSeconds() / 3600;
        int mins = (d.workSeconds() % 3600) / 60;
        tvPreview.setText(today[1] + " 月共 " + n + " 个工作日\n"
                + "日工资 ¥" + DateUtil.money(dayWage) + "　每秒 ¥"
                + String.format(Locale.US, "%.4f", perSec) + "\n"
                + "有效工时 " + hours + " 小时 " + mins + " 分 · 午休 "
                + d.lunchMinutes + " 分钟");
    }

    private double parseDouble(String s, double def) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private void save() {
        Config d = draft();
        if (d.salary < 0) {
            toast("月薪不能是负数");
            return;
        }
        if (d.endSecs() <= d.startSecs()) {
            toast("下班时间要晚于上班时间");
            return;
        }
        if (d.lunchMinutes < 0 || d.lunchMinutes > 300) {
            toast("午休时长请填 0–300 分钟");
            return;
        }
        cfg.salary = d.salary;
        cfg.workStart = d.workStart;
        cfg.workEnd = d.workEnd;
        cfg.lunchStart = d.lunchStart;
        cfg.lunchMinutes = d.lunchMinutes;
        cfg.restMode = d.restMode;
        cfg.singleRest = d.singleRest;
        cfg.save();
        toast("已保存");
        finish();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- 补签日历

    private void shiftMonth(int delta) {
        int idx = viewYear * 12 + (viewMonth - 1) + delta;
        int ny = idx / 12, nm = idx % 12 + 1;
        if (ny < 2020 || ny > 2035) return;
        viewYear = ny;
        viewMonth = nm;
        rebuildGrid();
    }

    private void rebuildGrid() {
        gridWrap.removeAllViews();
        tvMonthLabel.setText(viewYear + " 年 " + viewMonth + " 月");

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        String[] wd = {"一", "二", "三", "四", "五", "六", "日"};
        for (int i = 0; i < 7; i++) {
            TextView t = new TextView(this);
            t.setText(wd[i]);
            t.setTextSize(11);
            t.setTextColor(getResources().getColor(R.color.ink3));
            t.setGravity(Gravity.CENTER);
            head.addView(t, new LinearLayout.LayoutParams(0, dp(24), 1f));
        }
        gridWrap.addView(head);

        int firstWeekday = DateUtil.pyWeekday(viewYear, viewMonth, 1);
        int total = DateUtil.daysInMonth(viewYear, viewMonth);
        int day = 1;
        int rowIndex = 0;
        while (day <= total) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 7; col++) {
                if ((rowIndex == 0 && col < firstWeekday) || day > total) {
                    TextView blank = new TextView(this);
                    row.addView(blank, new LinearLayout.LayoutParams(0, dp(40), 1f));
                    continue;
                }
                final int d = day;
                row.addView(dayCell(d), new LinearLayout.LayoutParams(0, dp(40), 1f));
                day++;
            }
            gridWrap.addView(row);
            rowIndex++;
        }
    }

    private TextView dayCell(final int day) {
        int[] date = {viewYear, viewMonth, day};
        boolean work = cal.isWorkday(viewYear, viewMonth, day, cfg);
        boolean signed = checks.isChecked(date);
        boolean isToday = DateUtil.compare(date, today) == 0;
        boolean future = DateUtil.compare(date, today) > 0;

        TextView t = new TextView(this);
        t.setText(String.valueOf(day));
        t.setGravity(Gravity.CENTER);
        t.setTextSize(12);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);

        if (signed) {
            bg.setColor(getResources().getColor(R.color.accent));
            t.setBackground(bg);
            t.setTextColor(Color.WHITE);
        } else if (isToday) {
            bg.setColor(Color.TRANSPARENT);
            bg.setStroke(Math.max(1, dp(1)), getResources().getColor(R.color.accent));
            t.setBackground(bg);
            t.setTextColor(getResources().getColor(R.color.ink));
        } else if (!work) {
            t.setTextColor(getResources().getColor(R.color.muted));
        } else if (future) {
            t.setTextColor(getResources().getColor(R.color.bar_bg));
        } else {
            t.setTextColor(getResources().getColor(R.color.ink));
        }

        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDayTap(day);
            }
        });
        return t;
    }

    private void onDayTap(final int day) {
        final int[] date = {viewYear, viewMonth, day};
        if (DateUtil.compare(date, today) > 0) {
            toast("还没到那天");
            return;
        }
        if (!cal.isWorkday(date[0], date[1], date[2], cfg)) {
            toast("休息日，不用签");
            return;
        }
        if (checks.isChecked(date)) {
            new AlertDialog.Builder(this)
                    .setTitle(DateUtil.key(date) + " " + DateUtil.weekdayCn(date[0], date[1], date[2]))
                    .setMessage("这天已经签到了，要撤销吗？")
                    .setPositiveButton("撤销签到", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            checks.unmark(date);
                            rebuildGrid();
                            toast("已撤销 " + DateUtil.key(date));
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        double amount = model.dayWageFor(date[0], date[1]);
        checks.mark(date, amount, true);
        rebuildGrid();
        toast("已补签 " + DateUtil.key(date) + " · ¥" + DateUtil.money(amount));
    }
}
