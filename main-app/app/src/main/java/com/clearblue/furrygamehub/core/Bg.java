package com.clearblue.furrygamehub.core;

/**
 * 后台任务的统一入口。
 *
 * 以前每个页面都自己 `new Thread(...).start()`：点一下管理层的「刷新」，能同时起四五个线程
 * 去抢 TLS 握手，主线程被这些握手和锁饿住，表现就是"点进去过一会弹无响应"。
 * 这里固定 4 个工作线程、无界队列排队：短任务照样跑，线程数不再随点击次数增长。
 *
 * 2027-12 这一版补了三件「看不见」的事：
 * 1. `ui/later` 不再每次 new 一个 Handler（一次点击就能建好几个，白扔的对象）；
 * 2. 超过 600ms 的任务记一条 `bg:slow:<名字>`，谁在暗处吃时间一眼能看到；
 * 3. 队列堆到 12 个以上记一次积压，同一批积压 10 秒内只记一次，不刷屏。
 *
 * 刻意**没有**做的事：把 loadBoth 里「两条通道并行 + join」的那两个线程也塞进池子——
 * 4 个工人里两个在等对方，剩下两个还要跑别的任务，容易互等死锁。那种「池内再等待」的代码
 * 必须留在池外的短生命周期线程里。
 *
 * 用法：`Bg.run("mgmt", runnable)` —— 立刻返回，不阻塞 UI；要回主线程用 `Bg.ui(...)`。
 */
public final class Bg {

    /* 6 个工人：把「一次写要挨个发到 9 台 broker」的广播任务也算进去了。
       2 个在等连接名额（Mq 的 MAX_OPEN=2）、2 个在挨台发布会把 4 个工人全占死，
       点一下的读就只能排在后面；6 个留出周转位，又不至于回到「点一下起五六条线程」。 */
    private static final int WORKERS = 6;
    /** 超过这个时长就算「慢任务」，记一条日志。600ms 是主线程一帧 16ms 的三十多倍，肉眼能感到卡。 */
    private static final long SLOW_MS = 600L;
    private static final int BACKLOG_WARN = 12;

    private static final java.util.concurrent.ThreadPoolExecutor POOL = build();
    private static final android.os.Handler MAIN =
            new android.os.Handler(android.os.Looper.getMainLooper());

    private static volatile long lastBacklogLog;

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

    /** 丢到后台；name 只用于调试（线程名固定，任务名会记在异常与慢任务日志里）。 */
    public static void run(final String name, final Runnable r) {
        if (r == null) return;
        final String tag = name == null ? "task" : name;
        try {
            int queued = POOL.getQueue().size();
            if (queued >= BACKLOG_WARN) {
                long now = System.currentTimeMillis();
                if (now - lastBacklogLog > 10000L) {
                    lastBacklogLog = now;
                    AppLog.add("bg:backlog", queued + " 个任务在排队（最新：" + tag + "）");
                }
            }
            POOL.execute(new Runnable() {
                @Override
                public void run() {
                    long t0 = System.nanoTime();
                    try {
                        r.run();
                    } catch (Throwable t) {
                        AppLog.add("bg:" + tag, String.valueOf(t));
                    } finally {
                        long ms = (System.nanoTime() - t0) / 1000000L;
                        if (ms >= SLOW_MS) {
                            AppLog.add("bg:slow:" + tag, ms + "ms");
                        }
                    }
                }
            });
        } catch (Throwable t) {
            AppLog.add("bg:" + tag, String.valueOf(t));
        }
    }

    public static void run(Runnable r) {
        run("task", r);
    }

    /** 回主线程。 */
    public static void ui(Runnable r) {
        if (r == null) return;
        MAIN.post(r);
    }

    /** 主线程延时执行。 */
    public static void later(Runnable r, long ms) {
        if (r == null) return;
        MAIN.postDelayed(r, ms);
    }

    /** 撤掉一个还没跑的主线程回调（页面已经关了，别再回主线程摸旧界面）。 */
    public static void cancel(Runnable r) {
        if (r == null) return;
        MAIN.removeCallbacks(r);
    }
}
