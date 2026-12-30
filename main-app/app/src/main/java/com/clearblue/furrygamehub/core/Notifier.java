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

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** 下载与安装结果通知；渠道统一，避免每个功能各自弹一条。 */
public final class Notifier {
    private static final String CHANNEL = "download_install";

    private Notifier() {}

    private static void channel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, L10n.tr(c, "下载与安装", "下載與安裝", "Downloads & installs"), NotificationManager.IMPORTANCE_LOW);
        ch.setDescription(L10n.tr(c, "下载完成、安装完成与插件更新提醒", "下載完成、安裝完成與外掛更新提醒", "Download and install results, plus plugin update alerts"));
        ch.setShowBadge(true);
        nm.createNotificationChannel(ch);
    }

    public static void done(Context c, String title, String text) {
        done(c, title, text, null, false);
    }

    public static void done(Context c, String title, String text, String taskId, boolean install) {
        try {
            channel(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Intent i = new Intent(c, DownloadActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 1, i,
                    Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                            : PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            if (taskId != null) {
                Intent pause = new Intent(c, DownloadActionReceiver.class);
                pause.setAction(DownloadActionReceiver.ACTION_PAUSE);
                pause.putExtra("id", taskId);
                PendingIntent pp = PendingIntent.getBroadcast(c, 11, pause,
                        Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                                : PendingIntent.FLAG_UPDATE_CURRENT);
                b.addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,
                        "暂停/继续", pp).build());
                Intent act = new Intent(c, DownloadActionReceiver.class);
                act.setAction(DownloadActionReceiver.ACTION_INSTALL);
                act.putExtra("id", taskId);
                PendingIntent ai = PendingIntent.getBroadcast(c, 10, act,
                        Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                                : PendingIntent.FLAG_UPDATE_CURRENT);
                b.addAction(new Notification.Action.Builder(android.R.drawable.stat_sys_download_done,
                        install ? "安装" : "打开", ai).build());
            }
            nm.notify(title.hashCode(), b.build());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Notifier"); }
    }
}
