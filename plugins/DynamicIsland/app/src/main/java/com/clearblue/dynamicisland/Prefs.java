package com.clearblue.dynamicisland;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 灵动岛自己的设置：位置、尺寸、颜色、动画速度与要显示哪些实时活动。
 * 全部存在插件自己的 prefs 里，与主软件互不相通。
 */
public final class Prefs {

    private static final String FILE = "di_prefs";

    /** 主题色候选。 */
    public static final int[] COLORS = {
            0xFF16B98C, 0xFF3E8BFF, 0xFF7A5CFA, 0xFFE2557B, 0xFFF08A2C, 0xFF1B1F1E
    };
    public static final String[] COLOR_NAMES = {"薄荷", "蔚蓝", "紫藤", "莓红", "暖橙", "墨黑"};

    public static SharedPreferences of(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context c) {
        return of(c).getBoolean("enabled", false);
    }

    public static void setEnabled(Context c, boolean v) {
        of(c).edit().putBoolean("enabled", v).apply();
    }

    /** 距屏幕顶部的距离（dp）：躲开刘海、挖孔与状态栏。 */
    public static int offsetY(Context c) {
        return clamp(of(c).getInt("offset_y", 6), 0, 240);
    }

    public static void setOffsetY(Context c, int dp) {
        of(c).edit().putInt("offset_y", clamp(dp, 0, 240)).apply();
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /** 紧凑状态的高度（dp）。 */
    public static int pillHeight(Context c) {
        return clamp(of(c).getInt("pill_h", 34), 24, 56);
    }

    public static void setPillHeight(Context c, int dp) {
        of(c).edit().putInt("pill_h", clamp(dp, 24, 56)).apply();
    }

    /** 紧凑状态的宽度（dp）。 */
    public static int pillWidth(Context c) {
        return clamp(of(c).getInt("pill_w", 104), 60, 200);
    }

    public static void setPillWidth(Context c, int dp) {
        of(c).edit().putInt("pill_w", clamp(dp, 60, 200)).apply();
    }

    /** 圆角（0 表示按高度做成胶囊）。 */
    public static int radius(Context c) {
        return clamp(of(c).getInt("radius", 0), 0, 28);
    }

    public static void setRadius(Context c, int dp) {
        of(c).edit().putInt("radius", clamp(dp, 0, 28)).apply();
    }

    public static int colorIndex(Context c) {
        return Math.max(0, Math.min(COLORS.length - 1, of(c).getInt("color", 0)));
    }

    public static void setColorIndex(Context c, int i) {
        of(c).edit().putInt("color", i).apply();
    }

    public static int color(Context c) {
        return COLORS[colorIndex(c)];
    }

    /** 动画速度：1.0 为标准，数值越大越快。 */

    /** 用封面主色给岛上色，而不是固定那一套。 */
    public static boolean artColor(Context c) {
        return of(c).getBoolean("art_color", false);
    }

    public static void setArtColor(Context c, boolean v) {
        of(c).edit().putBoolean("art_color", v).apply();
    }

    public static float speed(Context c) {
        if (!animations(c)) return 500f;
        int v = of(c).getInt("speed", 100);
        return Math.max(40, Math.min(200, v)) / 100f;
    }

    public static void setSpeed(Context c, int percent) {
        of(c).edit().putInt("speed", clamp(percent, 40, 200)).apply();
    }

    public static boolean showBattery(Context c) {
        return of(c).getBoolean("act_battery", true);
    }

    public static boolean showTimer(Context c) {
        return of(c).getBoolean("act_timer", true);
    }

    public static boolean showNotif(Context c) {
        return of(c).getBoolean("act_notif", true);
    }

    public static boolean showMusic(Context c) {
        return of(c).getBoolean("act_music", true);
    }

    /** 拦截其他应用的通知：岛自己展示，系统通知栏里那条撤掉；撤不掉就照常放行。 */
    public static boolean interceptNotif(Context c) {
        return of(c).getBoolean("notif_intercept", true);
    }

    public static void setInterceptNotif(Context c, boolean v) {
        of(c).edit().putBoolean("notif_intercept", v).apply();
    }

    public static boolean showCall(Context c) {
        return of(c).getBoolean("act_call", true);
    }

    public static void setActivity(Context c, String key, boolean v) {
        of(c).edit().putBoolean(key, v).apply();
    }

    /** 展开后多久自动收起（毫秒），0 表示不自动收起。 */
    public static int autoCollapseMs(Context c) {
        return of(c).getInt("auto_collapse", 4500);
    }

    public static void setAutoCollapseMs(Context c, int ms) {
        of(c).edit().putInt("auto_collapse", ms).apply();
    }

    /** 计时器剩余秒数（关掉服务前记一下）。 */
    /** 多久没有内容就把岛收成小球滑出屏幕（秒，0 = 不收）。 */
    public static int idleSeconds(Context c) {
        return clamp(of(c).getInt("idle_sec", 6), 0, 120);
    }

    public static void setIdleSeconds(Context c, int s) {
        of(c).edit().putInt("idle_sec", clamp(s, 0, 120)).apply();
    }

    public static int timerSeconds(Context c) {
        return clamp(of(c).getInt("timer_seconds", 0), 0, 86400);
    }

    public static int shapeTheme(Context c) {
        return clamp(of(c).getInt("shape_theme", 0), 0, 2);
    }

    public static void setShapeTheme(Context c, int v) {
        of(c).edit().putInt("shape_theme", clamp(v, 0, 2)).apply();
    }

    public static String signature(Context c) {
        String v = of(c).getString("signature", "");
        return v == null ? "" : v;
    }

    public static void setSignature(Context c, String v) {
        of(c).edit().putString("signature", v == null ? "" : v.trim()).apply();
    }

    /** 岛底色不透明度：30~100（百分比）。 */
    public static int bgAlpha(Context c) {
        return clamp(of(c).getInt("bg_alpha", 100), 30, 100);
    }

    public static void setBgAlpha(Context c, int v) {
        of(c).edit().putInt("bg_alpha", clamp(v, 30, 100)).apply();
    }

    public static boolean gradient(Context c) {
        return of(c).getBoolean("gradient", false);
    }

    public static void setGradient(Context c, boolean v) {
        of(c).edit().putBoolean("gradient", v).apply();
    }

    /** 自定义主色（#RRGGBB），留空就用预设那一档。 */
    public static String customColor(Context c) {
        String v = of(c).getString("custom_color", "");
        return v == null ? "" : v.trim();
    }

    public static void setCustomColor(Context c, String v) {
        of(c).edit().putString("custom_color", v == null ? "" : v.trim()).apply();
    }

    /** 自定义第二色，渐变用。 */
    public static String customColor2(Context c) {
        String v = of(c).getString("custom_color2", "");
        return v == null ? "" : v.trim();
    }

    public static void setCustomColor2(Context c, String v) {
        of(c).edit().putString("custom_color2", v == null ? "" : v.trim()).apply();
    }

    public static boolean fontStroke(Context c) {
        return of(c).getBoolean("font_stroke", false);
    }

    public static void setFontStroke(Context c, boolean v) {
        of(c).edit().putBoolean("font_stroke", v).apply();
    }

    /** 左右图标位对调。 */
    public static boolean swapActions(Context c) {
        return of(c).getBoolean("swap_actions", false);
    }

    public static void setSwapActions(Context c, boolean v) {
        of(c).edit().putBoolean("swap_actions", v).apply();
    }

    public static boolean sound(Context c) {
        return of(c).getBoolean("sound", false);
    }

    public static void setSound(Context c, boolean v) {
        of(c).edit().putBoolean("sound", v).apply();
    }

    public static boolean animations(Context c) {
        return of(c).getBoolean("animations", true);
    }

    public static void setAnimations(Context c, boolean v) {
        of(c).edit().putBoolean("animations", v).apply();
    }

    /** 计时暂停/恢复要能跨进程重启，存剩余秒和终点时间。 */
    public static long timerEnd(Context c) {
        return of(c).getLong("timer_end", 0L);
    }

    public static void setTimerEnd(Context c, long ms) {
        of(c).edit().putLong("timer_end", ms).apply();
    }

    public static int timerLeftSaved(Context c) {
        return of(c).getInt("timer_left", 0);
    }

    public static void setTimerLeftSaved(Context c, int s) {
        of(c).edit().putInt("timer_left", clamp(s, 0, 86400)).apply();
    }

    public static void setTimerSeconds(Context c, int s) {
        of(c).edit().putInt("timer_seconds", clamp(s, 0, 86400)).apply();
    }

    // ---- 通知过滤：按包名或正文关键词挡住，不进岛 ----

    public static String notifMutedPackages(Context c) {
        return of(c).getString("mute_pkgs", "");
    }

    public static String notifMutedWords(Context c) {
        return of(c).getString("mute_words", "");
    }

    public static void setNotifMuted(Context c, String pkgs, String words) {
        of(c).edit().putString("mute_pkgs", pkgs == null ? "" : pkgs)
                .putString("mute_words", words == null ? "" : words).apply();
    }

    private static boolean hit(String raw, String needle) {
        if (raw == null || raw.length() == 0 || needle == null || needle.length() == 0) return false;
        for (String one : raw.split("[\\n,，;；]")) {
            String k = one.trim();
            if (k.length() > 0 && needle.contains(k)) return true;
        }
        return false;
    }

    public static boolean notifBlocked(Context c, String pkg, String text) {
        String pkgs = notifMutedPackages(c);
        String words = notifMutedWords(c);
        if (pkg != null && pkg.length() > 0) {
            for (String one : pkgs.split("[\\n,，;；]")) {
                String k = one.trim();
                if (k.length() > 0 && pkg.equalsIgnoreCase(k)) return true;
            }
        }
        return hit(words, text == null ? "" : text);
    }
}
