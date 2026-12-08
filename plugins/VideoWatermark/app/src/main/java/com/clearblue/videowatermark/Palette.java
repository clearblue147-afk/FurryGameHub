package com.clearblue.videowatermark;

import android.content.Context;
import android.content.res.Configuration;

/** 与主软件一致的青绿配色，支持浅色、深色、跟随系统。 */
public class Palette {
    public int bg, card, text, sub, primary, primaryDark, soft, line, danger, warn;
    public boolean dark;

    public static Palette of(Context c, String mode) {
        Palette p = new Palette();
        boolean night = "dark".equals(mode) || (!"light".equals(mode)
                && (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        p.dark = night;
        if (night) {
            p.bg = 0xFF0F1614; p.card = 0xFF16211D; p.text = 0xFFFFFFFF;
            p.sub = 0xFFB3C9C1; p.primary = 0xFF57DFB8; p.primaryDark = 0xFF0E8F6D;
            p.soft = 0xFF1D2B26; p.line = 0xFF253B34; p.danger = 0xFFFF6B6B;
            p.warn = 0xFFF3B63F;
        } else {
            p.bg = 0xFFF2FBF8; p.card = 0xFFFFFFFF; p.text = 0xFF0B1A16;
            p.sub = 0xFF5A6B66; p.primary = 0xFF16B98C; p.primaryDark = 0xFF0E8F6D;
            p.soft = 0xFFEAF7F2; p.line = 0xFFD6EFE6; p.danger = 0xFFE5484D;
            p.warn = 0xFFF3A127;
        }
        return p;
    }
}
