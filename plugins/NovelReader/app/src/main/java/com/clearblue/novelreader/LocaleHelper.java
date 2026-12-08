package com.clearblue.novelreader;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/** 插件自己的语言偏好；从主软件进入时继承 fgh_lang。 */
public final class LocaleHelper {
    public static final String PREF = "novel_prefs";
    public static final String KEY_LANG = "language";

    public static final String ZH_CN = "zh-CN";
    public static final String ZH_TW = "zh-TW";
    public static final String EN = "en";

    private LocaleHelper() {
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String language(Context c) {
        return prefs(c).getString(KEY_LANG, "");
    }

    public static void setLanguage(Context c, String code) {
        prefs(c).edit().putString(KEY_LANG, code).apply();
    }

    public static String systemLanguage(Context c) {
        android.content.res.Configuration _cfg = c.getResources().getConfiguration();
        java.util.Locale l = android.os.Build.VERSION.SDK_INT >= 24
                ? _cfg.getLocales().get(0) : _cfg.locale;
        if (l == null) l = Locale.getDefault();
        String lang = l.getLanguage();
        if ("en".equals(lang)) return EN;
        if ("zh".equals(lang)) {
            String country = l.getCountry();
            if ("TW".equals(country) || "HK".equals(country) || "MO".equals(country)) return ZH_TW;
            return ZH_CN;
        }
        return ZH_CN;
    }

    public static boolean applyIntent(Context c, Intent i) {
        if (i == null) return false;
        String v = i.getStringExtra("fgh_lang");
        if (v == null || v.length() == 0) return false;
        if (v.equals(language(c))) return false;
        setLanguage(c, v);
        i.removeExtra("fgh_lang");
        return true;
    }

    public static Locale toLocale(String code) {
        if (ZH_TW.equals(code)) return Locale.TRADITIONAL_CHINESE;
        if (EN.equals(code)) return Locale.ENGLISH;
        if (ZH_CN.equals(code)) return Locale.SIMPLIFIED_CHINESE;
        return null;
    }

    /** 让资源按插件自己的语言解析。 */
    public static Context wrap(Context base) {
        String code = language(base);
        if (code == null || code.length() == 0) code = systemLanguage(base);
        Locale l = toLocale(code);
        if (l == null) return base;
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        if (Build.VERSION.SDK_INT >= 24) {
            cfg.setLocales(new LocaleList(l));
        } else {
            cfg.setLocale(l);
        }
        return base.createConfigurationContext(cfg);
    }
}
