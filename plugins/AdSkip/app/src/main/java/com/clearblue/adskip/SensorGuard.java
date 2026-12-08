package com.clearblue.adskip;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 摇一摇广告防护：检测到广告窗口后，用 Shizuku 临时把该应用的
 * SENSOR_DATA（加速度计/陀螺仪）和定位 appops 设为 ignore，离开广告或超时后恢复原值。
 * 不 Root；没有 Shizuku 时此功能不工作。
 */
public final class SensorGuard {
    private static final String[] OPS = {"SENSOR_DATA", "COARSE_LOCATION", "FINE_LOCATION"};
    private static final Pattern MODE = Pattern.compile(":\\s*(allow|ignore|deny|default|foreground|ask)", Pattern.CASE_INSENSITIVE);
    private static final Object LOCK = new Object();
    private static final Map<String, Map<String, String>> SAVED = new HashMap<>();
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Runnable restoreTask;

    private SensorGuard() {}

    public static boolean ready() { return ShizukuShell.available(); }

    public static void freeze(Context c, String pkg) {
        if (!Prefs.sensorGuard(c) || !ready()) return;
        if (pkg == null || pkg.length() == 0 || pkg.equals(c.getPackageName())) return;
        if (!pkg.matches("[A-Za-z0-9._]+")) return;
        synchronized (LOCK) {
            if (SAVED.containsKey(pkg)) {
                H.removeCallbacks(restoreTask);
                restoreTask = () -> restoreAll(c);
                H.postDelayed(restoreTask, 45000);
                return;
            }
            Map<String, String> old = new HashMap<>();
            boolean any = false;
            for (String op : OPS) {
                String out = ShizukuShell.run("appops get " + pkg + " " + op);
                Matcher m = MODE.matcher(out);
                if (!m.find()) continue;
                String mode = m.group(1).toLowerCase();
                old.put(op, mode);
                ShizukuShell.run("appops set " + pkg + " " + op + " ignore");
                any = true;
            }
            if (any) {
                SAVED.put(pkg, old);
                AdLogDB.event(c, "摇一摇防护", "已临时冻结传感器/定位", pkg);
                H.removeCallbacks(restoreTask);
                restoreTask = () -> restoreAll(c);
                H.postDelayed(restoreTask, 45000);
            }
        }
    }

    public static void thaw(Context c, String pkg) {
        if (pkg == null) return;
        synchronized (LOCK) {
            Map<String, String> old = SAVED.remove(pkg);
            if (old == null) return;
            restore(pkg, old);
            AdLogDB.event(c, "摇一摇防护", "已恢复传感器/定位权限", pkg);
        }
    }

    public static void restoreAll(Context c) {
        synchronized (LOCK) {
            for (Map.Entry<String, Map<String, String>> e : SAVED.entrySet()) {
                restore(e.getKey(), e.getValue());
            }
            SAVED.clear();
        }
    }

    private static void restore(String pkg, Map<String, String> old) {
        for (Map.Entry<String, String> e : old.entrySet()) {
            ShizukuShell.run("appops set " + pkg + " " + e.getKey() + " " + e.getValue());
        }
    }
}
