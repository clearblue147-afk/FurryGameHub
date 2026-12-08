package com.clearblue.sparkguard;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("sparkguard", Context.MODE_PRIVATE);
    }

    public static String target(Context c) { return sp(c).getString("target", "douyin"); }

    /** 0 慢 / 1 标准 / 2 快；低内存设备会自动再放慢。 */
    public static int speed(Context c) { return sp(c).getInt("speed", 1); }
    public static void setSpeed(Context c, int v) { sp(c).edit().putInt("speed", v).apply(); }

    /** 自定义点击间隔，毫秒；-1 表示仍用慢/标准/快档位。范围 100–15000。 */
    public static int interval(Context c) { return sp(c).getInt("interval_ms", -1); }
    public static void setInterval(Context c, int v) { sp(c).edit().putInt("interval_ms", v).apply(); }
    public static void setTarget(Context c, String v) { sp(c).edit().putString("target", v).apply(); }

    /** 总开关：默认关闭，用户主动开启后才会识别、发送或拉起任何 App。 */
    public static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    public static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }

    public static boolean auto(Context c) { return sp(c).getBoolean("auto", false); }
    public static void setAuto(Context c, boolean v) { sp(c).edit().putBoolean("auto", v).apply(); }

    public static boolean onlySpark(Context c) { return sp(c).getBoolean("only_spark", true); }
    public static void setOnlySpark(Context c, boolean v) { sp(c).edit().putBoolean("only_spark", v).apply(); }

    /** 自动续火花的当前聊天目标用户名；必须与聊天标题匹配才发送。 */
    public static String contact(Context c) { return sp(c).getString("contact", ""); }
    public static void setContact(Context c, String v) { sp(c).edit().putString("contact", v).apply(); }

    public static String text(Context c) { return sp(c).getString("text", "续火花"); }
    public static void setText(Context c, String v) { sp(c).edit().putString("text", v).apply(); }

    public static String status(Context c) { return sp(c).getString("status", "还没有识别记录"); }
    public static void setStatus(Context c, String v) { sp(c).edit().putString("status", v).apply(); }

    public static String lastDay(Context c, String app) {
        return sp(c).getString("last_" + app, "");
    }
    public static void setLastDay(Context c, String app, String day) {
        sp(c).edit().putString("last_" + app, day).apply();
    }
}
