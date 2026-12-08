package com.clearblue.translator;

import android.content.Context;
import android.content.res.Configuration;

/** 翻译插件配色：浅色薄荷纸白 / 深色墨绿；支持浅色、深色、跟随系统。 */
public final class Palette {
    public final boolean dark;
    public final int bg, surface, surfaceAlt, text, textSub, primary, onPrimary, divider, chipBg, chipText, danger, scrim;

    public Palette(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF0F1614; surface = 0xFF18211E; surfaceAlt = 0xFF1F2B27;
            text = 0xFFE6F5F1; textSub = 0xFF9DB8B2;
            primary = 0xFF57DFB8; onPrimary = 0xFF06201A;
            divider = 0xFF2A3733; chipBg = 0xFF1F2B27; chipText = 0xFF8FE6CC;
            danger = 0xFFFF8A80; scrim = 0xCC05100D;
        } else {
            bg = 0xFFF2FBF8; surface = 0xFFFFFFFF; surfaceAlt = 0xFFE4F6F0;
            text = 0xFF0B1A16; textSub = 0xFF5A6B66;
            primary = 0xFF16B98C; onPrimary = 0xFFFFFFFF;
            divider = 0xFFD3EAE3; chipBg = 0xFFE4F6F0; chipText = 0xFF0F5F4A;
            danger = 0xFFC0392B; scrim = 0xCC0A241E;
        }
    }

    public static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static String mode(Context c) {
        return c.getSharedPreferences("translator", Context.MODE_PRIVATE).getString("theme", "auto");
    }

    public static void setMode(Context c, String v) {
        c.getSharedPreferences("translator", Context.MODE_PRIVATE).edit().putString("theme", v).apply();
    }

    public static String label(String t) {
        return "light".equals(t) ? "浅色" : "dark".equals(t) ? "深色" : "跟随系统";
    }

    public static Palette of(Context c) {
        String t = mode(c);
        boolean d = "dark".equals(t) || (!"light".equals(t) && systemDark(c));
        return new Palette(d);
    }
}
