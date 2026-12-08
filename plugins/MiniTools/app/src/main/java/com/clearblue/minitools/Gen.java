package com.clearblue.minitools;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/** 批量生成工具时共用的小工具：数值格式化、输入框、取参数。 */
final class Gen {

    private Gen() {}

    /** 六位有效数字，去掉尾随零；极大极小值用科学计数。 */
    static String f(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        if (v == 0) return "0";
        double a = Math.abs(v);
        if (a >= 1e9 || a < 1e-6) {
            return String.format(Locale.US, "%.4e", v);
        }
        BigDecimal b = new BigDecimal(v, new MathContext(7, RoundingMode.HALF_UP));
        b = b.stripTrailingZeros();
        String s = b.toPlainString();
        if (s.indexOf('.') >= 0 && s.length() > 12) {
            b = b.setScale(Math.max(0, 12 - s.indexOf('.')), RoundingMode.HALF_UP);
            s = b.stripTrailingZeros().toPlainString();
        }
        return s;
    }

    static String f(double v, int scale) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        java.math.BigDecimal b = java.math.BigDecimal.valueOf(v)
                .setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros();
        return b.toPlainString();
    }

    static Tool.In num() {
        return new Tool.In("数值", "數值", "Number", "输入数字，例如 12.5", "輸入數字，例如 12.5", "A number, e.g. 12.5", false);
    }

    static Tool.In txt() {
        return new Tool.In("文本", "文字", "Text", "在这里输入…", "在這裡輸入…", "Type here…", true);
    }

    static Tool.In line() {
        return new Tool.In("输入", "輸入", "Input", "输入一行", "輸入一行", "One line", false);
    }

    static Tool.In two(String zh, String tw, String en) {
        return new Tool.In(zh, tw, en, "输入数字", "輸入數字", "A number", false);
    }

    static String s(String[] in, int i) {
        return in.length > i && in[i] != null ? in[i] : "";
    }

    static String d(String[] in, int i) {
        String v = s(in, i).trim();
        if (v.isEmpty()) throw new IllegalArgumentException("empty");
        return v;
    }

    static double n(String[] in, int i) {
        return Kit.num(s(in, i));
    }
}
