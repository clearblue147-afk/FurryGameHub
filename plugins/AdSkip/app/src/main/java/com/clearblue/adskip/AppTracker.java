package com.clearblue.adskip;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Process;

/** 用「使用情况访问」权限做前台应用归因；没有权限时日志里显示“未知应用”。 */
public final class AppTracker {
    private AppTracker() {}

    public static boolean hasAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int mode = ops.checkOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) { return false; }
    }

    public static String current(Context c) {
        // 无障碍看到的前台窗口最准；没开无障碍时再用使用情况事件兜底。
        String win = AdGuardAccessibilityService.currentWindowPackage();
        if (win != null && !win.equals(c.getPackageName())
                && !win.equals("com.android.systemui") && !win.equals("com.android.launcher")) return win;
        if (!hasAccess(c)) return null;
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            // 原先只看 60 秒，应用在前台停留超过一分钟后就不会再有 MOVE_TO_FOREGROUND，
            // 日志就会全部变成“未知应用”。这里扩大到 30 分钟，并保留最近一次前台事件。
            UsageEvents ev = usm.queryEvents(now - 30 * 60 * 1000L, now);
            String last = null;
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e);
                String p = e.getPackageName();
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    if (p != null && !p.equals(c.getPackageName())
                            && !p.equals("com.android.systemui")
                            && !p.equals("com.android.launcher")) last = p;
                } else if (e.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                    if (p != null && p.equals(last)) last = null;
                }
            }
            if (last != null) return last;
            // 兜底：某些 ROM 不投递 MOVE_TO_FOREGROUND，用最近使用时间补前台应用。
            long since = now - 24 * 60 * 60 * 1000L;
            java.util.List<android.app.usage.UsageStats> stats =
                    usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, since, now);
            android.app.usage.UsageStats best = null;
            if (stats != null) for (android.app.usage.UsageStats s : stats) {
                if (s == null) continue;
                String p = s.getPackageName();
                if (p == null || p.equals(c.getPackageName()) || p.equals("com.android.systemui")
                        || p.equals("com.android.launcher")) continue;
                if (best == null || s.getLastTimeUsed() > best.getLastTimeUsed()) best = s;
            }
            return best == null ? null : best.getPackageName();
        } catch (Throwable t) { return null; }
    }

    public static String label(Context c, String pkg) {
        if (pkg == null || pkg.length() == 0) return "后台/系统";
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return pm.getApplicationLabel(ai).toString();
        } catch (Throwable t) { return pkg; }
    }

    public static Drawable icon(Context c, String pkg) {
        try {
            if (pkg != null && pkg.length() > 0) {
                return c.getPackageManager().getApplicationIcon(pkg);
            }
        } catch (Throwable ignored) {}
        return c.getDrawable(android.R.drawable.sym_def_app_icon);
    }
}
