package com.inkshelf.reader;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/** 下载 APK → 校验包名/签名 → PackageInstaller 会话安装。 */
public final class ExtInstaller {
    public interface Progress { void on(String stage, int percent, String message); }
    public interface Done { void on(boolean ok, String message); }

    private static volatile boolean cancelled = false;

    private ExtInstaller() {}

    public static void cancelAll() { cancelled = true; }

    public static String sha256(byte[] b) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] h = d.digest(b);
            StringBuilder s = new StringBuilder();
            for (byte x : h) s.append(String.format(Locale.ROOT, "%02x", x));
            return s.toString();
        } catch (Throwable t) { return ""; }
    }

    public static void downloadAndInstall(final Context c, final Store.Ext e, final Progress p, final Done done) {
        cancelled = false;
        new Thread(() -> {
            File dir = new File(c.getCacheDir(), "ext");
            if (!dir.exists() && !dir.mkdirs()) { done.on(false, "无法创建下载目录"); return; }
            File apk = new File(dir, e.pkg + "-" + e.code + ".apk");
            Throwable last = null;
            String[] urls = mirrors(e.apk);
            for (int attempt = 0; attempt < urls.length; attempt++) {
                if (cancelled) { done.on(false, "已取消"); return; }
                HttpURLConnection conn = null;
                try {
                    p.on("连接", 0, "正在连接" + (attempt == 0 ? "直连" : "镜像 " + attempt) + " / " + urls.length);
                    conn = (HttpURLConnection) new URL(urls[attempt]).openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(7000); conn.setReadTimeout(14000);
                    conn.setRequestProperty("User-Agent", "InkShelf/1.0");
                    int code = conn.getResponseCode();
                    if (code != 200) throw new Exception("HTTP " + code);
                    int total = conn.getContentLength();
                    InputStream in = conn.getInputStream();
                    OutputStream out = new FileOutputStream(apk);
                    byte[] buf = new byte[8192]; long got = 0; int n;
                    while ((n = in.read(buf)) > 0) {
                        if (cancelled) { in.close(); out.close(); done.on(false, "已取消"); return; }
                        out.write(buf, 0, n); got += n;
                        if (total > 0) p.on("下载", (int)(got * 100 / total),
                                "已下载 " + (got/1024) + " KB / " + (total/1024) + " KB · " + (attempt == 0 ? "直连" : "镜像 " + attempt));
                    }
                    out.close(); in.close();
                    p.on("校验", 100, "正在校验包名与签名");
                    PackageInfo info;
                    if (Build.VERSION.SDK_INT >= 28) {
                        info = c.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),
                                PackageManager.GET_SIGNING_CERTIFICATES);
                    } else {
                        info = c.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),
                                PackageManager.GET_SIGNATURES);
                    }
                    if (info == null) throw new Exception("APK 解析失败，文件可能不完整");
                    if (!e.pkg.equals(info.packageName))
                        throw new Exception("包名不匹配：仓库写的是 " + e.pkg + "，APK 是 " + info.packageName);
                    String actual = "";
                    Signature[] sigs;
                    if (Build.VERSION.SDK_INT >= 28 && info.signingInfo != null) {
                        sigs = info.signingInfo.getApkContentsSigners();
                    } else {
                        sigs = info.signatures;
                    }
                    if (sigs != null && sigs.length > 0) actual = sha256(sigs[0].toByteArray());
                    String expected = e.fingerprint == null ? "" : e.fingerprint.replace(":", "").toLowerCase(Locale.ROOT);
                    if (expected.length() > 0 && !expected.equals(actual))
                        throw new Exception("来源不可信：签名指纹不一致\n仓库 " + expected + "\nAPK " + actual);
                    if (expected.length() == 0) p.on("提示", 100, "仓库未提供指纹，本次无法做来源强绑定");
                    conn.disconnect();
                    if (cancelled) { done.on(false, "已取消"); return; }
                    install(c, apk, e.pkg, done);
                    return;
                } catch (Throwable t) {
                    last = t;
                    if (conn != null) { try { conn.disconnect(); } catch (Throwable ignored) {} }
                    if (apk.exists()) apk.delete();
                }
            }
            String detail = last == null ? "未知错误" : (last.getMessage() == null ? last.getClass().getSimpleName() : last.getMessage());
            done.on(false, "下载/校验失败：" + detail);
        }, "ext-install").start();
    }

    /** GitHub 下载在国内经常长时间无响应；直连失败后自动尝试常见镜像。 */
    private static String[] mirrors(String url) {
        if (url == null || url.length() == 0) return new String[]{""};
        if (url.contains("github.com") || url.contains("raw.githubusercontent.com")) {
            return new String[]{
                    url,
                    "https://ghproxy.net/" + url,
                    "https://gh-proxy.com/" + url,
                    "https://ghfast.top/" + url
            };
        }
        return new String[]{url};
    }

    public static int activeSessions(Context c) {
        try { return c.getPackageManager().getPackageInstaller().getMySessions().size(); }
        catch (Throwable t) { return 0; }
    }

    /** 清掉本应用未确认的旧安装会话，避免触发 Too many active sessions。 */
    public static void abandonSessions(Context c) {
        try {
            PackageInstaller pi = c.getPackageManager().getPackageInstaller();
            for (PackageInstaller.SessionInfo info : pi.getMySessions()) {
                try { pi.abandonSession(info.getSessionId()); } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private static void install(Context c, File apk, String pkg, Done done) {
        PackageInstaller.Session session = null;
        try {
            PackageManager pm = c.getPackageManager();
            PackageInstaller pi = pm.getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
            int sid;
            try {
                sid = pi.createSession(params);
            } catch (Throwable tooMany) {
                // UID 可同时存在的安装会话有上限；清理自己遗留的未确认会话后再试一次。
                abandonSessions(c);
                sid = pi.createSession(params);
            }
            session = pi.openSession(sid);
            try (InputStream in = new java.io.FileInputStream(apk);
                 OutputStream out = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                session.fsync(out);
            } catch (Throwable t) {
                try { session.abandon(); } catch (Throwable ignored) {}
                done.on(false, "写入安装会话失败");
                return;
            }
            Intent intent = new Intent(c, InstallReceiver.class).setAction("com.inkshelf.reader.INSTALL_RESULT")
                    .putExtra("pkg", pkg);
            PendingIntent pending = PendingIntent.getBroadcast(c, 9001 + (pkg == null ? 0 : pkg.hashCode()), intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            session.commit(pending.getIntentSender());
            try { session.close(); } catch (Throwable ignored) {}
            done.on(true, "已提交安装会话，请在系统安装界面确认");
        } catch (Throwable t) {
            if (session != null) { try { session.abandon(); } catch (Throwable ignored) {} }
            String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            if (msg.contains("Too many active sessions")) {
                abandonSessions(c);
                msg = "安装会话已满，已清理旧会话，请再点一次安装";
            }
            done.on(false, "无法启动安装器：" + msg);
        }
    }
}