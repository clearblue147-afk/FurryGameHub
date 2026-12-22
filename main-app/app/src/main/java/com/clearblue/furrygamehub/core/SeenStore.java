package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;

/** 记录某条目是否打开过，用于列表里的“新”角标。 */
public final class SeenStore {
    private SeenStore() {}

    private static String pref() { return "fgh_seen"; }

    public static boolean isSeen(Context c, String type, int index) {
        return isSeen(c, type, (long) index);
    }

    public static void mark(Context c, String type, int index) {
        mark(c, type, (long) index);
    }

    /** 应用条目用数据库主键做键，翻页、换语言都不会串。 */
    public static boolean isSeen(Context c, String type, long id) {
        return c.getSharedPreferences(pref(), Context.MODE_PRIVATE)
                .getBoolean(type + ":" + id, false);
    }

    public static void mark(Context c, String type, long id) {
        if (id <= 0) return;
        c.getSharedPreferences(pref(), Context.MODE_PRIVATE).edit()
                .putBoolean(type + ":" + id, true).apply();
    }
}
