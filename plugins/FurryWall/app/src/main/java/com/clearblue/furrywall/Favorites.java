package com.clearblue.furrywall;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 收藏只存 JSON 快照，不依赖服务器。 */
public final class Favorites {
    private Favorites() {}

    public static List<WallpaperItem> list(Context c) {
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        String raw = FwPrefs.str(c, FwPrefs.KEY_FAVORITES, "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                WallpaperItem w = WallpaperItem.fromJson(a.optJSONObject(i));
                if (w != null) out.add(w);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static boolean contains(Context c, WallpaperItem item) {
        if (item == null) return false;
        for (WallpaperItem w : list(c)) if (w.key.equals(item.key)) return true;
        return false;
    }

    public static void toggle(Context c, WallpaperItem item) {
        if (item == null) return;
        List<WallpaperItem> all = list(c);
        boolean removed = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).key.equals(item.key)) { all.remove(i); removed = true; break; }
        }
        if (!removed) all.add(0, item);
        save(c, all);
    }

    public static void save(Context c, List<WallpaperItem> all) {
        JSONArray a = new JSONArray();
        for (WallpaperItem w : all) a.put(w.toJson());
        FwPrefs.set(c, FwPrefs.KEY_FAVORITES, a.toString());
    }
}
