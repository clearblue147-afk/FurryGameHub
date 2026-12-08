package com.clearblue.perfboost;

import java.util.ArrayList;
import java.util.List;

/**
 * “榨干性能”候选目录：严格区分可直接执行、需 root/内核、只读/需适配。
 * 每条都有开启/关闭命令，成功后写入开关状态，失败回滚。
 */
public final class PerfCatalog {

    public static final class Item {
        public final String group;
        public final String title;
        public final String status;
        public final String onCommand;
        public final String offCommand;

        Item(String group, String title, String status, String onCommand, String offCommand) {
            this.group = group;
            this.title = title;
            this.status = status;
            this.onCommand = onCommand;
            this.offCommand = offCommand;
        }
    }

    private PerfCatalog() {
    }

    public static List<Item> items() {
        List<Item> l = new ArrayList<Item>();

        batch1(l);
        batch2(l);
        return l;
    }

    public static int size() {
        return items().size();
    }

    private static void add(List<Item> l, String group, String[] names, String status) {
        for (int i = 0; i < names.length; i++) {
            l.add(new Item(group, names[i], status,
                    CatalogCommands.command(group, i), CatalogCommands.off(group, i)));
        }
    }

    private static void batch1(List<Item> l) {
        add(l, "A · CPU 调度", new String[]{
                "分集群 governor 独立设置", "单核最小频率", "单核最大频率", "全部核心上线", "关闭核心热插拔",
                "前台进程绑大核", "top-app schedtune boost", "前台 uclamp 提升",
                "sched_wakeup_granularity", "sched_migration_cost"
        }, "需 root / 内核");
        add(l, "B · GPU 与图形", new String[]{
                "GPU min_pwrlevel 下限", "GPU max_pwrlevel 上限", "GPU force_clk_on", "GPU force_bus_on",
                "GPU force_rail_on", "GPU 可用频率档位读取", "每应用 GPU 频率上限", "每应用 GPU 频率下限",
                "每应用 ANGLE 驱动", "每应用 Vulkan 驱动"
        }, "需 root / 厂商接口");
        add(l, "C · 内存与进程", new String[]{
                "LMKD 杀进程阈值", "zram 压缩算法", "zram 容量", "vm.swappiness", "vm.vfs_cache_pressure",
                "vm.dirty_ratio", "vm.dirty_background_ratio", "compact_memory",
                "进程 oom_score_adj", "进程 renice / cgroup 权重"
        }, "需 root / 内核");
        add(l, "D · 存储与 I/O", new String[]{
                "I/O scheduler none", "I/O scheduler mq-deadline", "read_ahead_kb", "nr_requests", "fstrim",
                "package trim-caches", "文件系统 journal 模式", "ionice 优先级", "zram writeback",
                "安装 / 编译缓存清理"
        }, "需 root / 内核");
        add(l, "E · 显示与刷新", new String[]{
                "全局刷新率上限", "全局刷新率下限", "按应用刷新率", "分辨率降级 wm size", "密度降级 wm density",
                "关闭系统阴影", "关闭动态壁纸", "关闭 Always-on Display", "关闭启动窗口动画",
                "SurfaceFlinger 合成裁剪"
        }, "需 root / 系统权限");
        add(l, "F · 网络监控", new String[]{
                "延迟", "丢包", "抖动", "Wi-Fi RSSI / 频段 / 链路速率", "移动网络制式 / 信号强度",
                "实时上下行吞吐", "每应用流量排行", "DNS 解析耗时", "游戏服务器 Ping",
                "TCP 拥塞控制读取 / 切换"
        }, "可读取 · 需适配");
        add(l, "G · 温控与电源", new String[]{
                "温控状态历史", "温控阈值自定义", "超温自动降频", "超温自动回滚快照", "旁路供电",
                "充电功率限制", "充电上限", "低电量自动省电", "高温关闭快充", "Doze / 休眠策略"
        }, "可读取 · 需厂商");
        add(l, "H · 应用与后台", new String[]{
                "BOOT_COMPLETED 限制", "厂商自启动限制", "WAKE_LOCK 限制", "SET_ALARM 限制", "后台网络限制",
                "前台服务限制", "standby bucket", "按应用冻结", "应用缓存清理", "AOT speed-profile 编译"
        }, "需 root / 系统权限");
        add(l, "I · 运行时与系统", new String[]{
                "ART heapgrowthlimit", "ART largeHeap", "JIT threshold", "关闭 debug 日志", "关闭 ftrace",
                "关闭 perf events", "关闭 HWUI overdraw 调试", "SurfaceFlinger latch unsignaled",
                "vsync phase 调整", "Zygote preload 精简"
        }, "需 root / 内核");
        add(l, "J · 监控与安全", new String[]{
                "CPU / GPU 频率曲线", "每核心负载", "真实 FPS", "帧时间 / jank", "温度历史",
                "性能基线对比", "命令预演", "诊断报告导出", "快照 / 回滚", "开机安全恢复"
        }, "可读取 · 需适配");
    }

    private static void batch2(List<Item> l) {
        add(l, "A · 按应用策略", new String[]{
                "按应用 CPU 上限", "按应用 CPU 下限", "按应用 GPU 频率上限", "按应用触控采样率", "按应用分辨率",
                "按应用密度", "按应用动画倍率", "按应用温控档", "按应用内存上限", "按应用线程优先级"
        }, "可修改 / 应用级");
        add(l, "B · CPU 与调度", new String[]{
                "CPU 核心隔离 isolcpus", "中断绑核 IRQ affinity", "RPS/RFS 软中断绑核", "CPU 可用频率表读取",
                "CPU boost 脉冲时长", "输入 boost 频率", "触摸 boost 频率", "CPU 热插拔阈值",
                "调度域负载均衡", "CPU 温控频率上限"
        }, "需 root / 内核");
        add(l, "C · GPU 与渲染", new String[]{
                "GPU shader 缓存大小", "着色器预编译", "纹理过滤质量", "各向异性过滤", "MSAA 关闭",
                "渲染分辨率缩放", "帧缓冲格式", "垂直同步策略", "帧率上限", "渲染线程优先级"
        }, "需 root / 厂商接口");
        add(l, "D · 内存管理", new String[]{
                "zswap 开关", "内存回收水位", "overcommit_memory", "碎片整理阈值", "每应用内存压缩",
                "内存泄漏监控", "线程栈大小", "文件页缓存上限", "匿名页回收", "THP 大页开关"
        }, "需 root / 内核");
        add(l, "E · 存储与 I/O", new String[]{
                "inode / dentry 缓存上限", "文件系统预分配", "fsync 批处理", "存储热数据优先级",
                "存储 cgroup I/O 权重", "应用安装位置", "应用数据压缩", "缓存分区清理",
                "TRIM 周期调度", "存储健康 / 坏块检测"
        }, "需 root / 内核");
        add(l, "F · 显示与刷新", new String[]{
                "刷新率切换延迟", "VRR 可变刷新率策略", "HDR 开关", "色深 / 色域", "硬件合成器 HWC 强制",
                "显示缓冲区数量", "帧同步相位", "屏幕亮度曲线", "屏幕旋转动画", "刷新率白名单"
        }, "需 root / 厂商");
        add(l, "G · 网络", new String[]{
                "网络缓冲区大小", "TCP 窗口缩放", "TCP Fast Open", "TCP BBR 参数", "DNS 缓存",
                "Wi-Fi 漫游阈值", "Wi-Fi 省电策略", "移动网络首选制式", "连接优先级", "网络 QoS 策略"
        }, "需 root / 网络栈");
        add(l, "H · 温控与电源", new String[]{
                "温控降频曲线", "温控传感器偏移", "电池健康温度限制", "充电电流限制", "充电电压限制",
                "无线充电功率", "旁路供电阈值", "充电热插拔策略", "低电量性能档", "休眠唤醒锁策略"
        }, "需厂商 / 内核");
        add(l, "I · 运行时与系统", new String[]{
                "系统服务线程优先级", "Binder 线程池大小", "Binder 调用优先级", "系统进程 CPU 亲和性",
                "ART 编译器过滤器", "ART 编译线程数", "dex2oat 并发", "系统属性持久化策略",
                "内核调试开关", "init 服务优先级"
        }, "需 root / 内核");
        add(l, "J · 自动化与安全", new String[]{
                "游戏启动规则", "充电规则", "屏幕关闭规则", "温度触发规则", "时间 / 日程规则",
                "前台应用变化规则", "规则冲突检测", "规则执行日志", "规则导入 / 导出", "一键恢复所有规则"
        }, "可执行 · 需规则引擎");
    }
}
