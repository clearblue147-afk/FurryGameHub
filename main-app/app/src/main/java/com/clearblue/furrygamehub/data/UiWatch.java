package com.clearblue.furrygamehub.data;

import android.os.Handler;
import android.os.Looper;

/**
 * 界面卡死看门狗：主线程每秒回一次话，超过阈值没回就把「卡在哪儿」写进日志。
 *
 * 为什么要有：管理层那种长页面在部分手机上会「刚进来能滑，过一会儿就整页不动」，
 * 现场没有日志只能猜。这里不修任何东西，只负责把主线程当时的调用栈留下来，
 * 下次卡住时能直接从崩溃日志页看到到底卡在哪一行。
 */
public final class UiWatch {

    /** 稳定期超过这么久没回话就算卡住。 */
    private static final long STALL_MS = 2500L;
    /** 冷启动后 20 秒内门槛放低：这段时间本来活就多，卡 1.2 秒就值得记一笔。 */
    private static final long STARTUP_MS = 1200L;
    private static final long STARTUP_WINDOW_MS = 20000L;
    /** 同一次卡顿只记一条，别把日志刷满。 */
    private static final long REPORT_GAP_MS = 8000L;

    private static volatile boolean foreground = true;
    private static final Object LOCK = new Object();
    private static Handler handler;
    private static Runnable ping;

    private static volatile long beat = System.currentTimeMillis();
    private static volatile boolean started;
    private static volatile long lastReport;

    private UiWatch() {}

    public static void install() {
        if (started) return;
        started = true;
        handler = new Handler(Looper.getMainLooper());
        ping = new Runnable() {
            @Override public void run() {
                beat = System.currentTimeMillis();
                Handler h = handler;
                if (h != null && foreground) h.postDelayed(this, 1000L);
            }
        };
        handler.postDelayed(ping, 1000L);
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                while (true) {
                    try {
                        /* 退到后台就整个歇着：不再每秒醒一次去看有没有卡，
                           唤醒的那一刻什么也不做，纯粹白耗电 */
                        synchronized (LOCK) {
                            while (!foreground) LOCK.wait(30000L);
                        }
                        Thread.sleep(1000L);
                        if (!foreground) continue;
                        long gap = System.currentTimeMillis() - beat;
                        long age = com.clearblue.furrygamehub.core.Boot.ageMs();
                        boolean startup = age >= 0 && age < STARTUP_WINDOW_MS;
                        if (startup) com.clearblue.furrygamehub.core.Boot.noteGap(gap);
                        if (gap < (startup ? STARTUP_MS : STALL_MS)) continue;
                        long now = System.currentTimeMillis();
                        if (now - lastReport < (startup ? 3000L : REPORT_GAP_MS)) continue;
                        lastReport = now;
                        String where = "";
                        try {
                            for (Thread th : Thread.getAllStackTraces().keySet()) {
                                if (th.getId() != Looper.getMainLooper().getThread().getId()) continue;
                                StackTraceElement[] st = th.getStackTrace();
                                StringBuilder sb = new StringBuilder();
                                for (int i = 0; i < st.length && i < 10; i++) {
                                    sb.append("\n    at ").append(st[i].toString());
                                }
                                where = sb.toString();
                                break;
                            }
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UiWatch"); }
                        try {
                            com.clearblue.furrygamehub.core.AppLog.add("ui",
                                    (startup ? "启动期卡住 " : "界面卡住 ") + gap + "ms，主线程停在这里：" + where);
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UiWatch"); }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UiWatch"); }
                }
            }
        }, "fgh-ui-watch");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        try { t.start(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UiWatch"); }
    }

    /**
     * 前台/后台切换。后台时主线程的那一拍停掉、看门狗线程也睡死，
     * 回到前台再恢复——功能一点没少，只是别人关掉屏幕的时候不再陪着耗电。
     */
    public static void setForeground(boolean fg) {
        if (!started || foreground == fg) return;
        foreground = fg;
        beat = System.currentTimeMillis();
        Handler h = handler;
        Runnable p = ping;
        if (h != null && p != null) {
            h.removeCallbacks(p);
            if (fg) h.postDelayed(p, 1000L);
        }
        synchronized (LOCK) { LOCK.notifyAll(); }
    }
}
