package com.clearblue.translator;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/** 后台翻译任务的前台服务：从最近任务划掉界面，任务仍然继续跑。 */
public class JobService extends Service {
    private static final String CH = "translator_jobs";
    private static final int ID = 1001;

    public static void ensure(Context c) {
        try {
            Intent i = new Intent(c, JobService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {}
    }

    @Override public void onCreate() {
        super.onCreate();
        Jobs.init(this);
        startForeground(ID, notification("翻译任务准备中", 0));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        tick();
        return START_STICKY;
    }

    private void tick() {
        int active = Jobs.activeCount();
        int pct = Jobs.activePct();
        Notification n = notification(active > 0 ? "翻译任务进行中 · " + pct + "%" : "翻译任务已结束", pct);
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(ID, n);
        } catch (Throwable ignored) {}
        if (active == 0) {
            stopSelf();
        } else {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override public void run() { tick(); }
            }, 1500);
        }
    }

    private Notification notification(String text, int pct) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "翻译后台任务",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            try {
                ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                        .createNotificationChannel(ch);
            } catch (Throwable ignored) {}
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("各种语言翻译")
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi);
        if (pct > 0) b.setProgress(100, pct, false);
        return b.build();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
