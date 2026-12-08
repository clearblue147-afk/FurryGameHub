package com.inkshelf.reader;

import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

/** 持久化离线缓存队列；实际下载由 DownloadService 在后台串行执行。 */
public final class DownloadQueue {
    private static final String KEY = "download_queue";
    private DownloadQueue() {}

    public static synchronized void enqueue(Context c, String mangaId, int chapter) {
        try {
            JSONArray a = new JSONArray(Store.sp(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && mangaId.equals(o.optString("manga")) && chapter == o.optInt("chapter")) return;
            }
            a.put(new JSONObject().put("manga", mangaId).put("chapter", chapter));
            Store.sp(c).edit().putString(KEY, a.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static synchronized JSONObject next(Context c) {
        try {
            JSONArray a = new JSONArray(Store.sp(c).getString(KEY, "[]"));
            if (a.length() == 0) return null;
            JSONObject first = a.optJSONObject(0);
            JSONArray rest = new JSONArray();
            for (int i = 1; i < a.length(); i++) rest.put(a.get(i));
            Store.sp(c).edit().putString(KEY, rest.toString()).apply();
            return first;
        } catch (Throwable t) { return null; }
    }

    public static synchronized int size(Context c) {
        try { return new JSONArray(Store.sp(c).getString(KEY, "[]")).length(); } catch (Throwable t) { return 0; }
    }

    /** 单章失败后放回队尾，最多重试 2 次；返回是否还有重试机会。 */
    public static synchronized boolean retry(Context c, JSONObject job) {
        try {
            int tries = job.optInt("try", 0);
            if (tries >= 2) return false;
            job.put("try", tries + 1);
            JSONArray a = new JSONArray(Store.sp(c).getString(KEY, "[]"));
            a.put(job);
            Store.sp(c).edit().putString(KEY, a.toString()).apply();
            return true;
        } catch (Throwable t) { return false; }
    }

    public static synchronized void clear(Context c) {
        Store.sp(c).edit().remove(KEY).apply();
    }

    public static boolean paused(Context c) { return Store.sp(c).getBoolean("download_paused", false); }

    public static void pause(Context c) {
        Store.sp(c).edit().putBoolean("download_paused", true)
                .putString("download_state", "paused").apply();
    }

    public static void resume(Context c) {
        Store.sp(c).edit().putBoolean("download_paused", false)
                .putString("download_state", "running").apply();
        start(c);
    }

    /** 下载中心的状态都写在 SharedPreferences，Activity 轮询即可，不依赖通知。 */
    public static void beginSession(Context c, int jobs) {
        Store.sp(c).edit().putBoolean("download_paused", false)
                .putString("download_state", jobs > 0 ? "running" : "idle")
                .putInt("download_total_jobs", jobs)
                .putInt("download_done_jobs", 0)
                .putString("download_current", jobs > 0 ? "准备下载…" : "暂无任务")
                .putInt("download_page_done", 0)
                .putInt("download_page_total", 0).apply();
    }

    public static void current(Context c, String name, int pageDone, int pageTotal, int doneJobs, int totalJobs) {
        Store.sp(c).edit().putString("download_current", name)
                .putString("download_state", "running")
                .putInt("download_page_done", pageDone)
                .putInt("download_page_total", pageTotal)
                .putInt("download_done_jobs", doneJobs)
                .putInt("download_total_jobs", totalJobs).apply();
    }

    public static void finish(Context c, boolean ok) {
        Store.sp(c).edit().putString("download_state", ok ? "done" : "error")
                .putString("download_current", ok ? "全部缓存完成" : "下载已停止")
                .putInt("download_page_done", 100).putInt("download_page_total", 100).apply();
    }

    public static void start(Context c) {
        Intent i = new Intent(c, DownloadService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Throwable ignored) {}
    }

    public static int enqueueManga(Context c, Store.Manga m) {
        int added = 0;
        for (int i = 0; i < m.chapters.size(); i++) {
            Store.Chapter ch = m.chapters.get(i);
            if (ch.pages.isEmpty() && (ch.remoteId == null || ch.remoteId.length() == 0)) continue;
            if (OfflineCache.chapterCached(c, m, i)) continue;
            enqueue(c, m.id, i); added++;
        }
        if (added > 0) start(c);
        return added;
    }
}
