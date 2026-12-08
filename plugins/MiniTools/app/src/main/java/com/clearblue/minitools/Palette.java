package com.clearblue.minitools;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** 小功能配色：纸白底 + 薄荷绿点缀，深色为墨绿；不用霓虹和渐变堆砌。 */
public final class Palette {
    public final boolean dark;
    public final int bg, surface, surfaceAlt, text, textSub, primary, onPrimary, divider, chipBg, chipText, danger, warn, scrim;

    public Palette(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF0F1614; surface = 0xFF18211E; surfaceAlt = 0xFF1F2B27;
            text = 0xFFFFFFFF; textSub = 0xFFB3C9C1;
            primary = 0xFF57DFB8; onPrimary = 0xFF06201A;
            divider = 0xFF2A3733; chipBg = 0xFF1F2B27; chipText = 0xFF8FE6CC;
            danger = 0xFFFF6B6B; warn = 0xFFF3B63F; scrim = 0xCC05100D;
        } else {
            bg = 0xFFF2FBF8; surface = 0xFFFFFFFF; surfaceAlt = 0xFFE4F6F0;
            text = 0xFF0B1A16; textSub = 0xFF5A6B66;
            primary = 0xFF16B98C; onPrimary = 0xFFFFFFFF;
            divider = 0xFFD3EAE3; chipBg = 0xFFE4F6F0; chipText = 0xFF0F5F4A;
            danger = 0xFFC0392B; warn = 0xFFB8792F; scrim = 0xCC0A241E;
        }
    }

    public static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static String mode(Context c) {
        return c.getSharedPreferences("minitools", Context.MODE_PRIVATE).getString("theme", "auto");
    }

    public static void setMode(Context c, String v) {
        c.getSharedPreferences("minitools", Context.MODE_PRIVATE).edit().putString("theme", v).apply();
    }

    public static Palette of(Context c) {
        String t = mode(c);
        boolean d = "dark".equals(t) || (!"light".equals(t) && systemDark(c));
        return new Palette(d);
    }

    public String modeLabel(Context c) {
        return label(mode(c));
    }

    public static String label(String t) {
        if ("light".equals(t)) return "浅色";
        if ("dark".equals(t)) return "深色";
        return "跟随系统";
    }
}
