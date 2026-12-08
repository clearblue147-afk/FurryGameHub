package com.clearblue.zihai;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** 字海的薄荷纸色：浅色为主，深色跟随系统；不使用主软件那套玻璃卡片。 */
public final class Palette {
    public final boolean dark;
    public final int bg, paper, paperAlt, ink, sub, primary, primaryDeep, onPrimary,
            line, accent, accentSoft, gold, chip, chipText, scrim;

    public Palette(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF0B1512; paper = 0xFF13221D; paperAlt = 0xFF182A24;
            ink = 0xFFF1FBF7; sub = 0xFFA9C4B9;
            primary = 0xFF58E0B9; primaryDeep = 0xFF13A981; onPrimary = 0xFF042018;
            line = 0xFF294038; accent = 0xFFFF8A70; accentSoft = 0xFF3A241F;
            gold = 0xFFE9C46A; chip = 0xFF1B3029; chipText = 0xFF9DE8D1;
            scrim = 0xCC07100D;
        } else {
            bg = 0xFFF4FBF8; paper = 0xFFFFFFFF; paperAlt = 0xFFF0FAF6;
            ink = 0xFF0B1C17; sub = 0xFF5C7169;
            primary = 0xFF16B98C; primaryDeep = 0xFF0B7A5B; onPrimary = 0xFFFFFFFF;
            line = 0xFFD8ECE5; accent = 0xFFD95C43; accentSoft = 0xFFFCE8E3;
            gold = 0xFFB98A35; chip = 0xFFE5F6F0; chipText = 0xFF0D5C47;
            scrim = 0xCC08221B;
        }
    }

    public static Palette of(Context c) {
        boolean d = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        return new Palette(d);
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("zihai_prefs", Context.MODE_PRIVATE);
    }
}
