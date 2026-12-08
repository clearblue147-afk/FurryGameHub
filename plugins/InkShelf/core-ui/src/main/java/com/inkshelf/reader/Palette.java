package com.inkshelf.reader;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** 与主软件同一套薄荷色系；墨阁只换品牌图标与内容，不换视觉语言。 */
public final class Palette {
    public final boolean dark;
    public final int bg, surface, surfaceAlt, text, textSub, primary, onPrimary, divider, deep, mintPanel, warn, danger;
    private Palette(boolean dark, boolean amoled) {
        this.dark = dark;
        if (dark && amoled) {
            bg = 0xFF000000; surface = 0xFF080808; surfaceAlt = 0xFF141414;
            text = 0xFFFFFFFF; textSub = 0xFFAEBDB8; primary = 0xFF57DFB8;
            onPrimary = 0xFF06201A; divider = 0xFF202020; deep = 0xFF0B5C4F;
            mintPanel = 0xFF101A16; warn = 0xFFF3B63F; danger = 0xFFFF6B6B;
        } else if (dark) {
            bg = 0xFF0F1614; surface = 0xFF18211E; surfaceAlt = 0xFF1F2B27;
            text = 0xFFFFFFFF; textSub = 0xFFB3C9C1; primary = 0xFF57DFB8;
            onPrimary = 0xFF06201A; divider = 0xFF2A3733; deep = 0xFF0B5C4F;
            mintPanel = 0xFF18251F; warn = 0xFFF3B63F; danger = 0xFFFF6B6B;
        } else {
            bg = 0xFFF2FBF8; surface = 0xFFFFFFFF; surfaceAlt = 0xFFE4F6F0;
            text = 0xFF0B1A16; textSub = 0xFF5A6B66; primary = 0xFF16B98C;
            onPrimary = 0xFFFFFFFF; divider = 0xFFD3EAE3; deep = 0xFF0D6E5C;
            mintPanel = 0xFFE3FBEF; warn = 0xFFB8792F; danger = 0xFFC0392B;
        }
    }
    public static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }
    public static String mode(Context c) {
        return c.getSharedPreferences("inkshelf", Context.MODE_PRIVATE).getString("theme", "auto");
    }
    public static void setMode(Context c, String v) {
        c.getSharedPreferences("inkshelf", Context.MODE_PRIVATE).edit().putString("theme", v).apply();
    }
    public static Palette of(Context c) {
        String t = mode(c);
        boolean amoled = "amoled".equals(t);
        boolean d = amoled || "dark".equals(t) || (!"light".equals(t) && systemDark(c));
        return new Palette(d, amoled);
    }
}
