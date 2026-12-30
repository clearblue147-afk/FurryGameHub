package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 下载中心的后台任务表。
 *
 * 不是系统 DownloadManager：这样暂停后可以保留 .part 文件，长按任务可以重下、删任务、
 * 只删记录；进度、状态、文件名都写进 SharedPreferences，退出软件再回来还在。
 */
public final class Downloads {

    public static final int STATE_QUEUED = 0;
    public static final int STATE_RUNNING = 1;
    public static final int STATE_PAUSED = 2;
    public static final int STATE_DONE = 3;
    public static final int STATE_FAILED = 4;

    private static final String PREF = "download_center";
    public static volatile String lastDoneId = null;
    private static int runningCount = 0;
    private static final int MAX_RUNNING = 2;
    private static final String KEY = "tasks";
    private static final Map<String, Task> TASKS = new LinkedHashMap<>();
    private static boolean loaded;
    private static Context app;

    private Downloads() {
    }

    public static final class Task {
        public String id;
        public String title;
        public String sub;
        public String url;
        public String fileName;
        public String dir;
        public String pkg;
        public volatile long bytes;
        public volatile long total;
        public volatile long lastBytes;
        public volatile long lastTime;
        public volatile long speed;
        public volatile int state = STATE_QUEUED;
        public volatile String error;
        public long created;
        public long updated;

        transient volatile boolean stop;
        transient volatile int generation;
        transient Thread thread;
        transient HttpURLConnection conn;

        public int percent() {
            if (total <= 0) return state == STATE_DONE ? 100 : 0;
            int p = (int) (bytes * 100 / total);
            return Math.max(0, Math.min(100, p));
        }
    }

    public static synchronized void init(Context c) {
        if (loaded) return;
        app = c.getApplicationContext();
        SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Task t = new Task();
                t.id = o.optString("id");
                t.title = o.optString("title");
                t.sub = o.optString("sub");
                t.url = o.optString("url");
                t.fileName = o.optString("fileName");
                t.dir = o.optString("dir");
                t.pkg = o.optString("pkg");
                t.bytes = o.optLong("bytes");
                t.total = o.optLong("total");
                t.state = o.optInt("state", STATE_QUEUED);
                t.error = o.optString("error");
                t.created = o.optLong("created");
                t.updated = o.optLong("updated");
                if (t.id == null || t.id.length() == 0 || t.url == null || t.url.length() == 0) continue;
                if (t.state == STATE_RUNNING) t.state = STATE_PAUSED;
                if (t.title == null || t.title.length() == 0) t.title = t.fileName;
                TASKS.put(t.id, t);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
        loaded = true;
    }

    public static synchronized List<Task> all() {
        return new ArrayList<>(TASKS.values());
    }

    public static synchronized Task find(String id) {
        return id == null ? null : TASKS.get(id);
    }

    public static synchronized Task add(Context c, String title, String sub, String url, String pkg) {
        init(c);
        if (url == null || url.trim().length() == 0) return null;
        String clean = url.trim();
        for (Task t : TASKS.values()) {
            if (clean.equals(t.url)) {
                if (title != null && title.length() > 0) t.title = title;
                if (sub != null) t.sub = sub;
                save();
                return t;
            }
        }
        Task t = new Task();
        t.id = "d_" + System.currentTimeMillis() + "_" + Math.abs(clean.hashCode());
        t.url = clean;
        t.title = title == null || title.length() == 0 ? L10n.tr(c, "链接下载", "連結下載", "Link download") : title;
        t.sub = sub == null ? "" : sub;
        t.pkg = pkg;
        t.created = t.updated = System.currentTimeMillis();
        t.fileName = uniqueName(clean, t.id);
        t.dir = PluginInstaller.apkDir(c).getAbsolutePath();
        TASKS.put(t.id, t);
        save();
        return t;
    }

    public static void start(Context c, String id) {
        init(c);
        Task t = find(id);
        if (t == null) return;
        startTask(t);
    }

    private static synchronized void startTask(final Task t) {
        if (t.thread != null && t.thread.isAlive()) return;
        t.stop = false;
        t.error = null;
        t.state = STATE_RUNNING;
        t.updated = System.currentTimeMillis();
        AppLog.add("DOWNLOAD", "开始 " + t.title + " · " + t.url);
        if (wifiOnly(app) && !onWifi(app)) {
            t.state = STATE_PAUSED;
            t.error = L10n.tr(app, "仅 Wi-Fi 下载：当前不是 Wi-Fi", "僅 Wi-Fi 下載：目前不是 Wi-Fi", "Wi-Fi only: not on Wi-Fi");
            save();
            return;
        }
        if (runningCount >= MAX_RUNNING) {
            t.state = STATE_QUEUED;
            t.error = L10n.tr(app, "等待前面的下载完成（最多同时 2 个）", "等待前面的下載完成（最多同時 2 個）", "Waiting for earlier downloads (max 2 at once)");
            save();
            return;
        }
        runningCount++;
        final int gen = ++t.generation;
        save();
        Thread th = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    runTask(t, gen);
                } finally {
                    synchronized (Downloads.class) {
                        runningCount = Math.max(0, runningCount - 1);
                        pump();
                    }
                }
            }
        }, "fgh-download");
        t.thread = th;
        th.start();
    }

    private static long contentLength(java.net.HttpURLConnection c) {
        long n = c.getContentLength();
        if (n > 0) return n;
        try {
            String v = c.getHeaderField("Content-Length");
            if (v != null) return Long.parseLong(v.trim());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
        return 0;
    }

    private static void runTask(Task t, int gen) {
        HttpURLConnection conn = null;
        InputStream in = null;
        RandomAccessFile out = null;
        File part = partFile(app, t);
        File target = file(app, t);
        try {
            if (!Storage.ensure(part.getParentFile())) throw new IOExceptionText("无法创建下载目录");
            long startAt = part.isFile() ? part.length() : 0;
            conn = (HttpURLConnection) new URL(t.url).openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(90000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept-Encoding", "identity");
            conn.setRequestProperty("User-Agent", "FurryGameHub-Download");
            if (startAt > 0) conn.setRequestProperty("Range", "bytes=" + startAt + "-");
            int code = conn.getResponseCode();
            if (code != 200 && code != 206) throw new IOExceptionText("服务器返回 " + code);

            long total = contentLength(conn);
            if (code == 206) {
                String cr = conn.getHeaderField("Content-Range");
                if (cr != null && cr.indexOf('/') >= 0) {
                    try { total = Long.parseLong(cr.substring(cr.lastIndexOf('/') + 1).trim()); }
                    catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
                }
            } else {
                startAt = 0;
            }
            t.total = total > 0 ? total : 0;
            if (total > 0) {
                long free = 0;
                try {
                    android.os.StatFs sf = new android.os.StatFs(part.getParentFile().getAbsolutePath());
                    free = sf.getAvailableBytes();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
                if (free > 0 && total + 8L * 1024 * 1024 > free) {
                    throw new IOExceptionText("存储空间不足：还需 " + mb(total) + "，可用 " + mb(free));
                }
            }

            out = new RandomAccessFile(part, "rw");
            if (code == 206 && startAt > 0) out.seek(startAt);
            else { out.setLength(0); startAt = 0; t.bytes = 0; }

            in = conn.getInputStream();
            byte[] buf = new byte[32768];
            int n;
            long done = startAt;
            long lastSave = 0;
            while ((n = in.read(buf)) > 0) {
                if (t.stop || t.generation != gen) return;
                out.write(buf, 0, n);
                done += n;
                t.bytes = done;
                long now = System.currentTimeMillis();
                if (now - lastSave > 1000) {
                    if (t.lastTime > 0 && now > t.lastTime) {
                        t.speed = (t.bytes - t.lastBytes) * 1000L / (now - t.lastTime);
                    }
                    t.lastBytes = t.bytes;
                    t.lastTime = now;
                    t.updated = now;
                    lastSave = now;
                    save();
                }
            }
            if (t.stop || t.generation != gen) return;
            try { out.close(); } catch (Throwable ignored) { out = null; }
            close(in); in = null;
            if (target.exists() && !target.delete()) throw new IOExceptionText("无法覆盖旧文件");
            if (!part.renameTo(target)) throw new IOExceptionText("无法保存下载文件");
            t.bytes = target.length();
            t.total = t.bytes;
            t.state = STATE_DONE;
            t.updated = System.currentTimeMillis();
            AppLog.add("DOWNLOAD", "完成 " + t.title + " · " + t.bytes + " bytes");
            lastDoneId = t.id;
            Notifier.done(app, L10n.tr(app, "下载完成", "下載完成", "Download complete"),
                        t.title + (isPackage(app, t)
                                ? L10n.tr(app, " 已下载，可点击安装", " 已下載，可點擊安裝", " downloaded; tap to install")
                                : L10n.tr(app, " 已下载，可点击打开", " 已下載，可點擊開啟", " downloaded; tap to open")), t.id, isPackage(app, t));
            save();
        } catch (Throwable e) {
            if (!t.stop && t.generation == gen) {
                t.state = STATE_FAILED;
                t.error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                AppLog.add("DOWNLOAD", "失败 " + t.title + " · " + t.error);
                t.updated = System.currentTimeMillis();
                save();
            }
        } finally {
            close(in);
            try { if (out != null) out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
            t.conn = null;
            synchronized (Downloads.class) {
                if (t.generation == gen) t.thread = null;
            }
        }
    }

    public static boolean wifiOnly(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("wifi_only", false);
    }

    public static void setWifiOnly(Context c, boolean on) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean("wifi_only", on).apply();
    }

    private static boolean onWifi(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected() && ni.getType() == android.net.ConnectivityManager.TYPE_WIFI;
        } catch (Throwable t) {
            return false;
        }
    }

    public static synchronized void pause(String id) {
        Task t = find(id);
        if (t == null || t.state != STATE_RUNNING) return;
        t.stop = true;
        t.state = STATE_PAUSED;
        t.updated = System.currentTimeMillis();
        try { if (t.conn != null) t.conn.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
        save();
    }

    public static synchronized void resume(Context c, String id) {
        Task t = find(id);
        if (t == null) return;
        if (t.state == STATE_DONE) {
            install(c, t);
            return;
        }
        if (t.state == STATE_PAUSED || t.state == STATE_FAILED || t.state == STATE_QUEUED) startTask(t);
    }

    /** 长按「重新下载」：停掉旧任务，删掉 .part 和已下载文件，从 0 开始。 */
    public static void restart(Context c, final String id) {
        final Task t = find(id);
        if (t == null) return;
        final Context appCtx = c.getApplicationContext();
        t.stop = true;
        t.state = STATE_QUEUED;
        t.bytes = 0;
        t.total = 0;
        try { if (t.conn != null) t.conn.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
        /* join/删除文件都可能卡在慢存储上，不能放在 UI 线程等。 */
        new Thread(new Runnable() {
            @Override public void run() {
                Thread old = t.thread;
                if (old != null && old.isAlive()) {
                    try { old.join(800); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
                }
                File part = partFile(appCtx, t);
                File target = file(appCtx, t);
                if (part.exists()) part.delete();
                if (target.exists()) target.delete();
                synchronized (Downloads.class) {
                    t.generation++;
                    t.thread = null;
                    startTask(t);
                }
            }
        }, "fgh-download-restart").start();
    }

    /** 长按「删除任务并删除已下载内容」。 */
    public static void delete(Context c, final String id) {
        final Task t = find(id);
        if (t == null) return;
        final Context appCtx = c.getApplicationContext();
        t.stop = true;
        try { if (t.conn != null) t.conn.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
        /* 先从列表移除，文件删除放后台，避免用户点删除时主线程等 join/delete。 */
        synchronized (Downloads.class) { TASKS.remove(id); }
        save();
        new Thread(new Runnable() {
            @Override public void run() {
                Thread old = t.thread;
                if (old != null && old.isAlive()) {
                    try { old.join(800); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
                }
                File part = partFile(appCtx, t);
                File target = file(appCtx, t);
                if (part.exists()) part.delete();
                if (target.exists()) target.delete();
            }
        }, "fgh-download-delete").start();
    }

    /** 长按「只删任务记录」：保留已经下载好的文件。 */
    public static synchronized void forget(String id) {
        Task t = find(id);
        if (t == null) return;
        t.stop = true;
        try { if (t.conn != null) t.conn.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
        TASKS.remove(id);
        save();
    }

    private static File taskDir(Context c, Task t) {
        if (t != null && t.dir != null && t.dir.length() > 0) {
            File d = new File(t.dir);
            if (d.isDirectory()) return d;
        }
        return PluginInstaller.apkDir(c);
    }

    public static File file(Context c, Task t) {
        return new File(taskDir(c, t), t.fileName);
    }

    public static File partFile(Context c, Task t) {
        return new File(taskDir(c, t), t.fileName + ".part");
    }

    public static boolean install(Context c, Task t) {
        File f = file(c, t);
        if (!f.isFile() || f.length() <= 0) return false;
        if (t.pkg != null && t.pkg.length() > 0 && !PluginWare.archiveMatches(c, f, t.pkg)) return false;
        String compat = ApkCheck.reason(c, f);
        if (compat != null) {
            AppLog.add("INSTALL", "兼容检查未通过 " + t.title + " · " + compat);
            try { android.widget.Toast.makeText(c.getApplicationContext(), compat, android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
            return false;
        }
        if (t.pkg == null || t.pkg.length() == 0) {
            try {
                android.content.pm.PackageInfo pi = c.getPackageManager()
                        .getPackageArchiveInfo(f.getAbsolutePath(), 0);
                if (pi == null) return false;
            } catch (Throwable x) { return false; }
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(ApkProvider.uriFor(c, f), "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(i);
            return true;
        } catch (Throwable x) {
            return false;
        }
    }

    /**
     * 这个下载结果是不是能装的安装包。
     * 先看扩展名，再看能不能被系统解析成包信息；只有 .apk / 可解析的包才允许走「安装」，
     * 其余（md、txt、zip、mp4、jar、exe…）一律当作普通文件，按钮显示「外部打开」。
     */
    public static boolean isPackage(Context c, Task t) {
        if (t == null) return false;
        String name = t.fileName == null ? "" : t.fileName.toLowerCase(Locale.US);
        boolean apkName = name.endsWith(".apk") || name.endsWith(".apks") || name.endsWith(".xapk");
        File f = file(c, t);
        if (f.isFile() && f.length() > 0) {
            try {
                if (c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0) != null) return true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
        }
        return apkName;
    }

    /** 非安装包：用系统「打开方式」交给外部应用，MIME 交给 ApkProvider 按扩展名推断。 */
    public static boolean openExternal(Context c, Task t) {
        File f = file(c, t);
        if (!f.isFile() || f.length() <= 0) return false;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            Uri u = ApkProvider.uriForFile(c, f);
            i.setDataAndType(u, c.getContentResolver().getType(u) == null ? "*/*" : c.getContentResolver().getType(u));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(i);
            return true;
        } catch (Throwable x) {
            return false;
        }
    }

    public static void open(Activity a) {
        Intent i = new Intent(a, DownloadActivity.class);
        a.startActivity(i);
    }

    private static String speed(long bps) {
        if (bps >= 1048576) return String.format(Locale.US, "%.1f MB/s", bps / 1048576.0);
        if (bps >= 1024) return String.format(Locale.US, "%.0f KB/s", bps / 1024.0);
        return bps + " B/s";
    }

    public static String mb(long bytes) {
        if (bytes <= 0) return "0 MB";
        return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    public static synchronized boolean hasRunning() {
        for (Task t : TASKS.values()) if (t.state == STATE_RUNNING) return true;
        return false;
    }

    /** 清理安装包后调用：已完成/暂停的任务如果文件已被删除，标成失败，方便重新下载。 */
    public static synchronized void reconcileAfterCleanup(Context c) {
        init(c);
        boolean changed = false;
        for (Task t : TASKS.values()) {
            if (t.state != STATE_DONE && t.state != STATE_PAUSED) continue;
            File f = file(c, t);
            if (!f.isFile() || f.length() <= 0) {
                t.state = STATE_FAILED;
                t.bytes = 0;
                t.total = 0;
                t.error = L10n.tr(c, "文件已清理，请重新下载", "檔案已清理，請重新下載", "File cleared; download again");
                t.updated = System.currentTimeMillis();
                changed = true;
            }
        }
        if (changed) save();
    }

    public static String status(Task t) {
        if (t == null) return "";
        if (t.state == STATE_RUNNING) {
            String speed = t.speed > 0 ? " · " + speed(t.speed) : "";
            String eta = "";
            if (t.speed > 0 && t.total > t.bytes) {
                long sec = (t.total - t.bytes) / t.speed;
                eta = L10n.tr(app, " · 剩余 ", " · 剩餘 ", " · left ")
                        + (sec >= 60 ? (sec / 60) + L10n.tr(app, " 分", " 分", " min")
                        : sec + L10n.tr(app, " 秒", " 秒", " s"));
            }
            return t.total > 0
                    ? L10n.tr(app, "正在下载 ", "正在下載 ", "Downloading ") + t.percent() + "% · " + mb(t.bytes) + " / " + mb(t.total) + speed + eta
                    : L10n.tr(app, "正在下载 · ", "正在下載 · ", "Downloading · ") + mb(t.bytes) + speed;
        }
        if (t.state == STATE_PAUSED) return L10n.tr(app, "已暂停 · ", "已暫停 · ", "Paused · ") + mb(t.bytes) + L10n.tr(app, " 已下载", " 已下載", " downloaded");
        if (t.state == STATE_DONE) return L10n.tr(app, "下载完成 · ", "下載完成 · ", "Downloaded · ") + mb(t.total);
        if (t.state == STATE_FAILED) return L10n.tr(app, "下载失败", "下載失敗", "Download failed") + (t.error == null ? "" : " · " + t.error);
        return L10n.tr(app, "等待下载", "等待下載", "Waiting");
    }

    private static synchronized void pump() {
        if (runningCount >= MAX_RUNNING) return;
        for (Task t : TASKS.values()) {
            if (t.state == STATE_QUEUED && (t.thread == null || !t.thread.isAlive())) {
                startTask(t);
                if (runningCount >= MAX_RUNNING) return;
            }
        }
    }

    private static synchronized void save() {
        if (app == null) return;
        try {
            JSONArray arr = new JSONArray();
            for (Task t : TASKS.values()) {
                JSONObject o = new JSONObject();
                o.put("id", t.id);
                o.put("title", t.title);
                o.put("sub", t.sub);
                o.put("url", t.url);
                o.put("fileName", t.fileName);
                o.put("dir", t.dir);
                o.put("pkg", t.pkg);
                o.put("bytes", t.bytes);
                o.put("total", t.total);
                o.put("state", t.state);
                o.put("error", t.error);
                o.put("created", t.created);
                o.put("updated", t.updated);
                arr.put(o);
            }
            SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            sp.edit().putString(KEY, arr.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
    }

    private static String uniqueName(String url, String id) {
        String name = fileNameFromUrl(url);
        if (name == null || name.length() == 0) name = "download.apk";
        String base = name;
        String ext = "";
        int dot = base.lastIndexOf('.');
        if (dot > 0) { ext = base.substring(dot); base = base.substring(0, dot); }
        String hash = Math.abs(id.hashCode() + url.hashCode()) + "";
        String candidate = base + "-" + hash + ext;
        for (Task t : TASKS.values()) {
            if (candidate.equals(t.fileName)) candidate = base + "-" + hash + "-" + TASKS.size() + ext;
        }
        return candidate;
    }

    private static String fileNameFromUrl(String url) {
        try {
            String path = Uri.parse(url).getLastPathSegment();
            if (path == null) return "download.apk";
            path = URLDecoder.decode(path, "UTF-8");
            path = path.replace('/', '_').replace('\\', '_').replace(':', '_');
            if (path.length() > 80) path = path.substring(path.length() - 80);
            String type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    MimeTypeMap.getFileExtensionFromUrl(url));
            if (type != null && type.startsWith("application/vnd.android")) {
                if (!path.toLowerCase(Locale.ROOT).endsWith(".apk")) path += ".apk";
            }
            return path;
        } catch (Throwable t) {
            return "download.apk";
        }
    }

    private static void close(InputStream in) {
        try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Downloads"); }
    }

    private static final class IOExceptionText extends Exception {
        IOExceptionText(String m) { super(m); }
    }
}
