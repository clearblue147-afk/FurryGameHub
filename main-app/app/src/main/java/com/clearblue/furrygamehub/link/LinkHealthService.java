package com.clearblue.furrygamehub.link;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/** 链接体检的前台服务：只负责保活和通知栏进度，真正的检测仍在 LinkHealth 的线程里跑。 */
public class LinkHealthService extends Service {
    private static final String CHANNEL = "link_health_scan";
    private static final int NOTIFICATION_ID = 3101;
    private static final String ACTION_PAUSE = "com.clearblue.furrygamehub.LINK_HEALTH_PAUSE";
    private static final String ACTION_RESUME = "com.clearblue.furrygamehub.LINK_HEALTH_RESUME";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ticking;

    public static void start(Context c) {
        if (c == null) return;
        try {
            Intent i = new Intent(c.getApplicationContext(), LinkHealthService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
            // 通知被系统限制时，检测本身仍要继续，不能因为前台服务启动失败就停掉。
        }
    }

    public static void stop(Context c) {
        if (c == null) return;
        try { c.stopService(new Intent(c.getApplicationContext(), LinkHealthService.class)); }
        catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthService"); }
    }

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        try {
            Notification n = build();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthService"); }
        tick();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_PAUSE.equals(action)) {
            LinkHealth.pause(this);
        } else if (ACTION_RESUME.equals(action)) {
            LinkHealth.resume(this);
        }
        if (!LinkHealth.isRunning()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try { update(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthService"); }
        return START_NOT_STICKY;
    }

    /* 上一次发出去的那张通知的内容：进度与暂停状态都没变就不再重建 */
    private int lastDone = -1;
    private int lastTotal = -1;
    private boolean lastPaused;

    private void tick() {
        if (ticking) return;
        ticking = true;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                ticking = false;
                if (!LinkHealth.isRunning()) {
                    stopSelf();
                    return;
                }
                try { update(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthService"); }
                tick();
            }
        }, 1000L);
    }

    /**
     * 只有进度或暂停状态真的变了才重建通知。
     * 以前是一秒一次无条件 notify()：一次扫描几分钟下来，就是几百次白重画系统通知栏。
     */
    private void update() {
        int done = LinkHealth.progressDone();
        int total = LinkHealth.progressTotal();
        boolean paused = LinkHealth.isPaused();
        if (done == lastDone && total == lastTotal && paused == lastPaused) return;
        lastDone = done;
        lastTotal = total;
        lastPaused = paused;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIFICATION_ID, build());
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL,
                L10n.tr(this, "链接体检", "連結體檢", "Link check"),
                NotificationManager.IMPORTANCE_LOW);
        ch.setDescription(L10n.tr(this, "扫描链接时显示进度，可直接暂停或继续",
                "掃描連結時顯示進度，可直接暫停或繼續",
                "Shows scan progress with pause and resume controls"));
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private Notification build() {
        boolean paused = LinkHealth.isPaused();
        int done = LinkHealth.progressDone();
        int total = LinkHealth.progressTotal();
        int pct = total <= 0 ? 0 : Math.min(100, (int) (done * 100L / total));
        String title = L10n.tr(this, "链接体检 ", "連結體檢 ", "Link check ")
                + done + " / " + total;
        String text = paused
                ? L10n.tr(this, "已暂停 · 点继续接着跑", "已暫停 · 點繼續接著跑", "Paused · tap Resume to continue")
                : L10n.tr(this, "正在检测 · ", "正在檢測 · ", "Checking · ") + pct + "%";

        Intent open = new Intent(this, LinkHealthActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 20, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(content)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(Math.max(1, total), Math.min(done, Math.max(1, total)), total <= 0);
        b.setCategory(Notification.CATEGORY_PROGRESS);

        Intent act = new Intent(this, LinkHealthService.class);
        act.setAction(paused ? ACTION_RESUME : ACTION_PAUSE);
        PendingIntent pi = PendingIntent.getService(this, paused ? 22 : 21, act,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        b.addAction(new Notification.Action.Builder(
                paused ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause,
                paused ? L10n.tr(this, "继续", "繼續", "Resume") : L10n.tr(this, "暂停", "暫停", "Pause"),
                pi).build());
        return b.build();
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
