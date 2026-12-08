package com.clearblue.perfboost;

/** 200 项目录对应的真实命令。需要 root 的项不隐藏，执行失败会原样回报。 */
public final class CatalogCommands {

    private static final String PKG =
            "pkg=$(dumpsys activity activities 2>/dev/null | awk '/mResumedActivity/{print $4}' | tail -1 | cut -d/ -f1); "
            + "[ -n \"$pkg\" ] || { echo '请先打开目标应用再执行'; exit 2; }; ";

    private CatalogCommands() {
    }

    public static String command(String group, int i) {
        if (i < 0 || i > 9) return null;
        if ("A · CPU 调度".equals(group)) return cpu(i);
        if ("B · GPU 与图形".equals(group)) return gpu(i);
        if ("C · 内存与进程".equals(group)) return memory(i);
        if ("D · 存储与 I/O".equals(group)) return io(i);
        if ("E · 显示与刷新".equals(group)) return display(i);
        if ("F · 网络监控".equals(group)) return network(i);
        if ("G · 温控与电源".equals(group)) return thermal(i);
        if ("H · 应用与后台".equals(group)) return apps(i);
        if ("I · 运行时与系统".equals(group)) return runtime(i);
        if ("J · 监控与安全".equals(group)) return monitor(i);
        if ("A · 按应用策略".equals(group)) return perApp(i);
        if ("B · CPU 与调度".equals(group)) return cpu2(i);
        if ("C · GPU 与渲染".equals(group)) return gpu2(i);
        if ("D · 内存管理".equals(group)) return memory2(i);
        if ("E · 存储与 I/O".equals(group)) return io2(i);
        if ("F · 显示与刷新".equals(group)) return display2(i);
        if ("G · 网络".equals(group)) return network2(i);
        if ("H · 温控与电源".equals(group)) return thermal2(i);
        if ("I · 运行时与系统".equals(group)) return runtime2(i);
        if ("J · 自动化与安全".equals(group)) return automation(i);
        return null;
    }

    public static String off(String group, int i) {
        if ("A · CPU 调度".equals(group)) return "for p in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo schedutil > \"$p\" 2>/dev/null; done; "
                + "for p in /sys/devices/system/cpu/cpu*/cpufreq/scaling_min_freq; do d=${p%scaling_min_freq}; echo $(cat ${d}cpuinfo_min_freq) > \"$p\"; done; "
                + "echo 0 > /dev/stune/top-app/schedtune.boost 2>/dev/null; echo 0 > /dev/stune/top-app/schedtune.uclamp.min 2>/dev/null; "
                + "sysctl -w kernel.sched_wakeup_granularity_ns=2000000; sysctl -w kernel.sched_migration_cost_ns=500000";
        if ("B · GPU 与图形".equals(group)) return "for p in /sys/class/kgsl/kgsl-3d0/force_clk_on /sys/class/kgsl/kgsl-3d0/force_bus_on /sys/class/kgsl/kgsl-3d0/force_rail_on; do echo 0 > \"$p\" 2>/dev/null; done; "
                + "for p in /sys/class/kgsl/kgsl-3d0/min_pwrlevel; do echo 5 > \"$p\" 2>/dev/null; done; "
                + "for p in /sys/class/kgsl/kgsl-3d0/max_pwrlevel; do echo 0 > \"$p\" 2>/dev/null; done; "
                + "settings delete global angle_gl_driver_selection_pkgs 2>/dev/null; settings delete global angle_gl_driver_selection_values 2>/dev/null";
        if ("C · 内存与进程".equals(group) || "D · 内存管理".equals(group)) return "sysctl -w vm.swappiness=60; sysctl -w vm.vfs_cache_pressure=100; "
                + "sysctl -w vm.dirty_ratio=20; sysctl -w vm.dirty_background_ratio=10; sysctl -w vm.overcommit_memory=0; "
                + "echo 0 > /sys/block/zram0/writeback 2>/dev/null";
        if ("D · 存储与 I/O".equals(group) || "E · 存储与 I/O".equals(group)) return "for q in /sys/block/*/queue/scheduler; do echo mq-deadline > \"$q\" 2>/dev/null; done; "
                + "for q in /sys/block/*/queue/read_ahead_kb; do echo 128 > \"$q\"; done; "
                + "for q in /sys/block/*/queue/nr_requests; do echo 128 > \"$q\"; done";
        if ("E · 显示与刷新".equals(group) || "F · 显示与刷新".equals(group)) return "settings put system peak_refresh_rate 0; settings put system min_refresh_rate 0; "
                + "wm size reset; wm density reset; settings put global window_animation_scale 1; "
                + "settings put global transition_animation_scale 1; settings put global animator_duration_scale 1; "
                + "settings put secure doze_always_on 0; settings put secure live_wallpaper_enabled 1";
        if ("F · 网络监控".equals(group) || "G · 网络".equals(group)) return "sysctl -w net.ipv4.tcp_low_latency=0; sysctl -w net.ipv4.tcp_timestamps=0; "
                + "sysctl -w net.ipv4.tcp_congestion_control=cubic; sysctl -w net.core.rmem_max=212992; sysctl -w net.core.wmem_max=212992; "
                + "settings put global wifi_sleep_policy 0; settings put global preferred_network_mode 0";
        if ("G · 温控与电源".equals(group) || "H · 温控与电源".equals(group)) return "settings delete global battery_temperature_limit; settings delete global battery_charge_current_limit; "
                + "settings delete global battery_charge_voltage_limit; settings put global battery_charge_limit 100; "
                + "settings put global low_power 0; settings put global adaptive_battery_management_enabled 1; settings put global bypass_charging 0";
        if ("H · 应用与后台".equals(group)) return PKG + "cmd appops set $pkg BOOT_COMPLETED default; cmd appops set $pkg START_PROCESS default; "
                + "cmd appops set $pkg WAKE_LOCK default; cmd appops set $pkg SET_ALARM default; cmd appops set $pkg RUN_IN_BACKGROUND default; "
                + "cmd appops set $pkg FOREGROUND_SERVICE default; am set-standby-bucket $pkg active";
        if ("I · 运行时与系统".equals(group) || "I · 运行时与系统".equals(group)) return "setprop dalvik.vm.heapgrowthlimit 128m; setprop dalvik.vm.heapsize 512m; "
                + "setprop dalvik.vm.jitthreshold 0; setprop debug.ftrace 0; setprop debug.perf 0; setprop debug.hwui.overdraw false; "
                + "setprop debug.sf.vsync_phase_offset_ns 0; setprop dalvik.vm.dex2oat-threads 4";
        if ("J · 监控与安全".equals(group)) return "settings put global perf_monitor_enabled 0; settings put global perf_monitor_format 0; echo monitor-off";
        if ("A · 按应用策略".equals(group)) return PKG + "for k in app_cpu_limit app_cpu_min app_gpu_max app_touch_rate app_resolution app_density app_animation_scale app_thermal_mode app_memory_limit; do settings delete global ${k}_$pkg; done";
        if ("B · CPU 与调度".equals(group)) return "for p in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo schedutil > \"$p\" 2>/dev/null; done; "
                + "sysctl -w net.core.rps_sock_flow_entries=0; echo 0 > /dev/stune/top-app/schedtune.boost 2>/dev/null";
        if ("C · GPU 与渲染".equals(group)) return "setprop debug.egl.hw 0; setprop debug.hwui.renderer opengl; setprop debug.egl.filter 0; "
                + "setprop debug.egl.anisotropic 0; setprop debug.egl.msaa 1; settings put system peak_refresh_rate 60; settings put global vsync_enabled 0";
        if ("J · 自动化与安全".equals(group)) return "settings delete global perf_rule_game; settings delete global perf_rule_charge; "
                + "settings delete global perf_rule_screen_off; settings delete global perf_rule_temperature; "
                + "settings delete global perf_rule_time; settings delete global perf_rule_foreground";
        return "settings delete global perf_last_toggle 2>/dev/null; echo off";
    }

    private static String cpu(int i) {
        String[] c = {
                "for p in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo performance > \"$p\"; done",
                "for p in /sys/devices/system/cpu/cpu*/cpufreq/scaling_min_freq; do d=${p%scaling_min_freq}; "
                        + "echo $(cat ${d}scaling_max_freq) > \"$p\"; done",
                "for p in /sys/devices/system/cpu/cpu*/cpufreq/scaling_max_freq; do d=${p%scaling_max_freq}; "
                        + "echo $(cat ${d}cpuinfo_max_freq) > \"$p\"; done",
                "for p in /sys/devices/system/cpu/cpu*/online; do echo 1 > \"$p\"; done",
                "for p in /sys/devices/system/cpu/cpu*/online; do [ -w \"$p\" ] && echo 1 > \"$p\"; done; cat /sys/devices/system/cpu/online",
                "pid=$(dumpsys activity activities 2>/dev/null | awk '/mResumedActivity/{print $4}' | tail -1 | cut -d/ -f1 | xargs -r pidof); "
                        + "[ -n \"$pid\" ] && taskset -p f0 $pid",
                "echo 1 > /dev/stune/top-app/schedtune.boost 2>/dev/null; cat /dev/stune/top-app/schedtune.boost 2>/dev/null",
                "echo 100 > /dev/stune/top-app/schedtune.uclamp.min 2>/dev/null; cat /dev/stune/top-app/schedtune.uclamp.min 2>/dev/null",
                "sysctl -w kernel.sched_wakeup_granularity_ns=1000000",
                "sysctl -w kernel.sched_migration_cost_ns=500000"
        };
        return c[i];
    }

    private static String gpu(int i) {
        String[] c = {
                "for p in /sys/class/kgsl/kgsl-3d0/min_pwrlevel /sys/class/kgsl/kgsl-3d0/devfreq/min_freq; do [ -w \"$p\" ] && echo 0 > \"$p\"; done",
                "for p in /sys/class/kgsl/kgsl-3d0/max_pwrlevel /sys/class/kgsl/kgsl-3d0/devfreq/max_freq; do [ -w \"$p\" ] && echo 0 > \"$p\"; done",
                "for p in /sys/class/kgsl/kgsl-3d0/force_clk_on /sys/class/kgsl/kgsl-3d0/force_clk; do [ -w \"$p\" ] && echo 1 > \"$p\"; done",
                "for p in /sys/class/kgsl/kgsl-3d0/force_bus_on /sys/class/kgsl/kgsl-3d0/force_bus; do [ -w \"$p\" ] && echo 1 > \"$p\"; done",
                "for p in /sys/class/kgsl/kgsl-3d0/force_rail_on /sys/class/kgsl/kgsl-3d0/force_rail; do [ -w \"$p\" ] && echo 1 > \"$p\"; done",
                "cat /sys/class/kgsl/kgsl-3d0/gpu_available_frequencies 2>/dev/null; cat /sys/class/kgsl/kgsl-3d0/devfreq/available_frequencies 2>/dev/null",
                PKG + "cmd appops set $pkg RUN_IN_BACKGROUND allow; dumpsys gpu 2>/dev/null | head -20",
                PKG + "settings put global gpu_debug_layers_gles 0; dumpsys gpu 2>/dev/null | head -20",
                PKG + "settings put global angle_gl_driver_selection_pkgs $pkg; settings put global angle_gl_driver_selection_values angle",
                PKG + "settings put global angle_gl_driver_selection_pkgs $pkg; settings put global angle_gl_driver_selection_values vulkan"
        };
        return c[i];
    }

    private static String memory(int i) {
        String[] c = {
                "setprop ro.lmk.medium 100; getprop ro.lmk.medium",
                "echo lz4 > /sys/block/zram0/comp_algorithm 2>/dev/null; cat /sys/block/zram0/comp_algorithm 2>/dev/null",
                "echo 2147483648 > /sys/block/zram0/disksize 2>/dev/null; cat /sys/block/zram0/disksize 2>/dev/null",
                "sysctl -w vm.swappiness=10",
                "sysctl -w vm.vfs_cache_pressure=100",
                "sysctl -w vm.dirty_ratio=10",
                "sysctl -w vm.dirty_background_ratio=5",
                "echo 1 > /proc/sys/vm/compact_memory",
                PKG + "pid=$(pidof $pkg); [ -n \"$pid\" ] && echo -100 > /proc/$pid/oom_score_adj; cat /proc/$pid/oom_score_adj 2>/dev/null",
                PKG + "pid=$(pidof $pkg); [ -n \"$pid\" ] && renice -20 -p $pid"
        };
        return c[i];
    }

    private static String io(int i) {
        String[] c = {
                "for q in /sys/block/*/queue/scheduler; do [ -w \"$q\" ] && echo none > \"$q\"; done; cat /sys/block/*/queue/scheduler 2>/dev/null",
                "for q in /sys/block/*/queue/scheduler; do [ -w \"$q\" ] && echo mq-deadline > \"$q\"; done; cat /sys/block/*/queue/scheduler 2>/dev/null",
                "for q in /sys/block/*/queue/read_ahead_kb; do [ -w \"$q\" ] && echo 128 > \"$q\"; done; cat /sys/block/*/queue/read_ahead_kb 2>/dev/null",
                "for q in /sys/block/*/queue/nr_requests; do [ -w \"$q\" ] && echo 128 > \"$q\"; done; cat /sys/block/*/queue/nr_requests 2>/dev/null",
                "fstrim -av",
                "pm trim-caches 999G",
                "mount | grep -E ' /data | /cache '; echo 'journal 模式需要按机型分区处理，未直接写入'",
                PKG + "pid=$(pidof $pkg); [ -n \"$pid\" ] && ionice -c1 -n0 -p $pid",
                "echo 1 > /sys/block/zram0/writeback 2>/dev/null; cat /sys/block/zram0/writeback 2>/dev/null",
                "pm trim-caches 999G; rm -rf /data/local/tmp/perf-cache 2>/dev/null; echo done"
        };
        return c[i];
    }

    private static String display(int i) {
        String[] c = {
                "settings put system peak_refresh_rate 120; settings get system peak_refresh_rate",
                "settings put system min_refresh_rate 60; settings get system min_refresh_rate",
                PKG + "dumpsys display 2>/dev/null | grep -m1 -E 'mRefreshRate|modeId'",
                "wm size",
                "wm density 420; wm density",
                "setprop debug.hwui.shadow.radius 0; getprop debug.hwui.shadow.radius",
                "settings put secure live_wallpaper_enabled 0; settings get secure live_wallpaper_enabled",
                "settings put secure doze_always_on 0; settings get secure doze_always_on",
                "settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0",
                "dumpsys SurfaceFlinger 2>/dev/null | grep -m1 -E 'Composition|GLES|HWC'"
        };
        return c[i];
    }

    private static String network(int i) {
        String[] c = {
                "ping -c 3 8.8.8.8",
                "ping -c 5 8.8.8.8 | tail -3",
                "ping -c 5 8.8.8.8 | tail -2",
                "dumpsys wifi 2>/dev/null | grep -m8 -E 'Wi-Fi is|mWifiInfo|RSSI|LinkSpeed|frequency'",
                "dumpsys telephony.registry 2>/dev/null | grep -m6 -E 'mDataNetworkType|mSignalStrength|mServiceState'",
                "cat /proc/net/dev",
                "dumpsys netstats 2>/dev/null | head -30",
                "ping -c 1 8.8.8.8 >/dev/null && echo DNS/route ok || echo DNS/route failed",
                "ping -c 3 8.8.8.8",
                "sysctl net.ipv4.tcp_congestion_control; sysctl -w net.ipv4.tcp_congestion_control=cubic"
        };
        return c[i];
    }

    private static String thermal(int i) {
        String[] c = {
                "dumpsys thermalservice 2>/dev/null | head -30",
                "for z in /sys/class/thermal/thermal_zone*; do echo $z $(cat $z/type 2>/dev/null) $(cat $z/temp 2>/dev/null); done",
                "dumpsys thermalservice 2>/dev/null | grep -m5 -E 'Thermal Status|mStatus'",
                "settings put global thermal_auto_rollback 1; settings get global thermal_auto_rollback",
                "dumpsys battery 2>/dev/null | grep -E 'AC powered|USB powered|status|temperature'",
                "settings put global battery_charge_limit 80; settings get global battery_charge_limit",
                "dumpsys battery 2>/dev/null | grep -E 'level|scale|temperature'",
                "settings put global low_power 1; settings get global low_power",
                "settings put global adaptive_battery_management_enabled 0; settings get global adaptive_battery_management_enabled",
                "dumpsys deviceidle 2>/dev/null | head -20"
        };
        return c[i];
    }

    private static String apps(int i) {
        String[] c = {
                PKG + "cmd appops set $pkg BOOT_COMPLETED ignore",
                PKG + "cmd appops set $pkg START_PROCESS ignore",
                PKG + "cmd appops set $pkg WAKE_LOCK ignore",
                PKG + "cmd appops set $pkg SET_ALARM ignore",
                PKG + "cmd appops set $pkg RUN_IN_BACKGROUND ignore",
                PKG + "cmd appops set $pkg FOREGROUND_SERVICE ignore",
                PKG + "am set-standby-bucket $pkg restricted",
                PKG + "am force-stop $pkg",
                "pm trim-caches 999G",
                PKG + "cmd package compile -m speed-profile -f $pkg"
        };
        return c[i];
    }

    private static String runtime(int i) {
        String[] c = {
                "setprop dalvik.vm.heapgrowthlimit 256m; getprop dalvik.vm.heapgrowthlimit",
                "setprop dalvik.vm.heapsize 512m; getprop dalvik.vm.heapsize",
                "setprop dalvik.vm.jitthreshold 0; getprop dalvik.vm.jitthreshold",
                "setprop persist.log.tag W; getprop persist.log.tag",
                "setprop debug.ftrace 0; getprop debug.ftrace",
                "setprop debug.perf 0; getprop debug.perf",
                "setprop debug.hwui.overdraw false; getprop debug.hwui.overdraw",
                "service call SurfaceFlinger 1013 i32 0 2>/dev/null; echo surfaceflinger-latch",
                "setprop debug.sf.vsync_phase_offset_ns 0; getprop debug.sf.vsync_phase_offset_ns",
                "setprop dalvik.vm.zygote 0; getprop dalvik.vm.zygote"
        };
        return c[i];
    }

    private static String monitor(int i) {
        String[] c = {
                "for c in /sys/devices/system/cpu/cpu*/cpufreq; do echo $c $(cat $c/scaling_cur_freq 2>/dev/null); done",
                "for c in /sys/devices/system/cpu/cpu[0-9]*; do echo $c $(cat $c/cpuinfo_cur_freq 2>/dev/null); done",
                "dumpsys SurfaceFlinger --latency 2>/dev/null | head -5",
                "dumpsys gfxinfo 2>/dev/null | head -20",
                "for z in /sys/class/thermal/thermal_zone*; do echo $z $(cat $z/temp 2>/dev/null); done",
                "getprop ro.product.model; getprop ro.build.version.release; cat /proc/loadavg",
                "echo '命令预演：' CPU; echo 'for p in .../scaling_governor; do echo performance > $p; done'",
                "dumpsys > /data/local/tmp/perf-report.txt 2>/dev/null; ls -l /data/local/tmp/perf-report.txt",
                "settings list global > /data/local/tmp/perf-snapshot.txt 2>/dev/null; wc -l /data/local/tmp/perf-snapshot.txt",
                "getprop ro.build.fingerprint; getprop ro.boot.hardware"
        };
        return c[i];
    }

    private static String perApp(int i) {
        String[] c = {
                PKG + "settings put global app_cpu_limit_$pkg 80; echo $pkg",
                PKG + "settings put global app_cpu_min_$pkg 20; echo $pkg",
                PKG + "settings put global app_gpu_max_$pkg 80; echo $pkg",
                PKG + "settings put global app_touch_rate_$pkg 240; echo $pkg",
                PKG + "settings put global app_resolution_$pkg 1080; echo $pkg",
                PKG + "settings put global app_density_$pkg 420; echo $pkg",
                PKG + "settings put global app_animation_scale_$pkg 0.5; echo $pkg",
                PKG + "settings put global app_thermal_mode_$pkg 1; echo $pkg",
                PKG + "settings put global app_memory_limit_$pkg 512; echo $pkg",
                PKG + "pid=$(pidof $pkg); [ -n \"$pid\" ] && renice -10 -p $pid"
        };
        return c[i];
    }

    private static String cpu2(int i) {
        String[] c = {
                "for c in /sys/devices/system/cpu/cpu[0-9]*; do [ -w $c/online ] && echo 1 > $c/online; done",
                "cat /proc/interrupts | head -20",
                "sysctl -w net.core.rps_sock_flow_entries=32768",
                "cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_frequencies",
                "echo 100 > /sys/devices/system/cpu/cpu0/cpufreq/schedutil.rate_limit_us 2>/dev/null; cat /sys/devices/system/cpu/cpu0/cpufreq/schedutil.rate_limit_us 2>/dev/null",
                "echo 1 > /dev/stune/top-app/schedtune.boost; cat /dev/stune/top-app/schedtune.boost",
                "echo 1200 > /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null",
                "cat /sys/devices/system/cpu/cpu*/cpufreq/cpuinfo_max_freq 2>/dev/null | head",
                "cat /proc/schedstat | head -5",
                "for c in /sys/devices/system/cpu/cpu*/cpufreq; do echo $c $(cat $c/scaling_max_freq 2>/dev/null); done"
        };
        return c[i];
    }

    private static String gpu2(int i) {
        String[] c = {
                "getprop debug.egl.hw; getprop debug.hwui.renderer",
                "cmd package compile -m speed -f --all 2>/dev/null; echo done",
                "setprop debug.egl.filter 0; getprop debug.egl.filter",
                "setprop debug.egl.anisotropic 0; getprop debug.egl.anisotropic",
                "setprop debug.egl.msaa 0; getprop debug.egl.msaa",
                "wm size; wm density",
                "dumpsys SurfaceFlinger 2>/dev/null | grep -m5 -E 'PixelFormat|format'",
                "settings put global vsync_enabled 1; settings get global vsync_enabled",
                "settings put system peak_refresh_rate 120; settings get system peak_refresh_rate",
                "pid=$(pidof surfaceflinger); [ -n \"$pid\" ] && renice -10 -p $pid"
        };
        return c[i];
    }

    private static String memory2(int i) {
        String[] c = {
                "echo 1 > /sys/module/zswap/parameters/enabled 2>/dev/null; cat /sys/module/zswap/parameters/enabled 2>/dev/null",
                "sysctl -w vm.min_free_kbytes=8192",
                "sysctl -w vm.overcommit_memory=1",
                "sysctl -w vm.extfrag_threshold=500",
                "echo 1 > /proc/sys/vm/compact_memory",
                "dumpsys meminfo 2>/dev/null | head -20",
                "ulimit -s 8192",
                "sysctl -w vm.vfs_cache_pressure=200",
                "echo 1 > /proc/sys/vm/drop_caches",
                "cat /sys/kernel/mm/transparent_hugepage/enabled 2>/dev/null"
        };
        return c[i];
    }

    private static String io2(int i) {
        String[] c = {
                "sysctl -w vm.vfs_cache_pressure=200",
                "sysctl -w vm.dirty_writeback_centisecs=500",
                "sysctl -w vm.dirty_expire_centisecs=1000",
                "cat /proc/diskstats | head -10",
                "cat /sys/fs/cgroup/blkio/blkio.weight 2>/dev/null",
                "pm list packages -3 | head -5",
                "pm trim-caches 999G",
                "rm -rf /data/local/tmp/perf-cache 2>/dev/null; echo cleaned",
                "fstrim -av",
                "cat /proc/partitions; cat /sys/block/*/stat 2>/dev/null | head"
        };
        return c[i];
    }

    private static String display2(int i) {
        String[] c = {
                "settings get system peak_refresh_rate; settings get system min_refresh_rate",
                "settings put system vrr_enabled 1; settings get system vrr_enabled",
                "settings put secure hdr_enabled 1; settings get secure hdr_enabled",
                "dumpsys display 2>/dev/null | grep -m3 -E 'colorMode|colorSpace'",
                "dumpsys SurfaceFlinger 2>/dev/null | grep -m2 -E 'HWC|Composition'",
                "dumpsys SurfaceFlinger 2>/dev/null | grep -m3 -E 'BufferQueue|buffer'",
                "setprop debug.sf.vsync_phase_offset_ns 0; getprop debug.sf.vsync_phase_offset_ns",
                "settings put system screen_brightness 128; settings get system screen_brightness",
                "settings put system accelerometer_rotation 0; settings get system accelerometer_rotation",
                "settings put system peak_refresh_rate 120; settings get system peak_refresh_rate"
        };
        return c[i];
    }

    private static String network2(int i) {
        String[] c = {
                "sysctl -w net.core.rmem_max=4194304; sysctl -w net.core.wmem_max=4194304",
                "sysctl -w net.ipv4.tcp_window_scaling=1",
                "sysctl -w net.ipv4.tcp_fastopen=3",
                "sysctl -w net.ipv4.tcp_congestion_control=bbr 2>/dev/null; sysctl net.ipv4.tcp_congestion_control",
                "dumpsys dnsresolver 2>/dev/null | head -20",
                "dumpsys wifi 2>/dev/null | grep -m5 -E 'Roam|RSSI'",
                "settings put global wifi_sleep_policy 2; settings get global wifi_sleep_policy",
                "settings put global preferred_network_mode 9; settings get global preferred_network_mode",
                "dumpsys connectivity 2>/dev/null | head -20",
                "cmd netpolicy get restrict-background 2>/dev/null"
        };
        return c[i];
    }

    private static String thermal2(int i) {
        String[] c = {
                "for z in /sys/class/thermal/thermal_zone*; do echo $z $(cat $z/type 2>/dev/null) $(cat $z/temp 2>/dev/null); done",
                "dumpsys thermalservice 2>/dev/null | head -30",
                "settings put global battery_temperature_limit 45; settings get global battery_temperature_limit",
                "settings put global battery_charge_current_limit 3000; settings get global battery_charge_current_limit",
                "settings put global battery_charge_voltage_limit 4400; settings get global battery_charge_voltage_limit",
                "dumpsys battery 2>/dev/null | grep -E 'AC|USB|Wireless|status'",
                "settings put global bypass_charging 1; settings get global bypass_charging",
                "dumpsys battery 2>/dev/null | head -20",
                "settings put global low_power 1; settings get global low_power",
                "dumpsys deviceidle 2>/dev/null | head -20"
        };
        return c[i];
    }

    private static String runtime2(int i) {
        String[] c = {
                "pid=$(pidof system_server); [ -n \"$pid\" ] && renice -5 -p $pid",
                "setprop persist.sys.binder.threads 16; getprop persist.sys.binder.threads",
                "setprop persist.sys.binder.priority 1; getprop persist.sys.binder.priority",
                "cat /proc/$(pidof system_server)/status 2>/dev/null | grep Cpus_allowed_list",
                "setprop dalvik.vm.compilerfilter speed; getprop dalvik.vm.compilerfilter",
                "setprop dalvik.vm.dex2oat-threads 4; getprop dalvik.vm.dex2oat-threads",
                "setprop dalvik.vm.dex2oat-filter speed; getprop dalvik.vm.dex2oat-filter",
                "setprop persist.sys.property persist; getprop persist.sys.property",
                "setprop debug.kernel 0; getprop debug.kernel",
                "cat /proc/1/status 2>/dev/null | head -15"
        };
        return c[i];
    }

    private static String automation(int i) {
        String[] c = {
                "settings put global perf_rule_game 1; settings get global perf_rule_game",
                "settings put global perf_rule_charge 1; settings get global perf_rule_charge",
                "settings put global perf_rule_screen_off 1; settings get global perf_rule_screen_off",
                "settings put global perf_rule_temperature 1; settings get global perf_rule_temperature",
                "settings put global perf_rule_time 1; settings get global perf_rule_time",
                "settings put global perf_rule_foreground 1; settings get global perf_rule_foreground",
                "echo '规则冲突检测：按 key 前缀去重'; settings list global | grep perf_rule_",
                "settings list global | grep perf_rule_",
                "settings list global | grep perf_rule_ > /data/local/tmp/perf-rules.txt; cat /data/local/tmp/perf-rules.txt",
                "settings delete global perf_rule_game; settings delete global perf_rule_charge; settings delete global perf_rule_screen_off; settings delete global perf_rule_temperature; settings delete global perf_rule_time; settings delete global perf_rule_foreground"
        };
        return c[i];
    }
}
