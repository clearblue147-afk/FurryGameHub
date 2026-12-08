package com.clearblue.minitools;

import android.content.Context;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;

/** 扩展工具第二批：金融汇率、时间、随机、颜色。 */
final class Extra2 {

    static void addAll() {
        money();
        time();
        rand();
        color();
        Extra3.addAll();
    }

    private static Tool.In I(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.I(zh, tw, en, hz, htw, hen);
    }

    private static Tool.In M(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.M(zh, tw, en, hz, htw, hen);
    }

    private static String T(Context c, String zh, String tw, String en) { return L.t(c, zh, tw, en); }

    private static final Random RND = new Random();

    // ======================= 金融 =======================
    private static void money() {
        Tools.add(new Tool("fx.convert", "money", "汇率换算", "匯率換算", "Currency converter",
                "按最新汇率把一种货币换成另一种；没网时用内置参考值，仍可算",
                "依最新匯率把一種貨幣換成另一種；沒網時用內建參考值，仍可算",
                "Convert between currencies at the latest rate, or the built-in reference when offline.",
                new Tool.In[]{I("金额", "金額", "Amount", "例如 1000", "例如 1000", "e.g. 1000"),
                        I("从（货币代码）", "從（貨幣代碼）", "From (code)", "CNY / USD / JPY", "CNY / USD / JPY", "CNY / USD / JPY"),
                        I("到（货币代码）", "到（貨幣代碼）", "To (code)", "USD / EUR / JPY", "USD / EUR / JPY", "USD / EUR / JPY")},
                (c, in) -> {
                    String from = Rates.norm(in[1]), to = Rates.norm(in[2]);
                    double amount = Extra.n(in, 0);
                    double v = Rates.convert(c, amount, from, to);
                    double unit = Rates.convert(c, 1, from, to);
                    return Kit.fmt(amount, 2) + " " + from + " = " + Kit.fmt(v, 4) + " " + to
                            + "\n" + T(c, "1 " + from + " ≈ ", "1 " + from + " ≈ ", "1 " + from + " ≈ ") + Kit.fmt(unit, 6) + " " + to
                            + "\n" + T(c, "1 " + to + " ≈ ", "1 " + to + " ≈ ", "1 " + to + " ≈ ") + Kit.fmt(1 / unit, 6) + " " + from
                            + "\n" + Rates.stamp(c);
                }, false, true));

        Tools.add(new Tool("fx.table", "money", "汇率表", "匯率表", "Rate table",
                "以某货币为基准，看常见货币的最新汇率；顺便试试联网更新",
                "以某貨幣為基準，看常見貨幣的最新匯率；順便試試連網更新",
                "Common rates against one base currency.",
                new Tool.In[]{I("基准货币", "基準貨幣", "Base", "CNY", "CNY", "CNY")},
                (c, in) -> {
                    String base = Rates.norm(in[0]);
                    StringBuilder sb = new StringBuilder();
                    sb.append(T(c, "1 " + base + " 可换：\n", "1 " + base + " 可換：\n", "1 " + base + " buys:\n"));
                    for (String code : Rates.MAJOR) {
                        if (code.equals(base)) continue;
                        double v = Rates.convert(c, 1, base, code);
                        sb.append(String.format(Locale.US, "%-4s %-14s %s\n", code, Rates.name(c, code), Kit.fmt(v, 4)));
                    }
                    sb.append('\n').append(Rates.stamp(c));
                    return sb.toString().trim();
                }, true));

        Tools.add(Tools.tLong("money.compound", "money", "复利终值", "複利終值", "Compound interest",
                "本金按年利率滚 n 年，给出终值和利息", "本金依年利率滾 n 年，給出終值和利息", "Principal with compound interest.",
                new Tool.In[]{I("本金", "本金", "Principal", "例如 10000", "例如 10000", "e.g. 10000"),
                        I("年利率 %", "年利率 %", "Annual %", "例如 3.5", "例如 3.5", "e.g. 3.5"),
                        I("年数", "年數", "Years", "例如 5", "例如 5", "e.g. 5"),
                        I("每年复利次数", "每年複利次數", "Per year", "1=年 12=月 365=日", "1=年 12=月 365=日", "1, 12 or 365")},
                (c, in) -> {
                    double p = Extra.n(in, 0), r = Extra.n(in, 1) / 100, y = Extra.n(in, 2);
                    int k = (int) Math.max(1, Extra.n(in, 3));
                    double end = p * Math.pow(1 + r / k, k * y);
                    return T(c, "终值：", "終值：", "Final: ") + Kit.money(end)
                            + "\n" + T(c, "利息：", "利息：", "Interest: ") + Kit.money(end - p)
                            + "\n" + T(c, "相当于每年 ", "相當於每年 ", "Effective per year: ")
                            + Kit.fmt((Math.pow(1 + r / k, k) - 1) * 100, 3) + "%";
                }));

        Tools.add(Tools.tLong("money.simple", "money", "单利", "單利", "Simple interest",
                "只按本金计息", "只按本金計息", "Interest on the principal only.",
                new Tool.In[]{I("本金", "本金", "Principal", "例如 10000", "例如 10000", "e.g. 10000"),
                        I("年利率 %", "年利率 %", "Annual %", "例如 3", "例如 3", "e.g. 3"),
                        I("年数", "年數", "Years", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double p = Extra.n(in, 0), r = Extra.n(in, 1) / 100, y = Extra.n(in, 2);
                    double i = p * r * y;
                    return T(c, "利息：", "利息：", "Interest: ") + Kit.money(i)
                            + "\n" + T(c, "本息合计：", "本息合計：", "Total: ") + Kit.money(p + i);
                }));

        Tools.add(Tools.tLong("money.cagr", "money", "年化收益率", "年化收益率", "CAGR",
                "从期初到期末，每年平均增长多少", "從期初到期末，每年平均成長多少", "Average yearly growth between two values.",
                new Tool.In[]{I("期初金额", "期初金額", "Start", "例如 10000", "例如 10000", "e.g. 10000"),
                        I("期末金额", "期末金額", "End", "例如 18000", "例如 18000", "e.g. 18000"),
                        I("年数", "年數", "Years", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1), y = Extra.n(in, 2);
                    if (a <= 0 || y <= 0) throw new IllegalArgumentException("range");
                    double g = Math.pow(b / a, 1 / y) - 1;
                    return T(c, "年化：", "年化：", "CAGR: ") + Kit.fmt(g * 100, 3) + "%"
                            + "\n" + T(c, "总增长：", "總成長：", "Total growth: ") + Kit.fmt((b / a - 1) * 100, 2) + "%"
                            + "\n" + T(c, "倍率：", "倍率：", "Multiple: ") + Kit.fmt(b / a, 3) + "×";
                }));

        Tools.add(Tools.tLong("money.real", "money", "通胀后实际收益", "通膨後實際收益", "After inflation",
                "名义收益扣掉通胀，还剩多少购买力", "名目收益扣掉通膨，還剩多少購買力", "Purchasing power left after inflation.",
                new Tool.In[]{I("年化收益 %", "年化收益 %", "Return %", "例如 5", "例如 5", "e.g. 5"),
                        I("通胀率 %", "通膨率 %", "Inflation %", "例如 2.5", "例如 2.5", "e.g. 2.5"),
                        I("年数", "年數", "Years", "例如 10", "例如 10", "e.g. 10")},
                (c, in) -> {
                    double r = Extra.n(in, 0) / 100, f = Extra.n(in, 1) / 100, y = Extra.n(in, 2);
                    double nominal = Math.pow(1 + r, y), real = Math.pow((1 + r) / (1 + f), y);
                    return T(c, "一万元十年后名义：", "一萬元十年後名目：", "10k after N years, nominal: ") + Kit.money(10000 * nominal)
                            + "\n" + T(c, "按今天购买力：", "依今天購買力：", "In today's money: ") + Kit.money(10000 * real)
                            + "\n" + T(c, "实际年化：", "實際年化：", "Real rate: ") + Kit.fmt(((1 + r) / (1 + f) - 1) * 100, 3) + "%";
                }));

        Tools.add(Tools.tLong("money.installment", "money", "分期真实利率", "分期真實利率", "Instalment rate",
                "每期只收手续费的分期，真实年化比名义高不少",
                "每期只收手續費的分期，真實年化比名目高不少",
                "Fee-only instalments hide a much higher real annual rate.",
                new Tool.In[]{I("分期金额", "分期金額", "Amount", "例如 12000", "例如 12000", "e.g. 12000"),
                        I("每期费率 %", "每期費率 %", "Fee per period %", "例如 0.6", "例如 0.6", "e.g. 0.6"),
                        I("期数", "期數", "Periods", "例如 12", "例如 12", "e.g. 12")},
                (c, in) -> {
                    double amt = Extra.n(in, 0), fr = Extra.n(in, 1) / 100;
                    int k = (int) Extra.n(in, 2);
                    if (k <= 0) throw new IllegalArgumentException("range");
                    double pay = amt / k + amt * fr;
                    double irr = irr(amt, pay, k);
                    return T(c, "每期还款：", "每期還款：", "Per period: ") + Kit.money(pay)
                            + "\n" + T(c, "手续费合计：", "手續費合計：", "Total fee: ") + Kit.money(amt * fr * k)
                            + "\n" + T(c, "名义年化：", "名目年化：", "Nominal yearly: ") + Kit.fmt(fr * 12 * 100, 2) + "%"
                            + "\n" + T(c, "真实年化（IRR）：", "真實年化（IRR）：", "Real yearly (IRR): ") + Kit.fmt(irr * 1200, 2) + "%";
                }));

        Tools.add(Tools.tLong("money.stock", "money", "股票盈亏", "股票盈虧", "Stock profit",
                "买卖价差扣掉佣金和印花税后到手多少", "買賣價差扣掉佣金和印花稅後到手多少", "Net profit after commission and tax.",
                new Tool.In[]{I("买入价", "買入價", "Buy", "例如 10.50", "例如 10.50", "e.g. 10.50"),
                        I("卖出价", "賣出價", "Sell", "例如 12.30", "例如 12.30", "e.g. 12.30"),
                        I("股数", "股數", "Shares", "例如 1000", "例如 1000", "e.g. 1000"),
                        I("佣金率 %", "佣金率 %", "Commission %", "默认 0.03", "預設 0.03", "default 0.03")},
                (c, in) -> {
                    double buy = Extra.n(in, 0), sell = Extra.n(in, 1), q = Extra.n(in, 2);
                    double cr = in.length > 3 && !in[3].trim().isEmpty() ? Extra.n(in, 3) / 100 : 0.0003;
                    double gross = (sell - buy) * q;
                    double fee = (buy + sell) * q * cr;
                    double tax = sell * q * 0.0005;
                    double net = gross - fee - tax;
                    return T(c, "毛盈亏：", "毛盈虧：", "Gross: ") + Kit.money(gross)
                            + "\n" + T(c, "佣金：", "佣金：", "Commission: ") + Kit.money(fee)
                            + "\n" + T(c, "卖出印花税：", "賣出印花稅：", "Sell tax: ") + Kit.money(tax)
                            + "\n" + T(c, "净盈亏：", "淨盈虧：", "Net: ") + Kit.money(net)
                            + "\n" + T(c, "收益率：", "收益率：", "Return: ") + Kit.fmt(net / (buy * q) * 100, 2) + "%";
                }));

        Tools.add(Tools.t("money.fee", "money", "手续费", "手續費", "Fee",
                "按比例算手续费和实际到账", "依比例算手續費和實際到帳", "Fee and what actually arrives.",
                new Tool.In[]{I("金额", "金額", "Amount", "例如 1000", "例如 1000", "e.g. 1000"),
                        I("费率 %", "費率 %", "Rate %", "例如 0.6", "例如 0.6", "e.g. 0.6")},
                (c, in) -> {
                    double a = Extra.n(in, 0), r = Extra.n(in, 1) / 100;
                    return T(c, "手续费：", "手續費：", "Fee: ") + Kit.money(a * r)
                            + "\n" + T(c, "实际到账：", "實際到帳：", "Net: ") + Kit.money(a - a * r);
                }));

        Tools.add(Tools.tLong("money.sip", "money", "定投终值", "定投終值", "Monthly investing",
                "每月固定投入，按年化收益滚 n 年", "每月固定投入，依年化收益滾 n 年", "Monthly contributions grown at an annual rate.",
                new Tool.In[]{I("每月投入", "每月投入", "Monthly", "例如 1000", "例如 1000", "e.g. 1000"),
                        I("年化收益 %", "年化收益 %", "Annual %", "例如 6", "例如 6", "e.g. 6"),
                        I("年数", "年數", "Years", "例如 10", "例如 10", "e.g. 10")},
                (c, in) -> {
                    double m = Extra.n(in, 0), r = Extra.n(in, 1) / 100 / 12, y = Extra.n(in, 2);
                    int n = (int) Math.round(y * 12);
                    double end = r == 0 ? m * n : m * (Math.pow(1 + r, n) - 1) / r;
                    double paid = m * n;
                    return T(c, "期末总额：", "期末總額：", "Final: ") + Kit.money(end)
                            + "\n" + T(c, "累计投入：", "累計投入：", "Contributed: ") + Kit.money(paid)
                            + "\n" + T(c, "收益：", "收益：", "Gain: ") + Kit.money(end - paid)
                            + "\n" + T(c, "收益率：", "收益率：", "Return: ") + Kit.fmt((end / paid - 1) * 100, 2) + "%";
                }));
    }

    /** 等额本息下的月利率，用二分法逼近。 */
    static double irr(double principal, double pay, int periods) {
        double lo = 0, hi = 0.2;
        for (int i = 0; i < 80; i++) {
            double mid = (lo + hi) / 2;
            double total = mid == 0 ? pay * periods : pay * (1 - Math.pow(1 + mid, -periods)) / mid;
            if (total > principal) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2 * 12;
    }

    // ======================= 时间 =======================
    private static void time() {
        Tools.add(new Tool("time.world", "time", "世界时间", "世界時間", "World clock",
                "几个主要城市现在几点", "幾個主要城市現在幾點", "What time it is in major cities.",
                new Tool.In[0], (c, in) -> {
                    String[][] z = {{"Asia/Shanghai", "北京"}, {"Asia/Tokyo", "东京"}, {"Asia/Seoul", "首尔"},
                            {"Asia/Singapore", "新加坡"}, {"Asia/Dubai", "迪拜"}, {"Europe/London", "伦敦"},
                            {"Europe/Paris", "巴黎"}, {"Europe/Moscow", "莫斯科"}, {"America/New_York", "纽约"},
                            {"America/Los_Angeles", "洛杉矶"}, {"Australia/Sydney", "悉尼"}};
                    long now = System.currentTimeMillis();
                    StringBuilder sb = new StringBuilder();
                    for (String[] p : z) {
                        SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.US);
                        f.setTimeZone(TimeZone.getTimeZone(p[0]));
                        sb.append(p[1]).append("  ").append(f.format(new Date(now))).append('\n');
                    }
                    return sb.toString().trim();
                }, true));

        Tools.add(Tools.t("time.tz", "time", "时区换算", "時區換算", "Time zone convert",
                "把一个时区的时间换到另一个时区，偏移用 UTC+8 这种写法",
                "把一個時區的時間換到另一個時區，偏移用 UTC+8 這種寫法",
                "Shift a local time between UTC offsets.",
                new Tool.In[]{I("时间", "時間", "Time", "2026-12-06 10:00", "2026-12-06 10:00", "2026-12-06 10:00"),
                        I("原偏移", "原偏移", "From UTC", "例 +8", "例 +8", "e.g. +8"),
                        I("目标偏移", "目標偏移", "To UTC", "例 -5", "例 -5", "e.g. -5")},
                (c, in) -> {
                    long base = Kit.parseDate(in[0], "yyyy-MM-dd HH:mm");
                    double from = Extra.n(in, 1), to = Extra.n(in, 2);
                    long ms = base + (long) ((to - from) * 3600_000L);
                    return Kit.date(ms, "yyyy-MM-dd HH:mm") + "  (UTC" + (to >= 0 ? "+" : "") + Kit.fmt(to, 0) + ")";
                }));

        Tools.add(Tools.t("time.weekno", "time", "一年第几周", "一年第幾週", "Week of year",
                "按周一开始的周数，顺便给季度和年内天数", "依週一開始的週數，順便給季度和年內天數", "Week, quarter and day of year.",
                new Tool.In[]{I("日期", "日期", "Date", "2026-12-06", "2026-12-06", "2026-12-06")},
                (c, in) -> {
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setFirstDayOfWeek(Calendar.MONDAY);
                    cal.setMinimalDaysInFirstWeek(4);
                    cal.setTimeInMillis(Kit.flexibleDate(in[0]));
                    return T(c, "第 ", "第 ", "Week ") + cal.get(Calendar.WEEK_OF_YEAR) + T(c, " 周", " 週", "")
                            + "\n" + T(c, "第 ", "第 ", "Quarter ") + (cal.get(Calendar.MONTH) / 3 + 1) + T(c, " 季度", " 季度", "")
                            + "\n" + T(c, "年内第 ", "年內第 ", "Day ") + cal.get(Calendar.DAY_OF_YEAR) + T(c, " 天", " 天", " of the year");
                }));

        Tools.add(Tools.t("time.zodiac", "time", "星座", "星座", "Star sign",
                "按出生月日查星座", "依出生月日查星座", "Star sign from month and day.",
                new Tool.In[]{I("生日", "生日", "Birthday", "例如 12-06", "例如 12-06", "e.g. 12-06")},
                (c, in) -> {
                    String s = in[0].replace("/", "-").replace(".", "-").trim();
                    String[] p = s.split("-");
                    int m, d;
                    if (p.length >= 3) { m = Integer.parseInt(p[1]); d = Integer.parseInt(p[2]); }
                    else if (p.length == 2) { m = Integer.parseInt(p[0]); d = Integer.parseInt(p[1]); }
                    else throw new IllegalArgumentException("date");
                    if (m < 1 || m > 12 || d < 1 || d > 31) throw new IllegalArgumentException("date");
                    int[] cut = {20, 19, 21, 20, 21, 22, 23, 23, 23, 24, 23, 22};
                    String[] zn = {"摩羯座", "水瓶座", "双鱼座", "白羊座", "金牛座", "双子座", "巨蟹座", "狮子座", "处女座", "天秤座", "天蝎座", "射手座", "摩羯座"};
                    String[] zt = {"摩羯座", "水瓶座", "雙魚座", "牡羊座", "金牛座", "雙子座", "巨蟹座", "獅子座", "處女座", "天秤座", "天蠍座", "射手座", "摩羯座"};
                    String[] ze = {"Capricorn", "Aquarius", "Pisces", "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn"};
                    int idx = d < cut[m - 1] ? m - 1 : m;
                    return L.t(c, zn[idx], zt[idx], ze[idx]);
                }));

        Tools.add(Tools.t("time.shengxiao", "time", "生肖", "生肖", "Chinese zodiac",
                "按年份查生肖和干支", "依年份查生肖和干支", "Zodiac animal and stem-branch for a year.",
                new Tool.In[]{I("年份", "年份", "Year", "例如 1998", "例如 1998", "e.g. 1998")},
                (c, in) -> {
                    int y = (int) Extra.n(in, 0);
                    String[] an = {"鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪"};
                    String[] at = {"鼠", "牛", "虎", "兔", "龍", "蛇", "馬", "羊", "猴", "雞", "狗", "豬"};
                    String[] ae = {"Rat", "Ox", "Tiger", "Rabbit", "Dragon", "Snake", "Horse", "Goat", "Monkey", "Rooster", "Dog", "Pig"};
                    String[] gan = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
                    String[] zhi = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
                    int i = Math.floorMod(y - 1984, 12);
                    return L.t(c, an[i], at[i], ae[i]) + "  " + gan[Math.floorMod(y - 1984, 10)] + zhi[i] + "年";
                }));

        Tools.add(Tools.t("time.leap", "time", "闰年判断", "閏年判斷", "Leap year",
                "是不是闰年，二月几天", "是不是閏年，二月幾天", "Whether a year is a leap year.",
                new Tool.In[]{I("年份", "年份", "Year", "例如 2028", "例如 2028", "e.g. 2028")},
                (c, in) -> {
                    int y = (int) Extra.n(in, 0);
                    boolean leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0;
                    return (leap ? T(c, y + " 是闰年", y + " 是閏年", y + " is a leap year")
                            : T(c, y + " 不是闰年", y + " 不是閏年", y + " is not a leap year"))
                            + "\n" + T(c, "二月 ", "二月 ", "February: ") + (leap ? 29 : 28) + T(c, " 天", " 天", " days")
                            + "\n" + T(c, "全年 ", "全年 ", "Year: ") + (leap ? 366 : 365) + T(c, " 天", " 天", " days");
                }));

        Tools.add(Tools.t("time.valid", "time", "日期合法性", "日期合法性", "Validate date",
                "查查这个日期到底存不存在", "查查這個日期到底存不存在", "Whether a date really exists.",
                new Tool.In[]{I("日期", "日期", "Date", "2026-02-30 试试看", "2026-02-30 試試看", "try 2026-02-30")},
                (c, in) -> {
                    String s = in[0].replace("/", "-").replace(".", "-").trim();
                    String[] p = s.split("-");
                    if (p.length != 3) throw new IllegalArgumentException("date");
                    int y = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]), d = Integer.parseInt(p[2]);
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.clear();
                    cal.set(y, m - 1, d);
                    boolean ok = cal.get(Calendar.YEAR) == y && cal.get(Calendar.MONTH) == m - 1 && cal.get(Calendar.DAY_OF_MONTH) == d;
                    return ok ? T(c, "有效，而且是", "有效，而且是", "Valid, and it is ") + weekday(c, cal)
                            : T(c, "这个日期不存在。", "這個日期不存在。", "That date does not exist.");
                }));

        Tools.add(Tools.t("time.gap", "time", "两个时刻相差", "兩個時刻相差", "Time difference",
                "两个 HH:mm 之间差几分几秒", "兩個 HH:mm 之間差幾分幾秒", "Minutes between two clock times.",
                new Tool.In[]{I("开始 HH:mm", "開始 HH:mm", "Start HH:mm", "09:15", "09:15", "09:15"),
                        I("结束 HH:mm", "結束 HH:mm", "End HH:mm", "17:40", "17:40", "17:40")},
                (c, in) -> {
                    int a = minutes(in[0]), b = minutes(in[1]);
                    int d = b - a;
                    if (d < 0) d += 24 * 60;
                    return d / 60 + T(c, " 小时 ", " 小時 ", " h ") + d % 60 + T(c, " 分钟", " 分鐘", " min")
                            + "\n" + T(c, "共 ", "共 ", "Total ") + d + T(c, " 分钟", " 分鐘", " minutes");
                }));

        Tools.add(Tools.t("time.addhm", "time", "时间加减", "時間加減", "Add hours",
                "从一个时刻加上小时和分钟，结果可能跨天",
                "從一個時刻加上小時和分鐘，結果可能跨天",
                "Add hours and minutes to a clock time; may cross midnight.",
                new Tool.In[]{I("时间 HH:mm", "時間 HH:mm", "Time HH:mm", "22:30", "22:30", "22:30"),
                        I("加几小时", "加幾小時", "Hours", "例如 3", "例如 3", "e.g. 3"),
                        I("加几分钟", "加幾分鐘", "Minutes", "例如 45", "例如 45", "e.g. 45")},
                (c, in) -> {
                    int total = minutes(in[0]) + (int) (Extra.n(in, 1) * 60) + (int) Extra.n(in, 2);
                    int day = Math.floorDiv(total, 1440);
                    int t = Math.floorMod(total, 1440);
                    return String.format(Locale.US, "%02d:%02d", t / 60, t % 60)
                            + (day > 0 ? "\n" + T(c, "跨过 ", "跨過 ", "Next day +") + day + T(c, " 天", " 天", "") : "");
                }));

        Tools.add(Tools.t("time.yearend", "time", "距年底天数", "距年底天數", "Days to year end",
                "今年还剩多少天，顺便给百分比", "今年還剩多少天，順便給百分比", "Days left in the year.",
                new Tool.In[]{I("日期（留空为今天）", "日期（留空為今天）", "Date (blank = today)", "2026-12-06", "2026-12-06", "2026-12-06")},
                (c, in) -> {
                    long ms = in[0].trim().isEmpty() ? System.currentTimeMillis() : Kit.flexibleDate(in[0]);
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setTimeInMillis(ms);
                    int y = cal.get(Calendar.YEAR);
                    int doy = cal.get(Calendar.DAY_OF_YEAR);
                    int total = ((y % 4 == 0 && y % 100 != 0) || y % 400 == 0) ? 366 : 365;
                    return T(c, "今年还剩 ", "今年還剩 ", "Days left: ") + (total - doy) + T(c, " 天", " 天", "")
                            + "\n" + T(c, "已过 ", "已過 ", "Elapsed ") + Kit.fmt(doy * 100.0 / total, 1) + "%";
                }));
    }

    private static int minutes(String hhmm) {
        String[] p = hhmm.trim().split(":");
        if (p.length < 2) throw new IllegalArgumentException("date");
        return Integer.parseInt(p[0].trim()) * 60 + Integer.parseInt(p[1].trim());
    }

    private static String weekday(Context c, Calendar cal) {
        String[] zn = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        String[] zt = {"週日", "週一", "週二", "週三", "週四", "週五", "週六"};
        String[] ze = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
        int i = cal.get(Calendar.DAY_OF_WEEK) - 1;
        return L.t(c, zn[i], zt[i], ze[i]);
    }

    // ======================= 随机 =======================
    private static final String[] WORDS = {"薄荷", "纸鸢", "晨雾", "橘子", "青石", "白鹭", "晚风", "松针", "陶土",
            "细雨", "木舟", "灯火", "苔痕", "竹影", "沙丘", "旧铁", "玻璃", "茶烟", "梨白", "苔绿"};

    private static void rand() {
        Tools.add(Tools.t("rand.strength", "rand", "密码强度", "密碼強度", "Password strength",
                "从长度和字符种类估算强度与破解时间", "從長度和字元種類估算強度與破解時間", "Estimate strength and cracking time.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0];
                    if (s.isEmpty()) throw new IllegalArgumentException("empty");
                    int pool = 0;
                    if (s.matches(".*[a-z].*")) pool += 26;
                    if (s.matches(".*[A-Z].*")) pool += 26;
                    if (s.matches(".*\\d.*")) pool += 10;
                    if (s.matches(".*[^a-zA-Z0-9].*")) pool += 33;
                    double bits = s.length() * (Math.log(pool == 0 ? 1 : pool) / Math.log(2));
                    String level = bits < 28 ? T(c, "很弱", "很弱", "very weak")
                            : bits < 40 ? T(c, "较弱", "較弱", "weak")
                            : bits < 60 ? T(c, "一般", "一般", "fair")
                            : bits < 80 ? T(c, "较强", "較強", "strong") : T(c, "很强", "很強", "very strong");
                    double guesses = Math.pow(2, bits - 1);
                    double sec = guesses / 1e10;
                    return T(c, "长度：", "長度：", "Length: ") + s.length()
                            + "\n" + T(c, "字符池：", "字元池：", "Pool: ") + pool
                            + "\n" + T(c, "熵：", "熵：", "Entropy: ") + Kit.fmt(bits, 1) + " bits"
                            + "\n" + T(c, "强度：", "強度：", "Level: ") + level
                            + "\n" + T(c, "离线暴破约：", "離線暴破約：", "Offline crack: ") + human(sec, c);
                }));

        Tools.add(Tools.tLong("rand.hanzi", "rand", "随机汉字", "隨機漢字", "Random characters",
                "按字数生成一串随机汉字", "依字數產生一串隨機漢字", "A run of random CJK characters.",
                new Tool.In[]{I("几个字", "幾個字", "Count", "例如 8", "例如 8", "e.g. 8")},
                (c, in) -> {
                    int k = (int) Extra.n(in, 0);
                    if (k <= 0 || k > 500) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < k; i++) sb.append((char) (0x4E00 + RND.nextInt(0x51A5)));
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("rand.emoji", "rand", "随机表情", "隨機表情", "Random emoji",
                "从常用表情里抽几个", "從常用表情裡抽幾個", "Draw a few emoji.",
                new Tool.In[]{I("几个", "幾個", "Count", "例如 6", "例如 6", "e.g. 6")},
                (c, in) -> {
                    int k = (int) Extra.n(in, 0);
                    String[] pool = {"🌿", "🍊", "🌤", "📚", "🫖", "🧵", "🪴", "🐈", "🍂", "🪁", "🧊", "🌙",
                            "🎧", "🧭", "🪑", "🧺", "🌾", "🍋", "🧶", "🕯"};
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < Math.max(1, Math.min(k, 50)); i++) sb.append(pool[RND.nextInt(pool.length)]).append(' ');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("rand.date", "rand", "随机日期", "隨機日期", "Random date",
                "在两个日期之间随机挑一天", "在兩個日期之間隨機挑一天", "A random day between two dates.",
                new Tool.In[]{I("起", "起", "From", "2026-01-01", "2026-01-01", "2026-01-01"),
                        I("止", "止", "To", "2026-12-31", "2026-12-31", "2026-12-31")},
                (c, in) -> {
                    long a = Kit.flexibleDate(in[0]), b = Kit.flexibleDate(in[1]);
                    long lo = Math.min(a, b), hi = Math.max(a, b);
                    long day = 86400000L;
                    long pick = lo + ((long) (RND.nextDouble() * ((hi - lo) / day + 1))) * day;
                    return Kit.date(pick, "yyyy-MM-dd");
                }));

        Tools.add(Tools.tLong("rand.groups", "rand", "随机分组", "隨機分組", "Split into groups",
                "把名单随机打散后分成若干组", "把名單隨機打散後分成若干組", "Shuffle a list and split it into groups.",
                new Tool.In[]{M("名单", "名單", "Names", "一行一个名字", "一行一個名字", "One name per line"),
                        I("分几组", "分幾組", "Groups", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    List<String> list = new ArrayList<>();
                    for (String x : Kit.splitLines(in[0])) if (!x.trim().isEmpty()) list.add(x.trim());
                    if (list.isEmpty()) throw new IllegalArgumentException("empty");
                    Collections.shuffle(list, RND);
                    int g = Math.max(1, (int) Extra.n(in, 1));
                    List<List<String>> out = new ArrayList<>();
                    for (int i = 0; i < g; i++) out.add(new ArrayList<>());
                    for (int i = 0; i < list.size(); i++) out.get(i % g).add(list.get(i));
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < g; i++) {
                        sb.append(T(c, "第 ", "第 ", "Group ") + (i + 1) + T(c, " 组：", " 組：", ": "));
                        sb.append(Kit.join(out.get(i), "、")).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("rand.passphrase", "rand", "密码短语", "密碼短語", "Passphrase",
                "用几个词拼成好记又够长的口令", "用幾個詞拼成好記又夠長的口令", "A few words joined into a memorable passphrase.",
                new Tool.In[]{I("几个词", "幾個詞", "Words", "例如 4", "例如 4", "e.g. 4")},
                (c, in) -> {
                    int k = Math.max(2, Math.min(10, (int) Extra.n(in, 0)));
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < k; i++) {
                        if (i > 0) sb.append('-');
                        sb.append(WORDS[RND.nextInt(WORDS.length)]);
                    }
                    sb.append('-').append(100 + RND.nextInt(900));
                    return sb.toString();
                }));

        Tools.add(Tools.t("rand.dlt", "rand", "大乐透号码", "大樂透號碼", "Lottery numbers",
                "前区 5 个 1-35，后区 2 个 1-12", "前區 5 個 1-35，後區 2 個 1-12", "Five from 1-35 plus two from 1-12.",
                new Tool.In[0], (c, in) -> {
                    List<Integer> front = pick(35, 5), back = pick(12, 2);
                    Collections.sort(front);
                    Collections.sort(back);
                    return T(c, "前区：", "前區：", "Front: ") + Kit.join(ints(front), " ")
                            + "\n" + T(c, "后区：", "後區", "Back: ").replace("：", "：") + " " + Kit.join(ints(back), " ")
                            + "\n" + T(c, "仅供参考，理性看待。", "僅供參考，理性看待。", "For fun only.");
                }));
    }

    private static List<Integer> pick(int max, int k) {
        List<Integer> pool = new ArrayList<>();
        for (int i = 1; i <= max; i++) pool.add(i);
        Collections.shuffle(pool, RND);
        return new ArrayList<>(pool.subList(0, k));
    }

    private static List<String> ints(List<Integer> l) {
        List<String> out = new ArrayList<>();
        for (int i : l) out.add(String.format(Locale.US, "%02d", i));
        return out;
    }

    static String human(double sec, Context c) {
        if (sec < 1) return T(c, "瞬间", "瞬間", "instantly");
        if (sec < 60) return Kit.fmt(sec, 0) + T(c, " 秒", " 秒", " s");
        if (sec < 3600) return Kit.fmt(sec / 60, 0) + T(c, " 分钟", " 分鐘", " min");
        if (sec < 86400) return Kit.fmt(sec / 3600, 1) + T(c, " 小时", " 小時", " h");
        if (sec < 86400L * 365) return Kit.fmt(sec / 86400, 0) + T(c, " 天", " 天", " days");
        return Kit.fmt(sec / (86400.0 * 365), 1) + T(c, " 年", " 年", " years");
    }

    // ======================= 颜色 =======================
    private static void color() {
        Tools.add(Tools.t("color.alpha", "color", "调整透明度", "調整透明度", "Adjust alpha",
                "在颜色上叠一层不透明度，给出 #AARRGGBB",
                "在顏色上疊一層不透明度，給出 #AARRGGBB",
                "Add an alpha channel and show #AARRGGBB.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C"), I("不透明度 %", "不透明度 %", "Opacity %", "例如 60", "例如 60", "e.g. 60")},
                (c, in) -> {
                    int col = Kit.color(in[0]);
                    int a = (int) Math.round(Math.max(0, Math.min(100, Extra.n(in, 1))) * 255 / 100);
                    String hexA = String.format(Locale.US, "#%02X%06X", a, col & 0xFFFFFF);
                    return hexA + "\n" + T(c, "不透明度：", "不透明度：", "Alpha: ") + Kit.fmt(a * 100.0 / 255, 1) + "%";
                }));

        Tools.add(Tools.tLong("color.gradient", "color", "渐变色阶", "漸變色階", "Gradient steps",
                "两个颜色之间平均取若干档，做图表和配色都方便",
                "兩個顏色之間平均取若干檔，做圖表和配色都方便",
                "Even steps between two colours.",
                new Tool.In[]{I("起始色", "起始色", "From", "#16B98C", "#16B98C", "#16B98C"),
                        I("结束色", "結束色", "To", "#2F4E6B", "#2F4E6B", "#2F4E6B"),
                        I("几档", "幾檔", "Steps", "例如 6", "例如 6", "e.g. 6")},
                (c, in) -> {
                    int a = Kit.color(in[0]), b = Kit.color(in[1]);
                    int k = Math.max(2, Math.min(20, (int) Extra.n(in, 2)));
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < k; i++) {
                        double t = i / (double) (k - 1);
                        int col = Kit.rgb(
                                (int) Math.round(Kit.channel(a, 16) + (Kit.channel(b, 16) - Kit.channel(a, 16)) * t),
                                (int) Math.round(Kit.channel(a, 8) + (Kit.channel(b, 8) - Kit.channel(a, 8)) * t),
                                (int) Math.round(Kit.channel(a, 0) + (Kit.channel(b, 0) - Kit.channel(a, 0)) * t));
                        sb.append(i + 1).append(". ").append(Kit.hexOf(col)).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("color.triadic", "color", "三角配色", "三角配色", "Triadic",
                "色轮上相隔 120° 的两个伙伴色", "色輪上相隔 120° 的兩個夥伴色", "Two partners 120° apart on the wheel.",
                new Tool.In[]{I("基色", "基色", "Base", "#16B98C", "#16B98C", "#16B98C")},
                (c, in) -> {
                    double[] h = Kit.hsl(Kit.color(in[0]));
                    int a = Kit.fromHsl(h[0] + 120, h[1], h[2]);
                    int b = Kit.fromHsl(h[0] + 240, h[1], h[2]);
                    return T(c, "基色：", "基色：", "Base: ") + Kit.hexOf(Kit.color(in[0]))
                            + "\n+120°: " + Kit.hexOf(a) + "\n+240°: " + Kit.hexOf(b);
                }));

        Tools.add(Tools.tLong("color.tetradic", "color", "四角配色", "四角配色", "Tetradic",
                "相隔 90° 的三个伙伴色，做图表分组很好用",
                "相隔 90° 的三個夥伴色，做圖表分組很好用",
                "Three partners 90° apart, handy for chart series.",
                new Tool.In[]{I("基色", "基色", "Base", "#B5743E", "#B5743E", "#B5743E")},
                (c, in) -> {
                    double[] h = Kit.hsl(Kit.color(in[0]));
                    StringBuilder sb = new StringBuilder(T(c, "基色：", "基色：", "Base: ") + Kit.hexOf(Kit.color(in[0])));
                    for (int i = 1; i < 4; i++) sb.append("\n+").append(i * 90).append("°: ").append(Kit.hexOf(Kit.fromHsl(h[0] + i * 90, h[1], h[2])));
                    return sb.toString();
                }));

        Tools.add(Tools.t("color.contrastcheck", "color", "对比度检查", "對比度檢查", "Contrast check",
                "两个颜色放一起，文字看得清吗，是否够 WCAG 标准",
                "兩個顏色放一起，文字看得清嗎，是否夠 WCAG 標準",
                "Is text on that background readable under WCAG?",
                new Tool.In[]{I("文字色", "文字色", "Text", "#1E2B26", "#1E2B26", "#1E2B26"),
                        I("背景色", "背景色", "Background", "#F5FAF8", "#F5FAF8", "#F5FAF8")},
                (c, in) -> {
                    double l1 = relLum(Kit.color(in[0])), l2 = relLum(Kit.color(in[1]));
                    double hi = Math.max(l1, l2), lo = Math.min(l1, l2);
                    double ratio = (hi + 0.05) / (lo + 0.05);
                    String body = ratio >= 4.5 ? T(c, "正文合格", "正文合格", "passes for body text") : T(c, "正文不合格", "正文不合格", "fails for body text");
                    String big = ratio >= 3 ? T(c, "大字合格", "大字合格", "passes for large text") : T(c, "大字也不够", "大字也不夠", "fails for large text too");
                    return T(c, "对比度：", "對比度：", "Ratio: ") + Kit.fmt(ratio, 2) + ":1"
                            + "\nAA：" + body + "\nAA 大字：" + big
                            + "\nAAA：" + (ratio >= 7 ? T(c, "合格", "合格", "passes") : T(c, "不够", "不夠", "fails"));
                }));

        Tools.add(Tools.tLong("color.css", "color", "CSS 写法", "CSS 寫法", "CSS values",
                "一个颜色给出 hex、rgb、rgba、hsl 全部写法",
                "一個顏色給出 hex、rgb、rgba、hsl 全部寫法",
                "Hex, rgb, rgba and hsl for one colour.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C")},
                (c, in) -> {
                    int col = Kit.color(in[0]);
                    int r = Kit.channel(col, 16), g = Kit.channel(col, 8), b = Kit.channel(col, 0);
                    double[] h = Kit.hsl(col);
                    return Kit.hexOf(col)
                            + "\nrgb(" + r + ", " + g + ", " + b + ")"
                            + "\nrgba(" + r + ", " + g + ", " + b + ", 1)"
                            + "\nhsl(" + Kit.fmt(h[0], 0) + ", " + Kit.fmt(h[1], 0) + "%, " + Kit.fmt(h[2], 0) + "%)"
                            + "\n" + T(c, "整数：", "整數：", "Int: ") + String.format(Locale.US, "0xFF%06X", col & 0xFFFFFF);
                }));
    }

    static double relLum(int color) {
        double[] c = new double[3];
        int[] raw = {Kit.channel(color, 16), Kit.channel(color, 8), Kit.channel(color, 0)};
        for (int i = 0; i < 3; i++) {
            double v = raw[i] / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    private Extra2() {}
}
