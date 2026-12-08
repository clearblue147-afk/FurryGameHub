package com.clearblue.furrywall;

import android.content.Context;

import org.json.JSONObject;

/** 当前壁纸配置；服务与主界面共同读取。 */
public final class WallpaperConfig {
    public static final int MODE_SINGLE = 0;
    public static final int MODE_DUAL = 1;

    public WallpaperItem portrait;
    public WallpaperItem landscape;
    public int mode = MODE_SINGLE;
    public int effect = 2; // 0 关 1 轻 2 标准 3 明显
    /** 选择横屏时，把竖图顺时针旋转 90°，原图下边贴手机左边。 */
    public boolean rotateLandscape;

    public static WallpaperConfig read(Context c) {
        WallpaperConfig cfg = new WallpaperConfig();
        cfg.mode = FwPrefs.integer(c, FwPrefs.KEY_WALL_MODE, MODE_SINGLE);
        cfg.effect = FwPrefs.integer(c, FwPrefs.KEY_EFFECT, 2);
        cfg.rotateLandscape = FwPrefs.bool(c, FwPrefs.KEY_WALL_ROTATE, false);
        try {
            String p = FwPrefs.str(c, FwPrefs.KEY_WALL_PORTRAIT, "");
            if (p.length() > 0) cfg.portrait = WallpaperItem.fromJson(new JSONObject(p));
            String l = FwPrefs.str(c, FwPrefs.KEY_WALL_LANDSCAPE, "");
            if (l.length() > 0) cfg.landscape = WallpaperItem.fromJson(new JSONObject(l));
        } catch (Throwable ignored) {}
        return cfg;
    }

    public void save(Context c) {
        FwPrefs.setInt(c, FwPrefs.KEY_WALL_MODE, mode);
        FwPrefs.setInt(c, FwPrefs.KEY_EFFECT, effect);
        FwPrefs.setBool(c, FwPrefs.KEY_WALL_ROTATE, rotateLandscape);
        if (portrait != null) FwPrefs.set(c, FwPrefs.KEY_WALL_PORTRAIT, portrait.toJson().toString());
        else FwPrefs.set(c, FwPrefs.KEY_WALL_PORTRAIT, "");
        if (landscape != null) FwPrefs.set(c, FwPrefs.KEY_WALL_LANDSCAPE, landscape.toJson().toString());
        else FwPrefs.set(c, FwPrefs.KEY_WALL_LANDSCAPE, "");
        if (portrait != null) UsageLog.record(c, portrait);
        if (landscape != null && (portrait == null || landscape.identity().equals(portrait.identity()) == false)) {
            UsageLog.record(c, landscape);
        }
    }

    public WallpaperItem current(boolean landscapeNow) {
        if (mode == MODE_DUAL) {
            WallpaperItem preferred = landscapeNow ? landscape : portrait;
            if (preferred != null) return preferred;
            return landscapeNow ? portrait : landscape;
        }
        return portrait != null ? portrait : landscape;
    }

    public boolean hasAny() { return portrait != null || landscape != null; }
}
