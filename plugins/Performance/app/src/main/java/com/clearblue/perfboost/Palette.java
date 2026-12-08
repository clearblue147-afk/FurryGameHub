package com.clearblue.perfboost;

import android.content.Context;
import android.content.res.Configuration;

/** 与主软件同一套色：深色墨绿 + 薄荷，浅色薄荷底 + 纸白卡片。 */
public final class Palette {
    public final boolean dark;
    public final int bg, surface, surfaceAlt, text, textSub, primary, onPrimary, divider, chipBg, chipText, deep, scrim;

    public Palette(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF0F1614; surface = 0xFF18211E; surfaceAlt = 0xFF1F2B27;
            text = 0xFFFFFFFF; textSub = 0xFF9FB3AC;
            primary = 0xFF57DFB8; onPrimary = 0xFF06201A;
            divider = 0xFF2A3733; chipBg = 0xFF1F2B27; chipText = 0xFF8FE6CC;
            deep = 0xFF0B5C4F; scrim = 0xCC05100D;
        } else {
            bg = 0xFFF2FBF8; surface = 0xFFFFFFFF; surfaceAlt = 0xFFE4F6F0;
            text = 0xFF17211E; textSub = 0xFF5A6B66;
            primary = 0xFF16B98C; onPrimary = 0xFFFFFFFF;
            divider = 0xFFD3EAE3; chipBg = 0xFFE4F6F0; chipText = 0xFF0F5F4A;
            deep = 0xFF0D6E5C; scrim = 0xCC0A241E;
        }
    }

    public static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    public static String mode(Context c) {
        return c.getSharedPreferences("perf_theme", Context.MODE_PRIVATE).getString("mode", "auto");
    }

    public static void setMode(Context c, String v) {
        c.getSharedPreferences("perf_theme", Context.MODE_PRIVATE).edit().putString("mode", v).apply();
    }

    public static String label(String v) {
        return "light".equals(v) ? "浅色" : "dark".equals(v) ? "深色" : "跟随系统";
    }

    public static Palette of(Context c) {
        String t = mode(c);
        return new Palette("dark".equals(t) || (!"light".equals(t) && systemDark(c)));
    }

    public int raised() { return dark ? 0xFF1F2B27 : 0xFFFFFFFF; }
    public int amber() { return dark ? 0xFFE9A65C : 0xFFB8792F; }
    public int danger() { return dark ? 0xFFFF8A80 : 0xFFB3261E; }
}
