package com.clearblue.dynamicisland;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/** 插件自己的偏好存取（与主软件各存一份，互不共用）。 */
public final class LocaleHelper {

    public static final String PREF = "di_prefs";
    public static final String KEY_LANG = "language";
    public static final String KEY_THEME = "theme";
    public static final String KEY_LAYOUT = "layout";
    public static final String KEY_FONT = "font_size";
    public static final String KEY_TEXT_COLOR = "text_color";
    public static final String KEY_ANIM = "anim_speed";
    public static final String KEY_NAV_SIDE = "nav_side";
    public static final String KEY_FAV = "favorites";
    /** 需要联网的导出格式（例如 MP3）用到的云端转码地址。 */
    public static final String KEY_CLOUD = "cloud_endpoint";

    public static final String LANG_ZH_CN = "zh-CN";
    public static final String LANG_ZH_TW = "zh-TW";
    public static final String LANG_EN = "en";

    /** 导航栏靠屏幕哪一侧：默认右侧（右撇子更顺手，左撇子可在设置里换成左侧）。 */
    public static final String SIDE_RIGHT = "right";
    public static final String SIDE_LEFT = "left";

    private LocaleHelper() {
    }

    public static String cloudEndpoint(Context c) {
        return prefs(c).getString(KEY_CLOUD, "");
    }

    public static void setCloudEndpoint(Context c, String v) {
        prefs(c).edit().putString(KEY_CLOUD, v == null ? "" : v.trim()).apply();
    }

    /** 收藏的目录路径（按收藏时间倒序）。 */
    public static java.util.List<String> favorites(Context c) {
        String raw = prefs(c).getString(KEY_FAV, "");
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (raw == null || raw.length() == 0) return out;
        for (String s : raw.split("\n")) {
            if (s.trim().length() > 0 && !out.contains(s)) out.add(s);
        }
        return out;
    }

    public static boolean isFavorite(Context c, String path) {
        return favorites(c).contains(path);
    }

    /** 加/取消收藏；返回操作后是否仍是收藏状态。 */
    public static boolean setFavorite(Context c, String path, boolean on) {
        java.util.List<String> list = favorites(c);
        list.remove(path);
        if (on) list.add(0, path);
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(s);
        }
        prefs(c).edit().putString(KEY_FAV, sb.toString()).apply();
        return on;
    }

    public static boolean askedPermission(Context c) {
        return prefs(c).getBoolean("asked_perm", false);
    }

    public static void setAskedPermission(Context c, boolean v) {
        prefs(c).edit().putBoolean("asked_perm", v).apply();
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String language(Context c) {
        return prefs(c).getString(KEY_LANG, "");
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

    public static boolean hasLanguage(Context c) {
        return language(c).length() > 0;
    }

    public static void setLanguage(Context c, String code) {
        prefs(c).edit().putString(KEY_LANG, code).apply();
    }

    public static String theme(Context c) {
        return prefs(c).getString(KEY_THEME, "auto");
    }

    public static void setTheme(Context c, String v) {
        prefs(c).edit().putString(KEY_THEME, v).apply();
    }

    public static String layout(Context c) {
        return prefs(c).getString(KEY_LAYOUT, "auto");
    }

    public static void setLayout(Context c, String v) {
        prefs(c).edit().putString(KEY_LAYOUT, v).apply();
    }

    public static String font(Context c) {
        return prefs(c).getString(KEY_FONT, "normal");
    }

    public static void setFont(Context c, String v) {
        prefs(c).edit().putString(KEY_FONT, v).apply();
    }

    /** 字号缩放倍率。 */
    public static float fontFactor(Context c) {
        String v = font(c);
        if ("small".equals(v)) return 0.90f;
        if ("large".equals(v)) return 1.12f;
        if ("xlarge".equals(v)) return 1.26f;
        return 1f;
    }

    public static String textColor(Context c) {
        return prefs(c).getString(KEY_TEXT_COLOR, "auto");
    }

    public static void setTextColor(Context c, String v) {
        prefs(c).edit().putString(KEY_TEXT_COLOR, v).apply();
    }

    public static String animSpeed(Context c) {
        return prefs(c).getString(KEY_ANIM, "normal");
    }

    public static void setAnimSpeed(Context c, String v) {
        prefs(c).edit().putString(KEY_ANIM, v).apply();
    }

    /** 侧边导航栏在屏幕哪一侧，默认右侧。 */
    public static String navSide(Context c) {
        return prefs(c).getString(KEY_NAV_SIDE, SIDE_RIGHT);
    }

    public static void setNavSide(Context c, String v) {
        prefs(c).edit().putString(KEY_NAV_SIDE, v).apply();
    }

    public static boolean navSideIsRight(Context c) {
        return !SIDE_LEFT.equals(navSide(c));
    }

    public static int navSideIndex(Context c) {
        return SIDE_LEFT.equals(navSide(c)) ? 1 : 0;
    }

    /** 动画时长倍率：0 表示关闭动画，值越大越慢。 */
    public static float animFactor(Context c) {
        String v = animSpeed(c);
        if ("off".equals(v)) return 0f;
        if ("slow".equals(v)) return 1.8f;
        if ("fast".equals(v)) return 0.55f;
        return 1f;
    }

    public static Locale toLocale(String code) {
        if (LANG_ZH_TW.equals(code)) return Locale.TRADITIONAL_CHINESE;
        if (LANG_EN.equals(code)) return Locale.ENGLISH;
        if (LANG_ZH_CN.equals(code)) return Locale.SIMPLIFIED_CHINESE;
        return null;
    }

    /** 让资源按用户选择的语言解析。 */
    public static Context wrap(Context base) {
        Locale l = toLocale(language(base));
        if (l == null) return base;
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        if (Build.VERSION.SDK_INT >= 24) {
            cfg.setLocales(new LocaleList(l));
        } else {
            cfg.setLocale(l);
        }
        return base.createConfigurationContext(cfg);
    }

    public static String langCode(int index) {
        if (index == 1) return LANG_ZH_TW;
        if (index == 2) return LANG_EN;
        return LANG_ZH_CN;
    }
}