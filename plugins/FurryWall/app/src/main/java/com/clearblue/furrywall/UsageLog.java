package com.clearblue.furrywall;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本机使用记录：只保存最近实际应用过的壁纸，按最新在前，重复的只留一条。 */
public final class UsageLog {
    private static final String PREFS = "fw_usage";
    private static final String KEY = "items";
    private static final int MAX = 30;

    private UsageLog() {}

    public static synchronized void record(Context c, WallpaperItem item) {
        if (c == null || item == null || (item.key == null && item.fullUrl == null && item.localPath == null)) return;
        try {
            JSONArray old = new JSONArray(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, "[]"));
            JSONArray out = new JSONArray();
            out.put(item.toJson());
            String id = item.identity();
            for (int i = 0; i < old.length() && out.length() < MAX; i++) {
                JSONObject o = old.optJSONObject(i);
                WallpaperItem w = WallpaperItem.fromJson(o);
                if (w == null || w.identity().equals(id)) continue;
                out.put(o);
            }
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY, out.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    public static synchronized List<WallpaperItem> list(Context c) {
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (c == null) return out;
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, "[]"));
            for (int i = 0; i < a.length() && out.size() < MAX; i++) {
                WallpaperItem w = WallpaperItem.fromJson(a.optJSONObject(i));
                if (w != null) out.add(w);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
