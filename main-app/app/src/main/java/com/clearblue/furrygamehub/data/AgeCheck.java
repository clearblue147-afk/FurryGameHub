package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.clearblue.furrygamehub.L10n;

import java.util.Calendar;

/**
 * 年龄验证：只在本机算、只存"已满 18"这个结论和年份，出生信息一个字都不上云。
 *
 * 输入不设范围：填 7 亿年前、填 3026 年都能算。年份离现在太远时，
 * 界面按纯数字显示差值并加负号（例如 −699,997,974 表示那一年比现在早这么多年），
 * 否则天文数字套进"XXXX 年"读起来更乱。
 */
public final class AgeCheck {

    private AgeCheck() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("fgh_profile", Context.MODE_PRIVATE);
    }

    public static boolean ok(Context c, String id) {
        return sp(c).getBoolean("ageok|" + id, false);
    }

    public static long year(Context c, String id) {
        return sp(c).getLong("ageyear|" + id, 0L);
    }

    public static void clear(Context c, String id) {
        sp(c).edit().remove("ageok|" + id).remove("ageyear|" + id).apply();
    }

    /** 今年（按设备时区）。 */
    public static int nowYear() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    /** 填入的年份是否通过 18 岁校验；返回 null 表示通过，否则是可展示的原因。 */
    public static String check(Context c, long year) {
        int now = nowYear();
        if (year > now) {
            return L10n.tr(c, "这一年还没到（现在 " + now + " 年）", "這一年還沒到（現在 " + now + " 年）",
                    "That year has not arrived yet (now " + now + ")");
        }
        long age = (long) now - year;
        if (age < 18) {
            return L10n.tr(c, "还没满 18 岁（" + age + " 岁）", "還沒滿 18 歲（" + age + " 歲）",
                    "Under 18 (" + age + ")");
        }
        return null;
    }

    /** 通过就记下来：只记布尔 + 年份，别的什么都不存。 */
    public static void pass(Context c, String id, long year) {
        sp(c).edit().putBoolean("ageok|" + id, true).putLong("ageyear|" + id, year)
                .remove("agemonth|" + id).remove("ageday|" + id).apply();
    }

    /** 手选年月日那一档：三个数都记在本机，一样不上云。 */
    public static void passDate(Context c, String id, int y, int m, int d) {
        sp(c).edit().putBoolean("ageok|" + id, true).putLong("ageyear|" + id, y)
                .putInt("agemonth|" + id, m).putInt("ageday|" + id, d).apply();
    }

    public static int month(Context c, String id) {
        return sp(c).getInt("agemonth|" + id, 0);
    }

    public static int day(Context c, String id) {
        return sp(c).getInt("ageday|" + id, 0);
    }

    /** 按年月日算周岁：没到生日那天算小一岁，跟身份证上的算法一致。 */
    public static String checkDate(Context c, int y, int m, int d) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int ny = now.get(java.util.Calendar.YEAR);
        int nm = now.get(java.util.Calendar.MONTH) + 1;
        int nd = now.get(java.util.Calendar.DAY_OF_MONTH);
        if (y > ny || (y == ny && (m > nm || (m == nm && d > nd)))) {
            return L10n.tr(c, "这个日期还没到", "這個日期還沒到", "That date has not arrived yet");
        }
        int age = ny - y;
        if (m > nm || (m == nm && d > nd)) age--;
        if (age < 18) {
            return L10n.tr(c, "还没满 18 岁（" + age + " 岁）", "還沒滿 18 歲（" + age + " 歲）",
                    "Under 18 (" + age + ")");
        }
        return null;
    }

    public static int ageFromDate(Context c, int y, int m, int d) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int age = now.get(java.util.Calendar.YEAR) - y;
        int nm = now.get(java.util.Calendar.MONTH) + 1;
        int nd = now.get(java.util.Calendar.DAY_OF_MONTH);
        if (m > nm || (m == nm && d > nd)) age--;
        return age;
    }

    /**
     * 展示用文字：正常年份写"1998 年 · 28 岁"；
     * 差得离谱的（比如 7 亿年前）只写带负号的纯数字，不套"年"字。
     */
    public static String pretty(Context c, long year) {
        int now = nowYear();
        long diff = (long) now - year;
        if (Math.abs(diff) >= 100000L) {
            return (diff > 0 ? "-" : "+") + Math.abs(diff);
        }
        long age = diff;
        return year + L10n.tr(c, " 年 · ", " 年 · ", " · ") + age + L10n.tr(c, " 岁", " 歲", "");
    }

    /** 手选日期那一档的展示：1998-04-17 · 28 岁；年份离谱时同样只给带符号的纯数字。 */
    public static String prettyDate(Context c, long year, int month, int day) {
        long diff = (long) nowYear() - year;
        if (Math.abs(diff) >= 100000L) return (diff > 0 ? "-" : "+") + Math.abs(diff);
        String ymd = year + "-" + (month < 10 ? "0" + month : String.valueOf(month)) + "-"
                + (day < 10 ? "0" + day : String.valueOf(day));
        return ymd + L10n.tr(c, " · ", " · ", " · ") + ageFromDate(c, (int) year, month, day)
                + L10n.tr(c, " 岁", " 歲", "");
    }
}
