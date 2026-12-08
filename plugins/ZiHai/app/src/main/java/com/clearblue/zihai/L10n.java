package com.clearblue.zihai;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** 三语界面文案；可自由切换，语料本身保持中文。 */
public final class L10n {
    private static String current;
    private L10n() {}

    public static void init(Context c) {
        Fonts.init(c);
        Variants.init(c);
        if (current != null) return;
        SharedPreferences sp = Palette.prefs(c);
        current = sp.getString("lang", null);
        if (current == null) current = system();
    }

    public static String system() {
        String l = Locale.getDefault().getLanguage();
        String c = Locale.getDefault().getCountry();
        if ("zh".equals(l)) return ("TW".equals(c) || "HK".equals(c) || "MO".equals(c)) ? "tw" : "zh";
        return "en";
    }

    public static String lang() {
        return current == null ? system() : current;
    }

    public static void set(Context c, String lang) {
        current = lang;
        Palette.prefs(c).edit().putString("lang", lang).apply();
    }

    public static String next() {
        String l = lang();
        return "zh".equals(l) ? "tw" : ("tw".equals(l) ? "en" : "zh");
    }

    public static String label() {
        String l = lang();
        return "zh".equals(l) ? "简" : ("tw".equals(l) ? "繁" : "EN");
    }

    public static String tr(String zh, String tw, String en) {
        String l = lang();
        return "tw".equals(l) ? tw : ("en".equals(l) ? en : zh);
    }
}
