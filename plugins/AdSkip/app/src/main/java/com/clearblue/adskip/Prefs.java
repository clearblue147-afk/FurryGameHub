package com.clearblue.adskip;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("adskip", Context.MODE_PRIVATE);
    }

    /** 从旧的无障碍版本升级时，默认关闭，避免一打开就自动建立 VPN。 */
    public static void migrate(Context c) {
        if (sp(c).getInt("vpn_ver", 0) < 1) {
            sp(c).edit().putInt("vpn_ver", 1).putBoolean("enabled", false)
                    .putBoolean("vpn_running", false).apply();
        }
    }

    /** 总开关：只有开启才建立本地 VPN。 */
    public static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    public static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }

    public static boolean vpnRunning(Context c) { return sp(c).getBoolean("vpn_running", false); }
    public static void setVpn(Context c, boolean v) { sp(c).edit().putBoolean("vpn_running", v).apply(); }

    public static int rules(Context c) { return sp(c).getInt("rules", 0); }
    public static void setRules(Context c, int v) { sp(c).edit().putInt("rules", v).apply(); }

    public static long queries(Context c) { return sp(c).getLong("queries", 0); }
    public static long hits(Context c) { return sp(c).getLong("hits", 0); }
    public static void setStats(Context c, long q, long h) {
        sp(c).edit().putLong("queries", q).putLong("hits", h).apply();
    }

    public static long sessionId(Context c) { return sp(c).getLong("session_id", -1); }
    public static long sessionStart(Context c) { return sp(c).getLong("session_start", 0); }
    public static void setSession(Context c, long id, long start) {
        sp(c).edit().putLong("session_id", id).putLong("session_start", start).apply();
    }
    public static void clearSession(Context c) {
        sp(c).edit().remove("session_id").remove("session_start").apply();
    }

    public static String rangeKey(Context c) { return sp(c).getString("range_key", "1h"); }
    public static void setRangeKey(Context c, String v) { sp(c).edit().putString("range_key", v).apply(); }
    public static long customStart(Context c) { return sp(c).getLong("custom_start", 0); }
    public static long customEnd(Context c) { return sp(c).getLong("custom_end", 0); }
    public static void setCustom(Context c, long s, long e) {
        sp(c).edit().putLong("custom_start", s).putLong("custom_end", e).apply();
    }

    /** 摇一摇防护：用 Shizuku 临时冻结前台广告页的传感器/定位 appops。 */
    public static boolean sensorGuard(Context c) { return sp(c).getBoolean("sensor_guard", false); }
    public static void setSensorGuard(Context c, boolean v) { sp(c).edit().putBoolean("sensor_guard", v).apply(); }

    /** 广告窗口识别：无障碍只监听窗口类型；开启极速跳过时只点“跳过/关闭”。 */
    public static boolean adWindow(Context c) { return sp(c).getBoolean("ad_window", false); }
    public static void setAdWindow(Context c, boolean v) { sp(c).edit().putBoolean("ad_window", v).apply(); }

    /** 识别到开屏广告后自动点“跳过/关闭”，没有跳过按钮就返回，尽量直接回到应用主页。 */
    public static boolean fastSkip(Context c) { return sp(c).getBoolean("fast_skip", true); }
    public static void setFastSkip(Context c, boolean v) { sp(c).edit().putBoolean("fast_skip", v).apply(); }

    /** 首次启动的权限说明弹窗只弹一次。 */
    public static boolean onboarded(Context c) { return sp(c).getBoolean("onboarded", false); }
    public static void setOnboarded(Context c, boolean v) { sp(c).edit().putBoolean("onboarded", v).apply(); }

    /** 用户自定义的屏蔽/放行域名；换行、逗号、空格分隔，只接受域名，不接受通配符。 */
    public static String customBlock(Context c) { return sp(c).getString("custom_block", ""); }
    public static String customAllow(Context c) { return sp(c).getString("custom_allow", ""); }
    public static void setCustomBlock(Context c, String v) { sp(c).edit().putString("custom_block", v == null ? "" : v).apply(); }
    public static void setCustomAllow(Context c, String v) { sp(c).edit().putString("custom_allow", v == null ? "" : v).apply(); }

    public static String dnsInfo(Context c) { return sp(c).getString("dns_info", "尚未读取"); }
    public static void setDnsInfo(Context c, String v) { sp(c).edit().putString("dns_info", v == null ? "" : v).apply(); }

    public static String status(Context c) {
        return sp(c).getString("status", "未开启：打开开关并允许 VPN 后生效");
    }
    public static void setStatus(Context c, String s) { sp(c).edit().putString("status", s).apply(); }

    public static void resetStats(Context c) {
        sp(c).edit().putLong("queries", 0).putLong("hits", 0)
                .putString("status", vpnRunning(c) ? "已保护，统计已清零" : "未开启：打开开关并允许 VPN 后生效")
                .apply();
    }
}
