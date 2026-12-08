package com.clearblue.perfboost;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 后台清理与悬浮窗权限：都走 Shizuku 的 shell，白名单共用同一份。 */
public final class AppCleaner {

    private AppCleaner() {
    }

    public static Set<String> whitelist(Context c) {
        return new HashSet<String>(Perf.prefs(c).getStringSet("whitelist", new HashSet<String>()));
    }

    public static void saveWhitelist(Context c, Set<String> set) {
        Perf.prefs(c).edit().putStringSet("whitelist", new HashSet<String>(set)).apply();
    }

    /** 当前用户装的应用（用 pm 列，系统应用也包含）。 */
    public static List<String> packages() {
        List<String> out = new ArrayList<String>();
        Shell.Result r = Shell.run("pm list packages -3");
        if (!r.ok) return out;
        for (String line : r.out.split("\n")) {
            line = line.trim();
            if (line.startsWith("package:")) {
                String p = line.substring(8).trim();
                if (p.length() > 0) out.add(p);
            }
        }
        return out;
    }

    /** am kill 只结束后台进程，前台不动；白名单和自己跳过。 */
    public static Perf.Report killBackground(Context c) {
        if (!Shell.canRun()) {
            return new Perf.Report(false, 0, 0, "没有 Shizuku 或 root 权限");
        }
        Set<String> white = whitelist(c);
        List<String> pkgs = packages();
        int total = 0, ok = 0;
        for (String p : pkgs) {
            if (p.equals(c.getPackageName()) || white.contains(p)) continue;
            total++;
            Shell.Result r = Shell.run("am kill " + Shell.q(p));
            if (r.ok) ok++;
        }
        return new Perf.Report(total > 0, total, ok,
                "已尝试清理 " + ok + "/" + total + " 个后台进程；白名单 " + white.size() + " 个未动");
    }

    /**
     * 把第三方应用的悬浮窗权限收回；只记录原来 allow 的包，关闭开关时只恢复这些。
     * 立即结束选项只对原来有悬浮窗权限的包做 force-stop，白名单不动。
     */
    public static Perf.Report closeOverlays(Context c, boolean forceStop) {
        if (!Shell.canRun()) {
            return new Perf.Report(false, 0, 0, "没有 Shizuku 或 root 权限");
        }
        Set<String> white = whitelist(c);
        Set<String> saved = new HashSet<String>(Perf.prefs(c).getStringSet("overlay_saved", new HashSet<String>()));
        List<String> pkgs = packages();
        int allowed = 0, denied = 0;
        for (String p : pkgs) {
            if (p.equals(c.getPackageName()) || white.contains(p)) continue;
            Shell.Result get = Shell.run("appops get " + Shell.q(p) + " SYSTEM_ALERT_WINDOW");
            String txt = (get.out + " " + get.err).toLowerCase();
            if (!txt.contains("allow")) continue;
            allowed++;
            saved.add(p);
            Shell.Result set = Shell.run("appops set " + Shell.q(p) + " SYSTEM_ALERT_WINDOW deny");
            if (set.ok) denied++;
            if (forceStop) Shell.run("am force-stop " + Shell.q(p));
        }
        Perf.prefs(c).edit().putStringSet("overlay_saved", saved).apply();
        return new Perf.Report(denied > 0, allowed, denied,
                "收回 " + denied + "/" + allowed + " 个悬浮窗权限；白名单 " + white.size() + " 个未动"
                        + (forceStop ? "，并结束了持有悬浮窗的应用" : ""));
    }

    public static Perf.Report restoreOverlays(Context c) {
        if (!Shell.canRun()) {
            return new Perf.Report(false, 0, 0, "没有 Shizuku 或 root 权限");
        }
        Set<String> saved = new HashSet<String>(Perf.prefs(c).getStringSet("overlay_saved", new HashSet<String>()));
        int ok = 0;
        for (String p : saved) {
            Shell.Result r = Shell.run("appops set " + Shell.q(p) + " SYSTEM_ALERT_WINDOW allow");
            if (r.ok) ok++;
        }
        Perf.prefs(c).edit().remove("overlay_saved").apply();
        return new Perf.Report(ok > 0, saved.size(), ok,
                "恢复 " + ok + "/" + saved.size() + " 个之前开放过悬浮窗的应用");
    }
}
