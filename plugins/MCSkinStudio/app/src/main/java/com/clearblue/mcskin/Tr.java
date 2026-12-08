package com.clearblue.mcskin;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** 三语：0 简体 / 1 繁體 / 2 English。用户在工坊内可以随时切换，默认跟随系统。 */
final class Tr {
    static final String PREF = "mcskin_pref";
    private static final String KEY_LANG = "lang";
    static final int ZH = 0, TW = 1, EN = 2;

    private Tr() {}

    static int lang(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        int v = sp.getInt(KEY_LANG, -1);
        if (v >= 0 && v <= 2) return v;
        Locale l = Locale.getDefault();
        String code = l.toString().toLowerCase(Locale.US);
        if (code.startsWith("zh")) {
            if (code.contains("tw") || code.contains("hk") || code.contains("hant")) return TW;
            return ZH;
        }
        return EN;
    }

    static void setLang(Context c, int v) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt(KEY_LANG, v).apply();
    }

    static String s(Context c, String cn, String tw, String en) {
        int l = lang(c);
        return l == TW ? tw : l == EN ? en : cn;
    }

    static String name(Context c) {
        return s(c, "MC 皮肤工坊", "MC 皮膚工坊", "MC Skin Studio");
    }
}
