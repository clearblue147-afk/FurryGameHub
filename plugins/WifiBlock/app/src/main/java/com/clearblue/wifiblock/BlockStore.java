package com.clearblue.wifiblock;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public final class BlockStore {
    private BlockStore() {}
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("wifi_block", Context.MODE_PRIVATE);
    }
    public static Set<String> blocked(Context c) {
        return new HashSet<>(sp(c).getStringSet("blocked", new HashSet<>()));
    }
    public static boolean isBlocked(Context c, String pkg) {
        return blocked(c).contains(pkg);
    }
    public static void setBlocked(Context c, String pkg, boolean on) {
        Set<String> s = blocked(c);
        if (on) s.add(pkg); else s.remove(pkg);
        sp(c).edit().putStringSet("blocked", s).apply();
    }
    public static boolean running(Context c) {
        return sp(c).getBoolean("running", false);
    }
    public static void setRunning(Context c, boolean on) {
        sp(c).edit().putBoolean("running", on).apply();
    }
    public static void clear(Context c) {
        sp(c).edit().putStringSet("blocked", new HashSet<>()).apply();
    }
}
