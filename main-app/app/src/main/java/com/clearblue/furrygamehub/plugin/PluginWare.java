package com.clearblue.furrygamehub.plugin;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 附属插件清单：每个插件都是**独立的分发包**，主软件只做三件事——进去、装上、卸掉，
 * 外加在权限管理里列出它申请了哪些权限。插件自己的数据、设置与主软件完全分开，互不读写。
 */
public final class PluginWare {

    /** 二十六个插件的签名证书 SHA-256。换签名必须同步改这里，否则下载会被拒。 */
    private static final java.util.Map<String, String> CERTS = new java.util.HashMap<>();
    static {
        CERTS.put("com.clearblue.dynamicisland",
                "046be6ef334c875a7e9870a9af08624700acb9bf167b7a2bfe6494b80ed01b54");
        CERTS.put("com.clearblue.filemanager",
                "25199e87a68dc84edd7af33c3a7771e2eef99386bd62699515bd062b17574591");
        CERTS.put("com.clearblue.videoaudioextractor",
                "7628b4fe81d421aa9618173d70f85e928830d29f9cea8b56af88ec555e80c84c");
        CERTS.put("com.clearblue.translator",
                "2631130ca7ddab56fdc8d87de8b1b7186adf040bea0ea7f93f4edfd195979949");
        CERTS.put("com.clearblue.adskip",
                "0a9e9342fb4eb30cf4df7d5acb54fbf1b78638cd880d4b18162d1bf5794d0ce6");
        CERTS.put("com.clearblue.metaldetect",
                "dba8b2d7b0f7623dd3610ab0120fec6020b9b67fe3a91a5f14f3583cdf1ab6f4");
        CERTS.put("com.clearblue.perfboost",
                "0c2a05f25cfceab1b0fb8afaf8b45c7da142525ac9485f956904e2a8adb03f1b");
        CERTS.put("com.clearblue.fakecall",
                "c7e6231d58169600875c9fcf68e052e4d060f816fae0d817014786f9a1dad45d");
        CERTS.put("com.clearblue.videowatermark",
                "b3accac70ede80b51d75053e50f56c1b2cd8b059154012187a74f66ca3c6bd71");
        CERTS.put("com.clearblue.sparkguard",
                "56573a0f5b4d559dc87b49a8ad427caa0c1e5c8ddde035a3f8d7078d668caf80");
        CERTS.put("com.clearblue.loudalarm",
                "9db5692838e9368e7a5e342d3a87a23d5b5a6709c8073db12e60d3ba4b9af92a");
        CERTS.put("com.clearblue.wifiscreen",
                "e816837e9999f5e6eb9ae03c70c41aca66a57bce177a8caccc368c3fb7d9048a");
        CERTS.put("com.clearblue.permforce",
                "25199e87a68dc84edd7af33c3a7771e2eef99386bd62699515bd062b17574591");
        CERTS.put("com.clearblue.wifiblock",
                "25199e87a68dc84edd7af33c3a7771e2eef99386bd62699515bd062b17574591");
        CERTS.put("com.clearblue.closeapp",
                "25199e87a68dc84edd7af33c3a7771e2eef99386bd62699515bd062b17574591");
        CERTS.put("com.inkshelf.reader",
                "bc53dfb83f4c4f348d094139734b22dd28f6a8dd246bbb0e68cfd0c93d7e288b");
        CERTS.put("com.clearblue.multiwindow",
                "c4649f5cfb887f9843d519f2f690239beda6e619f10097ea78664ee75fedd5ee");
        CERTS.put("com.clearblue.furrywall",
                "31b185d3a91bd8c932691f3cce5a0e44f27873a083e2ff6ab60c5a12ef5aee77");
        CERTS.put("com.clearblue.zihai",
                "6676063624d10c425ac8320deefdc812bb5f8b38e97b3febe351c7198f39c470");
        CERTS.put("com.clearblue.svgstudio",
                "b5d85ec5022c2c1fb7502e5c1d947fbcf6ffc725489b78881f9f38c0196f92bc");
        CERTS.put("com.clearblue.novelreader",
                "9cf0366ea840b9090402f9477987abd4f7fec2613716a4511e8fe41d043695a0");
        CERTS.put("com.clearblue.execompat",
                "30ea81fb54bdaae3e62f3a5b12cc98628cc5935b73496547042f522c51b837f6");
        CERTS.put("com.clearblue.execompat.x86",
                "30ea81fb54bdaae3e62f3a5b12cc98628cc5935b73496547042f522c51b837f6");
        CERTS.put("com.clearblue.storagelab",
                "25199e87a68dc84edd7af33c3a7771e2eef99386bd62699515bd062b17574591");
        CERTS.put("com.clearblue.minitools",
                "30ea81fb54bdaae3e62f3a5b12cc98628cc5935b73496547042f522c51b837f6");
        CERTS.put("com.clearblue.mcskin",
                "8bed6bf03823dfb704a3b98603b1f5b96299dbbdb5b78243454a221a8a124765");
        CERTS.put("com.clearblue.homedeck",
                "64c3e85ade64923ef6ea99279117aa43dde5e47f36ea065f91a85c25af966d46");
    }

    /** 下载地址：25 个插件走蓝奏云分享页，EXE兼容走迅雷分享页；直链仍可继续使用。 */
    /** 各插件对应的蓝奏云提取码；迅雷分享页没有提取码。 */
    private static final java.util.Map<String, String> PASSWORDS = new java.util.HashMap<>();
    static {
        PASSWORDS.put("zihai", "3bvt");
        PASSWORDS.put("perf", "cibc");
        PASSWORDS.put("minitools", "3sir");
        PASSWORDS.put("files", "7e2c");
        PASSWORDS.put("video_audio", "1txc");
        PASSWORDS.put("permforce", "51jj");
        PASSWORDS.put("novelreader", "9wjj");
        PASSWORDS.put("inkshelf", "1put");
        PASSWORDS.put("island", "35ou");
        PASSWORDS.put("adskip", "1q04");
        PASSWORDS.put("metal", "17tc");
        PASSWORDS.put("fakecall", "f6sg");
        PASSWORDS.put("spark", "ht7y");
        PASSWORDS.put("closeapp", "cj7u");
        PASSWORDS.put("wifiblock", "et9r");
        PASSWORDS.put("translator", "fs91");
        PASSWORDS.put("multiwindow", "du5j");
        PASSWORDS.put("homedeck", "3fv5");
        PASSWORDS.put("furrywall", "ct8v");
        PASSWORDS.put("storagelab", "d048");
        PASSWORDS.put("wifiscreen", "ebuo");
        PASSWORDS.put("svgstudio", "fd4e");
        PASSWORDS.put("mcskin", "db8k");
        PASSWORDS.put("loudalarm", "g3ku");
        PASSWORDS.put("video_watermark", "4bc5");
    }

    public static int ipToInt(String ip) {
        if (ip == null) return 0;
        String[] p = ip.split("\\.");
        if (p.length != 4) return 0;
        try {
            return (Integer.parseInt(p[0]) & 0xff) << 24
                    | (Integer.parseInt(p[1]) & 0xff) << 16
                    | (Integer.parseInt(p[2]) & 0xff) << 8
                    | (Integer.parseInt(p[3]) & 0xff);
        } catch (Throwable t) { return 0; }
    }

    public static String expectedCert(String pkg) {
        return CERTS.get(pkg);
    }

    /** 校验一个 APK 的包名与签名是否属于这个插件；用于安装前/自检。 */
    public static boolean archiveMatches(Context c, File apk, String pkg) {
        if (apk == null || !apk.isFile() || apk.length() <= 0 || pkg == null) return false;
        try {
            PackageInfo pi = c.getPackageManager().getPackageArchiveInfo(
                    apk.getAbsolutePath(), PackageManager.GET_SIGNATURES);
            if (pi == null || !pkg.equals(pi.packageName)) return false;
            String expected = CERTS.get(pkg);
            // 没登记证书就拒绝，不能把“未知”当成“可信”。
            if (expected == null) return false;
            if (pi.signatures == null || pi.signatures.length == 0) return false;
            return expected.equalsIgnoreCase(sha256(pi.signatures[0].toByteArray()));
        } catch (Throwable t) {
            return false;
        }
    }

    private static String sha256(byte[] data) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** 判断包名是不是本软件的插件。 */
    public static boolean isPluginPackage(String pkg) {
        if (pkg == null) return false;
        for (Item item : ALL) {
            if (item.pkg.equals(pkg)) return true;
            if (item.pkgX86 != null && item.pkgX86.equals(pkg)) return true;
        }
        return false;
    }

    /** 安装/更新成功后，清掉同包名的所有安装包与残留分片；旧版本也一并删除。 */
    public static void cleanupForPackage(Context c, String pkg) {
        if (!isPluginPackage(pkg)) return;
        File dir = VIDEO_AUDIO.apkDir(c);
        File[] files = dir.listFiles();
        if (files == null) return;
        PackageManager pm = c.getPackageManager();
        for (File f : files) {
            if (f == null || !f.isFile()) continue;
            String name = f.getName();
            if (name.endsWith(".part")) {
                f.delete();
                continue;
            }
            if (!name.endsWith(".apk")) continue;
            try {
                PackageInfo pi = pm.getPackageArchiveInfo(f.getAbsolutePath(), 0);
                if (pi != null && pkg.equals(pi.packageName)) f.delete();
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
        }
    }

    /** 插件页与详情页共用的元数据。 */
    public static final class Item {
        public final String key;
        public final String pkg;
        public final String activity;
        /** x86_64 安装包的独立包名；为空表示与 pkg 相同。两包可共存。 */
        public String pkgX86;
        /** x86_64 安装包的入口类；为空表示与 activity 相同。 */
        public String activityX86;
        public String apkUrl;
        /** x86_64 设备使用的安装包；为空表示与 apkUrl 相同。 */
        public String urlX86;
        public String apkName;
        public String apkNameX86;
        public final int iconRes;
        public final int nameRes;
        public final int descRes;
        public final int descLongRes;
        public final int featuresRes;
        /** 主软件打包时认识的最新版本；没有服务器，只能按这个值判断。 */
        public int latestCode;
        public String latestName;

        Item(String key, String pkg, String apkUrl, String apkName, int iconRes,
             int nameRes, int descRes, int descLongRes, int featuresRes,
             int latestCode, String latestName) {
            this(key, pkg, apkUrl, apkName, iconRes, nameRes, descRes, descLongRes,
                    featuresRes, latestCode, latestName, pkg + ".MainActivity");
        }

        /** 允许指定真实入口：有的插件没有 MainActivity，或入口类名与包名不同。 */
        Item(String key, String pkg, String apkUrl, String apkName, int iconRes,
             int nameRes, int descRes, int descLongRes, int featuresRes,
             int latestCode, String latestName, String activityClass) {
            this.key = key;
            this.pkg = pkg;
            this.activity = activityClass;
            this.pkgX86 = pkg;
            this.activityX86 = activityClass;
            this.apkUrl = apkUrl;
            this.apkName = apkName;
            this.urlX86 = apkUrl;
            this.apkNameX86 = apkName;
            this.iconRes = iconRes;
            this.nameRes = nameRes;
            this.descRes = descRes;
            this.descLongRes = descLongRes;
            this.featuresRes = featuresRes;
            this.latestCode = latestCode;
            this.latestName = latestName;
        }

        /** 设备是 x86_64 时改用对应安装包；普通设备仍取 ARM64 入口。 */
        public String urlForDevice() {
            boolean x86 = false;
            try {
                for (String abi : android.os.Build.SUPPORTED_ABIS) {
                    if ("x86_64".equals(abi) || "x86".equals(abi)) { x86 = true; break; }
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            if (x86 && urlX86 != null && urlX86.length() > 0) return urlX86;
            return apkUrl;
        }

        public String apkNameForDevice() {
            boolean x86 = false;
            try {
                for (String abi : android.os.Build.SUPPORTED_ABIS) {
                    if ("x86_64".equals(abi) || "x86".equals(abi)) { x86 = true; break; }
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            if (x86 && apkNameX86 != null && apkNameX86.length() > 0) return apkNameX86;
            return apkName;
        }

        /** 给 EXE兼容这类按架构分包的条目补两个下载入口。 */
        public Item abiPackages(String arm64Url, String arm64Name, String x86Url, String x86Name) {
            this.apkUrl = arm64Url;
            this.apkName = arm64Name;
            this.urlX86 = x86Url;
            this.apkNameX86 = x86Name;
            return this;
        }

        /** x86_64 安装包使用独立包名，Android 才能同时装下两个包。 */
        public Item x86Package(String pkg, String activityClass) {
            if (pkg != null && pkg.length() > 0) this.pkgX86 = pkg;
            if (activityClass != null && activityClass.length() > 0) this.activityX86 = activityClass;
            return this;
        }

        public String pkgForDevice() {
            return deviceX86() && pkgX86 != null && pkgX86.length() > 0 ? pkgX86 : pkg;
        }

        public String activityForDevice() {
            return deviceX86() && activityX86 != null && activityX86.length() > 0 ? activityX86 : activity;
        }

        public boolean deviceX86() {
            try {
                for (String abi : android.os.Build.SUPPORTED_ABIS) {
                    if ("x86_64".equals(abi) || "x86".equals(abi)) return true;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            return false;
        }

        public String name(Context c) {
            return c.getString(nameRes);
        }

        /** 有密码的插件走蓝奏云网页；直链插件仍由主软件直接下载。 */
        public String password() {
            return PASSWORDS.get(key);
        }

        public boolean needsPassword() {
            return password() != null;
        }

        /** 直链：不经过蓝奏云/迅雷分享页，主软件可以直接下载 APK。 */
        public boolean isDirect() {
            return !isWebOnly();
        }

        /** 网盘分享页（迅雷等）：没有直链文件，只能打开页面让用户自己保存。 */
        public boolean isWebOnly() {
            if (apkUrl == null) return false;
            // CDN 直链不一定带 .apk 后缀，别把它误判成分享页，否则会跳浏览器而不是下载
            if (apkUrl.contains("doubaocdn.com")) return false;
            if (apkUrl.endsWith(".apk")) return false;
            return apkUrl.contains("xunlei") || apkUrl.contains("lanzou") || apkUrl.contains("pan.");
        }

        public File previousFile(Context c) {
            return new File(apkDir(c), apkNameForDevice() + ".prev");
        }

        /** 安装上一次保留的旧安装包（只做本地回滚，仍校验包名与签名）。 */
        public boolean installPrevious(Context c) {
            File prev = previousFile(c);
            if (!archiveMatches(c, prev, pkgForDevice())) return false;
            try {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(ApkProvider.uriFor(c, prev), "application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                c.startActivity(i);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        public Intent installIntent(Context c) {
            File apk = apkFile(c);
            if (!apk.isFile() || apk.length() == 0) return null;
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(ApkProvider.uriFor(c, apk), "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            return i;
        }

        /** 安装包在共享目录里的存放目录（两个插件共用同一个目录，按各自文件名区分）。 */
        public File apkDir(Context c) {
            return new File(Storage.root(c), PluginInstaller.APK_DIR);
        }

        public File apkFile(Context c) {
            return new File(apkDir(c), apkNameForDevice());
        }

        public boolean hasDownloaded(Context c) {
            File apk = apkFile(c);
            if (!apk.isFile() || apk.length() <= 0) return false;
            try {
                return c.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), 0) != null;
            } catch (Throwable t) {
                return false;
            }
        }

        /** 下载进度回调；在后台线程触发，UI 请自行切主线程。 */
        public interface DownloadProgress {
            void onProgress(int percent, long downloaded, long total);
        }

        /** 从发布地址下载安装包。**会阻塞**，请在后台线程调用。 */
        public File download(Context c) { return download(c, null); }

        public File download(Context c, DownloadProgress progress) {
            File dir = apkDir(c);
            if (!Storage.ensure(dir)) return null;
            if (!networkOk(c)) return null;
            try {
                android.os.StatFs st = new android.os.StatFs(dir.getAbsolutePath());
                if (st.getAvailableBytes() < 20L * 1024 * 1024) return null;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            File target = apkFile(c);
            File part = new File(dir, apkNameForDevice() + "-" + latestCode + ".part");
            HttpURLConnection conn = null;
            InputStream in = null;
            OutputStream out = null;
            try {
                URL url = new URL(urlForDevice());
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(90000);
                conn.setRequestProperty("Accept-Encoding", "identity");
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "FurryGameHub");
                long existing = part.isFile() ? part.length() : 0;
                if (existing > 0) conn.setRequestProperty("Range", "bytes=" + existing + "-");
                conn.connect();
                int code = conn.getResponseCode();
                if (code == 416 && part.isFile() && part.length() > 0) {
                    if (target.exists() && !target.delete()) return null;
                    return part.renameTo(target) ? target : null;
                }
                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) return null;
                if (code == HttpURLConnection.HTTP_OK) existing = 0;
                long size = conn.getContentLength();
                if (size <= 0) {
                    String cl = conn.getHeaderField("Content-Length");
                    if (cl != null) try { size = Long.parseLong(cl.trim()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
                }
                final long totalSize = existing + Math.max(0, size);
                if (size > 0) {
                    try {
                        android.os.StatFs st = new android.os.StatFs(dir.getAbsolutePath());
                        if (st.getAvailableBytes() < size + 8L * 1024 * 1024) return null;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
                }
                in = conn.getInputStream();
                out = new FileOutputStream(part, existing > 0);
                byte[] buf = new byte[32768];
                int n;
                long total = existing;
                int lastPct = -1;
                long lastAt = 0;
                IslandProgress.send(c, "下载 " + apkNameForDevice(), 0);
                if (progress != null) progress.onProgress(0, total, totalSize);
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    total += n;
                    if (totalSize > 0) {
                        int pct = (int) Math.min(99, total * 100 / totalSize);
                        long now = System.currentTimeMillis();
                        if (pct >= lastPct + 2 || now - lastAt > 800) {
                            lastPct = pct; lastAt = now;
                            IslandProgress.send(c, "下载 " + apkNameForDevice(), pct);
                            if (progress != null) progress.onProgress(pct, total, totalSize);
                        }
                    }
                }
                if (totalSize > 0 && total != totalSize) return null;
                IslandProgress.send(c, "下载完成", -1);
                if (progress != null) progress.onProgress(100, total, totalSize > 0 ? totalSize : total);
                out.flush();
                if (total <= 0) return null;
                close(out);
                out = null;

                if (target.exists() && !target.delete()) return null;
                if (!part.renameTo(target)) return null;
                if (c.getPackageManager().getPackageArchiveInfo(target.getAbsolutePath(), 0) == null) {
                    target.delete();
                    return null;
                }
                // 包能解析不代表是我们签的那个包，证书指纹对不上就删掉
                if (!certOk(c, target, pkgForDevice())) {
                    target.delete();
                    return null;
                }
                return target;
            } catch (Throwable t) {
                return null;
            } finally {
                close(out);
                close(in);
                if (conn != null) conn.disconnect();
                // 失败时保留 .part，下次点击安装会从断点续传；成功后 part 已改名为 target。
            }
        }

        /** 每个插件只认自己的签名证书，CDN 被换包也装不进去。 */
        private static boolean certOk(Context c, File apk, String pkg) {
            String CERT_SHA256 = CERTS.get(pkg);
            if (CERT_SHA256 == null) return false;
            try {
                android.content.pm.PackageManager pm = c.getPackageManager();
                android.content.pm.PackageInfo pi;
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    pi = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                            android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);
                    if (pi == null || pi.signingInfo == null) return false;
                    android.content.pm.Signature[] sigs = pi.signingInfo.getApkContentsSigners();
                    for (android.content.pm.Signature sig : sigs) {
                        if (CERT_SHA256.equals(sha256(sig.toByteArray()))) return true;
                    }
                    return false;
                }
                pi = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                        android.content.pm.PackageManager.GET_SIGNATURES);
                if (pi == null || pi.signatures == null) return false;
                for (android.content.pm.Signature sig : pi.signatures) {
                    if (CERT_SHA256.equals(sha256(sig.toByteArray()))) return true;
                }
                return false;
            } catch (Throwable t) {
                return false;
            }
        }

        private static String sha256(byte[] data) {
            try {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] d = md.digest(data);
                StringBuilder b = new StringBuilder();
                for (byte x : d) b.append(String.format(java.util.Locale.US, "%02x", x));
                return b.toString();
            } catch (Throwable t) {
                return "";
            }
        }

        private static boolean networkOk(Context c) {
            try {
                android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                        c.getSystemService(Context.CONNECTIVITY_SERVICE);
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    android.net.Network n = cm.getActiveNetwork();
                    android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                    return nc != null && nc.hasCapability(
                            android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
                }
                android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
                return ni != null && ni.isConnected();
            } catch (Throwable t) {
                return true;
            }
        }

        /** 版本与权限：优先读已装版本，其次读本地留下的安装包。 */
        public PackageInfo info(Context c) {
            PackageManager pm = c.getPackageManager();
            try {
                return pm.getPackageInfo(pkgForDevice(), PackageManager.GET_PERMISSIONS);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            File apk = apkFile(c);
            if (!apk.isFile()) return null;
            try {
                return pm.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_PERMISSIONS);
            } catch (Throwable t) {
                return null;
            }
        }

        public boolean isInstalled(Context c) {
            PackageManager pm = c.getPackageManager();
            try {
                pm.getPackageInfo(pkgForDevice(), 0);
                return true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            try {
                List<PackageInfo> list = pm.getInstalledPackages(
                        android.os.Build.VERSION.SDK_INT >= 24
                                ? PackageManager.MATCH_DISABLED_COMPONENTS : 0);
                for (int i = 0; i < list.size(); i++) {
                    if (pkgForDevice().equals(list.get(i).packageName)) return true;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            return false;
        }

        /** 主软件里点进去：显式指定组件，插件没有桌面图标也能开。 */
        public boolean open(Context c) {
            final String pkg = pkgForDevice();
            final String activity = activityForDevice();
            // 先走显式组件；部分系统/ROM 会拦截显式启动，再退回系统启动入口。
            try {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.setComponent(new ComponentName(pkg, activity));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                i.putExtra("fgh_lang", LocaleHelper.language(c));
                c.startActivity(i);
                Recent.add(c, name(c), "plugin", 0);
                return true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            try {
                Intent launch = c.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    launch.putExtra("fgh_lang", LocaleHelper.language(c));
                    c.startActivity(launch);
                    Recent.add(c, name(c), "plugin", 0);
                    return true;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            // 没有 LAUNCHER 的插件：用包名 + MAIN + DEFAULT 再解析一次。
            try {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.setPackage(pkg);
                i.addCategory(Intent.CATEGORY_DEFAULT);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                i.putExtra("fgh_lang", LocaleHelper.language(c));
                c.startActivity(i);
                Recent.add(c, name(c), "plugin", 0);
                return true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            try {
                Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
                if (i == null) {
                    i = new Intent(Intent.ACTION_MAIN);
                    i.setPackage(pkg);
                    i.addCategory(Intent.CATEGORY_LAUNCHER);
                }
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                i.putExtra("fgh_lang", LocaleHelper.language(c));
                c.startActivity(i);
                return true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            return false;
        }

        /** 卸载：交给系统卸载界面，用户还要在系统提示里确认一次。 */
        public boolean uninstall(Context c) {
            String pkg = pkgForDevice();
            try {
                Intent i = new Intent(Intent.ACTION_DELETE);
                i.setData(Uri.parse("package:" + pkg));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        /** 批量更新复用本地包前先核对一次证书，避免把残留的旧包当新包安装。 */
        public boolean verifyApk(Context c, File apk) {
            return certOk(c, apk, pkgForDevice());
        }

        /** 已经下载过本地安装包时直接复用，避免用户看到「未安装」又被重新下载一遍。 */
        public boolean installDownloaded(Context c) {
            File apk = apkFile(c);
            if (!archiveMatches(c, apk, pkgForDevice())) return false;
            return installViaSystem(c);
        }

        public boolean installViaSystem(Context c) {
            Intent i = installIntent(c);
            if (i == null) return false;
            try {
                c.startActivity(i);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        /** 下载 → 显示真实进度 → 唤起系统安装界面。 */
        public void downloadThenInstall(final Activity a) {
            if (!isDirect()) {
                WebSheet.showWebWithPassword(a, Palette.of(a), name(a), apkUrl, password());
                return;
            }
            /* 下载过但还没点系统安装时，直接复用本地包，别让用户以为“没下载”又下一遍。 */
            if (hasDownloaded(a)) {
                try {
                    PackageInfo local = a.getPackageManager().getPackageArchiveInfo(
                            apkFile(a).getAbsolutePath(), 0);
                    if (local != null && local.versionCode >= latestCode && installDownloaded(a)) {
                        Toast.makeText(a, a.getString(R.string.plugin_install_downloaded),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
            }
            final Palette p = Palette.of(a);
            LinearLayout body = Sheet.body(a, p);
            body.addView(Sheet.title(a, p, L10n.tr(a, "正在下载 ", "正在下載 ", "Downloading ") + apkName));
            LinearLayout stRow = Ui.row(a);
            stRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
            Spin stSpin = new Spin(a, Spin.colorOf(a, p), 2.4f);
            stRow.addView(stSpin, new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16)));
            final TextView status = Ui.tv(a, "0%  ·  " + L10n.tr(a, "正在连接", "正在連線", "Connecting"), 13, p.textSub);
            status.setPadding(Ui.dp(a, 9), 0, 0, 0);
            stRow.addView(status, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            body.addView(stRow);
            final ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(0);
            bar.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
            body.addView(bar);
            body.addView(Sheet.note(a, p,
                    L10n.tr(a, "文件较大时会慢一些；下载完成后会自动打开系统安装界面。下载期间请保持网络连接。", "檔案較大時會慢一些；下載完成後會自動開啟系統安裝介面。下載期間請保持網路連線。", "Large files take longer; the system installer opens when done. Keep the network connected.")));
            final Dialog dialog = Sheet.show(a, p, body);
            dialog.setCanceledOnTouchOutside(false);
            final Context app = a.getApplicationContext();
            final Handler ui = new Handler(Looper.getMainLooper());
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final File apk = download(app, new DownloadProgress() {
                        @Override public void onProgress(final int percent, final long done, final long total) {
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    if (a.isFinishing()) return;
                                    bar.setProgress(Math.max(0, Math.min(100, percent)));
                                    if (total > 0) {
                                        status.setText(percent + "%  ·  " + mb(done) + " / " + mb(total));
                                    } else {
                                        status.setText(percent + "%  ·  " + mb(done));
                                    }
                                }
                            });
                        }
                    });
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (a.isFinishing()) return;
                            try { dialog.dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
                            if (apk == null || !apk.isFile()) {
                                Toast.makeText(a, R.string.plugin_download_failed, Toast.LENGTH_LONG).show();
                                return;
                            }
                            try {
                                PackageInfo pi = a.getPackageManager().getPackageArchiveInfo(
                                        apk.getAbsolutePath(), 0);
                                if (pi == null || pi.versionCode < latestCode) {
                                    apk.delete();
                                    Toast.makeText(a, R.string.plugin_download_failed, Toast.LENGTH_LONG).show();
                                    return;
                                }
                            } catch (Throwable ignored) {
                                apk.delete();
                                Toast.makeText(a, R.string.plugin_download_failed, Toast.LENGTH_LONG).show();
                                return;
                            }
                            Toast.makeText(a, R.string.plugin_download_done, Toast.LENGTH_LONG).show();
                            if (!installViaSystem(a)) {
                                Toast.makeText(a, R.string.plugin_install_failed, Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                }
            }, "plugin-download").start();
        }

        private static String mb(long bytes) {
            if (bytes <= 0) return "0 MB";
            return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
        }
    }

    private static void close(Object closeable) {
        if (closeable == null) return;
        try {
            if (closeable instanceof java.io.Closeable) {
                ((java.io.Closeable) closeable).close();
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginWare"); }
    }

    /** Furry 动态壁纸：独立薄荷插件，公开图源，无作者服务器。 */
    public static final Item FURRY_WALL = new Item(
            "furrywall",
            "com.clearblue.furrywall",
            "https://wwanx.lanzout.com/iB1ZA4juy17g",
            "FurryWall.apk",
            R.drawable.ic_plugin_furrywall,
            R.string.plugin17_name,
            R.string.plugin17_desc,
            R.string.plugin17_desc_long,
            R.string.plugin17_features_body,
            21, "1.5.0020");

    /** 多窗工坊：Shizuku 驱动的自由窗口编排，自定义网格/比例，窗口可拖成浮窗。 */
    public static final Item MULTI_WINDOW = new Item(
            "multiwindow",
            "com.clearblue.multiwindow",
            "https://wwanx.lanzout.com/iFvJA4juy19i",
            "MultiWindow.apk",
            R.drawable.ic_plugin_multiwindow,
            R.string.plugin18_name,
            R.string.plugin18_desc,
            R.string.plugin18_desc_long,
            R.string.plugin18_features_body, 9, "1.5.0008");

    /** 字海：离线汉字/繁体/民族文字/乡音查阅，独立排版，零敏感权限。 */
    public static final Item ZI_HAI = new Item(
            "zihai",
            "com.clearblue.zihai",
            "https://wwanx.lanzout.com/i17iK4juy55i",
            "ZiHai.apk",
            R.drawable.ic_plugin_zihai,
            R.string.plugin19_name,
            R.string.plugin19_desc,
            R.string.plugin19_desc_long,
            R.string.plugin19_features_body, 18, "1.5.0017");

    /** 视频音频提取器：1.1 的新包地址。 */
    public static final Item VIDEO_AUDIO = new Item(
            "video_audio",
            "com.clearblue.videoaudioextractor",
            "https://wwanx.lanzout.com/ijqL04juy2lg",
            "VideoAudioExtractor.apk",
            R.drawable.ic_plugin_audio,
            R.string.plugin_name,
            R.string.plugin_desc,
            R.string.plugin_desc_long,
            R.string.plugin_features_body, 14, "1.5.0012");

    /** 文件管理：主软件里第二个独立插件。 */
    public static final Item FILES = new Item(
            "files",
            "com.clearblue.filemanager",
            "https://wwanx.lanzout.com/iCkG54juy2sd",
            "FileManager.apk",
            R.drawable.ic_plugin_files,
            R.string.plugin2_name,
            R.string.plugin2_desc,
            R.string.plugin2_desc_long,
            R.string.plugin2_features_body, 21, "1.5.0017");

    /** 灵动岛：第三个独立插件，顶部悬浮的实时信息胶囊。 */
    public static final Item ISLAND = new Item(
            "island",
            "com.clearblue.dynamicisland",
            "https://wwanx.lanzout.com/iaRpI4juy2af",
            "DynamicIsland.apk",
            R.drawable.ic_plugin_island,
            R.string.plugin3_name,
            R.string.plugin3_desc,
            R.string.plugin3_desc_long,
            R.string.plugin3_features_body, 45, "1.5.0040");

    /** 各种语言翻译：第四个独立插件，联网 64 通道 + 离线模型。 */
    public static final Item TRANSLATOR = new Item(
            "translator",
            "com.clearblue.translator",
            "https://wwanx.lanzout.com/if9oB4juy20f",
            "Translator.apk",
            R.drawable.ic_plugin_translator,
            R.string.plugin4_name,
            R.string.plugin4_desc,
            R.string.plugin4_desc_long,
            R.string.plugin4_features_body, 36, "1.5.0032");

    /** 金属探测：第六个独立插件，真实磁力计。 */
    public static final Item METAL = new Item(
            "metal",
            "com.clearblue.metaldetect",
            "https://wwanx.lanzout.com/ildqq4juy26b",
            "MetalDetect.apk",
            R.drawable.ic_plugin_metal,
            R.string.plugin6_name,
            R.string.plugin6_desc,
            R.string.plugin6_desc_long,
            R.string.plugin6_features_body, 15, "1.5.0012");

    /** 性能提升：第五个独立插件，四种模式 + 品牌专属页。 */
    public static final Item PERF = new Item(
            "perf",
            "com.clearblue.perfboost",
            "https://wwanx.lanzout.com/iZNgp4juy2vg",
            "PerformanceBoost.apk",
            R.drawable.ic_plugin_perf,
            R.string.plugin5_name,
            R.string.plugin5_desc,
            R.string.plugin5_desc_long,
            R.string.plugin5_features_body, 29, "1.5.0026");

    /** 假来电：第七个独立插件。 */
    public static final Item FAKE_CALL = new Item(
            "fakecall",
            "com.clearblue.fakecall",
            "https://wwanx.lanzout.com/idZZe4juy25a",
            "FakeCall.apk",
            R.drawable.ic_plugin_fakecall,
            R.string.plugin7_name,
            R.string.plugin7_desc,
            R.string.plugin7_desc_long,
            R.string.plugin7_features_body, 20, "1.5.0017");

    /** 视频水印摩尔纹保护：第八个独立插件。 */
    public static final Item VIDEO_WATERMARK = new Item(
            "video_watermark",
            "com.clearblue.videowatermark",
            "https://wwanx.lanzout.com/iO4Ox4juy2kf",
            "VideoWatermark.apk",
            R.drawable.ic_plugin_videowatermark,
            R.string.plugin8_name,
            R.string.plugin8_desc,
            R.string.plugin8_desc_long,
            R.string.plugin8_features_body, 26, "1.5.0023");

    /** 火花续期：第九个独立插件，先做抖音，QQ 规则同时预置。 */
    public static final Item SPARK = new Item(
            "spark",
            "com.clearblue.sparkguard",
            "https://wwanx.lanzout.com/iodLr4juy23i",
            "SparkGuard.apk",
            R.drawable.ic_plugin_spark,
            R.string.plugin9_name,
            R.string.plugin9_desc,
            R.string.plugin9_desc_long,
            R.string.plugin9_features_body, 18, "1.5.0015");

    /** 真“闹”钟：第十个独立插件，到点拉满音量、全屏、强震。 */
   public static final Item LOUD_ALARM = new Item(
            "loudalarm",
            "com.clearblue.loudalarm",
            "https://wwanx.lanzout.com/iOufZ4juy2wh",
            "LoudAlarm.apk",
            R.drawable.ic_plugin_alarm,
            R.string.plugin10_name,
            R.string.plugin10_desc,
            R.string.plugin10_desc_long,
            R.string.plugin10_features_body, 14, "1.5.0011");

    /** WIFI 共享屏幕：局域网屏幕共享与控制；带扫码加入、浏览器逐帧观看、同网段识别修正。电脑端 1.5.0005 https://aka.doubaocdn.com/s/8IMy5C2nJY（Java 8+ 可跑）。 */
    public static final Item WIFI_SCREEN = new Item(
            "wifiscreen",
            "com.clearblue.wifiscreen",
            "https://wwanx.lanzout.com/iNFjO4juy14d",
            "WifiScreen.apk",
            R.drawable.ic_plugin_wifiscreen,
            R.string.plugin11_name,
            R.string.plugin11_desc,
            R.string.plugin11_desc_long,
            R.string.plugin11_features_body, 11, "1.5.0008");

    /** 强制赋予权限：Shizuku + AppOps，全部应用/权限/忽略与拒绝记录。 */
    public static final Item PERM_FORCE = new Item(
            "permforce",
            "com.clearblue.permforce",
            "https://wwanx.lanzout.com/iAOpy4juy2id",
            "PermissionForce.apk",
            R.drawable.ic_plugin_permforce,
            R.string.plugin12_name,
            R.string.plugin12_desc,
            R.string.plugin12_desc_long,
            R.string.plugin12_features_body, 12, "1.5.0009");

    /** 关闭应用：用 Shizuku 直接暂停任意应用的全部行为，可在插件内恢复。 */
    public static final Item CLOSE_APP = new Item(
            "closeapp",
            "com.clearblue.closeapp",
            "https://wwanx.lanzout.com/iOFQV4juy22h",
            "CloseApp.apk",
            R.drawable.ic_plugin_closeapp,
            R.string.plugin14_name,
            R.string.plugin14_desc,
            R.string.plugin14_desc_long,
            R.string.plugin14_features_body, 18, "1.5.0016");

    /** 关闭 WIFI 权限：按应用断网，WiFi/流量都无法联网。 */
    public static final Item WIFI_BLOCK = new Item(
            "wifiblock",
            "com.clearblue.wifiblock",
            "https://wwanx.lanzout.com/iWVPP4juy21g",
            "WifiBlock.apk",
            R.drawable.ic_plugin_wifiblock,
            R.string.plugin13_name,
            R.string.plugin13_desc,
            R.string.plugin13_desc_long,
            R.string.plugin13_features_body, 13, "1.5.0010");

    /** 开屏广告拦截：本地 VPN 在 DNS 阶段直接拦掉广告域名，广告不渲染。 */
    public static final Item AD_SKIP = new Item(
            "adskip",
            "com.clearblue.adskip",
            "https://wwanx.lanzout.com/i7SY54juy29e",
            "AdSkip.apk",
            R.drawable.ic_plugin_adskip,
            R.string.plugin15_name,
            R.string.plugin15_desc,
            R.string.plugin15_desc_long,
            R.string.plugin15_features_body, 19, "1.5.0017");

    /** 墨阁：独立漫画阅读插件，不内置内容，只做本地导入与仓库入口。 */
    public static final Item INKSHELF = new Item(
            "inkshelf",
            "com.inkshelf.reader",
            "https://wwanx.lanzout.com/it5NM4juy2gb",
            "InkShelf.apk",
            R.drawable.ic_plugin_inkshelf,
            R.string.plugin16_name,
            R.string.plugin16_desc,
            R.string.plugin16_desc_long,
            R.string.plugin16_features_body, 45, "1.5.0037");

    /** SVG 工坊：图片打底、SVG 叠加、吸管取色、缩放预览、完整导出。 */
    public static final Item SVG_STUDIO = new Item(
            "svgstudio",
            "com.clearblue.svgstudio",
            "https://wwanx.lanzout.com/im1tq4juy13c",
            "SvgStudio.apk",
            R.drawable.ic_plugin_svgstudio,
            R.string.plugin20_name,
            R.string.plugin20_desc,
            R.string.plugin20_desc_long,
            R.string.plugin20_features_body, 16, "1.5.0015");

    /** 墨卷：本地 ZIP 文字小说阅读器，另带多来源在线书库。 */
    public static final Item NOVEL_READER = new Item(
            "novelreader",
            "com.clearblue.novelreader",
            "https://wwanx.lanzout.com/iYReo4juy2hc",
            "NovelReader.apk",
            R.drawable.ic_plugin_novelreader,
            R.string.plugin21_name,
            R.string.plugin21_desc,
            R.string.plugin21_desc_long,
            R.string.plugin21_features_body, 22, "1.5.0021");

    /** EXE兼容：本地 Wine + Box64 运行 Windows EXE，入口在 com.winlator.execompat。 */
    public static final Item EXE_COMPAT = new Item(
            "execompat",
            "com.clearblue.execompat",
            "https://pan.xunlei.com/s/VP8wLtHP5gb0QHzN4mxlB-TFA1?pwd=kdeh#",
            "EXE兼容ARM64_ExeCompat_1.5.0079.apk",
            R.drawable.ic_plugin_execompat,
            R.string.plugin22_name,
            R.string.plugin22_desc,
            R.string.plugin22_desc_long,
            R.string.plugin22_features_body,
            79, "1.5.0079",
            "com.winlator.execompat.SystemChooserActivity").abiPackages(
            "https://pan.xunlei.com/s/VP8wLtHP5gb0QHzN4mxlB-TFA1?pwd=kdeh#", "EXE兼容ARM64_ExeCompat_1.5.0079.apk",
            "https://pan.xunlei.com/s/VP8wLoLFH9npLRukOSFBSP2hA1?pwd=vahi#", "EXE兼容x86_64_ExeCompat_1.5.0079.apk")
            .x86Package("com.clearblue.execompat.x86", "com.winlator.execompat.SystemChooserActivity");

    /** 小功能：一页上百个离线小工具，按类别分开。 */
    public static final Item MINI_TOOLS = new Item(
            "minitools",
            "com.clearblue.minitools",
            "https://wwanx.lanzout.com/iuP9q4juy2te",
            "MiniTools.apk",
            R.drawable.ic_plugin_minitools,
            R.string.plugin23_name,
            R.string.plugin23_desc,
            R.string.plugin23_desc_long,
            R.string.plugin23_features_body,
            12, "1.5.0012");

    /** MC 皮肤工坊：我的世界皮肤编辑器，左侧 3D 预览、右侧像素绘制。 */
    public static final Item MC_SKIN = new Item(
            "mcskin",
            "com.clearblue.mcskin",
            "https://wwanx.lanzout.com/i3JWv4juy12b",
            "MCSkinStudio.apk",
            R.drawable.ic_plugin_mcskin,
            R.string.plugin24_name,
            R.string.plugin24_desc,
            R.string.plugin24_desc_long,
            R.string.plugin24_features_body,
            12, "1.5.0012");

    /** 独立桌面：真 HOME 桌面，三个固定入口，参数拖动即时生效。 */
    /** 存储实验室：读取外接盘、测速、容量、备份恢复、底层维护。 */
    public static final Item STORAGE_LAB = new Item(
            "storagelab",
            "com.clearblue.storagelab",
            "https://wwanx.lanzout.com/iiALF4juy16f",
            "StorageManager.apk",
            R.drawable.ic_plugin_storagelab,
            R.string.plugin26_name,
            R.string.plugin26_desc,
            R.string.plugin26_desc_long,
            R.string.plugin26_features_body,
            9, "1.5.0009",
            "com.clearblue.storagelab.DiskLabActivity");

    public static final Item HOME_DECK = new Item(
            "homedeck",
            "com.clearblue.homedeck",
            "https://wwanx.lanzout.com/iBdnQ4juy18h",
            "HomeDeck.apk",
            R.drawable.ic_plugin_homedeck,
            R.string.plugin25_name,
            R.string.plugin25_desc,
            R.string.plugin25_desc_long,
            R.string.plugin25_features_body,
            36, "1.5.0036",
            "com.clearblue.homedeck.ShortcutActivity");

    public static final List<Item> ALL = new ArrayList<Item>();

    static {
        ALL.add(VIDEO_AUDIO);
        ALL.add(FILES);
        ALL.add(ISLAND);
        ALL.add(TRANSLATOR);
        ALL.add(PERF);
        ALL.add(METAL);
        ALL.add(FAKE_CALL);
        ALL.add(VIDEO_WATERMARK);
        ALL.add(SPARK);
        ALL.add(LOUD_ALARM);
        ALL.add(WIFI_SCREEN);
        ALL.add(PERM_FORCE);
        ALL.add(WIFI_BLOCK);
        ALL.add(CLOSE_APP);
        ALL.add(AD_SKIP);
        ALL.add(INKSHELF);
        ALL.add(FURRY_WALL);
        ALL.add(MULTI_WINDOW);
        ALL.add(ZI_HAI);
        ALL.add(SVG_STUDIO);
        ALL.add(NOVEL_READER);
        ALL.add(EXE_COMPAT);
        ALL.add(MINI_TOOLS);
        ALL.add(MC_SKIN);
        ALL.add(HOME_DECK);
        ALL.add(STORAGE_LAB);
        applyGeneratedVersions();
    }

    /** 构建时从各插件 build.gradle 生成，禁止主软件手写版本号后再忘记同步。 */
    private static void applyGeneratedVersions() {
        for (Object[] row : PluginVersions.ALL) {
            String pkg = (String) row[0];
            int code = (Integer) row[1];
            String name = (String) row[2];
            for (Item item : ALL) {
                if (item.pkg.equals(pkg)) {
                    item.latestCode = code;
                    item.latestName = name;
                }
            }
        }
    }

    private PluginWare() {
    }

    public static List<Item> all() {
        return ALL;
    }

    /** 按下标取插件（详情页与插件页共用同一下标顺序）。 */
    public static Item at(int index) {
        if (index < 0 || index >= ALL.size()) return ALL.get(0);
        return ALL.get(index);
    }

    public static Item byKey(String key) {
        for (Item i : ALL) {
            if (i.key.equals(key)) return i;
        }
        return ALL.get(0);
    }
}
