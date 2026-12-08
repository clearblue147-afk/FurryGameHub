package com.clearblue.perfboost;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 把截图里的开关翻译成公开的系统设置；机型不支持的会明确返回失败，不假装成功。 */
public final class Perf {

    public static final String MODE_PERFORMANCE = "performance";
    public static final String MODE_BALANCED = "balanced";
    public static final String MODE_TOMBSTONE = "tombstone";
    public static final String MODE_BATTERY = "battery";

    public static final class Report {
        public final boolean ok;
        public final int total;
        public final int success;
        public final String detail;
        Report(boolean ok, int total, int success, String detail) {
            this.ok = ok; this.total = total; this.success = success; this.detail = detail;
        }
    }

    private Perf() {
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("perf_state", Context.MODE_PRIVATE);
    }

    private static Report all(boolean ok, List<String> errors, int total, int success) {
        String d = success + "/" + total + " 条命令执行成功";
        if (!errors.isEmpty()) {
            d += "；" + errors.get(0);
        }
        return new Report(ok, total, success, d);
    }

    private static Report runAll(List<String> cmds) {
        int total = 0, success = 0;
        List<String> errors = new ArrayList<>();
        for (String cmd : cmds) {
            total++;
            Shell.Result r = Shell.run(cmd);
            if (r.ok) success++;
            else if (errors.size() < 2 && r.err.trim().length() > 0) errors.add(r.err.trim());
        }
        return all(success > 0, errors, total, success);
    }

    private static String set(String ns, String key, String value) {
        return "settings put " + ns + " " + key + " " + value;
    }

    private static String del(String ns, String key) {
        return "settings delete " + ns + " " + key;
    }

    private static String governor(String name) {
        return "for f in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do "
                + "[ -w \"$f\" ] && echo " + name + " > \"$f\" 2>/dev/null; done";
    }

    public static Report mode(String id) {
        List<String> c = new ArrayList<>();
        if (MODE_PERFORMANCE.equals(id)) {
            c.add("cmd power set-mode 0");
            c.add(set("global", "low_power", "0"));
            c.add(set("global", "high_performance_mode", "1"));
            c.add(governor("performance"));
        } else if (MODE_BALANCED.equals(id)) {
            c.add("cmd power set-mode 0");
            c.add(set("global", "low_power", "0"));
            c.add(set("global", "high_performance_mode", "0"));
            c.add(governor("schedutil"));
        } else if (MODE_TOMBSTONE.equals(id)) {
            c.add(set("global", "cached_apps_freezer", "enabled"));
            c.add(set("global", "app_standby_enabled", "1"));
        } else if (MODE_BATTERY.equals(id)) {
            c.add("cmd power set-mode 1");
            c.add(set("global", "low_power", "1"));
        } else {
            return restore(id);
        }
        return runAll(c);
    }

    public static Report restore(String id) {
        List<String> c = new ArrayList<>();
        c.add("cmd power set-mode 0");
        c.add(set("global", "low_power", "0"));
        c.add(set("global", "high_performance_mode", "0"));
        c.add(set("global", "cached_apps_freezer", "disabled"));
        c.add(set("global", "app_standby_enabled", "0"));
        c.add(governor("schedutil"));
        return runAll(c);
    }

    public static Report wifi(boolean on) {
        return runAll(java.util.Collections.singletonList(
                set("global", "wifi_scan_throttle_enabled", on ? "0" : "1")));
    }

    public static Report touch(boolean on) {
        List<String> c = new ArrayList<>();
        c.add(set("system", "touch_sensitivity", on ? "1" : "0"));
        c.add(set("secure", "touch_sensitivity", on ? "1" : "0"));
        return runAll(c);
    }

    public static Report animation(float v) {
        String s = String.format(Locale.US, "%.2f", v);
        List<String> c = new ArrayList<>();
        c.add(set("global", "window_animation_scale", s));
        c.add(set("global", "transition_animation_scale", s));
        c.add(set("global", "animator_duration_scale", s));
        return runAll(c);
    }

    public static Report refresh(int hz) {
        List<String> c = new ArrayList<>();
        c.add(set("system", "peak_refresh_rate", hz + ".0"));
        c.add(set("system", "min_refresh_rate", hz + ".0"));
        return runAll(c);
    }

    public static Report maxRefresh(Context c) {
        int hz = 120;
        try {
            android.view.Display d = ((android.view.WindowManager) c.getSystemService(Context.WINDOW_SERVICE))
                    .getDefaultDisplay();
            for (android.view.Display.Mode m : d.getSupportedModes()) {
                if (m.getRefreshRate() > hz) hz = Math.round(m.getRefreshRate());
            }
        } catch (Throwable ignored) {
        }
        return refresh(hz);
    }

    public static Report extreme(Context c) {
        List<String> cmds = new ArrayList<>();
        cmds.add("cmd power set-mode 0");
        cmds.add("cmd power set-fixed-performance-mode-enabled true");
        cmds.add("cmd thermalservice override-status 0");
        cmds.add(set("global", "low_power", "0"));
        cmds.add(set("global", "high_performance_mode", "1"));
        cmds.add(set("global", "disable_window_blurs", "1"));
        cmds.add(set("global", "always_finish_activities", "1"));
        cmds.add("settings put global activity_manager_constants max_cached_processes=0");
        cmds.add("setprop debug.hwui.renderer skiavulkan");
        cmds.add(set("global", "force_gpu_rendering", "1"));
        cmds.add(governor("performance"));
        cmds.add(set("global", "window_animation_scale", "0.00"));
        cmds.add(set("global", "transition_animation_scale", "0.00"));
        cmds.add(set("global", "animator_duration_scale", "0.00"));
        int hz = 120;
        try {
            android.view.Display d = ((android.view.WindowManager) c.getSystemService(Context.WINDOW_SERVICE))
                    .getDefaultDisplay();
            for (android.view.Display.Mode m : d.getSupportedModes()) {
                if (m.getRefreshRate() > hz) hz = Math.round(m.getRefreshRate());
            }
        } catch (Throwable ignored) {
        }
        cmds.add(set("system", "peak_refresh_rate", hz + ".0"));
        cmds.add(set("system", "min_refresh_rate", hz + ".0"));
        Report base = runAll(cmds);
        Report cpu = cpuLock(true);
        Report gpu = gpuLock(true);
        return new Report(base.ok || cpu.ok || gpu.ok, base.total + cpu.total + gpu.total,
                base.success + cpu.success + gpu.success,
                base.detail + "；CPU " + cpu.detail + "；GPU " + gpu.detail);
    }

    /** 把每个 CPU 策略的 min/max 锁到硬件最高频；off 时回到硬件默认范围。 */
    public static Report cpuLock(boolean on) {
        String script = "fail=0; found=0; for d in /sys/devices/system/cpu/cpu*/cpufreq; do "
                + "[ -d \"$d\" ] || continue; found=1; "
                + "mx=$(cat \"$d/cpuinfo_max_freq\" 2>/dev/null); mn=$(cat \"$d/cpuinfo_min_freq\" 2>/dev/null); "
                + (on
                    ? "echo performance > \"$d/scaling_governor\" 2>/dev/null; "
                      + "echo $mx > \"$d/scaling_max_freq\" 2>/dev/null; echo $mx > \"$d/scaling_min_freq\" 2>/dev/null; "
                    : "echo schedutil > \"$d/scaling_governor\" 2>/dev/null; "
                      + "echo $mx > \"$d/scaling_max_freq\" 2>/dev/null; echo $mn > \"$d/scaling_min_freq\" 2>/dev/null; ")
                + "[ -w \"$d/scaling_governor\" ] || fail=1; done; [ $found = 1 ] || exit 2; exit $fail";
        return runAll(java.util.Collections.singletonList(script));
    }

    /** GPU devfreq 锁最高频；路径按高通/联发科常见位置尝试。 */
    public static Report gpuLock(boolean on) {
        String script = "fail=0; found=0; for d in /sys/class/kgsl/kgsl-3d0/devfreq /sys/class/devfreq/*gpu* /sys/class/devfreq/*mali*; do "
                + "[ -d \"$d\" ] || continue; found=1; mx=$(cat \"$d/max_freq\" 2>/dev/null); mn=$(cat \"$d/min_freq\" 2>/dev/null); "
                + (on
                    ? "echo performance > \"$d/governor\" 2>/dev/null; echo $mx > \"$d/max_freq\" 2>/dev/null; echo $mx > \"$d/min_freq\" 2>/dev/null; "
                    : "echo simple_ondemand > \"$d/governor\" 2>/dev/null; echo $mn > \"$d/min_freq\" 2>/dev/null; ")
                + "[ -w \"$d/max_freq\" ] || fail=1; done; [ $found = 1 ] || exit 2; exit $fail";
        return runAll(java.util.Collections.singletonList(script));
    }

    public static Report fixedPerf(boolean on) {
        return runAll(java.util.Collections.singletonList(
                "cmd power set-fixed-performance-mode-enabled " + (on ? "true" : "false")));
    }

    /** true=解除温控；false=恢复系统温控。 */
    public static Report thermalOverride(boolean release) {
        return runAll(java.util.Collections.singletonList(
                release ? "cmd thermalservice override-status 0" : "cmd thermalservice reset"));
    }

    public static Report windowBlur(boolean off) {
        return runAll(java.util.Collections.singletonList(
                "settings put global disable_window_blurs " + (off ? "1" : "0")));
    }

    public static Report vulkan(boolean on) {
        return runAll(java.util.Collections.singletonList(
                "setprop debug.hwui.renderer " + (on ? "skiavulkan" : "skiagl")));
    }

    public static Report alwaysFinish(boolean on) {
        return runAll(java.util.Collections.singletonList(
                "settings put global always_finish_activities " + (on ? "1" : "0")));
    }

    public static Report cacheLimit(boolean zero) {
        return runAll(java.util.Collections.singletonList(
                zero ? "settings put global activity_manager_constants max_cached_processes=0"
                     : "settings delete global activity_manager_constants"));
    }

    public static Report dropCaches() {
        return runAll(java.util.Collections.singletonList(
                "sync; echo 3 > /proc/sys/vm/drop_caches"));
    }

    public static Report dexopt() {
        return runAll(java.util.Collections.singletonList("cmd package bg-dexopt-job"));
    }

    public static Report forceGpu(boolean on) {
        return runAll(java.util.Collections.singletonList(
                "settings put global force_gpu_rendering " + (on ? "1" : "0")));
    }

    /** 一键恢复所有本插件动过的性能项，不保证恢复厂商私有调度。 */
    public static Report restorePerformance(Context c) {
        List<String> cmds = new ArrayList<>();
        cmds.add("cmd power set-fixed-performance-mode-enabled false");
        cmds.add("cmd thermalservice reset");
        cmds.add("cmd power set-mode 0");
        cmds.add(set("global", "low_power", "0"));
        cmds.add(set("global", "high_performance_mode", "0"));
        cmds.add(set("global", "disable_window_blurs", "0"));
        cmds.add("setprop debug.hwui.renderer skiagl");
        cmds.add(set("global", "always_finish_activities", "0"));
        cmds.add(del("global", "activity_manager_constants"));
        cmds.add(set("global", "force_gpu_rendering", "0"));
        cmds.add("for f in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do "
                + "[ -w \"$f\" ] && echo schedutil > \"$f\" 2>/dev/null; done");
        Report base = runAll(cmds);
        Report gpu = gpuLock(false);
        return new Report(base.ok || gpu.ok, base.total + gpu.total, base.success + gpu.success,
                base.detail + "；GPU " + gpu.detail);
    }

    public static Report displayOptimize(Context c, boolean on) {
        Report a = on ? maxRefresh(c) : resetRefresh();
        Report b = windowBlur(!on);
        return new Report(a.ok || b.ok, a.total + b.total, a.success + b.success,
                a.detail + "；模糊 " + b.detail);
    }

    public static Report resetRefresh() {
        List<String> c = new ArrayList<>();
        c.add(del("system", "peak_refresh_rate"));
        c.add(del("system", "min_refresh_rate"));
        return runAll(c);
    }

    public static Report clockSeconds(boolean on) {
        List<String> c = new ArrayList<>();
        c.add(set("secure", "clock_seconds", on ? "1" : "0"));
        c.add(set("secure", "systemui_clock_seconds", on ? "1" : "0"));
        return runAll(c);
    }

    public static Report battery(int level) {
        int v = Math.max(1, Math.min(100, level));
        return runAll(java.util.Collections.singletonList("dumpsys battery set level " + v));
    }

    public static Report fakeCharging(boolean charging) {
        List<String> c = new ArrayList<>();
        if (charging) {
            c.add("dumpsys battery set ac 1");
            c.add("dumpsys battery set status 2");
        } else {
            c.add("dumpsys battery unplug");
            c.add("dumpsys battery set status 3");
        }
        return runAll(c);
    }

    public static Report resetBattery() {
        return runAll(java.util.Collections.singletonList("dumpsys battery reset"));
    }

    public static int batteryPercent(Context c) {
        try {
            BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
            return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        } catch (Throwable t) {
            return -1;
        }
    }

    public static String brandKey() {
        String s = (Build.MANUFACTURER + " " + Build.BRAND + " " + Build.MODEL).toLowerCase(Locale.US);
        if (s.contains("vivo") || s.contains("iqoo")) return "vivo";
        if (s.contains("oppo") || s.contains("oneplus") || s.contains("realme")) return "oppo";
        if (s.contains("xiaomi") || s.contains("redmi") || s.contains("poco")) return "xiaomi";
        if (s.contains("honor") || s.contains("荣耀")) return "honor";
        return "other";
    }

    public static String brandName(String key) {
        if ("vivo".equals(key)) return "vivo / iQOO";
        if ("oppo".equals(key)) return "OPPO / 1+ / 真我";
        if ("xiaomi".equals(key)) return "小米 / 红米";
        if ("honor".equals(key)) return "荣耀";
        return "其他品牌";
    }

    public static Report scene(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage("com.omarea.vtools");
        if (i == null) {
            return new Report(false, 1, 0, "没有找到 Scene（com.omarea.vtools），先安装再打开");
        }
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return new Report(true, 1, 1, "已打开 Scene");
        } catch (Throwable t) {
            return new Report(false, 1, 0, "打不开 Scene：" + t.getClass().getSimpleName());
        }
    }

    /** 高温保护只读取状态；不替用户关掉温控。 */
    public static String thermalStatus() {
        Shell.Result r = Shell.run("dumpsys thermalservice");
        if (!r.ok) return "读不到温控状态";
        String s = r.out;
        int i = s.indexOf("Thermal Status:");
        if (i < 0) i = s.indexOf("thermal status");
        if (i < 0) return "系统没有返回温控状态";
        int nl = s.indexOf('\n', i);
        return s.substring(i, nl > i ? nl : Math.min(s.length(), i + 80)).trim();
    }

    /** 品牌页里能安全落到公开接口的部分。 */
    public static Report brandAction(String brand, String action, int hz) {
        if ("super".equals(action)) {
            List<String> c = new ArrayList<>();
            c.add(set("global", "low_power", "0"));
            c.add(set("global", "high_performance_mode", "1"));
            c.add(governor("performance"));
            return runAll(c);
        }
        if ("daily".equals(action)) {
            List<String> c = new ArrayList<>();
            c.add(set("global", "low_power", "0"));
            c.add(set("global", "high_performance_mode", "0"));
            c.add(governor("schedutil"));
            return runAll(c);
        }
        if ("refresh".equals(action)) {
            return refresh(hz);
        }
        if ("seconds".equals(action)) {
            return clockSeconds(true);
        }
        if ("scene_super".equals(action)) {
            return brandAction(brand, "super", hz);
        }
        if ("scene_daily".equals(action)) {
            return brandAction(brand, "daily", hz);
        }
        return new Report(false, 0, 0, "这个开关在这台机型上没有可安全执行的公开命令，先不写系统参数");
    }

    public static Report saveOnly(Context c, String key, boolean on) {
        prefs(c).edit().putBoolean(key, on).apply();
        return new Report(true, 0, 0, "已记录选择；该开关没有公开写入接口，不会假装已改系统");
    }
}
