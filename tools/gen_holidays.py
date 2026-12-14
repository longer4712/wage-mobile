#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成「推算版」节假日 JSON（供官方数据尚未发布的年份使用）。

官方安排由国务院办公厅每年 11-12 月发布次年方案，因此 2028 及以后目前无官方数据。
本脚本按《全国年节及纪念日放假办法》（2024-11 修订，2025 起施行）的 13 天法定假日推算：

    元旦 1 天 + 春节 4 天（除夕、初一、初二、初三）+ 清明 1 天 + 劳动节 2 天
    + 端午 1 天 + 中秋 1 天 + 国庆 3 天 = 13 天

为什么不推算调休：调休的本质是把周末与法定日互换位置，并补上等量周末班，
**年度工作日总数与「只放法定日」完全一致**；推算具体哪几个周末上班没有意义
（官方可能调前后，甚至不调）。所以这里只标注法定放假日，其余交给周末规则。

用法：
    python3 tools/gen_holidays.py 2028 2029 2030
    python3 tools/gen_holidays.py --check 2025 2026 2027   # 与官方文件比对
"""
import json
import os
import sys
import datetime

from lunardate import LunarDate
import cnlunar

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "assets")

SCHEMA = "https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/schema.json"
ID = "https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/{}.json"


def qingming(y):
    """清明节气所在日。"""
    for d in range(3, 7):
        if "清明" in str(cnlunar.Lunar(datetime.datetime(y, 4, d), godType="8char").todaySolarTerms):
            return datetime.date(y, 4, d)
    raise RuntimeError("清明 not found for %d" % y)


def chunjie(y):
    """返回 (除夕, 初一, 初二, 初三)。"""
    d1 = LunarDate(y, 1, 1).to_solar_date()
    return [d1 - datetime.timedelta(days=1)] + [d1 + datetime.timedelta(days=i) for i in range(3)]


def build(y):
    """返回 [(date, name), ...]，已按日期排序并合并同日多节日。"""
    item = {}
    def add(d, name):
        item.setdefault(d, []).append(name)

    add(datetime.date(y, 1, 1), "元旦")
    for i, d in enumerate(chunjie(y)):
        add(d, "春节" if i else "除夕")
    add(qingming(y), "清明节")
    add(datetime.date(y, 5, 1), "劳动节")
    add(datetime.date(y, 5, 2), "劳动节")
    add(LunarDate(y, 5, 5).to_solar_date(), "端午节")
    add(LunarDate(y, 8, 15).to_solar_date(), "中秋节")
    for i in range(3):
        add(datetime.date(y, 10, 1 + i), "国庆节")

    out = []
    for d in sorted(item):
        names = item[d]
        # 同名去重，保持出现顺序
        seen, uniq = set(), []
        for n in names:
            if n not in seen:
                seen.add(n)
                uniq.append(n)
        out.append((d, "、".join(uniq) if len(uniq) > 1 else uniq[0]))
    return out


def write(y):
    days = [{"name": n, "date": d.isoformat(), "isOffDay": True} for d, n in build(y)]
    payload = {
        "$schema": SCHEMA,
        "$id": ID.format(y),
        "year": y,
        "papers": [],
        "estimated": True,
        "note": ("官方尚未发布，按 13 天法定假日推算，未含调休。"
                 "调休只互换周末与法定日，年度工作日总数与本表一致。"),
        "days": days,
    }
    path = os.path.join(ASSETS, "holidays-%d.json" % y)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)
        f.write("\n")
    print("写出 %s（%d 条）" % (path, len(days)))
    for d, n in build(y):
        print("   %s %s %s" % (d.isoformat(), "周" + "一二三四五六日"[d.weekday()], n))


def check(y):
    """用官方文件验证推算：推算的每一天都必须是官方放假日的子集。"""
    path = os.path.join(ASSETS, "holidays-%d.json" % y)
    off = json.load(open(path, encoding="utf-8"))
    official = {x["date"] for x in off["days"] if x["isOffDay"]}
    mine = build(y)
    miss = [(d, n) for d, n in mine if d.isoformat() not in official]
    print("%d 推算 %d 天，官方放假日 %d 天，缺失 %d 天 %s"
          % (y, len(mine), len(official), len(miss),
             "" if not miss else "→ " + ", ".join("%s %s" % (d, n) for d, n in miss)))
    return not miss


def workdays(y, offs):
    """按「法定放假日 + 周末休息」统计全年工作日。"""
    s = {d.isoformat() for d, _ in offs}
    n, d = 0, datetime.date(y, 1, 1)
    while d.year == y:
        if d.weekday() < 5 and d.isoformat() not in s:
            n += 1
        d += datetime.timedelta(days=1)
    return n


if __name__ == "__main__":
    args = sys.argv[1:]
    if args and args[0] == "--check":
        ok = all(check(int(a)) for a in args[1:])
        sys.exit(0 if ok else 1)
    for a in args:
        y = int(a)
        write(y)
        off = json.load(open(os.path.join(ASSETS, "holidays-%d.json" % y), encoding="utf-8"))
        print("   → 按「法定日 + 周末」计，%d 年工作日 %d 天\n"
              % (y, workdays(y, [(datetime.date.fromisoformat(x["date"]), x["name"]) for x in off["days"]])))
