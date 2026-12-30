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
import android.content.SharedPreferences;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

/** 上次异常退出后的安全启动提示；只读崩溃目录，不自动删除用户日志。 */
public final class CrashGate {
    private CrashGate() {}

    public static void maybeShow(final Activity a, final Palette p) {
        try {
            java.io.File dir = Storage.crashDir(a);
            java.io.File[] files = dir.listFiles();
            if (files == null || files.length == 0) return;
            SharedPreferences sp = a.getSharedPreferences("fgh_state", Context.MODE_PRIVATE);
            String seen = sp.getString("crash_seen", "");
            String latest = files[0].getName();
            long newest = 0;
            for (java.io.File f : files) newest = Math.max(newest, f.lastModified());
            final String mark = latest + ":" + newest;
            if (seen.equals(mark)) return;

            LinearLayout body = Sheet.body(a, p);
            body.addView(Sheet.title(a, p, L10n.tr(a,"上次运行出现异常","上次執行發生異常","Last run ended unexpectedly")));
            body.addView(Sheet.note(a, p,
                    L10n.tr(a,"发现 ","發現 ","Found ") + files.length + L10n.tr(a," 条崩溃记录。可以先导出诊断，再清理日志继续使用。"," 筆崩潰記錄。可以先匯出診斷，再清理記錄繼續使用。"," crash records. Export diagnostics first, then clear logs to continue.")
                            + L10n.tr(a,"清理只删运行与崩溃日志，不影响插件和下载文件。","清理只刪執行與崩潰記錄，不影響外掛和下載檔案。","Clearing only removes run and crash logs; plugins and downloads are untouched.")));
            final Dialog[] holder = new Dialog[1];

            LinearLayout safe = Sheet.row(a, p, L10n.tr(a,"进入精简模式并清理日志","進入精簡模式並清理記錄","Enter safe mode and clear logs"), null, p.primary);
            safe.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sp.edit().putBoolean("safe_mode", true)
                            .putString("crash_seen", mark).apply();
                    int n = Storage.wipeLogs(a);
                    Toast.makeText(a, L10n.tr(a,"已清理 ","已清理 ","Cleared ") + n + L10n.tr(a," 个日志文件，本次启动使用精简模式"," 個記錄檔，本次啟動使用精簡模式"," log files; starting in safe mode"), Toast.LENGTH_LONG).show();
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            body.addView(safe);

            LinearLayout export = Sheet.row(a, p, L10n.tr(a,"只看诊断记录，暂不清理","只看診斷記錄，暫不清理","View diagnostics only"), null, p.textSub);
            export.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sp.edit().putString("crash_seen", mark).apply();
                    if (holder[0] != null) holder[0].dismiss();
                    Maintenance.logs(a, p);
                }
            });
            body.addView(export);

            LinearLayout later = Sheet.row(a, p, L10n.tr(a,"稍后处理","稍後處理","Later"), null, p.textSub);
            later.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
            });
            body.addView(later);
            holder[0] = Sheet.show(a, p, body);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashGate"); }
    }
}
