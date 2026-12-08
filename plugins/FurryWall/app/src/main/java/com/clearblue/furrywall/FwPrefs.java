package com.clearblue.furrywall;

import android.content.Context;
import android.content.SharedPreferences;

/** 本机配置；插件没有作者服务器，所有状态都在这里。 */
public final class FwPrefs {
    private static final String NAME = "furrywall";
    public static final String KEY_LANG = "lang";
    public static final String KEY_ICON = "icon_on";
    public static final String KEY_SOURCES = "sources";
    public static final String KEY_EFFECT = "effect";
    public static final String KEY_3D = "depth_on";
    public static final String KEY_PLAY_H = "play_h";
    public static final String KEY_PLAY_FPS = "play_fps";
    public static final String KEY_SAVE_H = "save_h";
    public static final String KEY_SAVE_FPS = "save_fps";
    public static final String KEY_WALL_PORTRAIT = "wall_portrait";
    public static final String KEY_WALL_LANDSCAPE = "wall_landscape";
    public static final String KEY_WALL_MODE = "wall_mode";
    public static final String KEY_WALL_ROTATE = "wall_rotate";
    public static final String KEY_FAVORITES = "favorites";
    public static final String KEY_UPLOADS = "uploads";
    public static final String KEY_HAPTIC = "haptic";
    public static final String KEY_SHOW_BADGES = "badges";

    private FwPrefs() {}

    public static SharedPreferences p(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String str(Context c, String key, String def) {
        return p(c).getString(key, def);
    }

    public static void set(Context c, String key, String value) {
        p(c).edit().putString(key, value).apply();
    }

    public static int integer(Context c, String key, int def) {
        return p(c).getInt(key, def);
    }

    public static void setInt(Context c, String key, int value) {
        p(c).edit().putInt(key, value).apply();
    }

    public static boolean bool(Context c, String key, boolean def) {
        return p(c).getBoolean(key, def);
    }

    public static void setBool(Context c, String key, boolean value) {
        p(c).edit().putBoolean(key, value).apply();
    }
}
