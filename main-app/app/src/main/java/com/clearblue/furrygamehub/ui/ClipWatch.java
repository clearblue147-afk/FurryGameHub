package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 粘进剪贴板里的自家链接，进软件时问一句要不要打开。
 *
 * 只在「真的像自家深链」时才提示：普通网址、聊天文字、验证码一概不碰，
 * 不然一进软件就弹窗、用户会烦。同一段链接只提示一次（记在本机偏好里），
 * 设置里可以整个关掉。
 */
public final class ClipWatch {

    private static final String PREF = "fgh_clip";
    private static final String KEY_LAST = "last";
    private static final String KEY_ON = "on";

    private ClipWatch() {}

    public static boolean enabled(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_ON, true);
    }

    public static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply();
    }

    /** 读剪贴板；Android 10 起后台读不到，所以只在窗口有焦点时调用。 */
    private static String read(Context c) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return "";
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return "";
            CharSequence t = cd.getItemAt(0).coerceToText(c);
            return t == null ? "" : t.toString().trim();
        } catch (Throwable t) {
            Err.silent(t, "ClipWatch.read");
            return "";
        }
    }

    private static String last(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_LAST, "");
    }

    private static void setLast(Context c, String s) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_LAST, s).apply();
    }

    /** 在页面回到前台、且 1.2 秒内没有别的弹层时检查一次；不弹叠层、不抢焦点。 */
    public static void check(final Activity a) {
        if (a == null || a.isFinishing() || !enabled(a)) return;
        if (!Sheet.canShow(a)) return;
        /* 已经有弹层在显示就别叠加：公告、更新、退出确认都可能先到 */
        if (Sheet.hasVisible(a)) return;
        /* 一分钟内只读一次剪贴板：Android 12 起每次读都会弹一条系统提示，
           回一次软件就读一遍会显得软件很吵。 */
        long now = System.currentTimeMillis();
        if (now - a.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong("at", 0L) < 60_000L) return;
        a.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putLong("at", now).apply();
        final String raw = read(a);
        if (raw.length() == 0) return;
        if (raw.equals(last(a))) return;
        final DeepParse dp = DeepParse.of(raw);
        /* 只认自家深链：光秃秃的合集号可能是别处复制来的随机串，不主动弹 */
        if (dp.kind != DeepParse.CARD && dp.kind != DeepParse.COL && dp.kind != DeepParse.APP) return;
        setLast(a, raw);

        final Palette p = Palette.of(a);
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "剪贴板里有个链接", "剪貼簿裡有個連結", "A link is on your clipboard")));
        body.addView(Sheet.note(a, p, dp.describe(a)));
        final Dialog[] holder = new Dialog[1];
        LinearLayout open = Sheet.row(a, p, L10n.tr(a, "打开它", "打開它", "Open it"), null, p.primary);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                dp.open(a);
            }
        });
        body.addView(open);
        LinearLayout scan = Sheet.row(a, p, L10n.tr(a, "改成扫一扫", "改成掃一掃", "Scan instead"), null, p.text);
        scan.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                QrScanActivity.open(a);
            }
        });
        body.addView(scan);
        LinearLayout off = Sheet.row(a, p, L10n.tr(a, "以后别再提示", "以後別再提示", "Stop suggesting links"),
                L10n.tr(a, "设置里随时可以再开", "設定裡隨時可以再開", "You can turn it back on in Settings"), p.textSub);
        off.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                setEnabled(a, false);
                if (holder[0] != null) holder[0].dismiss();
                android.widget.Toast.makeText(a,
                        L10n.tr(a, "已关闭剪贴板提示", "已關閉剪貼簿提示", "Clipboard suggestions off"),
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(off);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "忽略", "忽略", "Ignore"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }
}
