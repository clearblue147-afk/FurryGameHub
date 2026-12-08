package com.clearblue.videowatermark;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** 插件语言偏好：默认跟随系统；从主软件打开时继承主软件语言。 */
public final class LocaleHelper {
    public static final String PREF = "com.clearblue.videowatermark_lang";
    public static final String KEY_LANG = "language";
    public static final String LANG_ZH_CN = "zh-CN";
    public static final String LANG_ZH_TW = "zh-TW";
    public static final String LANG_EN = "en";
    private LocaleHelper() {}

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String language(Context c) {
        String v = prefs(c).getString(KEY_LANG, "");
        return v == null ? "" : v;
    }

    public static void setLanguage(Context c, String v) {
        if (!LANG_EN.equals(v) && !LANG_ZH_TW.equals(v) && !LANG_ZH_CN.equals(v)) v = "";
        prefs(c).edit().putString(KEY_LANG, v).apply();
    }

    /** 系统语言作为默认值：用户没在插件里选过时自动跟随系统。 */
    public static String systemLanguage(Context c) {
        android.content.res.Configuration _cfg = c.getResources().getConfiguration();
        java.util.Locale l = android.os.Build.VERSION.SDK_INT >= 24
                ? _cfg.getLocales().get(0) : _cfg.locale;
        if (l == null) l = java.util.Locale.getDefault();
        String lang = l.getLanguage();
        if ("en".equals(lang)) return LANG_EN;
        if ("zh".equals(lang)) {
            String country = l.getCountry();
            if ("TW".equals(country) || "HK".equals(country) || "MO".equals(country)) return LANG_ZH_TW;
            return LANG_ZH_CN;
        }
        return LANG_ZH_CN;
    }

    /** 从主软件打开时继承主软件语言；返回是否发生了变化。 */
    public static boolean applyIntent(Context c, android.content.Intent i) {
        if (i == null) return false;
        String v = i.getStringExtra("fgh_lang");
        if (v == null || v.length() == 0) return false;
        if (v.equals(language(c))) return false;
        setLanguage(c, v);
        return true;
    }

    public static int langIndex(Context c) {
        String code = language(c);
        if (code == null || code.length() == 0) code = systemLanguage(c);
        if (LANG_ZH_TW.equals(code)) return 1;
        if (LANG_EN.equals(code)) return 2;
        return 0;
    }
}
