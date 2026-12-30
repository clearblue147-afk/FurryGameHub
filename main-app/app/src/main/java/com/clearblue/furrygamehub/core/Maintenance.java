package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.net.InetAddress;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 维护中心：搜索、最近使用、网络预检、资产库、日志、冲突、批量检查。 */
public final class Maintenance {

    private Maintenance() {
    }

    private static final String[] PAGE_NAMES = {
            "主页", "应用", "AI 官网", "Furry 网站", "插件", "设置", "关于"};

    /** 入口统一走独立页面，避免弹窗内容超过一屏后无法滚动。 */
    public static void showCenter(final Activity a, final Palette p) {
        MaintenanceActivity.open(a);
    }

    /** 个人页直接调这几项，别在那里再写一份收藏列表与导出逻辑。 */
    public static void showContentFavorites(Activity a, Palette p) { contentFav(a, p); }

    public static void showWebFavorites(Activity a, Palette p) { webList(a, p, true); }

    public static void exportFavourites(Activity a, Palette p) { exportFavorites(a, p); }

    public static void showBackup(Activity a, Palette p) { fullBackup(a, p); }

    /** 从维护中心搬到设置页的几项：统一开出口，设置页不再各写一份。 */
    public static void showCrashes(Activity a, Palette p) { crashes(a, p); }

    public static void showSnapshots(Activity a, Palette p) { snapshots(a, p); }

    public static void showLayoutAudit(Activity a, Palette p) { audit(a, p); }

    public static void showTidyPrefs(Activity a, Palette p) { tidyPrefs(a, p); }

    public static void showLinkCheck(Activity a, Palette p) { linkCheck(a, p); }

    /** 运行日志：以前只在维护中心里，设置页的「维护」区也该有一行。 */
    public static void showLogs(Activity a, Palette p) { logs(a, p); }

    /** 维护中心页面里的工具清单：只留日常工具；插件检查在插件页，备份/崩溃/偏好整理在设置页。 */
    public static void fillCenter(final Activity a, final Palette p, final LinearLayout body) {
        body.addView(Ui.tv(a, L10n.tr(a, "这里只留平时最常用的几项。插件相关的检查已经挪到插件页，全量备份、崩溃记录、偏好整理、界面适配挪到设置页。", "這裡只留平時最常用的幾項。外掛相關的檢查已經挪到外掛頁，完整備份、崩潰記錄、偏好整理、介面適配挪到設定頁。", "Only the everyday tools stay here. Plugin checks moved to the Plugins page; full backup, crash records, preference tidy-up and layout audit moved to Settings."),
                12.5f, p.textSub));
        body.addView(Ui.spacer(a, 6));

        Pages.sectionTitle(a, p, body, L10n.tr(a, "搜索与记录", "搜尋與記錄", "Search & history"));
        addTool(a, p, body, L10n.tr(a, "全局搜索", "全域搜尋", "Global search"), L10n.tr(a, "搜插件、页面和维护入口", "搜尋外掛、頁面與維護入口", "Search plugins, pages and tools"), new Runnable() {
            @Override public void run() { search(a, p); }
        });
        addTool(a, p, body, L10n.tr(a, "最近使用", "最近使用", "Recents"), L10n.tr(a, "最近打开的插件与入口", "最近開啟的外掛與入口", "Recently opened plugins and entries"), new Runnable() {
            @Override public void run() { recent(a, p); }
        });
        addTool(a, p, body, L10n.tr(a, "使用统计", "使用統計", "Usage stats"), L10n.tr(a, "最近打开最多的插件与入口", "最近開啟最多的外掛與入口", "Most-opened plugins and entries"), new Runnable() {
            @Override public void run() { stats(a, p); }
        });
        Pages.sectionTitle(a, p, body, L10n.tr(a, "运行与诊断", "執行與診斷", "Runtime & diagnostics"));
        addTool(a, p, body, L10n.tr(a, "网络诊断", "網路診斷", "Network check"), L10n.tr(a, "测同网段、端口和共享地址", "測同網段、連接埠與共享位址", "Check subnet, port and share address"), new Runnable() {
            @Override public void run() { network(a, p); }
        });
        addTool(a, p, body, L10n.tr(a, "日志与诊断", "記錄與診斷", "Logs & diagnostics"), L10n.tr(a, "搜索运行日志、分享报告", "搜尋執行記錄、分享報告", "Search logs and share reports"), new Runnable() {
            @Override public void run() { logs(a, p); }
        });
        addTool(a, p, body, L10n.tr(a, "维护任务队列", "維護任務佇列", "Maintenance queue"), L10n.tr(a, "按顺序检查插件、清理旧日志、统计缓存", "依序檢查外掛、清理舊記錄、統計快取", "Check plugins, clear old logs, count cache"), new Runnable() {
            @Override public void run() { queue(a, p); }
        });
        addTool(a, p, body, L10n.tr(a, "扫码识别", "掃碼辨識", "Scan QR code"), L10n.tr(a, "相机拍照或相册选图识别二维码", "相機拍照或相簿選圖辨識 QR Code", "Use camera or gallery to read a QR code"), new Runnable() {
            @Override public void run() { a.startActivity(new android.content.Intent(a, QrScanActivity.class)); }
        });
        addTool(a, p, body, L10n.tr(a, "插件权限总览", "外掛權限總覽", "Plugin permissions"),
                L10n.tr(a, "逐个数各插件声明了什么权限、装没装", "逐個數各外掛宣告了什麼權限、裝沒裝",
                        "What each plugin declares, and whether it is installed"), new Runnable() {
            @Override public void run() { perms(a, p); }
        });
    }

    /** 关键偏好键整理：旧版那份全局资料迁移完就没人读了，留着白占空间。 */
    private static void tidyPrefs(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "偏好数据整理", "偏好資料整理", "Tidy preferences")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "只会删「已经迁移到按账号存放」的那几个旧键；当前账号的资料一个不动。",
                "只會刪「已經遷移到按帳號存放」的那幾個舊鍵；當前帳號的資料一個不動。",
                "Only keys already migrated to per-account storage are removed; current data is untouched.")));
        final TextView out = Ui.tv(a, L10n.tr(a, "还没整理", "還沒整理", "Not run yet"), 12.5f, p.textSub);
        out.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        body.addView(out);
        final Dialog[] holder = new Dialog[1];
        LinearLayout run = Sheet.row(a, p, L10n.tr(a, "开始整理", "開始整理", "Run"), null, p.primary);
        run.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int n = 0;
                String detail = "";
                try {
                    com.clearblue.furrygamehub.data.ProfileStore.CleanReport r =
                            com.clearblue.furrygamehub.data.ProfileStore.cleanLegacy(a);
                    n = r.count;
                    detail = r.detail;
                } catch (Throwable t) {
                    detail = String.valueOf(t.getMessage());
                }
                out.setText(n > 0
                        ? L10n.tr(a, "清掉了 ", "清掉了 ", "Removed ") + n + L10n.tr(a, " 个旧键（", " 個舊鍵（", " old keys (")
                        + detail + "）"
                        : L10n.tr(a, "没有可整理的旧键，已经很干净了。", "沒有可整理的舊鍵，已經很乾淨了。",
                        "Nothing to tidy; it is already clean."));
            }
        });
        body.addView(run);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
        final Dialog d = holder[0];
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
    }

    /** 队列进度统一入口：还在跑就转圈，跑完立刻停。 */
    private static void setProg(TextView t, Spin spin, CharSequence text) {
        if (t == null) return;
        t.setText(text);
        String s = text == null ? "" : text.toString();
        boolean busy = s.contains("检查") || s.contains("清理旧日志") || s.contains("统计缓存")
                || s.contains("Checking") || s.contains("Cleaning") || s.contains("Measuring");
        if (spin != null) spin.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    private static void queue(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "维护任务队列", "維護任務佇列", "Maintenance queue")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "按顺序执行：插件状态 → 清理旧日志 → 缓存统计。不会删除已安装插件和下载文件。", "依序執行：外掛狀態 → 清理舊記錄 → 快取統計。不會刪除已安裝外掛與下載檔案。", "Runs in order: plugin status, old log cleanup, cache summary. Installed plugins and downloads are never deleted.")));
        LinearLayout progRow = Ui.row(a);
        progRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        progRow.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        final Spin progSpin = new Spin(a, Spin.colorOf(a, p), 2.4f);
        progRow.addView(progSpin, new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16)));
        final TextView progress = Ui.tv(a, L10n.tr(a, "等待开始", "等待開始", "Waiting"), 12.5f, p.textSub);
        progress.setPadding(Ui.dp(a, 9), 0, 0, 0);
        progRow.addView(progress, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(progRow);
        final Dialog[] holder = new Dialog[1];
        final LinearLayout start = Sheet.row(a, p, L10n.tr(a, "开始维护", "開始維護", "Start"), null, p.primary);
        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                start.setEnabled(false);
                setProg(progress, progSpin, L10n.tr(a, "1/3 检查插件状态…", "1/3 檢查外掛狀態…", "1/3 Checking plugins…"));
                a.getWindow().getDecorView().postDelayed(new Runnable() {
                    @Override public void run() {
                        int installed = 0, updates = 0, missing = 0;
                        for (PluginWare.Item it : PluginWare.all()) {
                            PackageInfo info = it.info(a);
                            if (it.isInstalled(a) && info != null) {
                                installed++;
                                if (info.versionCode < it.latestCode) updates++;
                            }
                            if (it.isInstalled(a) && !PluginDoctor.signatureOk(a, it.pkgForDevice())) missing++;
                        }
                        AppLog.add("MAINT", "队列：插件 " + installed + " 个，可更新 " + updates + "，签名异常 " + missing);
                        setProg(progress, progSpin, L10n.tr(a, "1/3 完成：已安装 ", "1/3 完成：已安裝 ", "1/3 done: installed ") + installed
                                + L10n.tr(a, "，可更新 ", "，可更新 ", ", updatable ") + updates
                                + L10n.tr(a, "，异常 ", "，異常 ", ", abnormal ") + missing);
                        a.getWindow().getDecorView().postDelayed(new Runnable() {
                            @Override public void run() {
                                setProg(progress, progSpin, L10n.tr(a, "2/3 清理旧日志…", "2/3 清理舊記錄…", "2/3 Cleaning old logs…"));
                                int logs = Storage.cleanupOldLogs(a);
                                setProg(progress, progSpin, L10n.tr(a, "2/3 完成：清理旧日志 ", "2/3 完成：清理舊記錄 ", "2/3 done: removed ") + logs
                                        + L10n.tr(a, " 个", " 個", " old logs"));
                                a.getWindow().getDecorView().postDelayed(new Runnable() {
                                    @Override public void run() {
                                        setProg(progress, progSpin, L10n.tr(a, "3/3 统计缓存…", "3/3 統計快取…", "3/3 Measuring cache…"));
                                        long cache = cacheSize(a);
                                        setProg(progress, progSpin, L10n.tr(a, "3/3 完成：缓存约 ", "3/3 完成：快取約 ", "3/3 done: cache about ") + (cache / 1024)
                                                + L10n.tr(a, " KB\n维护完成，可关闭窗口", " KB\n維護完成，可關閉視窗", " KB\nAll done; you can close this window"));
                                        start.setEnabled(true);
                                    }
                                }, 350);
                            }
                        }, 350);
                    }
                }, 350);
            }
        });
        body.addView(start);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    /** 插件权限总览：只读声明，不代授权。 */
    private static void perms(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "插件权限总览", "外掛權限總覽", "Plugin permissions")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "下面列出的是各插件自己声明的权限，不代表已经授权；需要哪项，到对应插件里按提示操作，主软件不会代你开启。",
                "下面列出的是各外掛自己宣告的權限，不代表已經授權；需要哪項，到對應外掛裡依提示操作，主軟體不會代你開啟。",
                "These are the permissions each plugin declares, not what is granted. Grant them inside the plugin if needed; the main app never turns them on for you.")));
        for (PluginWare.Item it : PluginWare.all()) {
            LinearLayout row = Ui.col(a);
            row.setPadding(Ui.dp(a, 12), Ui.dp(a, 9), Ui.dp(a, 12), Ui.dp(a, 9));
            row.setBackground(Ui.bg(a, p.surfaceAlt, 12));
            LinearLayout head = Ui.row(a);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = Ui.tv(a, it.name(a), 13.5f, p.text, true);
            head.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView state = Ui.tv(a, it.isInstalled(a)
                            ? L10n.tr(a, "已安装", "已安裝", "Installed")
                            : L10n.tr(a, "未安装", "未安裝", "Not installed"),
                    10.5f, it.isInstalled(a) ? p.primary : p.textSub);
            head.addView(state);
            row.addView(head);
            TextView sum = Ui.tv(a, PluginPerms.summary(a, it.key), 11.5f, p.textSub);
            sum.setPadding(0, Ui.dp(a, 3), 0, 0);
            sum.setLineSpacing(Ui.dp(a, 3), 1f);
            row.addView(sum);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(a, 7);
            body.addView(row, lp);
        }
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    /** 最近异常：本机写下的崩溃记录，不联网、不上传。 */
    private static void crashes(final Activity a, final Palette p) {
        final LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "最近异常", "最近異常", "Recent crashes")));
        java.util.List<java.io.File> files = CrashLog.recent(a);
        if (files.isEmpty()) {
            body.addView(Sheet.note(a, p, L10n.tr(a, "本机还没有崩溃记录。", "本機還沒有崩潰記錄。", "No crash records on this device yet.")));
        } else {
            body.addView(Sheet.note(a, p, L10n.tr(a, "共 " + files.size() + " 份，点一条看详情；只存本机，不会上传。",
                    "共 " + files.size() + " 份，點一筆看詳情；只存本機，不會上傳。",
                    files.size() + " record(s). Tap one for details; stored locally and never uploaded.")));
            int shown = 0;
            for (final java.io.File f : files) {
                if (shown >= 20) break;
                shown++;
                String name = f.getName();
                LinearLayout row = Ui.row(a);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(Ui.dp(a, 12), Ui.dp(a, 9), Ui.dp(a, 10), Ui.dp(a, 9));
                row.setBackground(Ui.bg(a, p.surfaceAlt, 12));
                TextView t = Ui.tv(a, name, 12.5f, p.text, true);
                t.setMaxLines(1);
                t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView size = Ui.tv(a, (f.length() / 1024) + " KB", 10.5f, p.textSub);
                row.addView(size);
                row.setClickable(true);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String text = CrashLog.read(f);
                        LinearLayout d = Sheet.body(a, p);
                        d.addView(Sheet.title(a, p, L10n.tr(a, "崩溃详情", "崩潰詳情", "Crash details")));
                        d.addView(Sheet.note(a, p, text));
                        final Dialog[] h2 = new Dialog[1];
                        LinearLayout copy = Sheet.row(a, p, L10n.tr(a, "复制全文", "複製全文", "Copy all"), null, p.primary);
                        copy.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                        a.getSystemService(Activity.CLIPBOARD_SERVICE);
                                if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", text));
                                Toast.makeText(a, L10n.tr(a, "已复制", "已複製", "Copied"), Toast.LENGTH_SHORT).show();
                            }
                        });
                        d.addView(copy);
                        LinearLayout close2 = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
                        close2.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { if (h2[0] != null) h2[0].dismiss(); }
                        });
                        d.addView(close2);
                        h2[0] = Sheet.show(a, p, d);
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(a, 6);
                body.addView(row, lp);
            }
        }
        final Dialog[] holder = new Dialog[1];
        LinearLayout clear = Sheet.row(a, p, L10n.tr(a, "清空本机记录", "清空本機記錄", "Clear local records"), null, p.textSub);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int n = CrashLog.clear(a);
                Toast.makeText(a, L10n.tr(a, "已清空 " + n + " 份", "已清空 " + n + " 份", "Cleared " + n), Toast.LENGTH_SHORT).show();
                if (holder[0] != null) holder[0].dismiss();
                crashes(a, p);
            }
        });
        body.addView(clear);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static long cacheSize(Activity a) {
        long n = 0;
        java.io.File dir = new java.io.File(a.getCacheDir(), "");
        java.io.File[] fs = dir.listFiles();
        if (fs != null) for (java.io.File f : fs) n += f.length();
        return n;
    }

    private static void linkCheck(final Activity a, final Palette p) {
        final LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "批量链接体检", "批次連結體檢", "Batch link check")));
        final android.widget.TextView status = Ui.tv(a, "正在检测全部插件下载地址…", 12.5f, p.textSub);
        body.addView(status);
        final LinearLayout list = Ui.col(a);
        body.addView(list);
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                for (final PluginWare.Item it : PluginWare.all()) {
                    String res;
                    try {
                        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(it.urlForDevice()).openConnection();
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(8000);
                        conn.setInstanceFollowRedirects(true);
                        conn.setRequestMethod("GET");
                        int code = conn.getResponseCode();
                        conn.disconnect();
                        res = code >= 200 && code < 400 ? "可访问 · HTTP " + code : "异常 · HTTP " + code;
                        if (code >= 200 && code < 400) ok++;
                    } catch (Throwable e) {
                        res = "打不开 · " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                    }
                    final String result = res;
                    a.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            LinearLayout r = Ui.row(a);
                            r.setPadding(Ui.dp(a, 2), Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6));
                            r.addView(Ui.tv(a, it.name(a), 12, p.text, true),
                                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                            r.addView(Ui.tv(a, result, 10.5f,
                                    result.startsWith("可访问") ? p.primary : 0xFFC0392B, true));
                            list.addView(r);
                        }
                    });
                }
                final int good = ok;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        status.setText(L10n.tr(a, "检测完成：可访问 ", "檢測完成：可存取 ", "Checked: reachable ") + good + " / " + PluginWare.all().size());
                    }
                });
            }
        }).start();
    }

    private static void snapshots(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "离线快照", "離線快照", "Offline snapshot")));
        java.util.List<Snapshots.Item> list = Snapshots.list(a);
        if (list.isEmpty()) {
            body.addView(Sheet.note(a, p, L10n.tr(a, "还没有快照。打开网页后点工具条“快照”即可保存。", "還沒有快照。開啟網頁後點工具列「快照」即可儲存。", "No snapshots yet. Open a page and tap Snapshot in the toolbar to save one.")));
        }
        final Dialog[] holder = new Dialog[1];
        for (final Snapshots.Item it : list) {
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(a, 2), Ui.dp(a, 7), Ui.dp(a, 2), Ui.dp(a, 7));
            LinearLayout col = Ui.col(a);
            col.addView(Ui.tv(a, it.url, 12, p.text, true));
            col.addView(Ui.tv(a, new java.util.Date(it.time).toString(), 10.5f, p.textSub));
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView open = Ui.tv(a, "打开", 11.5f, p.primary, true);
            open.setPadding(Ui.dp(a, 8), Ui.dp(a, 5), Ui.dp(a, 6), Ui.dp(a, 5));
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    WebSheet.openSingle(a, p, L10n.tr(a, "离线快照", "離線快照", "Offline snapshot"), it.url);
                }
            });
            r.addView(open);
            TextView del = Ui.tv(a, "删除", 11.5f, p.textSub, true);
            del.setPadding(Ui.dp(a, 4), Ui.dp(a, 5), Ui.dp(a, 2), Ui.dp(a, 5));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Snapshots.remove(a, it.url);
                    Toast.makeText(a, "已删除快照", Toast.LENGTH_SHORT).show();
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            r.addView(del);
            body.addView(r);
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static void exportFavorites(final Activity a, final Palette p) {
        try {
            java.io.File dir = new java.io.File(Storage.root(a), "备份");
            if (!dir.exists()) dir.mkdirs();
            java.io.File out = new java.io.File(dir, "FurryGameHub-收藏导出.txt");
            StringBuilder b = new StringBuilder();
            b.append("# FurryGameHub 收藏导出 ").append(new java.util.Date()).append("\n\n[内容收藏]\n");
            for (FavStore.Item it : FavStore.list(a)) {
                b.append(it.type).append("\t").append(it.index).append("\t").append(it.title).append('\n');
            }
            b.append("\n[网页收藏]\n");
            for (WebStore.Item it : WebStore.favorites(a)) {
                b.append(it.title).append('\t').append(it.url).append('\n');
            }
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out, false);
            fo.write(b.toString().getBytes("UTF-8"));
            fo.close();
            Toast.makeText(a, "已导出到 " + out.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(a, "导出失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static void contentFav(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "内容收藏", "內容收藏", "Content favourites")));
        java.util.List<FavStore.Item> list = FavStore.list(a);
        if (list.isEmpty()) body.addView(Sheet.note(a, p, "还没有收藏。详情页右上角的“☆ 收藏”可以加入。"));
        final Dialog[] holder = new Dialog[1];
        for (final FavStore.Item it : list) {
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8));
            LinearLayout col = Ui.col(a);
            col.addView(Ui.tv(a, it.title, 13.5f, p.text, true));
            col.addView(Ui.tv(a, it.type + " · 第 " + (it.index + 1) + " 项", 11, p.textSub));
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView open = Ui.tv(a, "打开", 11.5f, p.primary, true);
            open.setPadding(Ui.dp(a, 8), Ui.dp(a, 5), Ui.dp(a, 8), Ui.dp(a, 5));
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    DetailActivity.open(a, it.type, it.index, it.title);
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            r.addView(open);
            TextView del = Ui.tv(a, "移除", 11.5f, p.textSub, true);
            del.setPadding(Ui.dp(a, 6), Ui.dp(a, 5), Ui.dp(a, 2), Ui.dp(a, 5));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    FavStore.remove(a, it.type, it.index);
                    Toast.makeText(a, "已移除收藏", Toast.LENGTH_SHORT).show();
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            r.addView(del);
            body.addView(r);
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static void stats(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "使用统计", "使用統計", "Usage stats")));
        java.util.Map<String, Integer> m = Recent.stats(a);
        if (m.isEmpty()) body.addView(Sheet.note(a, p, "还没有记录。打开插件或页面后会自动累计次数。"));
        int i = 0;
        for (java.util.Map.Entry<String, Integer> e : m.entrySet()) {
            if (i++ >= 15) break;
            LinearLayout r = Ui.row(a);
            r.setPadding(Ui.dp(a, 2), Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6));
            r.addView(Ui.tv(a, e.getKey(), 12.5f, p.text, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(Ui.tv(a, e.getValue() + " 次", 12, p.primary, true));
            body.addView(r);
        }
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static void webList(final Activity a, final Palette p, final boolean fav) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, fav ? L10n.tr(a, "网页收藏", "網頁收藏", "Web favourites") : L10n.tr(a, "浏览历史", "瀏覽歷史", "History")));
        java.util.List<WebStore.Item> list = fav ? WebStore.favorites(a) : WebStore.history(a);
        if (list.isEmpty()) {
            body.addView(Sheet.note(a, p, fav ? "还没有收藏。打开网页时点工具条上的“收藏”即可。" : "还没有浏览记录。"));
        }
        final Dialog[] holder = new Dialog[1];
        int shown = 0;
        for (final WebStore.Item it : list) {
            if (shown++ >= 12) break;
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8));
            LinearLayout col = Ui.col(a);
            col.addView(Ui.tv(a, it.title, 13.5f, p.text, true));
            col.addView(Ui.tv(a, it.url, 11, p.textSub));
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView act = Ui.tv(a, fav ? "移除" : "打开", 11.5f, p.primary, true);
            act.setPadding(Ui.dp(a, 8), Ui.dp(a, 5), Ui.dp(a, 8), Ui.dp(a, 5));
            act.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (fav) {
                        WebStore.removeFav(a, it.url);
                        Toast.makeText(a, "已移除收藏", Toast.LENGTH_SHORT).show();
                    } else {
                        WebSheet.openSingle(a, p, it.title, it.url);
                    }
                }
            });
            r.addView(act);
            Ui.clickable(a, r, p, 10);
            body.addView(r);
        }
        if (!fav && !list.isEmpty()) {
            LinearLayout clear = Sheet.row(a, p, "清空浏览历史", null, p.textSub);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WebStore.clearHistory(a);
                    Toast.makeText(a, "已清空浏览历史", Toast.LENGTH_SHORT).show();
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            body.addView(clear);
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static void fullBackup(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "全量备份 / 恢复", "完整備份 / 還原", "Full backup / restore")));
        body.addView(Sheet.note(a, p,
                "会导出本机全部设置、最近使用、下载记录和插件访问记录到一个文本包；不上传网络。"
                        + "恢复会覆盖同名设置，建议先导出一份新的再恢复。"));
        final SearchEditText pass = new SearchEditText(a);
        pass.setHint("备份密码（可留空）");
        pass.setSingleLine(true);
        pass.setTextSize(13);
        pass.setTextColor(p.text);
        pass.setHintTextColor(p.textSub);
        pass.setBackground(Ui.bg(a, p.surfaceAlt, 10));
        pass.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
        body.addView(pass);
        SearchBox.fix(a, pass);
        body.addView(Sheet.note(a, p, "备份是一个 zip：全部设置 + 头像、背景、精选图片（本机共 "
                + BackupAll.imageCount(a) + " 张图）。设置密码后配置会加密，恢复时必须输入同一个密码。"));
        final Dialog[] holder = new Dialog[1];
        LinearLayout save = Sheet.row(a, p, "导出全量备份", null, p.primary);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    java.io.File f = BackupAll.export(a, pass.getText().toString());
                    Toast.makeText(a, "已导出到 " + f.getAbsolutePath() + "（含 "
                            + BackupAll.imageCount(a) + " 张图片）", Toast.LENGTH_LONG).show();
                    Plugins.copyToClipboard(a, f.getAbsolutePath(), R.string.link_copied);
                } catch (Throwable t) {
                    Toast.makeText(a, "导出失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
                }
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(save);
        LinearLayout load = Sheet.row(a, p, "从全量备份恢复", null, p.textSub);
        load.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    int n = BackupAll.restore(a, pass.getText().toString());
                    Toast.makeText(a, "已恢复 " + n + " 项设置和全部图片，重新进入页面后生效",
                            Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    Toast.makeText(a, "恢复失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
                }
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(load);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static void audit(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "界面适配检查", "介面適配檢查", "Layout check")));
        float font = a.getResources().getConfiguration().fontScale;
        int w = a.getResources().getConfiguration().screenWidthDp;
        int h = a.getResources().getConfiguration().screenHeightDp;
        boolean land = w > h;
        body.addView(Sheet.note(a, p,
                "系统字体缩放：" + String.format(java.util.Locale.ROOT, "%.2f", font)
                        + "\n屏幕宽度：" + w + " dp · " + (land ? "横屏" : "竖屏")
                        + "\n\n" + (font >= 1.3f ? "大字体模式下建议检查按钮是否被裁切。" : "字体缩放正常。")
                        + "\n" + (w < 360 ? "窄屏：双栏内容会自动改为单栏。" : "宽度足够单栏阅读。")));
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, "知道了", null, p.primary);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    /** 渲染自检：把「到底有没有画」变成可以照着念的几行字，省得靠猜。 */
    /** 设置页也放一个入口。 */
    public static void showRenderCheck(Activity a, Palette p) { renderCheck(a, p); }

    private static void renderCheck(final Activity a, final Palette p) {
        boolean glass = com.clearblue.furrygamehub.ui.GlassStyle.on(a);
        boolean spring = com.clearblue.furrygamehub.ui.SpringStyle.on(a);
        String theme = LocaleHelper.theme(a);
        String styleName = glass ? (com.clearblue.furrygamehub.ui.GlassStyle.dark(a)
                ? "液态玻璃 · 深色" : "液态玻璃 · 浅色") : (spring ? "新春 2027" : "薄荷");
        java.io.File banner = com.clearblue.furrygamehub.data.ProfileStore.bannerFile(a);
        boolean hasBanner = com.clearblue.furrygamehub.data.ProfileStore.hasBanner(a);
        java.io.File wp = com.clearblue.furrygamehub.wallpaper.WallpaperStore.customFile(a);
        boolean hasWp = com.clearblue.furrygamehub.wallpaper.WallpaperStore.hasCustom(a);
        StringBuilder sb = new StringBuilder();
        sb.append("风格：").append(styleName).append("（设置=").append(theme).append("）\n");
        sb.append("个人页/名片是否画背景图：").append(glass || spring ? "否（该风格下不创建这个组件）" : "是").append("\n");
        sb.append("背景图文件：").append(hasBanner ? "有，" + (banner.length() / 1024) + " KB" : "没有").append("\n");
        sb.append("自定义壁纸：").append(hasWp ? "有，" + (wp.length() / 1024) + " KB\n" + wp.getName() : "没有").append("\n");
        sb.append("账号：").append(com.clearblue.furrygamehub.data.ProfileStore.id(a)).append("\n");
        try {
            android.content.pm.PackageInfo pi = a.getPackageManager()
                    .getPackageInfo(a.getPackageName(), 0);
            sb.append("版本：").append(pi.versionName).append("（").append(pi.versionCode).append("）\n");
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
        sb.append("屏幕：").append(a.getResources().getDisplayMetrics().widthPixels).append("×")
                .append(a.getResources().getDisplayMetrics().heightPixels).append(" @")
                .append(a.getResources().getDisplayMetrics().densityDpi).append("dpi\n");
        sb.append("字体缩放：").append(String.format(java.util.Locale.US, "%.2f",
                a.getResources().getConfiguration().fontScale));

        LinearLayout body = Ui.col(a);
        body.setPadding(Ui.dp(a, 18), Ui.dp(a, 16), Ui.dp(a, 18), Ui.dp(a, 14));
        body.addView(Sheet.title(a, p, L10n.tr(a, "渲染自检", "渲染自檢", "Render check")));
        body.addView(Sheet.note(a, p, sb.toString()));
        LinearLayout clear = Sheet.row(a, p, L10n.tr(a, "清空图片缓存", "清空圖片快取", "Clear image cache"),
                null, p.primary);
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { com.clearblue.furrygamehub.ui.Img.clear(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
                android.widget.Toast.makeText(a, L10n.tr(a, "已清空", "已清空", "Cleared"),
                        android.widget.Toast.LENGTH_SHORT).show();
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        body.addView(clear);
        hold[0] = Sheet.show(a, p, body);
    }

    private static void addTool(Activity a, Palette p, LinearLayout body, String title,
                                String sub, final Runnable action) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 10), Ui.dp(a, 2), Ui.dp(a, 10));
        LinearLayout col = Ui.col(a);
        col.addView(Ui.tv(a, title, 14, p.text, true));
        col.addView(Ui.tv(a, sub, 11.5f, p.textSub));
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.tv(a, "›", 18, p.primary, true));
        Ui.clickable(a, r, p, 10);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        body.addView(r);
    }

    public static void search(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "全局搜索", "全域搜尋", "Global search")));
        SearchEditText input = new SearchEditText(a);
        input.setSingleLine(true);
        input.setHint("插件名、页面名、工具名"); // 只按名称匹配
        input.setHintTextColor(p.textSub);
        input.setTextColor(p.text);
        input.setTextSize(16);
        input.setBackground(Ui.bgStroke(a, p.surfaceAlt, 10, p.divider, 1));
        input.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
        body.addView(input);
        SearchBox.fix(a, input);
        LinearLayout results = Ui.col(a);
        body.addView(results);

        final Runnable render = new Runnable() {
            @Override public void run() {
                results.removeAllViews();
                String q = input.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
                if (q.length() == 0) {
                    results.addView(Ui.tv(a, "输入关键词开始搜索", 12, p.textSub));
                    return;
                }
                int count = 0;
                for (int i = 0; i < PAGE_NAMES.length; i++) {
                    if (!PAGE_NAMES[i].toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
                    final int tab = i;
                    addResult(a, p, results, PAGE_NAMES[i], "页面", new Runnable() {
                        @Override public void run() {
                            if (a instanceof MainActivity) ((MainActivity) a).openTab(tab);
                        }
                    });
                    count++;
                }
                List<PluginWare.Item> all = PluginWare.all();
                for (int i = 0; i < all.size(); i++) {
                    final PluginWare.Item it = all.get(i);
                    String hay = it.name(a).toLowerCase(java.util.Locale.ROOT); // 只按插件名称匹配
                    if (!hay.contains(q)) continue;
                    final int index = i;
                    addResult(a, p, results, it.name(a), "插件", new Runnable() {
                        @Override public void run() {
                            DetailActivity.open(a, DetailActivity.TYPE_PLUGIN, index, it.name(a));
                        }
                    });
                    count++;
                }
                for (String extra : new String[]{L10n.tr(a, "网络诊断", "網路診斷", "Network check"), L10n.tr(a, "插件资产库", "外掛資產庫", "Plugin assets"), "日志", "冲突", "更新"}) {
                    if (!extra.contains(q)) continue;
                    addResult(a, p, results, extra, "维护工具", new Runnable() {
                        @Override public void run() { showCenter(a, p); }
                    });
                    count++;
                }
                if (count == 0) results.addView(Ui.tv(a, "没有匹配结果", 12, p.textSub));
            }
        };
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a1) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { render.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        render.run();
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
        input.requestFocus();
    }

    private static void addResult(Activity a, Palette p, LinearLayout body, String title,
                                  String kind, final Runnable action) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8));
        r.addView(Ui.tv(a, title, 13.5f, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.tv(a, kind, 11, p.textSub));
        Ui.clickable(a, r, p, 8);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        body.addView(r);
    }

    public static void recent(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "最近使用", "最近使用", "Recents")));
        List<Recent.Entry> list = Recent.list(a);
        if (list.isEmpty()) body.addView(Sheet.note(a, p, "还没有记录。打开软件、AI、Furry 站点、插件或网页后会出现在这里。"));
        for (final Recent.Entry e : list) {
            LinearLayout r = Sheet.row(a, p, e.label, e.type, p.text);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Recent.open(a, e);
                }
            });
            body.addView(r);
        }
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    public static void network(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "网络诊断", "網路診斷", "Network check")));
        body.addView(Sheet.note(a, p, "本机 IP：" + localIp(a)
                + "\n子网掩码按 /24 估算；同一 /24 才能直接加入共享房间。"));
        SearchEditText input = new SearchEditText(a);
        input.setSingleLine(true);
        input.setHint("共享端地址，例如 192.168.1.8:8088");
        input.setHintTextColor(p.textSub);
        input.setTextColor(p.text);
        input.setTextSize(16);
        input.setBackground(Ui.bgStroke(a, p.surfaceAlt, 10, p.divider, 1));
        input.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
        body.addView(input);
        TextView result = Ui.tv(a, "", 12.5f, p.textSub);
        result.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
        body.addView(result);
        LinearLayout test = Sheet.row(a, p, L10n.tr(a, "检测这个地址", "檢測這個位址", "Check this address"), null, p.primary);
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                result.setText(L10n.tr(a, "正在检测…", "正在檢測…", "Checking…"));
                final String raw = input.getText().toString().trim();
                new Thread(new Runnable() {
                    @Override public void run() {
                        final String out = probe(a, raw);
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() { result.setText(out); }
                        });
                    }
                }, "network-probe").start();
            }
        });
        body.addView(test);
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static String probe(Context c, String raw) {
        if (raw == null || raw.length() == 0) return "请输入地址";
        String host = raw;
        int port = 8088;
        if (raw.lastIndexOf(':') > 0 && raw.lastIndexOf(':') < raw.length() - 1) {
            try {
                host = raw.substring(0, raw.lastIndexOf(':'));
                port = Integer.parseInt(raw.substring(raw.lastIndexOf(':') + 1));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
        }
        int local = PluginWare.ipToInt(localIp(c));
        int remote = PluginWare.ipToInt(host);
        String subnet = (local != 0 && remote != 0 && (local & 0xFFFFFF00) == (remote & 0xFFFFFF00))
                ? "同网段（/24）" : "可能不同网段";
        boolean reachable = false;
        try {
            Socket s = new Socket();
            s.connect(new java.net.InetSocketAddress(host, port), 1800);
            s.close();
            reachable = true;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
        return "本机：" + localIp(c) + "\n目标：" + host + ":" + port
                + "\n网络判断：" + subnet
                + "\n端口：" + (reachable ? "可以连接" : "连接失败（防火墙、未开始共享或不在同一网络）")
                + (reachable ? "\n浏览器地址：http://" + host + ":" + port : "");
    }

    public static String localIp(Context c) {
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                    c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                int ip = wm.getConnectionInfo().getIpAddress();
                if (ip != 0) return String.format(java.util.Locale.US, "%d.%d.%d.%d",
                        (ip & 0xff), (ip >> 8 & 0xff), (ip >> 16 & 0xff), (ip >> 24 & 0xff));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InetAddress x : Collections.list(n.getInetAddresses())) {
                    if (x instanceof Inet4Address && !x.isLoopbackAddress()) return x.getHostAddress();
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
        return "127.0.0.1";
    }

    public static void assets(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "插件资产库", "外掛資產庫", "Plugin assets")));
        File dir = PluginInstaller.apkDir(a);
        File[] fs = dir.listFiles();
        if (fs == null || fs.length == 0) body.addView(Sheet.note(a, p, "本地还没有安装包。"));
        if (fs != null) {
            for (final File f : fs) {
                if (!f.isFile() || f.length() == 0) continue;
                PackageInfo parsed = null;
                try {
                    parsed = a.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
                final PackageInfo pi = parsed;
                String title = pi != null && pi.applicationInfo != null
                        ? String.valueOf(a.getPackageManager().getApplicationLabel(pi.applicationInfo)) : f.getName();
                String sub = (pi == null ? "无法读取" : pi.packageName + " · " + pi.versionName)
                        + " · " + Downloads.mb(f.length());
                LinearLayout r = Sheet.row(a, p, title, sub, p.text);
                final File file = f;
                r.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (pi == null) { Toast.makeText(a, "安装包损坏", Toast.LENGTH_SHORT).show(); return; }
                        try {
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setDataAndType(ApkProvider.uriFor(a, file), "application/vnd.android.package-archive");
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            a.startActivity(i);
                        } catch (Throwable t) { Toast.makeText(a, "无法安装", Toast.LENGTH_SHORT).show(); }
                    }
                });
                body.addView(r);
            }
        }
        body.addView(Sheet.note(a, p, "点击条目安装；长按需要删除时，到「存储占用」清理 .part/.prev。"));
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    public static void logs(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "日志与诊断", "記錄與診斷", "Logs & diagnostics")));
        SearchEditText filter = new SearchEditText(a);
        filter.setSingleLine(true);
        filter.setHint("筛选关键字（可留空）");
        filter.setHintTextColor(p.textSub);
        filter.setTextColor(p.text);
        filter.setTextSize(16);
        filter.setBackground(Ui.bgStroke(a, p.surfaceAlt, 10, p.divider, 1));
        filter.setPadding(Ui.dp(a, 12), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
        body.addView(filter);
        SearchBox.fix(a, filter);
        final TextView out = Ui.tv(a, AppLog.tail(a, 12000), 11.5f, p.textSub);
        out.setPadding(0, Ui.dp(a, 7), 0, Ui.dp(a, 7));
        body.addView(out);
        final String full = AppLog.tail(a, 12000);
        filter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a1) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                String q = s.toString().trim().toLowerCase(java.util.Locale.ROOT);
                if (q.length() == 0) { out.setText(full); return; }
                StringBuilder sb = new StringBuilder();
                for (String line : full.split("\n")) if (line.toLowerCase(java.util.Locale.ROOT).contains(q)) sb.append(line).append('\n');
                out.setText(sb.length() == 0 ? "没有匹配日志" : sb.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout share = Sheet.row(a, p, "分享诊断报告", null, p.primary);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { shareText(a, "FurryGameHub 诊断\n" + full); }
        });
        body.addView(share);
        LinearLayout copy = Sheet.row(a, p, "复制日志", null, p.text);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Plugins.copyToClipboard(a, full, "日志已复制"); }
        });
        body.addView(copy);
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private static void shareText(Activity a, String text) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            a.startActivity(Intent.createChooser(i, "分享诊断报告"));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
    }

    public static void conflicts(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "插件冲突检测", "外掛衝突檢測", "Plugin conflict check")));
        List<String> services = new ArrayList<String>();
        try {
            android.view.accessibility.AccessibilityManager am =
                    (android.view.accessibility.AccessibilityManager) a.getSystemService(Context.ACCESSIBILITY_SERVICE);
            for (android.accessibilityservice.AccessibilityServiceInfo i :
                    am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
                if (i.getResolveInfo() != null && i.getResolveInfo().serviceInfo != null) {
                    String pkg = i.getResolveInfo().serviceInfo.packageName;
                    if (pkg != null && pkg.startsWith("com.clearblue.")) services.add(pkg);
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
        body.addView(Sheet.note(a, p, services.isEmpty()
                ? "没有启用本软件插件的无障碍服务。"
                : "已启用 " + services.size() + " 个无障碍服务：\n" + android.text.TextUtils.join("\n", services)
                + (services.size() > 1 ? "\n\n多个服务同时开启可能争抢输入，建议只保留正在使用的那个。" : "")));
        LinearLayout open = Sheet.row(a, p, "打开系统无障碍设置", null, p.primary);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { a.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Maintenance"); }
            }
        });
        body.addView(open);
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    public static void batch(final Activity a, final Palette p) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "批量检查更新", "批次檢查更新", "Batch update check")));
        int updates = 0, missing = 0;
        LinearLayout content = Ui.col(a);
        for (final PluginWare.Item it : PluginWare.all()) {
            PackageInfo pi = it.info(a);
            boolean installed = pi != null;
            boolean old = installed && pi.versionCode < it.latestCode;
            if (old) updates++;
            if (!installed) missing++;
            LinearLayout r = Sheet.row(a, p, it.name(a),
                    installed ? ("已安装 " + pi.versionName + (old ? " · 可更新" : " · 已最新"))
                            : "未安装", old ? p.primary : p.text);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (old) it.downloadThenInstall(a);
                    else PluginDoctor.show(a, p, it);
                }
            });
            content.addView(r);
        }
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        body.addView(Sheet.note(a, p, "可更新 " + updates + " 个，未安装 " + missing + " 个。点条目单独处理。"));
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body, Sheet.heightDp(a, 0.84f));
    }

    public static void wizard(final Activity a, final Palette p, final PluginWare.Item it) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, it.name(a) + " · 安装向导"));
        PackageInfo pi = it.info(a);
        boolean installed = pi != null && it.isInstalled(a);
        body.addView(Sheet.note(a, p,
                "1. 下载并安装\n2. 打开所需权限\n3. 自检签名与入口\n4. 打开插件"
                        + "\n\n当前：" + (installed ? "已安装 " + pi.versionName : "未安装")));
        LinearLayout step1 = Sheet.row(a, p, installed ? "重新下载安装" : "① 下载并安装", null, p.primary);
        step1.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { it.downloadThenInstall(a); }
        });
        body.addView(step1);
        LinearLayout step2 = Sheet.row(a, p, "② 检查权限", null, p.text);
        step2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { PluginDoctor.show(a, p, it); }
        });
        body.addView(step2);
        LinearLayout step3 = Sheet.row(a, p, "③ 自检与修复", null, p.text);
        step3.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { PluginDoctor.show(a, p, it); }
        });
        body.addView(step3);
        LinearLayout step4 = Sheet.row(a, p, "④ 打开插件", null, installed ? p.primary : p.textSub);
        step4.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!it.open(a)) Toast.makeText(a, "还没安装好，先完成第①步", Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(step4);
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }
}
