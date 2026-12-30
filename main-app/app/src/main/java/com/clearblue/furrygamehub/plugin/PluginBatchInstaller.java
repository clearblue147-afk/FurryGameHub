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
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 插件一键更新：先把所有更新包下载完，再依次打开系统安装界面。
 * 每次从安装界面回到主软件时检查当前插件是否真的升级成功；成功才继续下一个。
 */
public final class PluginBatchInstaller {

    public static final int REQUEST_INSTALL = 0x5342; // "SB"
    private static volatile Batch running;

    private PluginBatchInstaller() {
    }

    public static boolean isRunning() {
        return running != null;
    }

    /** 插件页点“一键更新”时进入；正在下载/安装时再次点击只显示当前状态。 */
    public static void start(Activity a, List<PluginWare.Item> updates) {
        if (a == null || a.isFinishing()) return;
        Batch current = running;
        if (current != null) {
            current.showStatus(a);
            return;
        }
        ArrayList<PluginWare.Item> list = new ArrayList<PluginWare.Item>();
        if (updates != null) {
            for (PluginWare.Item item : updates) {
                if (item != null) list.add(item);
            }
        }
        if (list.isEmpty()) {
            Toast.makeText(a, L10n.tr(a, "没有需要更新的插件", "沒有需要更新的外掛", "No plugin updates"), Toast.LENGTH_SHORT).show();
            return;
        }
        Batch batch = new Batch(a, list);
        running = batch;
        batch.downloadAll();
    }

    /** MainActivity.onResume 调用：从系统安装界面回来时继续检查当前插件。 */
    public static void onHostResume(Activity a) {
        Batch b = running;
        if (b != null) b.hostResumed(a);
    }

    /** MainActivity.onActivityResult 调用；返回 true 表示这个 requestCode 由批量更新处理。 */
    public static boolean onActivityResult(Activity a, int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_INSTALL) return false;
        Batch b = running;
        if (b != null) b.installReturned(a, resultCode);
        return true;
    }

    private static final class Batch {
        final Activity a;
        final ArrayList<PluginWare.Item> wanted;
        final ArrayList<PluginWare.Item> ready = new ArrayList<PluginWare.Item>();
        final ArrayList<String> failed = new ArrayList<String>();
        final ArrayList<PluginWare.Item> manual = new ArrayList<PluginWare.Item>();
        final Handler ui = new Handler(Looper.getMainLooper());
        final Palette p;
        int next;
        int done;
        int skipped;
        boolean awaiting;
        boolean prompting;
        volatile boolean cancelled;
        long launchedAt;
        Dialog progressDialog;
        TextView status;
        ProgressBar bar;

        Batch(Activity a, ArrayList<PluginWare.Item> wanted) {
            this.a = a;
            this.wanted = wanted;
            this.p = Palette.of(a);
        }

        void downloadAll() {
            showProgress();
            new Thread(new Runnable() {
                @Override public void run() {
                    for (int i = 0; i < wanted.size(); i++) {
                        if (cancelled || running != Batch.this) return;
                        final PluginWare.Item item = wanted.get(i);
                        final int index = i;
                        final String name = item.name(a);
                        ui.post(new Runnable() {
                            @Override public void run() {
                                if (a.isFinishing() || cancelled) return;
                                if (status != null) status.setText(L10n.tr(a,
                                        "正在下载 ", "正在下載 ", "Downloading ")
                                        + (index + 1) + "/" + wanted.size() + " · " + name);
                                if (bar != null) bar.setProgress(0);
                            }
                        });
                        if (!item.isDirect()) {
                            manual.add(item);
                            continue;
                        }
                        File apk = readyApk(item);
                        if (apk == null) {
                            apk = item.download(a.getApplicationContext(), new PluginWare.Item.DownloadProgress() {
                                @Override public void onProgress(final int percent, final long downloaded, final long total) {
                                    ui.post(new Runnable() {
                                        @Override public void run() {
                                            if (a.isFinishing() || cancelled) return;
                                            if (status != null) {
                                                String size = total > 0
                                                        ? mb(downloaded) + " / " + mb(total)
                                                        : mb(downloaded);
                                                status.setText((index + 1) + "/" + wanted.size()
                                                        + " · " + name + "  " + percent + "% · " + size);
                                            }
                                            if (bar != null) bar.setProgress(Math.max(0, Math.min(100, percent)));
                                        }
                                    });
                                }
                            });
                        }
                        if (cancelled || running != Batch.this) return;
                        if (apk != null && validApk(item, apk)) {
                            ready.add(item);
                        } else {
                            failed.add(name);
                        }
                    }
                    ui.post(new Runnable() {
                        @Override public void run() { afterDownload(); }
                    });
                }
            }, "plugin-batch-download").start();
        }

        void showProgress() {
            LinearLayout body = Sheet.body(a, p);
            body.addView(Sheet.title(a, p, L10n.tr(a, "一键更新插件", "一鍵更新外掛", "One-tap plugin update")));
            status = Ui.tv(a, L10n.tr(a, "准备下载…", "準備下載…", "Preparing downloads…"), 13, p.textSub);
            body.addView(status);
            bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(0);
            bar.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 8));
            body.addView(bar);
            body.addView(Sheet.note(a, p, L10n.tr(a,
                    "全部更新包会先下载完，再按顺序逐个打开系统安装界面。装完一个自动继续下一个，不用再逐个点。",
                    "全部更新包會先下載完，再按順序逐個開啟系統安裝介面。裝完一個自動繼續下一個，不用再逐個點。",
                    "All update packages download first, then the system installer opens one by one. After one finishes, the next starts automatically.")));
            LinearLayout cancel = Sheet.row(a, p,
                    L10n.tr(a, "取消下载", "取消下載", "Cancel download"), null, p.textSub);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { cancelBatch(); }
            });
            body.addView(cancel);
            progressDialog = Sheet.show(a, p, body);
            progressDialog.setCanceledOnTouchOutside(false);
        }

        void showStatus(Activity host) {
            if (host != a) return;
            if (progressDialog != null && !progressDialog.isShowing() && !a.isFinishing()) {
                progressDialog.show();
                return;
            }
            Toast.makeText(a, L10n.tr(a, "批量更新正在进行，请按系统安装提示操作",
                    "批次更新正在進行，請按系統安裝提示操作",
                    "Batch update is running; follow the system installer prompts"), Toast.LENGTH_SHORT).show();
        }

        void hostResumed(Activity host) {
            if (host != a) return;
            if (!awaiting || prompting) return;
            scheduleCheck(1000);
        }

        void installReturned(Activity host, int resultCode) {
            if (host != a || !awaiting || prompting) return;
            scheduleCheck(800);
        }

        void scheduleCheck(long delay) {
            ui.removeCallbacks(checkRunnable);
            ui.postDelayed(checkRunnable, delay);
        }

        final Runnable checkRunnable = new Runnable() {
            @Override public void run() { checkInstall(); }
        };

        void checkInstall() {
            if (!awaiting || prompting || cancelled || running != this) return;
            if (next < 0 || next >= ready.size()) {
                finishSummary();
                return;
            }
            PluginWare.Item item = ready.get(next);
            if (installedCode(item.pkgForDevice()) >= item.latestCode) {
                awaiting = false;
                done++;
                next++;
                ui.postDelayed(nextRunnable, 600);
            } else if (System.currentTimeMillis() - launchedAt < 9000) {
                ui.postDelayed(checkRunnable, 1500);
            } else {
                awaiting = false;
                promptNotInstalled(item);
            }
        }

        final Runnable nextRunnable = new Runnable() {
            @Override public void run() { startNext(); }
        };

        void startNext() {
            if (cancelled || running != this) return;
            if (next >= ready.size()) {
                finishSummary();
                return;
            }
            PluginWare.Item item = ready.get(next);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(ApkProvider.uriFor(a, item.apkFile(a)),
                    "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            awaiting = true;
            prompting = false;
            launchedAt = System.currentTimeMillis();
            try {
                a.startActivityForResult(i, REQUEST_INSTALL);
            } catch (Throwable t) {
                awaiting = false;
                failed.add(item.name(a));
                next++;
                ui.postDelayed(nextRunnable, 200);
            }
        }

        void promptNotInstalled(final PluginWare.Item item) {
            prompting = true;
            LinearLayout body = Sheet.body(a, p);
            body.addView(Sheet.title(a, p, L10n.tr(a, "安装还没有完成", "安裝還沒有完成", "Install not completed")));
            body.addView(Sheet.note(a, p, L10n.tr(a,
                    "「" + item.name(a) + "」没有检测到升级成功，可能是取消了系统安装。要重试，还是跳过它继续下一个？",
                    "「" + item.name(a) + "」沒有偵測到升級成功，可能是取消了系統安裝。要重試，還是跳過它繼續下一個？",
                    "\"" + item.name(a) + "\" was not upgraded; the system install may have been cancelled. Retry it, or skip to the next plugin?")));
            final Dialog[] holder = new Dialog[1];

            LinearLayout retry = Sheet.row(a, p, L10n.tr(a, "重试这个插件", "重試這個外掛", "Retry this plugin"), null, p.primary);
            retry.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prompting = false;
                    if (holder[0] != null) holder[0].dismiss();
                    startNext();
                }
            });
            body.addView(retry);

            LinearLayout skip = Sheet.row(a, p, L10n.tr(a, "跳过，继续下一个", "跳過，繼續下一個", "Skip and continue"), null, p.text);
            skip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prompting = false;
                    skipped++;
                    next++;
                    if (holder[0] != null) holder[0].dismiss();
                    ui.postDelayed(nextRunnable, 300);
                }
            });
            body.addView(skip);

            LinearLayout stop = Sheet.row(a, p, L10n.tr(a, "结束批量更新", "結束批次更新", "End batch update"), null, p.textSub);
            stop.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prompting = false;
                    if (holder[0] != null) holder[0].dismiss();
                    cancelBatch();
                }
            });
            body.addView(stop);

            holder[0] = Sheet.show(a, p, body);
            holder[0].setCanceledOnTouchOutside(false);
            holder[0].setOnCancelListener(new android.content.DialogInterface.OnCancelListener() {
                @Override public void onCancel(android.content.DialogInterface dialog) {
                    if (prompting) {
                        prompting = false;
                        skipped++;
                        next++;
                        ui.postDelayed(nextRunnable, 300);
                    }
                }
            });
        }

        void afterDownload() {
            if (cancelled || running != this) return;
            if (progressDialog != null) {
                try { progressDialog.dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginBatchInstaller"); }
            }
            if (ready.isEmpty()) {
                finishSummary();
            } else {
                next = 0;
                startNext();
            }
        }

        void finishSummary() {
            if (running == this) running = null;
            final int installedCount = done;
            final int skipCount = skipped;
            final ArrayList<String> fails = new ArrayList<String>(failed);
            LinearLayout body = Sheet.body(a, p);
            String total = L10n.tr(a, "批量更新结束", "批次更新結束", "Batch update finished");
            body.addView(Sheet.title(a, p, total));
            StringBuilder sb = new StringBuilder();
            sb.append(L10n.tr(a, "已更新 ", "已更新 ", "Updated ")).append(installedCount)
                    .append(L10n.tr(a, " 个插件", " 個外掛", " plugin(s)"));
            if (skipCount > 0) {
                sb.append(L10n.tr(a, "，跳过 ", "，跳過 ", ", skipped ")).append(skipCount);
            }
            if (!fails.isEmpty()) {
                sb.append("\n").append(L10n.tr(a, "下载或打开安装失败：", "下載或開啟安裝失敗：", "Download or installer failed: "));
                for (int i = 0; i < fails.size(); i++) {
                    if (i > 0) sb.append("、");
                    sb.append(fails.get(i));
                }
            }
            if (!manual.isEmpty()) {
                sb.append("\n").append(L10n.tr(a, "需网页下载：", "需網頁下載：", "Download page required: "));
                for (int i = 0; i < manual.size(); i++) {
                    if (i > 0) sb.append("、");
                    sb.append(manual.get(i).name(a));
                }
                sb.append(L10n.tr(a, "（需逐个打开插件页下载，提取码见该插件详情）", "（需逐個開啟外掛頁下載，提取碼見該外掛詳情）", " (open each plugin page; the code is shown in its details)"));
            }
            body.addView(Sheet.note(a, p, sb.toString()));
            final Dialog[] holder = new Dialog[1];
            LinearLayout close = Sheet.row(a, p, L10n.tr(a, "完成", "完成", "Done"), null, p.primary);
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
            });
            body.addView(close);
            holder[0] = Sheet.show(a, p, body);
        }

        void cancelBatch() {
            cancelled = true;
            running = null;
            ui.removeCallbacks(checkRunnable);
            ui.removeCallbacks(nextRunnable);
            if (progressDialog != null) {
                try { progressDialog.dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginBatchInstaller"); }
            }
            Toast.makeText(a, L10n.tr(a, "已结束批量更新", "已結束批次更新", "Batch update cancelled"), Toast.LENGTH_SHORT).show();
        }

        File readyApk(PluginWare.Item item) {
            File apk = item.apkFile(a);
            if (!apk.isFile() || apk.length() <= 0) return null;
            if (validApk(item, apk) && item.verifyApk(a, apk)) return apk;
            return null;
        }

        boolean validApk(PluginWare.Item item, File apk) {
            try {
                PackageInfo pi = a.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), 0);
                return pi != null && item.pkgForDevice().equals(pi.packageName) && pi.versionCode >= item.latestCode;
            } catch (Throwable t) {
                return false;
            }
        }

        int installedCode(String pkg) {
            try {
                return a.getPackageManager().getPackageInfo(pkg, 0).versionCode;
            } catch (Throwable t) {
                return -1;
            }
        }

        static String mb(long bytes) {
            if (bytes <= 0) return "0 MB";
            return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
        }
    }
}
