package com.clearblue.closeapp;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;

import java.util.HashSet;
import java.util.Set;

/** 保护模式：系统拒绝真正停用后，记录被保护的应用并启动行为拦截服务。 */
public final class Protect {
    private static final String PREFS = "closeapp_protect";
    private static final String KEY = "packages";

    private Protect() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static Set<String> all(Context c) {
        Set<String> raw = sp(c).getStringSet(KEY, null);
        return raw == null ? new HashSet<>() : new HashSet<>(raw);
    }

    public static boolean has(Context c, String pkg) {
        return pkg != null && all(c).contains(pkg);
    }

    public static void add(Context c, String pkg) {
        Set<String> set = all(c);
        set.add(pkg);
        sp(c).edit().putStringSet(KEY, set).apply();
    }

    public static void remove(Context c, String pkg) {
        Set<String> set = all(c);
        set.remove(pkg);
        sp(c).edit().putStringSet(KEY, set).apply();
    }

    public static void start(Context c) {
        if (all(c).isEmpty()) return;
        try {
            Intent i = new Intent(c, ProtectService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    public static void stopIfEmpty(Context c) {
        if (all(c).isEmpty()) {
            try { c.stopService(new Intent(c, ProtectService.class)); } catch (Throwable ignored) {}
        }
    }

    /** 无障碍前台拦截是否已经在系统里启用。 */
    public static boolean accessibilityEnabled(Context c) {
        try {
            String enabled = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) return false;
            String me = c.getPackageName() + "/" + BlockAccessibilityService.class.getName();
            return enabled.contains(me);
        } catch (Throwable t) {
            return false;
        }
    }
}
