package com.clearblue.novelreader;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** 与主软件同一套薄荷色：浅色纸白、深色墨绿。 */
public final class Palette {
    public final boolean dark;
    public final int bg, surface, surfaceAlt, text, textSub, primary, primaryDeep, onPrimary,
            divider, chipBg, chipText, danger, warn, scrim, canvas, canvasLine, canvasCell;

    public Palette(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF0F1614; surface = 0xFF18211E; surfaceAlt = 0xFF1F2B27;
            text = 0xFFFFFFFF; textSub = 0xFFB3C9C1;
            primary = 0xFF57DFB8; primaryDeep = 0xFF16B98C; onPrimary = 0xFF06201A;
            divider = 0xFF2A3733; chipBg = 0xFF1F2B27; chipText = 0xFF8FE6CC;
            danger = 0xFFFF6B6B; warn = 0xFFF3B63F; scrim = 0xCC05100D;
            canvas = 0xFF12201C; canvasLine = 0x3357DFB8; canvasCell = 0xFF1B2C27;
        } else {
            bg = 0xFFF2FBF8; surface = 0xFFFFFFFF; surfaceAlt = 0xFFE4F6F0;
            text = 0xFF0B1A16; textSub = 0xFF5A6B66;
            primary = 0xFF16B98C; primaryDeep = 0xFF0C8A67; onPrimary = 0xFFFFFFFF;
            divider = 0xFFD3EAE3; chipBg = 0xFFE4F6F0; chipText = 0xFF0F5F4A;
            danger = 0xFFC0392B; warn = 0xFFB8792F; scrim = 0xCC0A241E;
            canvas = 0xFF0B2E26; canvasLine = 0x3357DFB8; canvasCell = 0xFF123D33;
        }
    }

    public static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static String mode(Context c) {
        return prefs(c).getString("theme", "auto");
    }

    public static void setMode(Context c, String v) {
        prefs(c).edit().putString("theme", v).apply();
    }

    public static Palette of(Context c) {
        String t = mode(c);
        boolean d = "dark".equals(t)
                || (("auto".equals(t) || "system".equals(t)) && systemDark(c));
        return new Palette(d);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("novel_prefs", Context.MODE_PRIVATE);
    }
}
