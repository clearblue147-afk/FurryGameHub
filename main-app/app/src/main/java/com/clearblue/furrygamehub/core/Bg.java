package com.clearblue.furrygamehub.core;

/**
 * 后台任务的统一入口。
 *
 * 以前每个页面都自己 `new Thread(...).start()`：点一下管理层的「刷新」，能同时起四五个线程
 * 去抢 TLS 握手，主线程被这些握手和锁饿住，表现就是"点进去过一会弹无响应"。
 * 这里固定 4 个工作线程、无界队列排队：短任务照样跑，线程数不再随点击次数增长。
 *
 * 用法：`Bg.run("mgmt", runnable)` —— 立刻返回，不阻塞 UI；要回主线程用 `Bg.ui(...)`。
 */
public final class Bg {

    private static final int WORKERS = 4;

    private static final java.util.concurrent.ThreadPoolExecutor POOL = build();

    private static java.util.concurrent.ThreadPoolExecutor build() {
        java.util.concurrent.ThreadFactory tf = new java.util.concurrent.ThreadFactory() {
            private int n = 0;

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "fgh-bg-" + (++n));
                t.setDaemon(true);
                t.setPriority(Thread.NORM_PRIORITY - 1);
                return t;
            }
        };
        java.util.concurrent.ThreadPoolExecutor p = new java.util.concurrent.ThreadPoolExecutor(
                WORKERS, WORKERS, 30L, java.util.concurrent.TimeUnit.SECONDS,
                new java.util.concurrent.LinkedBlockingQueue<Runnable>() /* 排队，不丢任务 */, tf);
        return p;
    }

    private Bg() {}

    /** 丢到后台；name 只用于调试（线程名固定，任务名会记在异常日志里）。 */
    public static void run(final String name, final Runnable r) {
        if (r == null) return;
        try {
            POOL.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        r.run();
                    } catch (Throwable t) {
                        AppLog.add("bg:" + name, String.valueOf(t));
                    }
                }
            });
        } catch (Throwable t) {
            AppLog.add("bg:" + name, String.valueOf(t));
        }
    }

    public static void run(Runnable r) {
        run("task", r);
    }

    /** 回主线程。 */
    public static void ui(Runnable r) {
        if (r == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }

    /** 主线程延时执行。 */
    public static void later(Runnable r, long ms) {
        if (r == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(r, ms);
    }
}
