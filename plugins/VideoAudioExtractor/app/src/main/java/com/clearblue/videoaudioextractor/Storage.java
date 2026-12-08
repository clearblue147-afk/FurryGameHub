package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 专属存储目录树：
 *
 * <pre>
 * 存储根/FurryGameHub/                 ← 主目录，本软件与以后新增的 App 插件共用
 *         └── &lt;软件自身名字&gt;/          ← 每个软件一个子目录，以软件名区分
 *                 └── 日志/
 *                         ├── 日常日志/   ← 每次冷启动一个文件，记录点击操作
 *                         └── 崩溃日志/   ← 一个崩溃一个文件
 * </pre>
 *
 * 写入位置按可用性依次降级：外部存储公共目录（需要存储权限）→ 本应用外部目录 → 应用内部目录。
 */
public final class Storage {

    /** 共用主目录名。 */
    public static final String ROOT_NAME = "FurryGameHub";
    /** 指定的存储根路径：用户要求日志与导出都落在这里，不存在就创建。 */
    public static final String TARGET_PATH = "/storage/emulated/0/FurryGameHub";
    /** 日志目录名。 */
    public static final String LOG_DIR_NAME = "日志";
    /** 日常日志目录名。 */
    public static final String DAILY_DIR_NAME = "日常日志";
    /** 崩溃日志目录名。 */
    public static final String CRASH_DIR_NAME = "崩溃日志";

    private static File rootCache;
    /** 公共目录是否可写：只实测一次并缓存，避免每次取目录都在主线程建探针文件。 */
    private static Boolean publicUsable;

    private Storage() {
    }

    /** 共用主目录：存储根下的 FurryGameHub。
     *  每次都重新看公共目录是否可用，用户刚授权存储后不需要重开软件就能生效。 */
    /** 指定的存储根目录。 */
    public static File targetRoot() {
        return new File(TARGET_PATH);
    }

    /** 按指定路径把目录建出来（已存在就直接用），返回是否可用。 */
    public static boolean ensureRequestedFolder(Context c) {
        return ensure(targetRoot());
    }

    /** 当前实际使用的存储根路径（设备不让写指定路径时会回退，这里给出真实位置）。 */
    public static String activeRootPath(Context c) {
        return root(c).getAbsolutePath();
    }

    /** 是否真的落在指定的公共路径上。 */
    public static boolean usesRequestedFolder(Context c) {
        return TARGET_PATH.equals(root(c).getAbsolutePath());
    }

    public static synchronized File root(Context c) {
        if (publicUsable == null) {
            /* 先按指定路径建（不存在就创建）；设备不让写时再退到系统给出的外部目录 */
            publicUsable = ensure(targetRoot());
            if (!publicUsable) {
                File pub = publicRoot();
                publicUsable = pub != null
                        && !TARGET_PATH.equals(pub.getAbsolutePath()) && ensure(pub);
            }
        }
        if (publicUsable) {
            File pub = publicRoot();
            rootCache = pub;
            return pub;
        }
        if (rootCache != null && rootCache.isDirectory() && !isPublic(rootCache)) return rootCache;

        File ext = externalAppRoot(c);
        if (ext != null && ensure(ext)) {
            rootCache = ext;
            return ext;
        }
        rootCache = internalRoot(c);
        ensure(rootCache);
        return rootCache;
    }

    /** 重新判定公共目录是否可用（用户在设置页授权存储后调用，无需重开软件）。 */
    public static synchronized void refreshRoot() {
        publicUsable = null;
        rootCache = null;
    }

    /** 日志保留天数：日常日志超过这些天就清理，崩溃日志一直保留。 */
    public static final int LOG_KEEP_DAYS = 7;

    /** 清理过期的日常日志，返回删掉的文件数；崩溃日志不动。 */
    public static int cleanupOldLogs(Context c) {
        return cleanupOlderThan(dailyDir(c), LOG_KEEP_DAYS * 24L * 60L * 60L * 1000L);
    }

    /** 删掉目录下比 ageMs 更早的文件（按最后修改时间）。 */
    static int cleanupOlderThan(File dir, long ageMs) {
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) return 0;
        long now = System.currentTimeMillis();
        int removed = 0;
        for (File f : files) {
            if (f == null || !f.isFile()) continue;
            if (now - f.lastModified() > ageMs && f.delete()) removed++;
        }
        return removed;
    }

    /** 目录树当前是否落在外部存储的公共主目录（用户可见的 FurryGameHub）。 */
    public static boolean isPublic(File dir) {
        File pub = publicRoot();
        return dir != null && pub != null && dir.getAbsolutePath().equals(pub.getAbsolutePath());
    }

    public static boolean usesPublicRoot(Context c) {
        return isPublic(root(c));
    }

    /** 本软件在共用主目录下的子目录，按软件自身名字命名。 */
    public static File appDir(Context c) {
        return new File(root(c), appName(c));
    }

    public static File logDir(Context c) {
        return new File(appDir(c), LOG_DIR_NAME);
    }

    public static File dailyDir(Context c) {
        return new File(logDir(c), DAILY_DIR_NAME);
    }

    public static File crashDir(Context c) {
        return new File(logDir(c), CRASH_DIR_NAME);
    }

    /** 建立整棵目录树；返回是否全部就绪。 */
    public static boolean ensureTree(Context c) {
        boolean ok = ensure(root(c)) && ensure(appDir(c));
        ok = ensure(dailyDir(c)) && ok;
        ok = ensure(crashDir(c)) && ok;
        return ok;
    }

    /** 应用名（含中文），仅替换文件系统不接受的字符；以后插件各自用自己的名字。 */
    public static String appName(Context c) {
        String name;
        try {
            CharSequence label = c.getApplicationInfo().loadLabel(c.getPackageManager());
            name = label == null ? c.getPackageName() : label.toString();
        } catch (Throwable t) {
            name = c.getPackageName();
        }
        return sanitize(name);
    }

    /** 新建文件时用的时间戳。 */
    public static String stamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date());
    }

    /** 可读的时间文本。 */
    public static String readableTime() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
    }

    /** 建目录并实际验证可写（canWrite 在部分机型上不可信，这里用探针文件确认）。 */
    public static boolean ensure(File dir) {
        if (dir == null) return false;
        try {
            if (!dir.exists() && !dir.mkdirs()) return false;
            if (!dir.isDirectory()) return false;
            File probe = new File(dir, ".fgh_write_probe");
            if (!probe.exists() && !probe.createNewFile()) return false;
            probe.delete();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 向文件追加一行（日志用），失败不抛异常。 */
    public static boolean appendLine(File file, String line) {
        FileOutputStream out = null;
        OutputStreamWriter w = null;
        try {
            out = new FileOutputStream(file, true);
            w = new OutputStreamWriter(out, "UTF-8");
            w.write(line);
            w.write("\n");
            w.flush();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            close(w);
            close(out);
        }
    }

    private static void close(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (IOException ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private static File publicRoot() {
        try {
            File ext = Environment.getExternalStorageDirectory();
            return ext == null ? null : new File(ext, ROOT_NAME);
        } catch (Throwable t) {
            return null;
        }
    }

    private static File externalAppRoot(Context c) {
        try {
            File dir = c.getExternalFilesDir(null);
            return dir == null ? null : new File(dir, ROOT_NAME);
        } catch (Throwable t) {
            return null;
        }
    }

    private static File internalRoot(Context c) {
        return new File(c.getFilesDir(), ROOT_NAME);
    }

    private static String sanitize(String s) {
        String out = s.replace('/', '_').replace('\\', '_').replace(':', '_')
                .replace('*', '_').replace('?', '_').replace('"', '_')
                .replace('<', '_').replace('>', '_').replace('|', '_').trim();
        return out.length() == 0 ? ROOT_NAME : out;
    }
}