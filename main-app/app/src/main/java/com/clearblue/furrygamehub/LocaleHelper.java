package com.clearblue.furrygamehub;

import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/** 语言 / 主题 / 排版比例 的偏好存取与 Context 语言包装。 */
public final class LocaleHelper {

    public static final String PREF = "fgh_prefs";
    public static final String KEY_LANG = "language";
    public static final String KEY_THEME = "theme";
    public static final String KEY_STYLE = "ui_style";
    public static final String KEY_WALLPAPER = "glass_wallpaper";
    public static final String KEY_LAYOUT = "layout";
    public static final String KEY_FONT = "font_size";
    public static final String KEY_TEXT_COLOR = "text_color";
    public static final String KEY_ANIM = "anim_speed";
    public static final String KEY_NAV_SIDE = "nav_side";

    public static final String LANG_ZH_CN = "zh-CN";
    public static final String LANG_ZH_TW = "zh-TW";
    public static final String LANG_EN = "en";

    /** 导航栏靠屏幕哪一侧：默认右侧（右撇子更顺手，左撇子可在设置里换成左侧）。 */
    public static final String SIDE_RIGHT = "right";
    public static final String SIDE_LEFT = "left";

    private LocaleHelper() {
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String language(Context c) {
        return prefs(c).getString(KEY_LANG, "");
    }

    public static boolean hasLanguage(Context c) {
        return language(c).length() > 0;
    }

    public static void setLanguage(Context c, String code) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putString(KEY_LANG, code).apply();
    }

    public static String theme(Context c) {
        return prefs(c).getString(KEY_THEME, "auto");
    }

    public static void setTheme(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putString(KEY_THEME, v).apply();
    }

    /** 界面风格：mint 薄荷（原有视觉）/ glass 液态玻璃 / spring 新春风格（2027）。 */
    public static String style(Context c) {
        String v = prefs(c).getString(KEY_STYLE, GlassStyle.MINT);
        if (GlassStyle.GLASS.equals(v)) return GlassStyle.GLASS;
        if (SpringStyle.SPRING.equals(v)) return SpringStyle.SPRING;
        return GlassStyle.MINT;
    }

    public static void setStyle(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        String safe = GlassStyle.GLASS.equals(v) ? GlassStyle.GLASS
                : SpringStyle.SPRING.equals(v) ? SpringStyle.SPRING : GlassStyle.MINT;
        prefs(c).edit().putString(KEY_STYLE, safe).apply();
        /* 插件皮肤与主软件共用同一套“新春”偏好，切换后两边保持一致。 */
        c.getSharedPreferences("fgh_spring", Context.MODE_PRIVATE).edit()
                .putBoolean("enabled", SpringStyle.SPRING.equals(safe)).apply();
    }

    /**
     * 薄荷风格专属：栏目切换用「一格两格整页横移、三格以上环出环入」。默认开；
     * 关掉就回到原来的轨道推移（跨多栏时中间页只画占位卡）。
     */
    public static boolean mintSlide(Context c) {
        return prefs(c).getBoolean("mint_slide", true);
    }

    public static void setMintSlide(Context c, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putBoolean("mint_slide", on).apply();
    }

    /** 新春动效：scroll 卷轴 / lantern 宫灯 / cloud 云纹。 */
    public static String springMotion(Context c) {
        return SpringStyle.motion(c);
    }

    public static void setSpringMotion(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        SpringStyle.setMotion(c, v);
    }

    /** 液态玻璃背景：random / custom / w1..w12。 */
    public static String wallpaper(Context c) {
        return prefs(c).getString(KEY_WALLPAPER, WallpaperStore.DEFAULT);
    }

    public static void setWallpaper(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putString(KEY_WALLPAPER, v).apply();
    }

    public static String layout(Context c) {
        return prefs(c).getString(KEY_LAYOUT, "auto");
    }

    public static void setLayout(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putString(KEY_LAYOUT, v).apply();
    }

    public static String font(Context c) {
        return prefs(c).getString(KEY_FONT, "normal");
    }

    public static void setFont(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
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

    /** 高对比度：文字更黑/更白、次要字更实，弱视或强光下看得清。 */
    public static boolean contrast(Context c) {
        return prefs(c).getBoolean("contrast", false);
    }

    public static void setContrast(Context c, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putBoolean("contrast", on).apply();
    }

    public static String textColor(Context c) {
        return prefs(c).getString(KEY_TEXT_COLOR, "auto");
    }

    public static void setTextColor(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putString(KEY_TEXT_COLOR, v).apply();
    }

    public static String animSpeed(Context c) {
        return prefs(c).getString(KEY_ANIM, "normal");
    }

    public static void setAnimSpeed(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        prefs(c).edit().putString(KEY_ANIM, v).apply();
    }

    /** 侧边导航栏在屏幕哪一侧，默认右侧。 */
    public static String navSide(Context c) {
        return prefs(c).getString(KEY_NAV_SIDE, SIDE_RIGHT);
    }

    public static void setNavSide(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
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
        try {
            if (c.getSharedPreferences("fgh_state", Context.MODE_PRIVATE)
                    .getBoolean("safe_mode", false)) return 0f;
        } catch (Throwable ignored) {}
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

    public static int langIndex(Context c) {
        String code = language(c);
        if (LANG_ZH_TW.equals(code)) return 1;
        if (LANG_EN.equals(code)) return 2;
        return 0;
    }

    public static String langCode(int index) {
        if (index == 1) return LANG_ZH_TW;
        if (index == 2) return LANG_EN;
        return LANG_ZH_CN;
    }
}