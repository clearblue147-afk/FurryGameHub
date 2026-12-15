package com.clearblue.storagelab;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.system.Os;
import android.system.StructStat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 存储探测与操作内核：Android 能拿到的真实信息都从这里出。
 * 读不到、做不了的裸设备操作一律返回明确原因，不在界面上假装成功。
 */
public final class StorageProbe {

    private StorageProbe() {}

    public static final class Volume {
        public String label = "";
        public String path = "";
        public String uuid = "";
        public String id = "";
        public String state = "";
        public String fs = "未知";
        public String device = "";
        public boolean removable;
        public boolean primary;
        public boolean emulated;
        public long total;
        public long free;
        public String kind = "存储设备";
        public String rotational = "未知";
        public String removableFlag = "未知";
        public String bus = "未知";

        public String summary() {
            return kind + " · " + fs + " · " + fmtBytes(total) + "（可用 " + fmtBytes(free) + "）";
        }
    }

    public static final class Mount {
        public String source;
        public String point;
        public String fs;
        public String options;
    }

    public static final class ScanResult {
        public long files;
        public long dirs;
        public long apparent;
        public long allocated;
        public long unreadable;
        public long errors;
        public long bytes;
        public long slowReads;
        public long elapsedMs;
        public final List<String> errorSamples = new ArrayList<>();
        public final List<String> slowSamples = new ArrayList<>();
        public final List<File> bigFiles = new ArrayList<>();
    }

    public static final class BenchResult {
        public double writeMb;
        public double readMb;
        public long writeMs;
        public long readMs;
        public double randomIops;
        public long randomMs;
        public long bytes;
        public String path;
    }

    public static final class RecoveryItem {
        public String name;
        public String path;
        public long size;
        public String source;
    }

    public static List<Volume> volumes(Context c) {
        List<Volume> out = new ArrayList<>();
        Map<String, Mount> mounts = mountMap();
        StorageManager sm = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
        if (sm != null) {
            List<StorageVolume> list = sm.getStorageVolumes();
            for (StorageVolume v : list) {
                Volume o = new Volume();
                try { o.label = String.valueOf(v.getDescription(c)); } catch (Throwable ignored) {}
                try { o.uuid = v.getUuid(); } catch (Throwable ignored) {}
                try {
                    java.lang.reflect.Method gm = v.getClass().getMethod("getId");
                    Object id = gm.invoke(v);
                    if (id != null) o.id = String.valueOf(id);
                } catch (Throwable ignored) {}
                try { o.state = v.getState(); } catch (Throwable ignored) {}
                try { o.removable = v.isRemovable(); } catch (Throwable ignored) {}
                try { o.primary = v.isPrimary(); } catch (Throwable ignored) {}
                try { o.emulated = v.isEmulated(); } catch (Throwable ignored) {}
                File dir = null;
                try { dir = v.getDirectory(); } catch (Throwable ignored) {}
                if (dir == null && Build.VERSION.SDK_INT < 30) {
                    try {
                        java.lang.reflect.Method m = StorageVolume.class.getMethod("getPath");
                        Object p = m.invoke(v);
                        if (p instanceof String) dir = new File((String) p);
                    } catch (Throwable ignored) {}
                }
                if (dir != null) o.path = dir.getAbsolutePath();
                if (o.path.isEmpty()) {
                    try {
                        java.lang.reflect.Method m = StorageVolume.class.getMethod("getPathFile");
                        Object p = m.invoke(v);
                        if (p instanceof File) o.path = ((File) p).getAbsolutePath();
                    } catch (Throwable ignored) {}
                }
                if (o.path.isEmpty()) continue;
                Mount m = mountFor(mounts, o.path);
                if (m != null) {
                    o.fs = m.fs;
                    o.device = m.source;
                }
                try {
                    StatFs sf = new StatFs(o.path);
                    o.total = sf.getTotalBytes();
                    o.free = sf.getAvailableBytes();
                } catch (Throwable ignored) {}
                classify(o);
                out.add(o);
            }
        }
        // StorageManager 偶尔漏掉已挂载卷：补 /proc/mounts 里的 /storage/* 与 /mnt/media_rw/*
        for (Mount m : mounts.values()) {
            if (!(m.point.startsWith("/storage/") || m.point.startsWith("/mnt/media_rw/")
                    || m.point.startsWith("/mnt/usb"))) continue;
            if ("tmpfs".equals(m.fs) || "proc".equals(m.fs) || "sysfs".equals(m.fs)) continue;
            boolean exists = false;
            for (Volume v : out) if (v.path.equals(m.point)) exists = true;
            if (exists) continue;
            Volume o = new Volume();
            o.path = m.point;
            o.fs = m.fs;
            o.device = m.source;
            o.label = new File(m.point).getName();
            o.state = "mounted";
            try {
                StatFs sf = new StatFs(o.path);
                o.total = sf.getTotalBytes();
                o.free = sf.getAvailableBytes();
            } catch (Throwable ignored) {}
            classify(o);
            out.add(o);
        }
        if (out.isEmpty()) {
            Volume o = new Volume();
            o.path = Environment.getExternalStorageDirectory().getAbsolutePath();
            o.label = "内部共享存储";
            o.fs = "未知";
            o.primary = true;
            o.state = "mounted";
            try {
                StatFs sf = new StatFs(o.path);
                o.total = sf.getTotalBytes();
                o.free = sf.getAvailableBytes();
            } catch (Throwable ignored) {}
            classify(o);
            out.add(o);
        }
        Collections.sort(out, new Comparator<Volume>() {
            @Override public int compare(Volume a, Volume b) {
                if (a.primary != b.primary) return a.primary ? -1 : 1;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }

    public static List<Volume> externalVolumes(Context c) {
        List<Volume> out = new ArrayList<>();
        for (Volume v : volumes(c)) if (isExternal(v)) out.add(v);
        return out;
    }

    public static boolean isExternal(Volume v) {
        if (v == null || v.path == null || v.path.isEmpty()) return false;
        if (v.primary || v.emulated) return false;
        String path = v.path;
        if (path.contains("emulated") || path.equals(Environment.getExternalStorageDirectory().getAbsolutePath())) return false;
        if (v.kind.contains("内部")) return false;
        if (v.removable || "可热插拔".equals(v.removableFlag)) return true;
        return path.startsWith("/storage/") || path.startsWith("/mnt/media_rw/") || path.startsWith("/mnt/usb");
    }

    public static final class EjectResult {
        public boolean ok;
        public String output = "";
    }

    /** 先走 root 的 sm 命令，再尝试系统隐藏的 StorageManager.unmount；两条都失败时返回原因。 */
    public static EjectResult ejectVolume(Context c, Volume v) {
        EjectResult r = new EjectResult();
        String id = v == null ? "" : v.id;
        StringBuilder log = new StringBuilder();
        if (id.isEmpty() && v != null && !v.uuid.isEmpty()) {
            RootResult lv = root("sm list-volumes all");
            if (lv.ok) {
                for (String line : lv.output.split("\n")) {
                    if (line.contains(v.uuid)) { id = line.trim().split("\\s+")[0]; break; }
                }
            }
        }
        if (!id.isEmpty() && hasRoot()) {
            RootResult rr = root("sm unmount " + id + " 2>&1");
            log.append(rr.output.trim());
            if (rr.ok && !rr.output.toLowerCase(Locale.ROOT).contains("fail")) {
                r.ok = true; r.output = log.toString().isEmpty() ? "已发起安全弹出：" + id : log.toString();
                return r;
            }
            RootResult ej = root("sm eject " + id + " 2>&1");
            log.append('\n').append(ej.output.trim());
            if (ej.ok && !ej.output.toLowerCase(Locale.ROOT).contains("fail")) {
                r.ok = true; r.output = log.toString().isEmpty() ? "已发起安全弹出：" + id : log.toString();
                return r;
            }
        }
        if (!id.isEmpty()) {
            try {
                StorageManager sm = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
                java.lang.reflect.Method m = StorageManager.class.getMethod("unmount", String.class);
                m.invoke(sm, id);
                r.ok = true; r.output = "已通过系统存储服务发起弹出：" + id;
                return r;
            } catch (Throwable t) {
                log.append('\n').append("系统接口：" ).append(shortErr(t));
            }
        } else {
            log.append("没有读到卷 ID");
        }
        r.ok = false;
        r.output = log.toString().trim();
        if (r.output.isEmpty()) r.output = "系统未开放弹出接口，需要 root 或到系统设置里弹出。";
        return r;
    }

    public static Volume volumeAt(String path) {
        Volume v = new Volume();
        v.path = path == null ? "" : path;
        v.label = new File(v.path).getName();
        if (v.label.isEmpty()) v.label = v.path;
        try {
            StatFs sf = new StatFs(v.path);
            v.total = sf.getTotalBytes();
            v.free = sf.getAvailableBytes();
        } catch (Throwable ignored) {}
        v.state = "mounted";
        return v;
    }

    public static Volume findVolume(Context c, String path) {
        for (Volume v : volumes(c)) if (path != null && path.equals(v.path)) return v;
        return null;
    }

    /** 展示容量（系统 StatFs）与块设备真实容量对比，不把“已占用”当成容量。 */
    public static String capacityQuick(Volume v, boolean root) {
        StringBuilder sb = new StringBuilder();
        long display = v == null ? 0 : v.total;
        long free = v == null ? 0 : v.free;
        long used = Math.max(0, display - free);
        sb.append("卷：").append(v == null ? "-" : v.label).append("\n");
        sb.append("路径：").append(v == null ? "-" : v.path).append("\n");
        sb.append("展示总容量：").append(fmtBytes(display)).append("\n");
        sb.append("展示可用：").append(fmtBytes(free)).append("\n");
        sb.append("展示已用：").append(fmtBytes(used)).append("\n");
        long raw = v == null ? -1 : blockDeviceBytes(v.device, root);
        if (raw > 0) {
            sb.append("块设备真实容量：").append(fmtBytes(raw)).append("\n");
            long diff = raw - display;
            sb.append("差值（块设备 - 展示）：").append(fmtBytes(Math.abs(diff))
                    + (diff >= 0 ? "（块设备更大）" : "（展示更大）")).append("\n");
            if (display > 0 && Math.abs(diff) > display / 20) {
                sb.append("提示：差值超过 5%，可能是分区/文件系统开销、隐藏分区，或容量信息不一致。\n");
            } else {
                sb.append("提示：两者差值在正常范围内。\n");
            }
        } else {
            sb.append("块设备真实容量：读不到（需要 root 或该卷没有设备节点）。\n");
            sb.append("可改用「完整容量校验」，用临时写入实测能写多少。\n");
        }
        sb.append("\n注意：这是容量对比，不是“只看已占用”。展示值来自文件系统，真实值来自块设备；\n两者不同不代表盘一定是扩容盘，扩容盘需要用完整写入校验。\n");
        return sb.toString();
    }

    private static long blockDeviceBytes(String device, boolean root) {
        if (device == null || device.isEmpty()) return -1;
        String name = device.substring(device.lastIndexOf('/') + 1);
        String sectors = readOneLine("/sys/class/block/" + name + "/size");
        if (sectors != null) {
            try { return Long.parseLong(sectors.trim()) * 512L; } catch (Throwable ignored) {}
        }
        if (root) {
            RootResult rr = root("blockdev --getsize64 " + device + " 2>/dev/null");
            if (rr.ok) {
                try { return Long.parseLong(rr.output.trim()); } catch (Throwable ignored) {}
            }
        }
        return -1;
    }

    /** 写满可用空间并回读校验；用于识别扩容盘/只能写一小段就报错的盘。 */
    public static String capacityFull(Volume v, Progress cb, Cancel cancel) {
        if (v == null) return "没有选中卷。";
        StringBuilder sb = new StringBuilder();
        File dir = new File(v.path);
        File test = new File(dir, ".storagelab_capacity_test.tmp");
        long beforeFree = v.free;
        long display = v.total;
        long written = 0, verified = 0;
        long badOffset = -1;
        String err = "";
        try {
            if (test.exists()) test.delete();
            byte[] buf = new byte[4 * 1024 * 1024];
            FileOutputStream fos = new FileOutputStream(test);
            try {
                StatFs sf = new StatFs(dir.getAbsolutePath());
                long free = sf.getAvailableBytes();
                long reserve = 8L * 1024 * 1024;
                while (free > reserve) {
                    if (cancel != null && cancel.cancelled()) { err = "已取消"; break; }
                    int len = (int) Math.min(buf.length, Math.max(1, free - reserve));
                    for (int i = 0; i < len; i++) buf[i] = (byte) (((written + i) * 31 + 17) & 0xFF);
                    fos.write(buf, 0, len);
                    written += len;
                    if (written % (16L * 1024 * 1024) < buf.length) {
                        fos.getFD().sync();
                        free = new StatFs(dir.getAbsolutePath()).getAvailableBytes();
                        if (cb != null) cb.onProgress("已写入 " + fmtBytes(written) + " · 剩余 " + fmtBytes(free));
                    }
                }
                fos.getFD().sync();
            } finally { close(fos); }
            if (written == 0 && err.isEmpty()) err = "没有写入任何数据，卷可能只读或没有可用空间";
            if (err.isEmpty()) {
                FileInputStream fis = new FileInputStream(test);
                try {
                    byte[] rbuf = new byte[4 * 1024 * 1024];
                    int n;
                    while ((n = fis.read(rbuf)) > 0) {
                        if (cancel != null && cancel.cancelled()) { err = "校验已取消"; break; }
                        for (int i = 0; i < n; i++) {
                            if (rbuf[i] != (byte) (((verified + i) * 31 + 17) & 0xFF)) { badOffset = verified + i; break; }
                        }
                        verified += n;
                        if (badOffset >= 0) { err = "回读校验失败，偏移 " + fmtBytes(badOffset); break; }
                        if (verified % (64L * 1024 * 1024) < rbuf.length && cb != null)
                            cb.onProgress("回读校验 " + fmtBytes(verified));
                    }
                } finally { close(fis); }
            }
        } catch (Throwable t) {
            err = shortErr(t);
        } finally {
            try { if (test.exists()) test.delete(); } catch (Throwable ignored) {}
        }
        long afterFree = 0;
        try { afterFree = new StatFs(dir.getAbsolutePath()).getAvailableBytes(); } catch (Throwable ignored) {}
        sb.append("=== 完整容量校验 ===\n");
        sb.append("卷：").append(v.label).append("\n");
        sb.append("展示总容量：").append(fmtBytes(display)).append("\n");
        sb.append("测试前展示可用：").append(fmtBytes(beforeFree)).append("\n");
        sb.append("实际写入：").append(fmtBytes(written)).append("\n");
        sb.append("回读校验：").append(badOffset < 0 ? "通过（写进去的数据能原样读回）" : "失败（在 " + fmtBytes(badOffset) + " 处开始不一致）").append("\n");
        sb.append("测试后可用：").append(fmtBytes(afterFree)).append("\n");
        sb.append("测试文件：已删除\n");
        if (!err.isEmpty()) sb.append("结果：").append(err).append("\n");
        if (written > 0 && beforeFree > 64L * 1024 * 1024 && written < beforeFree * 9 / 10 && badOffset < 0)
            sb.append("判定：可写容量明显小于展示可用，可能是扩容盘、坏块或文件系统限制。\n");
        else if (badOffset >= 0)
            sb.append("判定：写进去的数据读回不一致，扩容/坏块风险高。\n");
        else
            sb.append("判定：写入与回读正常，展示可用容量基本可信。\n");
        return sb.toString();
    }

    public interface Cancel { boolean cancelled(); }

    private static void classify(Volume o) {
        String dev = o.device == null ? "" : o.device;
        String base = baseBlock(dev);
        String rot = readOneLine("/sys/block/" + base + "/queue/rotational");
        String rem = readOneLine("/sys/block/" + base + "/removable");
        if (rot != null) o.rotational = "1".equals(rot.trim()) ? "机械硬盘（旋转盘片）" : "固态/闪存（无旋转）";
        if (rem != null) o.removableFlag = "1".equals(rem.trim()) ? "可热插拔" : "固定";
        if (base.startsWith("sd") || base.startsWith("usb")) o.kind = "USB / 移动硬盘";
        else if (base.startsWith("mmc")) o.kind = "内存卡 / eMMC";
        else if (base.startsWith("nvme")) o.kind = "NVMe 固态";
        else if (base.startsWith("dm") || base.startsWith("vold") || o.emulated) o.kind = "内部共享存储";
        else if (o.removable) o.kind = "可移动存储";
        if ("机械硬盘（旋转盘片）".equals(o.rotational)) o.kind = "机械硬盘";
        if (o.emulated) o.kind = "内部共享存储";
        if (o.path != null && o.path.contains("emulated")) o.kind = "内部共享存储";
    }

    public static String baseBlock(String device) {
        if (device == null || device.isEmpty()) return "";
        String name = device;
        if (name.contains("/")) name = name.substring(name.lastIndexOf('/') + 1);
        try {
            String link = Os.readlink("/sys/class/block/" + name);
            if (link != null && link.contains("/block/")) {
                name = link.substring(link.lastIndexOf('/') + 1);
            }
        } catch (Throwable ignored) {}
        // vold 的 public:179,1 这类，用 major:minor 反查
        if (name.contains(":")) {
            String[] p = name.split(":");
            if (p.length == 2) {
                try {
                    String[] parts = p[1].split(",");
                    String major = parts[0];
                    String minor = parts[1];
                    File[] blocks = new File("/sys/dev/block").listFiles();
                    if (blocks != null) for (File b : blocks) {
                        if (b.getName().equals(major + ":" + minor)) {
                            String link = Os.readlink(b.getAbsolutePath());
                            if (link != null) name = link.substring(link.lastIndexOf('/') + 1);
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }
        // 分区名去掉分区号：sda1 -> sda, mmcblk1p1 -> mmcblk1, nvme0n1p1 -> nvme0n1
        if (name.matches("sd[a-z]+\\d+")) name = name.replaceAll("\\d+$", "");
        else if (name.matches("mmcblk\\d+p\\d+")) name = name.replaceAll("p\\d+$", "");
        else if (name.matches("nvme\\d+n\\d+p\\d+")) name = name.replaceAll("p\\d+$", "");
        return name;
    }

    public static Map<String, Mount> mountMap() {
        List<Mount> list = mounts();
        Map<String, Mount> map = new LinkedHashMap<>();
        for (Mount m : list) map.put(m.point, m);
        return map;
    }

    public static List<Mount> mounts() {
        List<Mount> out = new ArrayList<>();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/self/mountinfo"), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                String[] halves = line.split(" - ");
                if (halves.length < 2) continue;
                String[] left = halves[0].split(" ");
                if (left.length < 5) continue;
                String[] right = halves[1].split(" ");
                Mount m = new Mount();
                m.point = unescape(left[4]);
                m.fs = right.length > 0 ? right[0] : "未知";
                m.source = right.length > 1 ? unescape(right[1]) : "";
                m.options = right.length > 3 ? right[3] : "";
                out.add(m);
            }
        } catch (Throwable ignored) {
        } finally { close(br); }
        if (out.isEmpty()) {
            try {
                br = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/mounts"), "UTF-8"));
                String line;
                while ((line = br.readLine()) != null) {
                    String[] p = line.split(" ");
                    if (p.length < 4) continue;
                    Mount m = new Mount();
                    m.source = unescape(p[0]);
                    m.point = unescape(p[1]);
                    m.fs = p[2];
                    m.options = p[3];
                    out.add(m);
                }
            } catch (Throwable ignored) {
            } finally { close(br); }
        }
        return out;
    }

    private static String unescape(String s) {
        return s.replace("\\040", " ").replace("\\011", "\t").replace("\\134", "\\");
    }

    public static Mount mountFor(Map<String, Mount> map, String path) {
        if (path == null) return null;
        String p = path;
        Mount best = null;
        for (Map.Entry<String, Mount> e : map.entrySet()) {
            String mp = e.getKey();
            if (p.equals(mp) || p.startsWith(mp.endsWith("/") ? mp : mp + "/")) {
                if (best == null || mp.length() > best.point.length()) best = e.getValue();
            }
        }
        return best;
    }

    public static String fsOf(String path) {
        Mount m = mountFor(mountMap(), path);
        return m == null ? "未知" : m.fs;
    }

    public static String deviceOf(String path) {
        Mount m = mountFor(mountMap(), path);
        return m == null ? "" : m.source;
    }

    public static List<Mount> realMounts() {
        List<Mount> out = new ArrayList<>();
        for (Mount m : mounts()) {
            if (m.point.startsWith("/") && !m.point.startsWith("/proc") && !m.point.startsWith("/sys")
                    && !m.point.startsWith("/dev") && !m.point.startsWith("/apex")) out.add(m);
        }
        Collections.sort(out, new Comparator<Mount>() {
            @Override public int compare(Mount a, Mount b) { return a.point.compareTo(b.point); }
        });
        return out;
    }

    public static ScanResult scan(File root, boolean readEveryByte, Progress cb) {
        ScanResult r = new ScanResult();
        long start = System.currentTimeMillis();
        if (root == null || !root.exists()) {
            r.errors = 1;
            r.errorSamples.add("路径不存在：" + root);
            return r;
        }
        List<File> stack = new ArrayList<>();
        stack.add(root);
        int n = 0;
        while (!stack.isEmpty()) {
            File f = stack.remove(stack.size() - 1);
            n++;
            if (cb != null && (n % 200 == 0)) cb.onProgress("已扫描 " + n + " 项 · " + f.getAbsolutePath());
            if (f.isDirectory()) {
                r.dirs++;
                File[] kids = f.listFiles();
                if (kids == null) {
                    r.unreadable++;
                    if (r.errorSamples.size() < 40) r.errorSamples.add("无法列出：" + f.getAbsolutePath());
                    continue;
                }
                for (File k : kids) stack.add(k);
            } else if (f.isFile()) {
                r.files++;
                long len = f.length();
                r.apparent += len;
                long alloc = allocated(f);
                r.allocated += alloc <= 0 ? len : alloc;
                if (len >= 50L * 1024 * 1024) r.bigFiles.add(f);
                if (readEveryByte) readFile(f, r);
            }
        }
        if (cb != null) cb.onProgress("整理结果…");
        Collections.sort(r.bigFiles, new Comparator<File>() {
            @Override public int compare(File a, File b) { return Long.compare(b.length(), a.length()); }
        });
        r.elapsedMs = System.currentTimeMillis() - start;
        return r;
    }

    private static long allocated(File f) {
        try {
            StructStat st = Os.lstat(f.getAbsolutePath());
            return st.st_blocks * 512L;
        } catch (Throwable t) {
            return f.length();
        }
    }

    private static void readFile(File f, ScanResult r) {
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(f, "r");
            byte[] buf = new byte[64 * 1024];
            long total = 0;
            while (true) {
                long t0 = System.nanoTime();
                int n = raf.read(buf);
                long ms = (System.nanoTime() - t0) / 1_000_000L;
                if (n <= 0) break;
                total += n;
                r.bytes += n;
                if (ms > 200) {
                    r.slowReads++;
                    if (r.slowSamples.size() < 30) {
                        r.slowSamples.add(f.getAbsolutePath() + " @" + fmtBytes(total) + " 读 " + fmtBytes(n) + " 用了 " + ms + "ms");
                    }
                }
            }
        } catch (Throwable t) {
            r.errors++;
            if (r.errorSamples.size() < 40) r.errorSamples.add("读失败：" + f.getAbsolutePath() + " · " + shortErr(t));
        } finally {
            try { if (raf != null) raf.close(); } catch (Throwable ignored) {}
        }
    }

    public static BenchResult benchmark(File dir, int mb, Progress cb) {
        BenchResult r = new BenchResult();
        if (dir == null) dir = Environment.getExternalStorageDirectory();
        try { if (!dir.isDirectory()) dir = dir.getParentFile(); } catch (Throwable ignored) {}
        if (dir == null || !dir.isDirectory() || !dir.canWrite()) {
            r.path = "目录不可写：" + (dir == null ? "null" : dir.getAbsolutePath());
            return r;
        }
        File f = new File(dir, ".storagelab_bench_" + System.currentTimeMillis() + ".tmp");
        long total = (long) mb * 1024L * 1024L;
        r.bytes = total;
        r.path = dir.getAbsolutePath();
        FileOutputStream fos = null;
        RandomAccessFile raf = null;
        try {
            fos = new FileOutputStream(f);
            byte[] buf = new byte[1024 * 1024];
            java.util.Random rnd = new java.util.Random(2027);
            for (int i = 0; i < buf.length; i++) buf[i] = (byte) rnd.nextInt(255);
            long t0 = System.nanoTime();
            long done = 0;
            while (done < total) {
                int n = (int) Math.min(buf.length, total - done);
                fos.write(buf, 0, n);
                done += n;
                if (cb != null) cb.onProgress("写入 " + fmtBytes(done) + " / " + fmtBytes(total));
            }
            fos.getFD().sync();
            r.writeMs = Math.max(1, (System.nanoTime() - t0) / 1_000_000L);
            r.writeMb = (total / 1024.0 / 1024.0) / (r.writeMs / 1000.0);
            close(fos);
            fos = null;

            raf = new RandomAccessFile(f, "r");
            byte[] rbuf = new byte[1024 * 1024];
            t0 = System.nanoTime();
            long read = 0;
            while (read < total) {
                int n = raf.read(rbuf);
                if (n <= 0) break;
                read += n;
                if (cb != null) cb.onProgress("读取 " + fmtBytes(read) + " / " + fmtBytes(total));
            }
            r.readMs = Math.max(1, (System.nanoTime() - t0) / 1_000_000L);
            r.readMb = (read / 1024.0 / 1024.0) / (r.readMs / 1000.0);
            close(raf);
            raf = null;

            // 4K 随机写：偏移随机，测 IOPS。只在小范围里跳，避免把整盘写满。
            raf = new RandomAccessFile(f, "rw");
            byte[] block = new byte[4096];
            java.util.Random rr = new java.util.Random(2027);
            long span = Math.min(total, 64L * 1024 * 1024);
            int ops = 256;
            t0 = System.nanoTime();
            for (int i = 0; i < ops; i++) {
                long off = (long) (rr.nextDouble() * Math.max(1, span - block.length));
                raf.seek(off);
                raf.write(block);
            }
            raf.getFD().sync();
            r.randomMs = Math.max(1, (System.nanoTime() - t0) / 1_000_000L);
            r.randomIops = ops / (r.randomMs / 1000.0);
        } catch (Throwable t) {
            r.path = "测试中断：" + shortErr(t);
        } finally {
            close(fos);
            close(raf);
            try { if (f.exists()) f.delete(); } catch (Throwable ignored) {}
        }
        return r;
    }

    public static boolean backup(File src, File dst, Progress cb, List<String> log) {
        if (src == null || !src.exists()) { log.add("源不存在：" + src); return false; }
        if (dst == null) { log.add("目标为空"); return false; }
        if (!dst.exists() && !dst.mkdirs()) { log.add("无法创建目标：" + dst); return false; }
        String srcPath = src.getAbsolutePath();
        String dstPath = dst.getAbsolutePath();
        if (dstPath.startsWith(srcPath + "/")) { log.add("目标不能放在源目录里"); return false; }
        List<File> stack = new ArrayList<>();
        stack.add(src);
        int n = 0;
        StringBuilder manifest = new StringBuilder();
        try {
            while (!stack.isEmpty()) {
                File f = stack.remove(stack.size() - 1);
                String rel = f.getAbsolutePath().substring(srcPath.length());
                if (rel.startsWith("/")) rel = rel.substring(1);
                File out = new File(dst, rel);
                if (f.isDirectory()) {
                    if (!out.exists()) out.mkdirs();
                    File[] kids = f.listFiles();
                    if (kids != null) for (File k : kids) stack.add(k);
                } else if (f.isFile()) {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    String sha = copyAndHash(f, out);
                    manifest.append(sha).append('|').append(f.length()).append('|').append(rel.replace("|", "_")).append('\n');
                    n++;
                    if (cb != null) cb.onProgress("已备份 " + n + " 个文件 · " + rel);
                }
            }
            writeText(new File(dst, "_storagelab_manifest.txt"),
                    "STORAGELAB-BACKUP-V1\n" + manifest);
            log.add("完成：共 " + n + " 个文件");
            log.add("清单：_storagelab_manifest.txt（含 SHA-256，用于恢复校验）");
            return true;
        } catch (Throwable t) {
            log.add("备份中断：" + shortErr(t));
            return false;
        }
    }

    public static boolean restore(File backup, File dst, Progress cb, List<String> log) {
        File manifest = new File(backup, "_storagelab_manifest.txt");
        if (!manifest.isFile()) { log.add("不是本工具生成的备份：缺少 _storagelab_manifest.txt"); return false; }
        if (!dst.exists() && !dst.mkdirs()) { log.add("无法创建恢复目录：" + dst); return false; }
        int ok = 0, bad = 0, missing = 0;
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(manifest), "UTF-8"));
            String line = br.readLine();
            if (line == null || !line.startsWith("STORAGELAB-BACKUP")) {
                close(br); log.add("清单版本不认识"); return false;
            }
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split("\\|", 3);
                if (p.length != 3) { bad++; continue; }
                String rel = p[2];
                File in = new File(backup, rel);
                File out = new File(dst, rel);
                if (!in.isFile()) { missing++; log.add("备份里缺少：" + rel); continue; }
                String sha = sha256(in);
                if (!sha.equalsIgnoreCase(p[0])) {
                    bad++;
                    log.add("校验失败，已跳过：" + rel);
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                copy(in, out);
                ok++;
                if (cb != null) cb.onProgress("已恢复 " + ok + " 个 · " + rel);
            }
            close(br);
            log.add("恢复完成：成功 " + ok + "，校验失败 " + bad + "，缺失 " + missing);
            return bad == 0 && missing == 0;
        } catch (Throwable t) {
            log.add("恢复中断：" + shortErr(t));
            return false;
        }
    }

    public static List<RecoveryItem> recoverable(Context c) {
        List<RecoveryItem> out = new ArrayList<>();
        // 1) MediaStore 里有记录、实际文件已经不在的“孤儿记录”
        try {
            android.database.Cursor cur = c.getContentResolver().query(
                    android.provider.MediaStore.Files.getContentUri("external"),
                    new String[]{android.provider.MediaStore.Files.FileColumns.DATA,
                            android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME,
                            android.provider.MediaStore.Files.FileColumns.SIZE},
                    null, null, android.provider.MediaStore.Files.FileColumns.SIZE + " DESC");
            if (cur != null) {
                int di = cur.getColumnIndex(android.provider.MediaStore.Files.FileColumns.DATA);
                int ni = cur.getColumnIndex(android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME);
                int si = cur.getColumnIndex(android.provider.MediaStore.Files.FileColumns.SIZE);
                int count = 0;
                while (cur.moveToNext() && count < 400) {
                    String p = di >= 0 ? cur.getString(di) : null;
                    if (p == null || p.isEmpty()) continue;
                    File f = new File(p);
                    if (f.exists()) continue;
                    RecoveryItem it = new RecoveryItem();
                    it.path = p;
                    it.name = ni >= 0 && cur.getString(ni) != null ? cur.getString(ni) : f.getName();
                    it.size = si >= 0 ? cur.getLong(si) : 0;
                    it.source = "媒体库残留记录";
                    out.add(it);
                    count++;
                }
                cur.close();
            }
        } catch (Throwable ignored) {}
        // 2) 系统回收站 / 各应用的 .trash、LOST.DIR
        File root = Environment.getExternalStorageDirectory();
        List<File> trash = new ArrayList<>();
        trash.add(new File(root, "LOST.DIR"));
        trash.add(new File(root, ".Trash"));
        trash.add(new File(root, "Android/data/com.google.android.apps.photos/files/trash"));
        for (File d : trash) collect(d, out, "回收站 / LOST.DIR", 300);
        // 3) 本插件自己的“安全删除暂存区”
        collect(new File(root, "StorageManager/Trash"), out, "存储管理暂存区", 200);
        return out;
    }

    private static void collect(File dir, List<RecoveryItem> out, String source, int limit) {
        if (dir == null || !dir.isDirectory()) return;
        List<File> stack = new ArrayList<>();
        stack.add(dir);
        int n = 0;
        while (!stack.isEmpty() && n < limit) {
            File f = stack.remove(stack.size() - 1);
            if (f.isDirectory()) {
                File[] kids = f.listFiles();
                if (kids != null) for (File k : kids) stack.add(k);
            } else if (f.isFile()) {
                RecoveryItem it = new RecoveryItem();
                it.name = f.getName();
                it.path = f.getAbsolutePath();
                it.size = f.length();
                it.source = source;
                out.add(it);
                n++;
            }
        }
    }

    public static List<String> partitionTable(Context c, boolean root) {
        List<String> out = new ArrayList<>();
        out.add("=== /proc/partitions ===");
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/partitions"), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) out.add(line);
        } catch (Throwable t) {
            out.add("读不到 /proc/partitions：" + shortErr(t));
        } finally { close(br); }
        out.add("");
        out.add("=== 已挂载文件系统 ===");
        out.add("挂载点 | 文件系统 | 设备 | 选项");
        for (Mount m : realMounts()) out.add(m.point + " | " + m.fs + " | " + m.source + " | " + m.options);
        out.add("");
        out.add("=== 分区表（需要 root） ===");
        if (root) {
            RootResult rr = root("fdisk -l 2>&1 || (which parted >/dev/null 2>&1 && parted -l 2>&1)");
            out.add(rr.output.trim().isEmpty() ? "系统里没有 fdisk / parted，可先安装：apt install fdisk parted" : rr.output.trim());
        } else {
            out.add("未授权 root：Android 应用层只能看到挂载后的卷，读不到 GPT/MBR 原始分区表。");
        }
        return out;
    }


    /** 长命令：badblocks、dd 这类可能跑几十分钟，单独给超时。 */
    public static RootResult rootTimed(String cmd, int seconds) {
        RootResult r = new RootResult();
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            final Process fp = p;
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                BufferedReader br = null;
                try {
                    br = new BufferedReader(new InputStreamReader(fp.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                } catch (Throwable ignored) {} finally { close(br); }
            });
            reader.start();
            boolean done = p.waitFor(Math.max(5, seconds), TimeUnit.SECONDS);
            if (!done) { p.destroy(); r.output = sb + "\n命令超时（" + seconds + " 秒），已终止。"; return r; }
            reader.join(3000);
            r.code = p.exitValue();
            r.output = sb.toString();
            r.ok = r.code == 0;
        } catch (Throwable t) {
            r.output = "root 不可用：" + shortErr(t);
        } finally { if (p != null) p.destroy(); }
        return r;
    }

    /** 只读坏道扫描：badblocks 默认只读；卷仍挂载时拒绝。 */
    public static String badBlocks(boolean root, String device) {
        if (!root) {
            return "未 root：只能做「读取完整性」的文件级扫描，无法对盘面做扇区级坏道检测。\n"
                    + "想用电脑式扫描：root 后安装 badblocks（e2fsprogs），或把盘接到电脑用 badblocks / Victoria / MHDD。";
        }
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头。";
        for (Mount m : realMounts()) {
            if (m.source.equals(device)) return "拒绝执行：" + device + " 仍挂载在 " + m.point + "。先卸载再扫描。";
        }
        String check = rootTimed("command -v badblocks || true", 15).output;
        if (check.trim().isEmpty()) {
            return "系统里没有 badblocks。可安装：apt install e2fsprogs；或把盘接到电脑用 Victoria / MHDD。";
        }
        return rootTimed("badblocks -sv " + q(device) + " 2>&1", 3600).output
                + "\n（只读扫描；badblocks 报出的坏块编号是设备逻辑块号。）";
    }

    /** 真 root 原始扇区签名扫描：只读 dd，按 JPEG/PNG/PDF/ZIP/MP4/GIF 签名切文件。 */
    public static String rawCarve(boolean root, String device, int maxMb, File outDir, Progress cb) {
        if (!root) return "未 root：不能读裸块设备，只能用「找回已删除」的媒体库/回收站方案。";
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头。";
        if (outDir == null) return "输出目录为空。";
        if (!outDir.exists() && !outDir.mkdirs()) return "无法创建输出目录：" + outDir;
        Process p = null;
        java.io.ByteArrayOutputStream cur = null;
        String curExt = null;
        int index = 0;
        long total = 0;
        long limit = (long) Math.max(1, Math.min(4096, maxMb)) * 1024L * 1024L;
        int maxPerFile = 32 * 1024 * 1024;
        try {
            p = new ProcessBuilder("su", "-c", "dd if=" + q(device) + " bs=1M count="
                    + Math.max(1, Math.min(4096, maxMb)) + " 2>/dev/null").start();
            java.io.InputStream in = p.getInputStream();
            byte[] buf = new byte[1024 * 1024];
            int n;
            while ((n = in.read(buf)) > 0 && total < limit) {
                for (int i = 0; i < n; i++) {
                    total++;
                    if (cur != null) {
                        cur.write(buf[i]);
                        if (cur.size() >= maxPerFile) {
                            saveCarve(outDir, curExt, index++, cur.toByteArray());
                            cur = null; curExt = null;
                        }
                        continue;
                    }
                    String ext = signatureAt(buf, i, n);
                    if (ext != null) {
                        cur = new java.io.ByteArrayOutputStream();
                        curExt = ext;
                        cur.write(buf, i, Math.min(n - i, 16));
                        i += Math.min(n - i, 16) - 1;
                    }
                }
                if (cb != null && (total % (8L * 1024 * 1024)) < (1024 * 1024)) {
                    cb.onProgress("原始扫描 " + fmtBytes(total) + " / " + fmtBytes(limit));
                }
            }
            if (cur != null && cur.size() > 0) saveCarve(outDir, curExt, index++, cur.toByteArray());
            return "扫描完成：读取 " + fmtBytes(total) + "，切出 " + index + " 个候选项。\n"
                    + "输出：" + outDir.getAbsolutePath() + "\n\n"
                    + "说明：这是按文件签名切段，不是文件系统级恢复；碎片、TRIM、加密会让结果不完整，"
                    + "恢复文件必须写到另一块盘，不能写回原盘。";
        } catch (Throwable t) {
            return "原始扫描失败：" + shortErr(t);
        } finally { if (p != null) p.destroy(); }
    }

    private static String signatureAt(byte[] b, int i, int n) {
        if (i + 3 < n && (b[i] & 0xFF) == 0xFF && (b[i+1] & 0xFF) == 0xD8 && (b[i+2] & 0xFF) == 0xFF) return "jpg";
        if (i + 8 < n && (b[i] & 0xFF) == 0x89 && b[i+1] == 'P' && b[i+2] == 'N' && b[i+3] == 'G'
                && b[i+4] == 0x0D && b[i+5] == 0x0A && b[i+6] == 0x1A && b[i+7] == 0x0A) return "png";
        if (i + 4 < n && b[i] == '%' && b[i+1] == 'P' && b[i+2] == 'D' && b[i+3] == 'F') return "pdf";
        if (i + 4 < n && b[i] == 'P' && b[i+1] == 'K' && b[i+2] == 3 && b[i+3] == 4) return "zip";
        if (i + 4 < n && b[i] == 'G' && b[i+1] == 'I' && b[i+2] == 'F' && b[i+3] == '8') return "gif";
        if (i + 8 < n && b[i+4] == 'f' && b[i+5] == 't' && b[i+6] == 'y' && b[i+7] == 'p') return "mp4";
        return null;
    }

    private static void saveCarve(File dir, String ext, int idx, byte[] data) {
        try {
            File f = new File(dir, "raw-" + System.currentTimeMillis() + "-" + idx + "." + (ext == null ? "bin" : ext));
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(data);
            fos.getFD().sync();
            fos.close();
        } catch (Throwable ignored) {}
    }

    public static String mountDevice(boolean root, String device, String point) {
        if (!root) return "未 root：应用层不能 mount。请用系统设置里的存储挂载，或 root 后再用。";
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头。";
        if (point == null || !point.startsWith("/")) return "挂载点必须是绝对路径。";
        RootResult r = rootTimed("mkdir -p " + q(point) + " && mount -t auto " + q(device) + " " + q(point) + " 2>&1", 60);
        return r.output + (r.ok ? "\n挂载完成。" : "\n挂载失败，退出码 " + r.code + "。");
    }

    public static String unmount(boolean root, String point) {
        if (!root) return "未 root：应用层不能 umount。";
        if (point == null || !point.startsWith("/")) return "挂载点必须是绝对路径。";
        RootResult r = rootTimed("umount " + q(point) + " 2>&1", 60);
        return r.output + (r.ok ? "\n卸载完成。" : "\n卸载失败，可能仍被占用。");
    }

    public static String chmodChown(boolean root, String path, String mode, String owner) {
        if (!root) return "未 root：只能改自己可访问的文件；系统/其他应用的文件改不了所有者。";
        if (path == null || path.isEmpty()) return "路径为空。";
        StringBuilder cmd = new StringBuilder();
        if (mode != null && !mode.trim().isEmpty()) cmd.append("chmod ").append(q(mode.trim())).append(' ').append(q(path)).append("; ");
        if (owner != null && !owner.trim().isEmpty()) cmd.append("chown ").append(q(owner.trim())).append(' ').append(q(path)).append("; ");
        if (cmd.length() == 0) return "没有填写权限或所有者。";
        RootResult r = rootTimed(cmd + "echo FGH_DONE", 60);
        return r.output + (r.ok ? "\n完成。" : "\n失败，退出码 " + r.code + "。");
    }

    public static String trim(boolean root, String point) {
        if (!root) return "未 root：不能对文件系统发 TRIM。可在系统设置里做存储维护，或 root 后使用 fstrim。";
        RootResult r = rootTimed("fstrim -v " + q(point) + " 2>&1", 120);
        if (r.output.contains("not found")) return "系统没有 fstrim。";
        return r.output + (r.ok ? "\n完成。" : "\n失败，退出码 " + r.code + "。");
    }

    public static String hddInfo(boolean root, String device) {
        if (!root) return "未 root：读不到 HPA/DCO、缓存、SMART 等硬盘固件参数。";
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头。";
        String a = rootTimed("hdparm -N " + q(device) + " 2>&1", 30).output;
        String b = rootTimed("hdparm -I " + q(device) + " 2>&1 | head -40", 30).output;
        if (a.contains("not found") && b.contains("not found")) return "系统里没有 hdparm。可安装：apt install hdparm。";
        return "=== HPA / DCO ===\n" + a + "\n=== 硬盘参数 ===\n" + b;
    }

    public static String gptVerify(boolean root, String device) {
        if (!root) return "未 root：只能看挂载后的卷；读不到 GPT/MBR 原始分区表。";
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头。";
        String a = rootTimed("command -v sgdisk >/dev/null 2>&1 && sgdisk -v " + q(device) + " 2>&1 || true", 60).output;
        String b = rootTimed("command -v gdisk >/dev/null 2>&1 && gdisk -l " + q(device) + " 2>&1 | head -60 || true", 60).output;
        String c = rootTimed("command -v parted >/dev/null 2>&1 && parted -l " + q(device) + " 2>&1 || true", 60).output;
        if (a.trim().isEmpty() && b.trim().isEmpty() && c.trim().isEmpty()) {
            return "系统里没有 sgdisk / gdisk / parted。\n可安装：apt install gdisk parted。";
        }
        return "=== GPT 校验 ===\n" + a + "\n=== 分区表 ===\n" + b + "\n=== parted ===\n" + c;
    }

    /** 极危险：先把 GPT 头尾备份到 StorageManager，再让 sgdisk 重建备份 GPT。 */
    public static String gptRepairBackup(boolean root, String device) {
        if (!root) return "未 root：不允许写分区表。";
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头。";
        for (Mount m : realMounts()) if (m.source.equals(device)) return "拒绝执行：设备仍挂载在 " + m.point + "，先卸载。";
        String check = rootTimed("command -v sgdisk || true", 15).output;
        if (check.trim().isEmpty()) return "系统里没有 sgdisk。可安装：apt install gdisk。";
        File dir = new File(Environment.getExternalStorageDirectory(), "StorageManager/GPT-Backups");
        if (!dir.exists()) dir.mkdirs();
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        String safeDev = device.replace("/", "_");
        String first = new File(dir, "gpt-" + safeDev + "-" + stamp + "-head.bin").getAbsolutePath();
        String last = new File(dir, "gpt-" + safeDev + "-" + stamp + "-tail.bin").getAbsolutePath();
        RootResult b1 = rootTimed("dd if=" + q(device) + " of=" + q(first) + " bs=512 count=34 2>&1", 60);
        RootResult b2 = rootTimed("SZ=$(blockdev --getsz " + q(device) + "); dd if=" + q(device) + " of=" + q(last)
                + " bs=512 skip=$((SZ-33)) count=33 2>&1", 60);
        if (!b1.ok || !b2.ok) return "备份 GPT 头尾失败，已中止：\n" + b1.output + "\n" + b2.output;
        RootResult fix = rootTimed("sgdisk -e " + q(device) + " 2>&1", 120);
        return "已备份：\n" + first + "\n" + last + "\n\n=== sgdisk -e 结果 ===\n"
                + fix.output + (fix.ok ? "\n完成：备份 GPT 已移到盘尾。重新插拔后检查挂载。"
                : "\n失败，退出码 " + fix.code + "。原头尾备份仍在，可人工恢复。");
    }

    public static String imageDump(boolean root, String device, File out, int maxMb) {
        if (!root) return "未 root：不能 dd 裸设备。可用「目录备份」备份文件，但备份不到分区表/空闲块。";
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头。";
        if (out == null) return "输出文件为空。";
        if (out.exists()) return "输出文件已存在，换一个名字，避免覆盖。";
        String cmd = "dd if=" + q(device) + " of=" + q(out.getAbsolutePath()) + " bs=1M";
        if (maxMb > 0) cmd += " count=" + maxMb;
        cmd += " conv=noerror,sync 2>&1";
        RootResult r = rootTimed(cmd, 3600);
        return r.output + (r.ok ? "\n镜像完成：" + out.getAbsolutePath() : "\n镜像失败，退出码 " + r.code);
    }

    public static String systemApps(boolean root) {
        if (!root) return "未 root：看不到 /data/data 下其他应用的数据。";
        return rootTimed("du -sh /data/data/* 2>/dev/null | sort -h | tail -40", 120).output
                + "\n（只读统计；不要直接删别的应用数据，会导致应用损坏。）";
    }

    private static String q(String s) {
        if (s == null) return "''";
        return "'" + s.replace("'", "'\\''") + "'";
    }

    public static String lostPartitionScan(boolean root) {
        StringBuilder sb = new StringBuilder();
        sb.append("模式：只读扫描，不写分区表。\n\n");
        sb.append("=== /proc/partitions ===\n");
        for (String line : partitionTable(null, false)) {
            if (line.startsWith("===") && line.contains("已挂载")) break;
            sb.append(line).append('\n');
        }
        sb.append("\n=== 块设备与文件系统 ===\n");
        sb.append("设备节点 | 大小 | 文件系统 | 卷标 | UUID\n");
        if (root) {
            RootResult b = root("blkid 2>&1");
            sb.append(b.output.trim().isEmpty() ? "blkid 没有输出；可能未安装或没有可识别签名。" : b.output.trim()).append('\n');
            RootResult l = root("lsblk -o NAME,SIZE,FSTYPE,LABEL,UUID,MOUNTPOINT 2>&1");
            if (!l.output.trim().isEmpty()) {
                sb.append("\n=== lsblk ===\n").append(l.output.trim()).append('\n');
            }
            RootResult p = root("parted -l 2>&1");
            if (!p.output.trim().isEmpty()) {
                sb.append("\n=== parted ===\n").append(p.output.trim()).append('\n');
            }
            RootResult t = root("command -v testdisk || command -v photorec || true");
            sb.append("\ntestdisk：").append(t.output.trim().isEmpty()
                    ? "未安装。可在 ExeCompat Linux 里 apt install testdisk。"
                    : t.output.trim()).append('\n');
        } else {
            sb.append("未 root：应用层读不到 blkid / parted / GPT 头，只能看到已挂载的卷。\n");
        }
        sb.append("\n=== 建议的只读排查顺序 ===\n");
        sb.append("1. 先在电脑上对整盘做只读镜像，不要在唯一一份数据上反复试验：\n"
                + "   ddrescue /dev/sdX disk.img disk.map\n"
                + "2. 用 TestDisk 打开镜像，Analyse 看分区结构，确认后再 Write。\n"
                + "3. 检查 GPT 主备头：gdisk -l disk.img；提示 backup GPT damaged 时先备份再修。\n"
                + "4. 分区恢复后先只读挂载，把数据拷到另一块盘。\n"
                + "5. 最后才考虑重建文件系统。\n\n");
        sb.append("本插件不自动执行 Write / repair，因为写错一个扇区就可能让剩余数据也丢失。\n");
        return sb.toString();
    }

    public static List<String> smartInfo(String device, boolean root) {
        List<String> out = new ArrayList<>();
        if (!root) {
            out.add("S.M.A.R.T. 需要直接读块设备，必须 root。");
            return out;
        }
        String dev = device == null || device.isEmpty() ? "/dev/block/sda" : device;
        RootResult rr = root("smartctl -a " + dev + " 2>&1");
        if (rr.output.contains("not found") || rr.output.contains("No such file")) {
            out.add("系统里没有 smartctl。可安装：apt install smartmontools");
        } else {
            out.add(rr.output.trim());
        }
        return out;
    }

    public static final class RootResult {
        public boolean ok;
        public int code = -1;
        public String output = "";
    }

    public static boolean hasRoot() {
        RootResult r = root("id");
        return r.ok && r.output.contains("uid=0");
    }

    public static RootResult root(String cmd) {
        RootResult r = new RootResult();
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            final Process fp = p;
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                BufferedReader br = null;
                try {
                    br = new BufferedReader(new InputStreamReader(fp.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                } catch (Throwable ignored) {} finally { close(br); }
            });
            reader.start();
            boolean done = p.waitFor(90, TimeUnit.SECONDS);
            if (!done) {
                p.destroy();
                r.output = "命令超时（90 秒），已终止。";
                return r;
            }
            reader.join(2000);
            r.code = p.exitValue();
            r.output = sb.toString();
            r.ok = r.code == 0;
        } catch (Throwable t) {
            r.output = "root 不可用：" + shortErr(t);
            r.ok = false;
        } finally { if (p != null) p.destroy(); }
        return r;
    }

    public static String format(boolean root, String device, String fs, String label) {
        if (!root) return "未 root：Android 应用无法对裸块设备执行 mkfs。请用系统设置里的“格式化”或 root 后再试。";
        if (device == null || !device.startsWith("/dev/block/")) return "设备路径必须以 /dev/block/ 开头";
        String base = baseBlock(device);
        for (Mount m : realMounts()) {
            if (m.source.equals(device) || baseBlock(m.source).equals(base)) {
                return "拒绝执行：" + device + " 仍挂载在 " + m.point + "，先卸载。";
            }
        }
        String cmd;
        switch (fs) {
            case "ext4": cmd = "mkfs.ext4 -F " + device; break;
            case "f2fs": cmd = "mkfs.f2fs -f " + device; break;
            case "vfat": cmd = "mkfs.vfat -F 32 " + device; break;
            case "exfat": cmd = "mkfs.exfat " + device; break;
            case "ntfs": cmd = "mkfs.ntfs -f " + device; break;
            default: return "不支持的文件系统：" + fs;
        }
        RootResult r = root(cmd + " 2>&1");
        String out = r.output + (r.ok ? "\n完成。重新插拔设备让系统重新挂载。" : "\n失败，退出码 " + r.code);
        return out;
    }

    public static String fsck(boolean root, String device) {
        if (!root) return "fsck 需要 root，并且要先卸载卷。";
        for (Mount m : realMounts()) {
            if (m.source.equals(device)) return "拒绝执行：" + device + " 仍挂载在 " + m.point + "。请先 umount。";
        }
        RootResult r = root("fsck -f -n " + device + " 2>&1");
        return r.output + (r.ok ? "\n检查完成（只读模式，未做修改）。" : "\nfsck 返回 " + r.code + "，可能发现错误。");
    }

    /** 安全删除：先覆盖再删；对闪存受磨损均衡影响，不能保证物理擦除。 */
    public static String shred(File f) {
        if (f == null || !f.isFile()) return "不是普通文件。";
        if (!f.canWrite()) return "没有写权限。";
        long len = f.length();
        try {
            java.util.Random rnd = new java.util.Random();
            byte[] buf = new byte[64 * 1024];
            for (int pass = 0; pass < 3; pass++) {
                RandomAccessFile raf = new RandomAccessFile(f, "rw");
                raf.seek(0);
                long done = 0;
                while (done < len) {
                    int n = (int) Math.min(buf.length, len - done);
                    for (int i = 0; i < n; i++) buf[i] = (byte) rnd.nextInt(255);
                    raf.write(buf, 0, n);
                    done += n;
                }
                raf.getFD().sync();
                raf.close();
            }
            boolean ok = f.delete();
            return ok ? "已覆盖 3 遍并删除。" : "覆盖完成，但删除失败。";
        } catch (Throwable t) {
            return "失败：" + shortErr(t);
        }
    }

    public static String wipeFree(File dir, int mb, Progress cb) {
        if (dir == null || !dir.isDirectory() || !dir.canWrite()) return "目录不可写。";
        long total = (long) mb * 1024L * 1024L;
        long done = 0;
        try {
            byte[] buf = new byte[1024 * 1024];
            java.util.Random rnd = new java.util.Random();
            while (done < total) {
                File f = new File(dir, ".storagelab_wipe_" + System.currentTimeMillis() + ".bin");
                FileOutputStream fos = new FileOutputStream(f);
                long fileDone = 0;
                try {
                    while (fileDone < 32L * 1024 * 1024 && done < total) {
                        int n = (int) Math.min(buf.length, Math.min(32L * 1024 * 1024 - fileDone, total - done));
                        for (int i = 0; i < n; i++) buf[i] = (byte) rnd.nextInt(255);
                        fos.write(buf, 0, n);
                        fileDone += n;
                        done += n;
                    }
                    fos.getFD().sync();
                } finally { close(fos); }
                f.delete();
                if (cb != null) cb.onProgress("已覆盖空闲空间 " + fmtBytes(done) + " / " + fmtBytes(total));
            }
            return "完成：覆盖并删除 " + fmtBytes(done) + " 的临时数据。闪存设备因磨损均衡，无法保证旧数据物理消失。";
        } catch (Throwable t) {
            return "中断：" + shortErr(t) + "，已写入 " + fmtBytes(done);
        }
    }

    public static List<File> duplicates(File root, int limit) {
        List<File> all = new ArrayList<>();
        List<File> stack = new ArrayList<>();
        stack.add(root);
        while (!stack.isEmpty()) {
            File f = stack.remove(stack.size() - 1);
            if (f.isDirectory()) {
                File[] kids = f.listFiles();
                if (kids != null) for (File k : kids) stack.add(k);
            } else if (f.isFile() && f.length() >= 5L * 1024 * 1024) all.add(f);
            if (all.size() > 4000) break;
        }
        Map<String, List<File>> bySize = new HashMap<>();
        for (File f : all) {
            String k = Long.toString(f.length());
            List<File> l = bySize.get(k);
            if (l == null) { l = new ArrayList<>(); bySize.put(k, l); }
            l.add(f);
        }
        List<File> out = new ArrayList<>();
        for (List<File> same : bySize.values()) {
            if (same.size() < 2) continue;
            Map<String, File> seen = new HashMap<>();
            for (File f : same) {
                String h = sha256(f, 1024 * 1024);
                if (seen.containsKey(h)) {
                    out.add(seen.get(h));
                    out.add(f);
                    if (out.size() >= limit) return out;
                } else seen.put(h, f);
            }
        }
        return out;
    }

    public static String humanInfo(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("设备：").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("系统：Android ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT).append('\n');
        sb.append("ABI：").append(Build.SUPPORTED_ABIS[0]).append('\n');
        sb.append("内核：").append(readOneLine("/proc/version")).append('\n');
        sb.append("内存：").append(memInfo()).append('\n');
        sb.append("root：").append(hasRoot() ? "可用" : "不可用").append('\n');
        sb.append("MANAGE_EXTERNAL_STORAGE：").append(Environment.isExternalStorageManager() ? "已授权" : "未授权").append('\n');
        sb.append('\n');
        for (Volume v : volumes(c)) {
            sb.append("— ").append(v.label).append('\n');
            sb.append("  路径：").append(v.path).append('\n');
            sb.append("  类型：").append(v.kind).append('\n');
            sb.append("  文件系统：").append(v.fs).append('\n');
            sb.append("  容量：").append(fmtBytes(v.total)).append("，可用 ").append(fmtBytes(v.free)).append('\n');
            sb.append("  设备：").append(v.device.isEmpty() ? "未公开" : v.device).append('\n');
            sb.append("  UUID：").append(v.uuid.isEmpty() ? "无" : v.uuid).append('\n');
            sb.append("  旋转：").append(v.rotational).append("，热插拔：").append(v.removableFlag).append('\n');
            sb.append("  状态：").append(v.state).append('\n');
        }
        return sb.toString();
    }

    private static String memInfo() {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/meminfo"), "UTF-8"));
            String a = br.readLine();
            String b = br.readLine();
            return (a == null ? "" : a) + " / " + (b == null ? "" : b);
        } catch (Throwable t) { return "读不到"; } finally { close(br); }
    }

    public static String readOneLine(String path) {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"));
            return br.readLine();
        } catch (Throwable t) { return null; } finally { close(br); }
    }

    public static String fmtBytes(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024L * 1024) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", b / 1024.0 / 1024.0);
        if (b < 1024L * 1024 * 1024 * 1024) return String.format(Locale.US, "%.2f GB", b / 1024.0 / 1024.0 / 1024.0);
        return String.format(Locale.US, "%.2f TB", b / 1024.0 / 1024.0 / 1024.0 / 1024.0);
    }

    public static String shortErr(Throwable t) {
        String m = t.getMessage();
        return t.getClass().getSimpleName() + (m == null ? "" : "：" + m);
    }

    public static String sha256(File f) {
        return sha256(f, Long.MAX_VALUE);
    }

    public static String sha256(File f, long maxBytes) {
        FileInputStream in = null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            in = new FileInputStream(f);
            byte[] buf = new byte[64 * 1024];
            long total = 0;
            while (total < maxBytes) {
                int n = in.read(buf);
                if (n <= 0) break;
                md.update(buf, 0, n);
                total += n;
            }
            return hex(md.digest());
        } catch (Throwable t) { return ""; } finally { close(in); }
    }

    private static String copyAndHash(File in, File out) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        FileInputStream fis = new FileInputStream(in);
        FileOutputStream fos = new FileOutputStream(out);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = fis.read(buf)) > 0) {
                fos.write(buf, 0, n);
                md.update(buf, 0, n);
            }
            fos.getFD().sync();
        } finally { close(fis); close(fos); }
        return hex(md.digest());
    }

    private static void copy(File in, File out) throws Exception {
        FileInputStream fis = new FileInputStream(in);
        FileOutputStream fos = new FileOutputStream(out);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
            fos.getFD().sync();
        } finally { close(fis); close(fos); }
    }

    private static void writeText(File f, String text) throws Exception {
        FileOutputStream fos = new FileOutputStream(f);
        try { fos.write(text.getBytes("UTF-8")); fos.getFD().sync(); }
        finally { close(fos); }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    private static void close(java.io.Closeable c) {
        try { if (c != null) c.close(); } catch (Throwable ignored) {}
    }

    public interface Progress {
        void onProgress(String text);
    }
}
