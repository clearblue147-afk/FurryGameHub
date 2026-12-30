package com.clearblue.furrygamehub.data;

import android.content.Context;

/**
 * 横屏抽屉的本地选项。
 *
 * 抽屉宽度不能写死成「屏幕三分之一」：小屏手机三分之一刚好，平板三分之一会空得离谱、
 * 又挡住太多列表。所以默认按屏幕宽度分档算，同时允许用户自己选窄/宽。
 */
public final class DrawerCfg {

    private static final String P = "fgh_ui";
    private static final String K_WIDTH = "drawer_width";
    private static final String K_TAP = "drawer_tap_close";
    private static final String K_TAGS = "drawer_tags_side";

    public static final int AUTO = 0;
    public static final int NARROW = 1;
    public static final int WIDE = 2;

    private DrawerCfg() {}

    /** 抽屉宽度档：0 跟随屏幕、1 窄、2 宽。 */
    public static int widthMode(Context c) {
        try {
            return c.getSharedPreferences(P, Context.MODE_PRIVATE).getInt(K_WIDTH, AUTO);
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.Err.silent(t, "DrawerCfg.width");
            return AUTO;
        }
    }

    public static void setWidthMode(Context c, int mode) {
        c.getSharedPreferences(P, Context.MODE_PRIVATE).edit()
                .putInt(K_WIDTH, Math.max(0, Math.min(2, mode))).apply();
    }

    /** 抽屉展开后，点列表任意位置是否收回；关掉就只能点箭头或往下划。 */
    public static boolean tapClose(Context c) {
        try {
            return c.getSharedPreferences(P, Context.MODE_PRIVATE).getBoolean(K_TAP, true);
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.Err.silent(t, "DrawerCfg.tap");
            return true;
        }
    }

    public static void setTapClose(Context c, boolean on) {
        c.getSharedPreferences(P, Context.MODE_PRIVATE).edit().putBoolean(K_TAP, on).apply();
    }

    /** 横屏标签面板贴哪一侧：0 右侧（默认，跟左侧抽屉错开）、1 左侧。 */
    public static int tagsSide(Context c) {
        try {
            return c.getSharedPreferences(P, Context.MODE_PRIVATE).getInt(K_TAGS, 0);
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.Err.silent(t, "DrawerCfg.tags");
            return 0;
        }
    }

    public static void setTagsSide(Context c, int side) {
        c.getSharedPreferences(P, Context.MODE_PRIVATE).edit()
                .putInt(K_TAGS, Math.max(0, Math.min(1, side))).apply();
    }
}
