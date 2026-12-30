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
import android.app.AppOpsManager;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * 插件自检与修复。不是“再弹一个失败提示”，而是把安装、签名、入口、权限、
 * 安装包和下载链接逐项查清楚，并给出可以直接处理的入口。
 */
public final class PluginDoctor {

    private PluginDoctor() {
    }

    public static void show(final Activity a, final Palette p, final PluginWare.Item ware) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, ware.name(a) + " · " + L10n.tr(a, "自检", "自檢", "self-check")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "逐项检查安装、签名、入口、权限和安装包。红色项可以直接点进去处理。", "逐項檢查安裝、簽名、入口、權限和安裝包。紅色項可以直接點進去處理。", "Checks installation, signature, entry, permissions and package. Red items can be tapped to fix.")));

        PackageInfo pi = installedInfo(a, ware.pkgForDevice());
        boolean installed = pi != null;
        String installedVersion = installed && pi.versionName != null ? pi.versionName : L10n.tr(a, "未安装", "未安裝", "Not installed");
        boolean certOk = installed && certMatches(a, ware.pkgForDevice(), PluginWare.expectedCert(ware.pkgForDevice()));
        boolean launchOk = installed && launchable(a, ware);
        List<String> missing = missingPermissions(a, ware);
        boolean prev = ware.previousFile(a).isFile();

        row(a, p, body, installed, L10n.tr(a, "已安装", "已安裝", "Installed"), installed ? L10n.tr(a, "版本 ", "版本 ", "Version ") + installedVersion : L10n.tr(a, "尚未安装", "尚未安裝", "Not installed"), null);
        row(a, p, body, certOk, L10n.tr(a, "签名校验", "簽名校驗", "Signature"),
                installed ? (certOk ? L10n.tr(a, "与主软件记录一致", "與主軟體記錄一致", "Matches the main app record") : L10n.tr(a, "不一致，可能被改包", "不一致，可能被改包", "Mismatch; package may be modified")) : L10n.tr(a, "安装后再校验", "安裝後再校驗", "Check after install"),
                installed && !certOk ? new Runnable() {
                    @Override public void run() { ware.uninstall(a); }
                } : null);
        row(a, p, body, launchOk, L10n.tr(a, "启动入口", "啟動入口", "Launch entry"),
                installed ? (launchOk ? L10n.tr(a, "MainActivity 可以启动", "MainActivity 可以啟動", "MainActivity launches") : L10n.tr(a, "找不到可启动的 Activity", "找不到可啟動的 Activity", "No launchable Activity")) : L10n.tr(a, "安装后再检查", "安裝後再檢查", "Check after install"),
                null);
        row(a, p, body, missing.isEmpty(), L10n.tr(a, "权限", "權限", "Permissions"),
                missing.isEmpty() ? L10n.tr(a, "未发现缺失", "未發現缺失", "None missing") : L10n.tr(a, "缺 ", "缺少 ", "Missing ") + missing.size() + L10n.tr(a, " 项：", " 項：", ": ") + TextUtils.join(L10n.tr(a, "、", "、", ", "), shortNames(missing)),
                missing.isEmpty() ? null : new Runnable() {
                    @Override public void run() { openAppDetails(a, ware.pkgForDevice()); }
                });

        if ("com.clearblue.wifiscreen".equals(ware.pkgForDevice())) {
            addSpecial(a, p, body, L10n.tr(a, "悬浮窗", "懸浮窗", "Overlay"), overlayAllowed(a, ware.pkgForDevice()),
                    new Runnable() { @Override public void run() { openOverlay(a, ware.pkgForDevice()); } });
            addSpecial(a, p, body, L10n.tr(a, "无障碍服务", "無障礙服務", "Accessibility"), accessibilityOn(a, ware.pkgForDevice()),
                    new Runnable() { @Override public void run() { openAccessibility(a); } });
            addSpecial(a, p, body, L10n.tr(a, "通知权限", "通知權限", "Notifications"), notificationsAllowed(a, ware.pkgForDevice()),
                    new Runnable() { @Override public void run() { openNotifications(a, ware.pkgForDevice()); } });
            addSpecial(a, p, body, L10n.tr(a, "电池优化", "電池優化", "Battery optimisation"), batteryIgnored(a, ware.pkgForDevice()),
                    new Runnable() { @Override public void run() { openBattery(a); } });
        }

        File apk = ware.apkFile(a);
        boolean apkOk = apk.isFile() && apk.length() > 0 && PluginWare.archiveMatches(a, apk, ware.pkgForDevice());
        row(a, p, body, apkOk, L10n.tr(a, "本地安装包", "本機安裝包", "Local package"),
                apk.isFile() ? (apkOk ? Downloads.mb(apk.length()) + L10n.tr(a, " · 包名匹配", " · 套件名相符", " · Package matches") : L10n.tr(a, "包名不匹配或文件损坏", "套件名不符或檔案損毀", "Package mismatch or corrupt file"))
                        : L10n.tr(a, "没有缓存安装包", "沒有快取安裝包", "No cached package"), null);

        final TextView link = Ui.tv(a, L10n.tr(a, "下载链接：未检测", "下載連結：未檢測", "Download link: not checked"), 12, p.textSub);
        link.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 4));
        body.addView(link);
        LinearLayout linkRow = Ui.row(a);
        TextView check = Ui.tv(a, L10n.tr(a, "检测下载链接", "檢測下載連結", "Check download link"), 12.5f, p.primary, true);
        check.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        check.setBackground(Ui.bg(a, p.surfaceAlt, 10));
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                link.setText(L10n.tr(a, "下载链接：正在检测…", "下載連結：正在檢測…", "Download link: checking…"));
                new Thread(new Runnable() {
                    @Override public void run() {
                        final boolean ok = pingUrl(ware.urlForDevice());
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                link.setText(ok ? L10n.tr(a, "下载链接：可以访问（", "下載連結：可以存取（", "Download link: reachable (") + shorten(ware.urlForDevice()) + "）"
                                        : L10n.tr(a, "下载链接：打不开，建议改用系统浏览器或更新链接", "下載連結：打不開，建議改用系統瀏覽器或更新連結", "Download link: unreachable; use a browser or update the link"));
                                link.setTextColor(ok ? p.primary : 0xFFC0392B);
                            }
                        });
                    }
                }, "plugin-link-check").start();
            }
        });
        linkRow.addView(check);
        if (ware.needsPassword()) {
            TextView pw = Ui.tv(a, "密码 " + ware.password(), 12.5f, p.textSub, true);
            pw.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), 0, Ui.dp(a, 6));
            linkRow.addView(pw);
        }
        body.addView(linkRow);

        if (prev) {
            LinearLayout rollback = Sheet.row(a, p, L10n.tr(a, "回滚上一版安装包", "回復上一版安裝包", "Roll back to previous package"), null, p.primary);
            rollback.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!ware.installPrevious(a)) Toast.makeText(a, L10n.tr(a, "上一版安装包不可用", "上一版安裝包不可用", "Previous package unavailable"), Toast.LENGTH_SHORT).show();
                }
            });
            body.addView(rollback);
        }

        LinearLayout install = Sheet.row(a, p, installed ? L10n.tr(a, "重新安装 / 覆盖安装", "重新安裝 / 覆蓋安裝", "Reinstall / overwrite") : L10n.tr(a, "下载并安装", "下載並安裝", "Download and install"), null, p.primary);
        install.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ware.downloadThenInstall(a); }
        });
        body.addView(install);
        if (installed) {
            LinearLayout open = Sheet.row(a, p, L10n.tr(a, "打开插件", "開啟外掛", "Open plugin"), null, p.primary);
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!ware.open(a)) Toast.makeText(a, L10n.tr(a, "启动失败，请重新安装", "啟動失敗，請重新安裝", "Could not launch; reinstall the plugin"), Toast.LENGTH_LONG).show();
                }
            });
            body.addView(open);
        }

        LinearLayout report = Sheet.row(a, p, L10n.tr(a, "复制诊断报告", "複製診斷報告", "Copy diagnostic report"), null, p.text);
        report.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Plugins.copyToClipboard(a, report(a, ware, pi, certOk, launchOk, missing),
                        L10n.tr(a, "诊断报告已复制", "診斷報告已複製", "Diagnostic report copied"));
            }
        });
        body.addView(report);

        LinearLayout clean = Sheet.row(a, p, "清理这个插件的安装包缓存", null, p.text);
        clean.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                PluginWare.cleanupForPackage(a, ware.pkgForDevice());
                Toast.makeText(a, L10n.tr(a, "已清理缓存的安装包", "已清理快取的安裝包", "Cached package cleared"), Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(clean);

        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    /** 设置页的“软件自检”：一次看全部插件、缓存、日志和崩溃记录。 */
    public static void showAll(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, "软件自检"));
        List<PluginWare.Item> all = PluginWare.all();
        int installed = 0, badCert = 0, badLaunch = 0, missing = 0;
        for (PluginWare.Item it : all) {
            PackageInfo pi = installedInfo(a, it.pkgForDevice());
            if (pi == null) continue;
            installed++;
            if (!certMatches(a, it.pkgForDevice(), PluginWare.expectedCert(it.pkgForDevice()))) badCert++;
            if (!launchable(a, it)) badLaunch++;
            if (!missingPermissions(a, it).isEmpty()) missing++;
        }
        body.addView(Sheet.note(a, p,
                "已安装 " + installed + " / " + all.size() + " 个插件"
                        + "\n签名异常 " + badCert + " 个 · 启动入口异常 " + badLaunch + " 个"
                        + " · 权限不完整 " + missing + " 个"
                        + "\n安装包缓存 " + Downloads.mb(dirSize(PluginInstaller.apkDir(a)))
                        + " · 崩溃日志 " + countFiles(Storage.crashDir(a)) + " 个"));

        for (final PluginWare.Item it : all) {
            PackageInfo pi = installedInfo(a, it.pkgForDevice());
            boolean ok = pi != null && certMatches(a, it.pkgForDevice(), PluginWare.expectedCert(it.pkgForDevice()))
                    && launchable(a, it) && missingPermissions(a, it).isEmpty();
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(a, 2), Ui.dp(a, 9), Ui.dp(a, 2), Ui.dp(a, 9));
            TextView dot = Ui.tv(a, ok ? "●" : (pi == null ? "○" : "●"), 13,
                    ok ? p.primary : (pi == null ? p.textSub : 0xFFC0392B), true);
            r.addView(dot);
            r.addView(Ui.hspacer(a, 8));
            r.addView(Ui.tv(a, it.name(a), 14, p.text, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(Ui.tv(a, pi == null ? L10n.tr(a, "未安装", "未安裝", "Not installed") : (ok ? "正常" : "需处理"), 11.5f,
                    ok ? p.primary : p.textSub));
            Ui.clickable(a, r, p, 10);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { show(a, p, it); }
            });
            body.addView(r);
        }

        LinearLayout logs = Sheet.row(a, p, "复制运行日志（最近 3000 字）", null, p.text);
        logs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Plugins.copyToClipboard(a, AppLog.tail(a, 3000), "运行日志已复制");
            }
        });
        body.addView(logs);

        LinearLayout clean = Sheet.row(a, p, "清理旧安装包与崩溃日志", null, p.text);
        clean.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                File dir = PluginInstaller.apkDir(a);
                File[] fs = dir.listFiles();
                if (fs != null) for (File f : fs) {
                    if (f.isFile() && (f.getName().endsWith(".part") || f.getName().endsWith(".prev"))) f.delete();
                }
                Storage.wipeLogs(a);
                Toast.makeText(a, "已清理下载残留和日志", Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(clean);

        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static void row(Activity a, Palette p, LinearLayout body, boolean ok,
                            String label, String detail, final Runnable action) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8));
        TextView dot = Ui.tv(a, ok ? "●" : "●", 13, ok ? p.primary : 0xFFC0392B, true);
        r.addView(dot);
        r.addView(Ui.hspacer(a, 8));
        LinearLayout col = Ui.col(a);
        col.addView(Ui.tv(a, label, 13.5f, p.text, true));
        col.addView(Ui.tv(a, detail, 11.5f, p.textSub));
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) {
            TextView go = Ui.tv(a, "处理", 12, p.primary, true);
            go.setPadding(Ui.dp(a, 8), Ui.dp(a, 5), Ui.dp(a, 4), Ui.dp(a, 5));
            r.addView(go);
            Ui.clickable(a, r, p, 8);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
        }
        body.addView(r);
    }

    private static void addSpecial(Activity a, Palette p, LinearLayout body, String label,
                                   boolean ok, final Runnable action) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 7), Ui.dp(a, 2), Ui.dp(a, 7));
        TextView dot = Ui.tv(a, "●", 12, ok ? p.primary : 0xFFB8792F, true);
        r.addView(dot);
        r.addView(Ui.hspacer(a, 8));
        r.addView(Ui.tv(a, label, 13, p.text), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.tv(a, ok ? "已开启" : "未开启，点这里", 11.5f,
                ok ? p.primary : 0xFFB8792F));
        Ui.clickable(a, r, p, 8);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        body.addView(r);
    }

    private static PackageInfo installedInfo(Context c, String pkg) {
        try {
            return c.getPackageManager().getPackageInfo(pkg, PackageManager.GET_PERMISSIONS | PackageManager.GET_SIGNATURES);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean launchable(Context c, PluginWare.Item ware) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.setComponent(new ComponentName(ware.pkgForDevice(), ware.activity));
            ResolveInfo ri = c.getPackageManager().resolveActivity(i, 0);
            return ri != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean signatureOk(Context c, String pkg) {
        return certMatches(c, pkg, PluginWare.expectedCert(pkg));
    }

    private static boolean certMatches(Context c, String pkg, String expected) {
        if (expected == null) return false;
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
            if (pi.signatures == null || pi.signatures.length == 0) return false;
            return expected.equalsIgnoreCase(sha256(pi.signatures[0].toByteArray()));
        } catch (Throwable t) {
            return false;
        }
    }

    private static List<String> missingPermissions(Context c, PluginWare.Item ware) {
        List<String> out = new ArrayList<String>();
        PackageInfo pi = installedInfo(c, ware.pkgForDevice());
        if (pi == null || pi.requestedPermissions == null) return out;
        for (String perm : pi.requestedPermissions) {
            if (perm == null || !perm.startsWith("android.permission.")) continue;
            if (perm.contains("INTERNET") || perm.contains("ACCESS_NETWORK_STATE")
                    || perm.contains("ACCESS_WIFI_STATE") || perm.contains("VIBRATE")
                    || perm.contains("WAKE_LOCK") || perm.contains("FOREGROUND_SERVICE")
                    || perm.contains("POST_NOTIFICATIONS") || perm.contains("SYSTEM_ALERT_WINDOW")
                    || perm.contains("REQUEST_IGNORE_BATTERY_OPTIMIZATIONS")
                    || perm.contains("CHANGE_WIFI_MULTICAST_STATE")) continue;
            try {
                if (c.getPackageManager().checkPermission(perm, ware.pkgForDevice())
                        != PackageManager.PERMISSION_GRANTED) out.add(perm);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginDoctor"); }
        }
        return out;
    }

    private static List<String> shortNames(List<String> perms) {
        List<String> out = new ArrayList<String>();
        for (String s : perms) out.add(s.replace("android.permission.", ""));
        return out;
    }

    private static boolean overlayAllowed(Context c, String pkg) {
        try {
            if (Build.VERSION.SDK_INT < 23) return true;
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, ai.uid, pkg);
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return Settings.canDrawOverlays(c);
        }
    }

    private static boolean accessibilityOn(Context c, String pkg) {
        try {
            android.view.accessibility.AccessibilityManager am =
                    (android.view.accessibility.AccessibilityManager)
                            c.getSystemService(Context.ACCESSIBILITY_SERVICE);
            List<android.accessibilityservice.AccessibilityServiceInfo> list =
                    am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
            for (android.accessibilityservice.AccessibilityServiceInfo i : list) {
                if (i.getResolveInfo() != null && i.getResolveInfo().serviceInfo != null
                        && pkg.equals(i.getResolveInfo().serviceInfo.packageName)) return true;
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginDoctor"); }
        return false;
    }

    private static boolean notificationsAllowed(Context c, String pkg) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            int mode = ops.checkOpNoThrow("android:post_notification", ai.uid, pkg);
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return true;
        }
    }

    private static boolean batteryIgnored(Context c, String pkg) {
        try {
            if (android.os.Build.VERSION.SDK_INT < 23) return true;
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm.isIgnoringBatteryOptimizations(pkg);
        } catch (Throwable t) {
            return true;
        }
    }

    private static void openAppDetails(Context c, String pkg) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginDoctor"); }
    }

    private static void openOverlay(Context c, String pkg) {
        try {
            Intent i = new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION",
                    Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            openAppDetails(c, pkg);
        }
    }

    private static void openAccessibility(Context c) {
        try {
            c.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginDoctor"); }
    }

    private static void openNotifications(Context c, String pkg) {
        try {
            Intent i = new Intent("android.settings.APP_NOTIFICATION_SETTINGS");
            i.putExtra("android.intent.extra.APP_PACKAGE", pkg);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            openAppDetails(c, pkg);
        }
    }

    private static void openBattery(Context c) {
        try {
            c.startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginDoctor"); }
    }

    private static boolean pingUrl(String url) {
        if (url == null) return false;
        java.net.HttpURLConnection conn = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Range", "bytes=0-0");
            conn.setRequestProperty("User-Agent", "FurryGameHub-Doctor");
            int code = conn.getResponseCode();
            return code >= 200 && code < 400;
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginDoctor"); }
        }
    }

    private static String report(Context c, PluginWare.Item ware, PackageInfo pi,
                                 boolean certOk, boolean launchOk, List<String> missing) {
        StringBuilder sb = new StringBuilder();
        sb.append("FurryGameHub 插件诊断\n");
        sb.append("时间: ").append(Storage.readableTime()).append('\n');
        sb.append("插件: ").append(ware.name(c)).append(" (").append(ware.pkgForDevice()).append(")\n");
        sb.append("已安装: ").append(pi != null).append('\n');
        sb.append("版本: ").append(pi != null && pi.versionName != null ? pi.versionName : "-").append('\n');
        sb.append("签名: ").append(certOk ? "一致" : "异常").append('\n');
        sb.append("启动入口: ").append(launchOk ? "正常" : "异常").append('\n');
        sb.append("缺失权限: ").append(missing.isEmpty() ? "无" : TextUtils.join(", ", missing)).append('\n');
        sb.append("下载地址: ").append(ware.urlForDevice()).append('\n');
        if (ware.needsPassword()) sb.append("访问密码: ").append(ware.password()).append('\n');
        sb.append("\n最近运行日志:\n").append(AppLog.tail(c, 3000));
        return sb.toString();
    }

    private static long dirSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        if (dir.isFile()) return dir.length();
        File[] fs = dir.listFiles();
        long n = 0;
        if (fs != null) for (File f : fs) n += dirSize(f);
        return n;
    }

    private static int countFiles(File dir) {
        if (dir == null || !dir.exists()) return 0;
        File[] fs = dir.listFiles();
        int n = 0;
        if (fs != null) for (File f : fs) n += f.isDirectory() ? countFiles(f) : 1;
        return n;
    }

    private static String shorten(String s) {
        if (s == null) return "";
        return s.length() > 44 ? s.substring(0, 42) + "…" : s;
    }

    private static String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }
}
