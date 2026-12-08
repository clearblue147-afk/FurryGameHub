package com.clearblue.dynamicisland;

import android.content.Context;

import org.json.JSONObject;

/** 岛上只保留一张“当前页”，布局固定，外部应用只填字段。 */
public final class IslandPageStore {
    private static final String PREF = "di_active_page";
    private static final String KEY = "page";
    private static final String LAST = "last";

    public static JSONObject get(Context c) {
        try {
            String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "");
            if (raw == null || raw.length() == 0) return null;
            return new JSONObject(raw);
        } catch (Throwable t) {
            return null;
        }
    }

    public static void set(Context c, JSONObject page) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY, page == null ? "" : page.toString()).apply();
    }

    public static void clear(Context c, String pkg) {
        JSONObject now = get(c);
        if (now == null) return;
        if (pkg != null && !pkg.equals(now.optString("pkg"))) return;
        set(c, null);
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(LAST, now.toString()).apply();
    }

    public static JSONObject last(Context c) {
        try {
            String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(LAST, "");
            return raw == null || raw.length() == 0 ? null : new JSONObject(raw);
        } catch (Throwable t) {
            return null;
        }
    }

    public static int priority(String page) {
        if ("call".equals(page)) return 100;
        if ("system".equals(page)) return 80;
        if ("task".equals(page) || "queue".equals(page)) return 60;
        if ("progress".equals(page)) return 50;
        if ("notice".equals(page) || "clipboard".equals(page)) return 40;
        if ("media".equals(page)) return 30;
        return 10;
    }
}
