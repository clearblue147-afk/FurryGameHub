package com.clearblue.furrygamehub;

import android.content.Context;

/** 记录某条目是否打开过，用于列表里的“新”角标。 */
public final class SeenStore {
    private SeenStore() {}

    private static String pref() { return "fgh_seen"; }

    public static boolean isSeen(Context c, String type, int index) {
        return c.getSharedPreferences(pref(), Context.MODE_PRIVATE)
                .getBoolean(type + ":" + index, false);
    }

    public static void mark(Context c, String type, int index) {
        if (index < 0) return;
        c.getSharedPreferences(pref(), Context.MODE_PRIVATE).edit()
                .putBoolean(type + ":" + index, true).apply();
    }
}
