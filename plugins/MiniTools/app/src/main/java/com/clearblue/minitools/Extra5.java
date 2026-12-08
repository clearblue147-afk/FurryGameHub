package com.clearblue.minitools;

import android.content.Context;

import java.util.Calendar;
import java.util.Locale;

/** 扩展第五批：计算、数学、金融、时间。 */
final class Extra5 {

    static void addAll() {
        calc();
        math();
        money();
        time();
        Extra6.addAll();
    }

    private static Tool.In I(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.I(zh, tw, en, hz, htw, hen);
    }

    private static Tool.In M(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.M(zh, tw, en, hz, htw, hen);
    }

    private static String T(Context c, String zh, String tw, String en) { return L.t(c, zh, tw, en); }

    private static void calc() {
        Tools.add(Tools.t("calc.proportion", "calc", "比例换算", "比例換算", "Proportion",
                "a : b = c : ?，求最后一个", "a : b = c : ?，求最後一個", "Solve a:b = c:?",
                new Tool.In[]{I("a", "a", "a", "例如 3", "例如 3", "e.g. 3"),
                        I("b", "b", "b", "例如 4", "例如 4", "e.g. 4"),
                        I("c", "c", "c", "例如 9", "例如 9", "e.g. 9")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1), cc = Extra.n(in, 2);
                    if (a == 0) throw new IllegalArgumentException("zero");
                    return "? = " + Kit.fmt(b * cc / a, 6);
                }));

        Tools.add(Tools.t("calc.unitprice", "calc", "单价计算", "單價計算", "Unit price",
                "总价除以数量", "總價除以數量", "Price divided by quantity.",
                new Tool.In[]{I("总价", "總價", "Total", "例如 39.9", "例如 39.9", "e.g. 39.9"),
                        I("数量", "數量", "Quantity", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double p = Extra.n(in, 0), q = Extra.n(in, 1);
                    if (q == 0) throw new IllegalArgumentException("zero");
                    return T(c, "单价：", "單價：", "Unit price: ") + Kit.fmt(p / q, 4);
                }));

        Tools.add(Tools.tLong("calc.deal", "calc", "两件商品比价", "兩件商品比價", "Compare deals",
                "算出两边的单价，看哪个更划算", "算出兩邊的單價，看哪個更划算", "Compare two unit prices.",
                new Tool.In[]{I("A 总价", "A 總價", "A total", "例如 25", "例如 25", "e.g. 25"),
                        I("A 数量", "A 數量", "A qty", "例如 3", "例如 3", "e.g. 3"),
                        I("B 总价", "B 總價", "B total", "例如 40", "例如 40", "e.g. 40"),
                        I("B 数量", "B 數量", "B qty", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double pa = Extra.n(in, 0) / Extra.n(in, 1);
                    double pb = Extra.n(in, 2) / Extra.n(in, 3);
                    String win = pa <= pb ? "A" : "B";
                    double diff = Math.abs(pa - pb) / Math.max(pa, pb) * 100;
                    return T(c, "A 单价：", "A 單價：", "A: ") + Kit.fmt(pa, 4)
                            + "\n" + T(c, "B 单价：", "B 單價：", "B: ") + Kit.fmt(pb, 4)
                            + "\n" + T(c, win + " 更划算，便宜约 ", win + " 更划算，便宜約 ", win + " is cheaper by ") + Kit.fmt(diff, 2) + "%";
                }));

        Tools.add(Tools.t("calc.multiple", "calc", "增长倍数", "成長倍數", "Multiple",
                "原来是 A，后来是 B，涨了几倍", "原來是 A，後來是 B，漲了幾倍", "How many times larger B is.",
                new Tool.In[]{I("原值", "原值", "Before", "例如 100", "例如 100", "e.g. 100"),
                        I("现值", "現值", "After", "例如 350", "例如 350", "e.g. 350")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1);
                    if (a == 0) throw new IllegalArgumentException("zero");
                    return T(c, "是原来的 ", "是原來的 ", "That is ") + Kit.fmt(b / a, 3) + T(c, " 倍", " 倍", "× the original")
                            + "\n" + T(c, "增长 ", "成長 ", "Growth: ") + Kit.fmt((b / a - 1) * 100, 2) + "%";
                }));

        Tools.add(Tools.t("calc.wavg", "calc", "加权平均", "加權平均", "Weighted average",
                "两组数值和权重，算出加权后的平均", "兩組數值和權重，算出加權後的平均", "Weighted mean of two values.",
                new Tool.In[]{I("数值 1", "數值 1", "Value 1", "例如 80", "例如 80", "e.g. 80"),
                        I("权重 1", "權重 1", "Weight 1", "例如 3", "例如 3", "e.g. 3"),
                        I("数值 2", "數值 2", "Value 2", "例如 95", "例如 95", "e.g. 95"),
                        I("权重 2", "權重 2", "Weight 2", "例如 1", "例如 1", "e.g. 1")},
                (c, in) -> {
                    double v1 = Extra.n(in, 0), w1 = Extra.n(in, 1), v2 = Extra.n(in, 2), w2 = Extra.n(in, 3);
                    if (w1 + w2 == 0) throw new IllegalArgumentException("zero");
                    return T(c, "加权平均：", "加權平均：", "Weighted mean: ") + Kit.fmt((v1 * w1 + v2 * w2) / (w1 + w2), 4);
                }));

        Tools.add(Tools.t("calc.doubledisc", "calc", "折上折", "折上折", "Stacked discounts",
                "打完一个折扣再打一个，最终几折", "打完一個折扣再打一個，最終幾折", "Two discounts applied one after the other.",
                new Tool.In[]{I("原价", "原價", "Price", "例如 299", "例如 299", "e.g. 299"),
                        I("折扣 1（几折）", "折扣 1（幾折）", "Discount 1", "8 表示八折", "8 表示八折", "8 means 20% off"),
                        I("折扣 2（几折）", "折扣 2（幾折）", "Discount 2", "9 表示九折，可填 10", "9 表示九折，可填 10", "9 means 10% off")},
                (c, in) -> {
                    double p = Extra.n(in, 0), d1 = Extra.n(in, 1) / 10, d2 = Extra.n(in, 2) / 10;
                    double end = p * d1 * d2;
                    return T(c, "实付：", "實付：", "Pay: ") + Kit.money(end)
                            + "\n" + T(c, "相当于 ", "相當於 ", "Effective ") + Kit.fmt(d1 * d2 * 10, 2) + T(c, " 折", " 折", "/10")
                            + "\n" + T(c, "省了：", "省了：", "Saved: ") + Kit.money(p - end);
                }));

        Tools.add(Tools.t("calc.fullreduce", "calc", "满减计算", "滿減計算", "Spend and save",
                "凑满多少减多少，算实际单价", "湊滿多少減多少，算實際單價", "Threshold discount and the real unit price.",
                new Tool.In[]{I("商品总价", "商品總價", "Subtotal", "例如 260", "例如 260", "e.g. 260"),
                        I("满多少", "滿多少", "Threshold", "例如 200", "例如 200", "e.g. 200"),
                        I("减多少", "減多少", "Discount", "例如 30", "例如 30", "e.g. 30"),
                        I("件数", "件數", "Items", "例如 4", "例如 4", "e.g. 4")},
                (c, in) -> {
                    double total = Extra.n(in, 0), th = Extra.n(in, 1), cut = Extra.n(in, 2), n = Extra.n(in, 3);
                    int times = th <= 0 ? 0 : (int) Math.floor(total / th);
                    double pay = total - times * cut;
                    return T(c, "可减 ", "可減 ", "Discount: ") + times + T(c, " 次，共 ", " 次，共 ", " × ") + Kit.money(times * cut)
                            + "\n" + T(c, "实付：", "實付：", "Pay: ") + Kit.money(pay)
                            + "\n" + T(c, "每件：", "每件：", "Per item: ") + (n > 0 ? Kit.money(pay / n) : "—");
                }));

        Tools.add(Tools.t("calc.power", "calc", "功率换算", "功率換算", "Power units",
                "瓦和马力互相换算", "瓦和馬力互相換算", "Watts and horsepower.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    double w = Extra.n(in, 0);
                    return Kit.fmt(w, 1) + " W\n" + Kit.fmt(w / 735.5, 3) + " 米制马力 PS\n"
                            + Kit.fmt(w / 745.7, 3) + " 英制马力 HP\n" + Kit.fmt(w / 1000, 3) + " kW";
                }));

        Tools.add(Tools.t("calc.volume", "calc", "容积换算", "容積換算", "Volume units",
                "升、毫升、加仑、品脱互相换算", "升、毫升、加侖、品脫互相換算", "Litres, millilitres, gallons and pints.",
                new Tool.In[]{I("数值（升）", "數值（升）", "Litres", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> {
                    double l = Extra.n(in, 0);
                    return Kit.fmt(l * 1000, 2) + " ml\n" + Kit.fmt(l * 0.2642, 4) + " 美制加仑\n"
                            + Kit.fmt(l * 0.22, 4) + " 英制加仑\n" + Kit.fmt(l * 2.113, 4) + " 美制品脱\n"
                            + Kit.fmt(l * 33.814, 3) + " 液体盎司";
                }));
    }

    private static void math() {
        Tools.add(Tools.t("math.fib", "math", "斐波那契", "斐波那契", "Fibonacci",
                "第 n 个斐波那契数，n 别太大", "第 n 個斐波那契數，n 別太大", "The nth Fibonacci number.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    int n = (int) Extra.n(in, 0);
                    if (n < 0 || n > 90) throw new IllegalArgumentException("range");
                    long a = 0, b = 1;
                    for (int i = 0; i < n; i++) {
                        long t = a + b;
                        a = b;
                        b = t;
                    }
                    return String.valueOf(a);
                }));

        Tools.add(Tools.t("math.apsum", "math", "等差数列和", "等差數列和", "Arithmetic series",
                "首项、末项、项数，求和", "首項、末項、項數，求和", "Sum of an arithmetic series.",
                new Tool.In[]{I("首项", "首項", "First", "例如 1", "例如 1", "e.g. 1"),
                        I("末项", "末項", "Last", "例如 99", "例如 99", "e.g. 99"),
                        I("项数", "項數", "Count", "例如 50", "例如 50", "e.g. 50")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1), n = Extra.n(in, 2);
                    return T(c, "和：", "和：", "Sum: ") + Kit.fmt((a + b) * n / 2, 4)
                            + "\n" + T(c, "公差：", "公差：", "Step: ") + Kit.fmt((b - a) / Math.max(1, n - 1), 4);
                }));

        Tools.add(Tools.t("math.gpsum", "math", "等比数列和", "等比數列和", "Geometric series",
                "首项、公比、项数，求和", "首項、公比、項數，求和", "Sum of a geometric series.",
                new Tool.In[]{I("首项", "首項", "First", "例如 1", "例如 1", "e.g. 1"),
                        I("公比", "公比", "Ratio", "例如 2", "例如 2", "e.g. 2"),
                        I("项数", "項數", "Count", "例如 10", "例如 10", "e.g. 10")},
                (c, in) -> {
                    double a = Extra.n(in, 0), r = Extra.n(in, 1), n = Extra.n(in, 2);
                    double s = r == 1 ? a * n : a * (1 - Math.pow(r, n)) / (1 - r);
                    return T(c, "和：", "和：", "Sum: ") + Kit.fmt(s, 6);
                }));

        Tools.add(Tools.t("math.det2", "math", "二阶行列式", "二階行列式", "2x2 determinant",
                "|a b; c d| = ad − bc", "|a b; c d| = ad − bc", "ad − bc.",
                new Tool.In[]{I("a", "a", "a", "1", "1", "1"), I("b", "b", "b", "2", "2", "2"),
                        I("c", "c", "c", "3", "3", "3"), I("d", "d", "d", "4", "4", "4")},
                (c, in) -> {
                    double v = Extra.n(in, 0) * Extra.n(in, 3) - Extra.n(in, 1) * Extra.n(in, 2);
                    return T(c, "行列式：", "行列式：", "Determinant: ") + Kit.fmt(v, 6);
                }));

        Tools.add(Tools.t("math.trig", "math", "三角函数", "三角函數", "Trigonometry",
                "输入角度，给 sin/cos/tan 和弧度", "輸入角度，給 sin/cos/tan 和弧度", "sin, cos, tan for an angle in degrees.",
                new Tool.In[]{I("角度", "角度", "Degrees", "例如 30", "例如 30", "e.g. 30")},
                (c, in) -> {
                    double d = Extra.n(in, 0);
                    double rad = Math.toRadians(d);
                    return "sin " + Kit.fmt(Math.sin(rad), 6) + "\ncos " + Kit.fmt(Math.cos(rad), 6)
                            + "\ntan " + Kit.fmt(Math.tan(rad), 6) + "\n" + Kit.fmt(rad, 6) + " rad";
                }));

        Tools.add(Tools.t("math.degrad", "math", "角度弧度换算", "角度弧度換算", "Degrees and radians",
                "两边互相换", "兩邊互相換", "Convert between degrees and radians.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    double v = Extra.n(in, 0);
                    return Kit.fmt(v, 6) + "° = " + Kit.fmt(Math.toRadians(v), 6) + " rad\n"
                            + Kit.fmt(v, 6) + " rad = " + Kit.fmt(Math.toDegrees(v), 4) + "°";
                }));

        Tools.add(Tools.tLong("math.factorize", "math", "质因数分解", "質因數分解", "Prime factors",
                "拆成质数相乘，顺便给约数个数", "拆成質數相乘，順便給約數個數", "Factorise into primes.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    long n = (long) Extra.n(in, 0);
                    if (n < 2 || n > 1000000000000L) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    long v = n;
                    int count = 1;
                    for (long p = 2; p * p <= v; p++) {
                        int e = 0;
                        while (v % p == 0) { v /= p; e++; }
                        if (e > 0) {
                            if (sb.length() > 0) sb.append(" × ");
                            sb.append(p);
                            if (e > 1) sb.append('^').append(e);
                            count *= (e + 1);
                        }
                    }
                    if (v > 1) {
                        if (sb.length() > 0) sb.append(" × ");
                        sb.append(v);
                        count *= 2;
                    }
                    return n + " = " + sb + "\n" + T(c, "约数个数：", "約數個數", "Divisors: ") + count;
                }));

        Tools.add(Tools.t("math.prob", "math", "至少一次概率", "至少一次機率", "At least once",
                "一次成功概率 p，试 n 次至少成一次的可能", "一次成功機率 p，試 n 次至少成一次的可能", "Chance of at least one hit in n tries.",
                new Tool.In[]{I("单次概率 %", "單次機率 %", "Chance %", "例如 5", "例如 5", "e.g. 5"),
                        I("次数", "次數", "Tries", "例如 20", "例如 20", "e.g. 20")},
                (c, in) -> {
                    double p = Extra.n(in, 0) / 100, n = Extra.n(in, 1);
                    double atLeast = 1 - Math.pow(1 - p, n);
                    return T(c, "至少一次：", "至少一次：", "At least once: ") + Kit.fmt(atLeast * 100, 3) + "%"
                            + "\n" + T(c, "一次都没有：", "一次都沒有：", "Never: ") + Kit.fmt(Math.pow(1 - p, n) * 100, 3) + "%";
                }));
    }

    private static void money() {
        Tools.add(Tools.t("money.symbol", "money", "货币符号查询", "貨幣符號查詢", "Currency symbol",
                "常见货币代码对应的符号和写法", "常見貨幣代碼對應的符號和寫法", "Symbol for a currency code.",
                new Tool.In[]{I("货币代码", "貨幣代碼", "Code", "USD / EUR / JPY / CNY", "USD / EUR / JPY / CNY", "USD / EUR / JPY / CNY")},
                (c, in) -> {
                    String code = Rates.norm(in[0]);
                    String sym;
                    switch (code) {
                        case "CNY": sym = "¥"; break;
                        case "USD": sym = "$"; break;
                        case "EUR": sym = "€"; break;
                        case "JPY": sym = "¥"; break;
                        case "GBP": sym = "£"; break;
                        case "KRW": sym = "₩"; break;
                        case "INR": sym = "₹"; break;
                        case "RUB": sym = "₽"; break;
                        case "THB": sym = "฿"; break;
                        case "VND": sym = "₫"; break;
                        case "TRY": sym = "₺"; break;
                        case "ILS": sym = "₪"; break;
                        case "HKD": sym = "HK$"; break;
                        case "TWD": sym = "NT$"; break;
                        default: sym = code;
                    }
                    return code + "  " + sym + "  " + Rates.name(c, code);
                }));

        Tools.add(Tools.t("money.salary", "money", "日薪时薪", "日薪時薪", "Daily and hourly pay",
                "月薪拆成日薪、时薪，按工作日和时长算", "月薪拆成日薪、時薪，依工作日和時長算", "Monthly pay split into daily and hourly.",
                new Tool.In[]{I("月薪", "月薪", "Monthly", "例如 9000", "例如 9000", "e.g. 9000"),
                        I("每月工作日", "每月工作日", "Workdays", "例如 21.75", "例如 21.75", "e.g. 21.75"),
                        I("每天工时", "每天工時", "Hours/day", "例如 8", "例如 8", "e.g. 8")},
                (c, in) -> {
                    double m = Extra.n(in, 0), d = Extra.n(in, 1), h = Extra.n(in, 2);
                    if (d <= 0 || h <= 0) throw new IllegalArgumentException("zero");
                    return T(c, "日薪：", "日薪：", "Daily: ") + Kit.money(m / d)
                            + "\n" + T(c, "时薪：", "時薪：", "Hourly: ") + Kit.money(m / d / h);
                }));

        Tools.add(Tools.t("money.overtime", "money", "加班费", "加班費", "Overtime pay",
                "按 1.5 倍和 2 倍分别算工作日和休息日加班", "依 1.5 倍和 2 倍分別算工作日和休息日加班", "Weekday and weekend overtime at 1.5× and 2×.",
                new Tool.In[]{I("时薪", "時薪", "Hourly", "例如 50", "例如 50", "e.g. 50"),
                        I("工作日加班 小时", "工作日加班 小時", "Weekday hours", "例如 10", "例如 10", "e.g. 10"),
                        I("休息日加班 小时", "休息日加班 小時", "Weekend hours", "例如 8", "例如 8", "e.g. 8")},
                (c, in) -> {
                    double h = Extra.n(in, 0), w = Extra.n(in, 1), r = Extra.n(in, 2);
                    double pay = h * (w * 1.5 + r * 2);
                    return T(c, "加班费：", "加班費：", "Overtime: ") + Kit.money(pay)
                            + "\n" + T(c, "工作日部分：", "工作日部分：", "Weekday: ") + Kit.money(h * w * 1.5)
                            + "\n" + T(c, "休息日部分：", "休息日部分：", "Weekend: ") + Kit.money(h * r * 2);
                }));

        Tools.add(Tools.tLong("money.tax", "money", "个税估算", "個稅估算", "Income tax",
                "按月算，扣 5000 起征点，按 3% 到 45% 的档位估算",
                "按月算，扣 5000 起徵點，依 3% 到 45% 的檔位估算",
                "Monthly estimate with a 5000 threshold and 3–45% brackets.",
                new Tool.In[]{I("月收入（税前）", "月收入（稅前）", "Gross monthly", "例如 15000", "例如 15000", "e.g. 15000"),
                        I("五险一金", "五險一金", "Social insurance", "例如 2000，可填 0", "例如 2000，可填 0", "e.g. 2000, or 0"),
                        I("专项附加扣除", "專項附加扣除", "Deductions", "例如 1000，可填 0", "例如 1000，可填 0", "e.g. 1000, or 0")},
                (c, in) -> {
                    double gross = Extra.n(in, 0);
                    double ins = in.length > 1 && !in[1].trim().isEmpty() ? Extra.n(in, 1) : 0;
                    double ded = in.length > 2 && !in[2].trim().isEmpty() ? Extra.n(in, 2) : 0;
                    double taxable = Math.max(0, gross - ins - ded - 5000);
                    double[][] steps = {{3000, 0.03, 0}, {12000, 0.1, 210}, {25000, 0.2, 1410},
                            {35000, 0.25, 2660}, {55000, 0.3, 4410}, {80000, 0.35, 7160}, {Double.MAX_VALUE, 0.45, 15160}};
                    double tax = 0;
                    for (double[] s : steps) {
                        if (taxable <= s[0]) {
                            tax = taxable * s[1] - s[2];
                            break;
                        }
                    }
                    tax = Math.max(0, tax);
                    return T(c, "应纳税所得：", "應納稅所得：", "Taxable: ") + Kit.money(taxable)
                            + "\n" + T(c, "估算个税：", "估算個稅：", "Est. tax: ") + Kit.money(tax)
                            + "\n" + T(c, "税后到手：", "稅後到手：", "Take home: ") + Kit.money(gross - ins - tax)
                            + "\n" + T(c, "简化估算，未考虑年终奖与地方差异。", "簡化估算，未考慮年終獎與地方差異。", "Simplified; bonuses and local rules excluded.");
                }));

        Tools.add(Tools.tLong("money.minpay", "money", "最低还款利息", "最低還款利息", "Minimum payment",
                "信用卡只还最低，剩下一月要付多少利息", "信用卡只還最低，剩下一月要付多少利息", "Interest if you only pay the minimum.",
                new Tool.In[]{I("账单金额", "帳單金額", "Balance", "例如 8000", "例如 8000", "e.g. 8000"),
                        I("日利率 %", "日利率 %", "Daily rate %", "例如 0.05", "例如 0.05", "e.g. 0.05"),
                        I("天数", "天數", "Days", "例如 30", "例如 30", "e.g. 30")},
                (c, in) -> {
                    double bal = Extra.n(in, 0), r = Extra.n(in, 1) / 100, d = Extra.n(in, 2);
                    double min = bal * 0.1;
                    double interest = (bal - min) * r * d;
                    return T(c, "最低还款：", "最低還款：", "Minimum: ") + Kit.money(min)
                            + "\n" + T(c, "剩余计息：", "剩餘計息：", "Charged on: ") + Kit.money(bal - min)
                            + "\n" + T(c, "本期利息：", "本期利息：", "Interest: ") + Kit.money(interest)
                            + "\n" + T(c, "折算年化约：", "折算年化約：", "≈ yearly: ") + Kit.fmt(r * 365 * 100, 1) + "%";
                }));

        Tools.add(Tools.t("money.deposit", "money", "定期存款收益", "定期存款收益", "Fixed deposit",
                "按单利算到期利息和本息", "依單利算到期利息和本息", "Simple interest on a fixed deposit.",
                new Tool.In[]{I("本金", "本金", "Principal", "例如 50000", "例如 50000", "e.g. 50000"),
                        I("年利率 %", "年利率 %", "Rate %", "例如 2.1", "例如 2.1", "e.g. 2.1"),
                        I("月数", "月數", "Months", "例如 12", "例如 12", "e.g. 12")},
                (c, in) -> {
                    double p = Extra.n(in, 0), r = Extra.n(in, 1) / 100, m = Extra.n(in, 2);
                    double interest = p * r * m / 12;
                    return T(c, "到期利息：", "到期利息：", "Interest: ") + Kit.money(interest)
                            + "\n" + T(c, "本息合计：", "本息合計：", "Total: ") + Kit.money(p + interest)
                            + "\n" + T(c, "平均每月：", "平均每月：", "Per month: ") + Kit.money(interest / Math.max(1, m));
                }));

        Tools.add(Tools.t("money.gold", "money", "金价换算", "金價換算", "Gold price",
                "美元/盎司换成人民币/克", "美元/盎司換成人民幣/克", "USD per ounce to CNY per gram.",
                new Tool.In[]{I("美元/盎司", "美元/盎司", "USD/oz", "例如 2650", "例如 2650", "e.g. 2650"),
                        I("美元兑人民币", "美元兌人民幣", "USD/CNY", "例如 7.2", "例如 7.2", "e.g. 7.2")},
                (c, in) -> {
                    double usd = Extra.n(in, 0), fx = Extra.n(in, 1);
                    double perGram = usd * fx / 31.1035;
                    return T(c, "约 ", "約 ", "≈ ") + Kit.money(perGram) + T(c, " 元/克", " 元/克", " CNY/g")
                            + "\n" + T(c, "约 ", "約 ", "≈ ") + Kit.money(perGram * 1000) + T(c, " 元/千克", " 元/公斤", " CNY/kg");
                }));
    }

    private static void time() {
        Tools.add(Tools.t("time.shichen", "time", "时辰", "時辰", "Traditional hours",
                "按时间查对应的十二时辰", "依時間查對應的十二時辰", "The traditional two-hour period.",
                new Tool.In[]{I("时间 HH:mm", "時間 HH:mm", "Time HH:mm", "例如 13:20", "例如 13:20", "e.g. 13:20")},
                (c, in) -> {
                    String[] p = in[0].trim().split(":");
                    if (p.length < 2) throw new IllegalArgumentException("date");
                    int h = Integer.parseInt(p[0]);
                    String[] zn = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
                    String[] ze = {"Zi", "Chou", "Yin", "Mao", "Chen", "Si", "Wu", "Wei", "Shen", "You", "Xu", "Hai"};
                    int idx = ((h + 1) / 2) % 12;
                    return L.t(c, zn[idx], zn[idx], ze[idx]) + T(c, "时", "時", " period")
                            + T(c, "（", "（", " (") + (idx * 2 - 1 + 24) % 24 + ":00–" + (idx * 2 + 1) % 24 + ":00）";
                }));

        Tools.add(Tools.t("time.birthday", "time", "距生日天数", "距生日天數", "Birthday countdown",
                "还有多久过生日，今年过了就算明年", "還有多久過生日，今年過了就算明年", "Days until the next birthday.",
                new Tool.In[]{I("生日 MM-dd", "生日 MM-dd", "Birthday MM-dd", "例如 12-06", "例如 12-06", "e.g. 12-06")},
                (c, in) -> {
                    String[] p = in[0].replace("/", "-").replace(".", "-").trim().split("-");
                    int mo, dd;
                    if (p.length >= 3) { mo = Integer.parseInt(p[1]); dd = Integer.parseInt(p[2]); }
                    else if (p.length == 2) { mo = Integer.parseInt(p[0]); dd = Integer.parseInt(p[1]); }
                    else throw new IllegalArgumentException("date");
                    if (mo < 1 || mo > 12 || dd < 1 || dd > 31) throw new IllegalArgumentException("date");
                    Calendar today = Calendar.getInstance(Locale.US);
                    today.set(Calendar.HOUR_OF_DAY, 0);
                    today.set(Calendar.MINUTE, 0);
                    today.set(Calendar.SECOND, 0);
                    today.set(Calendar.MILLISECOND, 0);
                    Calendar next = (Calendar) today.clone();
                    next.set(Calendar.MONTH, mo - 1);
                    next.set(Calendar.DAY_OF_MONTH, dd);
                    if (next.before(today)) next.add(Calendar.YEAR, 1);
                    long days = Math.round((next.getTimeInMillis() - today.getTimeInMillis()) / 86400000.0);
                    return (days == 0 ? T(c, "就是今天，生日快乐。", "就是今天，生日快樂。", "It is today — happy birthday.")
                            : T(c, "还有 ", "還有 ", "In ") + days + T(c, " 天", " 天", " days"))
                            + "\n" + Kit.date(next.getTimeInMillis(), "yyyy-MM-dd");
                }));

        Tools.add(Tools.t("time.workyears", "time", "入职天数", "入職天數", "Days since joining",
                "入职到今天多少天、几年", "入職到今天多少天、幾年", "Days and years since a start date.",
                new Tool.In[]{I("入职日期", "入職日期", "Start date", "2020-03-01", "2020-03-01", "2020-03-01")},
                (c, in) -> {
                    long start = Kit.flexibleDate(in[0]);
                    long now = System.currentTimeMillis();
                    long days = Math.round((now - start) / 86400000.0);
                    return T(c, "已 ", "已 ", "Days: ") + days + T(c, " 天", " 天", "")
                            + "\n" + T(c, "约 ", "約 ", "≈ ") + Kit.fmt(days / 365.0, 2) + T(c, " 年", " 年", " years")
                            + "\n" + T(c, "第 ", "第 ", "Year ") + (days / 365 + 1) + T(c, " 个年头", " 個年頭", "")
                            + "\n" + Kit.date(start, "yyyy-MM-dd");
                }));

        Tools.add(Tools.t("time.workdayspan", "time", "区间工作日", "區間工作日", "Workdays between",
                "两个日期之间有多少个周一到周五", "兩個日期之間有多少個週一到週五", "Weekdays between two dates.",
                new Tool.In[]{I("起", "起", "From", "2026-12-01", "2026-12-01", "2026-12-01"),
                        I("止", "止", "To", "2026-12-31", "2026-12-31", "2026-12-31")},
                (c, in) -> {
                    Calendar a = Calendar.getInstance(Locale.US);
                    a.setTimeInMillis(Kit.flexibleDate(in[0]));
                    Calendar b = Calendar.getInstance(Locale.US);
                    b.setTimeInMillis(Kit.flexibleDate(in[1]));
                    if (b.before(a)) { Calendar t = a; a = b; b = t; }
                    int days = 0, work = 0;
                    while (!a.after(b)) {
                        days++;
                        int dow = a.get(Calendar.DAY_OF_WEEK);
                        if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) work++;
                        a.add(Calendar.DAY_OF_MONTH, 1);
                    }
                    return T(c, "共 ", "共 ", "Days: ") + days + T(c, " 天，其中工作日 ", " 天，其中工作日 ", ", weekdays ") + work
                            + T(c, " 天，周末 ", " 天，週末 ", ", weekend ") + (days - work) + T(c, " 天", " 天", "");
                }));

        Tools.add(Tools.tLong("time.tsfmt", "time", "时间戳多格式", "時間戳多格式", "Timestamp formats",
                "一个时间戳给出几种常用写法", "一個時間戳給出幾種常用寫法", "One timestamp in several formats.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].trim();
                    long ms = s.length() <= 10 ? Long.parseLong(s) * 1000 : Long.parseLong(s);
                    return "yyyy-MM-dd HH:mm:ss  " + Kit.date(ms, "yyyy-MM-dd HH:mm:ss")
                            + "\nISO 8601            " + Kit.date(ms, "yyyy-MM-dd'T'HH:mm:ssXXX")
                            + "\nRFC 1123            " + Kit.date(ms, "EEE, dd MMM yyyy HH:mm:ss Z")
                            + "\n" + T(c, "中文 ", "中文 ", "Chinese ") + Kit.date(ms, "yyyy年M月d日 HH:mm")
                            + "\n" + T(c, "秒 ", "秒 ", "Seconds ") + (ms / 1000);
                }));

        Tools.add(Tools.t("time.weekrange", "time", "本周起止", "本週起止", "This week",
                "这一周的周一到周日分别是几号", "這一週的週一到週日分別是幾號", "Monday and Sunday of the current week.",
                new Tool.In[0], (c, in) -> {
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setFirstDayOfWeek(Calendar.MONDAY);
                    int dow = cal.get(Calendar.DAY_OF_WEEK);
                    int shift = dow == Calendar.SUNDAY ? -6 : Calendar.MONDAY - dow;
                    Calendar mon = (Calendar) cal.clone();
                    mon.add(Calendar.DAY_OF_MONTH, shift);
                    Calendar sun = (Calendar) mon.clone();
                    sun.add(Calendar.DAY_OF_MONTH, 6);
                    return T(c, "周一：", "週一：", "Mon: ") + Kit.date(mon.getTimeInMillis(), "yyyy-MM-dd")
                            + "\n" + T(c, "周日：", "週日：", "Sun: ") + Kit.date(sun.getTimeInMillis(), "yyyy-MM-dd")
                            + "\n" + T(c, "第 ", "第 ", "Week ") + mon.get(Calendar.WEEK_OF_YEAR) + T(c, " 周", " 週", "");
                }));

        Tools.add(Tools.t("time.nexthour", "time", "下个整点", "下個整點", "Next hour",
                "距离下一个整点还有多久", "距離下一個整點還有多久", "Time until the next full hour.",
                new Tool.In[]{I("当前时间 HH:mm", "目前時間 HH:mm", "Now HH:mm", "例如 13:42", "例如 13:42", "e.g. 13:42")},
                (c, in) -> {
                    String[] p = in[0].trim().split(":");
                    if (p.length < 2) throw new IllegalArgumentException("date");
                    int h = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]);
                    int left = 60 - m;
                    return T(c, "下一个整点：", "下一個整點：", "Next hour: ") + String.format(Locale.US, "%02d:00", (h + 1) % 24)
                            + "\n" + T(c, "还有 ", "還有 ", "In ") + left + T(c, " 分钟", " 分鐘", " min");
                }));

        Tools.add(Tools.t("time.ageymd", "time", "精确年龄", "精確年齡", "Exact age",
                "几年几月几天，按生日和今天算", "幾年幾月幾天，依生日和今天算", "Years, months and days since birth.",
                new Tool.In[]{I("出生日期", "出生日期", "Birth date", "1998-12-06", "1998-12-06", "1998-12-06")},
                (c, in) -> {
                    Calendar birth = Calendar.getInstance(Locale.US);
                    birth.setTimeInMillis(Kit.flexibleDate(in[0]));
                    Calendar now = Calendar.getInstance(Locale.US);
                    int y = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR);
                    int mo = now.get(Calendar.MONTH) - birth.get(Calendar.MONTH);
                    int d = now.get(Calendar.DAY_OF_MONTH) - birth.get(Calendar.DAY_OF_MONTH);
                    if (d < 0) {
                        mo--;
                        Calendar t = (Calendar) now.clone();
                        t.add(Calendar.MONTH, -1);
                        d += t.getActualMaximum(Calendar.DAY_OF_MONTH);
                    }
                    if (mo < 0) { y--; mo += 12; }
                    long days = Math.round((now.getTimeInMillis() - birth.getTimeInMillis()) / 86400000.0);
                    return y + T(c, " 年 ", " 年 ", " y ") + mo + T(c, " 个月 ", " 個月 ", " mo ") + d + T(c, " 天", " 天", " d")
                            + "\n" + T(c, "共 ", "共 ", "Total ") + days + T(c, " 天", " 天", " days");
                }));
    }

    private Extra5() {}
}
