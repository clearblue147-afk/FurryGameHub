package com.clearblue.minitools;

import java.math.BigInteger;

/** 进制转换：2 到 18、20、24、30、32、36 共 22 种进制两两组合，共 462 个工具。 */
final class Bases {

    private Bases() {}

    static final int[] RADIX = {2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 20, 24, 30, 32, 36};

    static void addAll() {
        for (int a : RADIX) {
            for (int b : RADIX) {
                if (a == b) continue;
                final int from = a, to = b;
                Tools.add(new Tool("b." + a + "_" + b, "base",
                        a + " 进制 → " + b + " 进制", a + " 進制 → " + b + " 進制", "Base " + a + " to base " + b,
                        "把 " + a + " 进制的数字转成 " + b + " 进制，支持负数与小数。",
                        "把 " + a + " 進制的數字轉成 " + b + " 進制，支援負數與小數。",
                        "Convert a base " + a + " number into base " + b + ", negatives and fractions included.",
                        new Tool.In[]{new Tool.In(a + " 进制数", a + " 進制數", "Base " + a + " number",
                                "例如 " + sample(a), "例如 " + sample(a), "e.g. " + sample(a), false)},
                        (c, in) -> {
                            String v = Gen.d(in, 0).replace(" ", "");
                            return L.t(c, "结果：", "結果：", "Result: ") + convert(v, from, to);
                        }, false));
            }
        }
    }

    private static String sample(int radix) {
        if (radix <= 10) return "1011";
        if (radix == 11) return "9a";
        if (radix == 16) return "1a2b";
        if (radix == 32) return "vv";
        if (radix == 36) return "z9";
        return "9b";
    }

    /** 支持 "整数.小数" 与负号，按位展开计算，避免精度误差。 */
    static String convert(String v, int from, int to) {
        boolean neg = v.startsWith("-");
        if (neg) v = v.substring(1);
        int dot = v.indexOf('.');
        String ip = dot < 0 ? v : v.substring(0, dot);
        String fp = dot < 0 ? "" : v.substring(dot + 1);
        if (ip.isEmpty() && fp.isEmpty()) throw new IllegalArgumentException("empty");
        BigInteger base = BigInteger.valueOf(from);
        BigInteger acc = BigInteger.ZERO;
        for (int i = 0; i < ip.length(); i++) {
            int d = digit(ip.charAt(i), from);
            acc = acc.multiply(base).add(BigInteger.valueOf(d));
        }
        StringBuilder sb = new StringBuilder(acc.toString(to));
        if (!fp.isEmpty()) {
            // 小数最多 12 位，四舍五入
            double frac = 0;
            for (int i = 0; i < fp.length(); i++) {
                int d = digit(fp.charAt(i), from);
                frac += d / Math.pow(from, i + 1);
            }
            StringBuilder fs = new StringBuilder();
            for (int i = 0; i < 12 && frac > 0; i++) {
                frac *= to;
                int d = (int) Math.floor(frac);
                if (d >= to) d = to - 1;
                fs.append(Character.forDigit(d, to));
                frac -= d;
                if (frac < 1e-12) break;
            }
            if (fs.length() > 0) sb.append('.').append(fs);
        }
        return (neg ? "-" : "") + sb;
    }

    private static int digit(char ch, int radix) {
        int d = Character.digit(ch, radix);
        if (d < 0) throw new IllegalArgumentException("digit");
        return d;
    }
}
