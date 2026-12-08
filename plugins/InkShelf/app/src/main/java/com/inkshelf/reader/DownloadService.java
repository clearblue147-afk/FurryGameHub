package com.inkshelf.reader;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

import org.json.JSONObject;

/** 前台服务：串行缓存队列；在线章节先取页面地址，再落盘到私有目录。 */
public class DownloadService extends Service {
    private static final String CHANNEL = "inkshelf_downloads";
    private static final int NOTIFY_ID = 7001;
    private volatile boolean running;
    private Thread worker;
    private static volatile boolean aborted = false;
    public static void cancel(Context c) {
        aborted = true;
        DownloadQueue.clear(c);
        c.stopService(new Intent(c, DownloadService.class));
    }

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "墨阁离线缓存", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("后台缓存漫画章节");
            nm.createNotificationChannel(ch);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        aborted = false;
        int jobs = DownloadQueue.size(this);
        DownloadQueue.beginSession(this, jobs);
        startForeground(NOTIFY_ID, note("准备缓存 · 队列 " + jobs + " 章", true));
        if (!running) {
            running = true;
            worker = new Thread(this::runQueue, "inkshelf-download");
            worker.start();
        }
        return START_STICKY;
    }

    private void runQueue() {
        int totalJobs = Math.max(1, DownloadQueue.size(this));
        int doneJobs = 0;
        try {
            while (true) {
                if (aborted || !running) break;
                if (DownloadQueue.paused(this)) {
                    Store.sp(this).edit().putString("download_state", "paused").apply();
                    notify("已暂停 · 队列保留 " + DownloadQueue.size(this) + " 章", false);
                    break;
                }
                JSONObject job = DownloadQueue.next(this);
                if (job == null) break;
                String mangaId = job.optString("manga");
                int ci = job.optInt("chapter");
                Store.Manga m = Store.manga(mangaId, this);
                if (m == null || ci < 0 || ci >= m.chapters.size()) continue;
                Store.Chapter ch = m.chapters.get(ci);
                final String currentName = m.title + " · " + ch.title;
                try {
                    DownloadQueue.current(this, currentName + "（读取页列表）", 0, 0, doneJobs, totalJobs);
                    notify("正在读取：" + currentName, true);
                    if (ch.pages.isEmpty() && ch.remoteId != null && ch.remoteId.length() > 0) {
                        java.util.List<String> pages = RemoteSource.loadPagesBlocking(m, ch);
                        ch.pages.clear(); ch.pages.addAll(pages);
                        ch.pageCount = pages.size();
                        Store.save(this, m);
                    }
                    if (!ch.pages.isEmpty()) {
                        final int completedNow = doneJobs;
                        final Store.Chapter fch = ch;
                        OfflineCache.cacheForService(this, m, ci, new OfflineCache.Callback() {
                            @Override public void onProgress(int done, int total, String message) {
                                DownloadQueue.current(DownloadService.this, currentName, done, total, completedNow, totalJobs);
                                DownloadService.this.notify("正在缓存 " + done + "/" + total + "：" + currentName, true);
                            }
                            @Override public void onDone(boolean ok, String message) {}
                        });
                    }
                    doneJobs++;
                    DownloadQueue.current(this, "已完成 " + doneJobs + " / " + totalJobs + " 章", 0, 0, doneJobs, totalJobs);
                } catch (Throwable ignored) {
                    // 单章失败重排队尾重试，仍不终止整条队列；已落盘的页会续传。
                    if (DownloadQueue.retry(this, job)) {
                        notify("缓存失败，稍后重试：" + m.title + " · " + ch.title, true);
                    }
                }
            }
            DownloadQueue.finish(this, !aborted);
            notify(aborted ? "下载已取消" : "离线缓存已完成", false);
        } catch (Throwable ignored) {
            DownloadQueue.finish(this, false);
            notify("缓存已停止", false);
        } finally {
            running = false;
            stopForeground(true);
            stopSelf();
        }
    }

    private Notification note(String text, boolean ongoing) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 7002, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_nav_shelf).setContentTitle("墨阁").setContentText(text)
                .setOngoing(ongoing).setContentIntent(pi);
        if (ongoing) b.setProgress(0, 0, true);
        return b.build();
    }

    private void notify(String text, boolean ongoing) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(NOTIFY_ID, note(text, ongoing));
        } catch (Throwable ignored) {}
    }

    @Override public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
