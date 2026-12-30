package com.clearblue.furrygamehub.ui;

import android.view.Choreographer;

/**
 * 性能自保：盯着每一帧花了多久，跟不上就一级一级往下退。
 *
 * 现象是「不管点开哪个页面，过一会儿就整页无响应」。这类问题不一定是某一页的代码，
 * 而是玻璃这一套（流光 + 页面快照 + 每张卡重新合成）在中等机型上把主线程吃满，
 * 输入事件排不进去，系统就报无响应。这里不去猜哪一页有问题，直接按帧时间做退让：
 *
 * 1 档：停掉全屏流光（它每帧都在 invalidate）；
 * 2 档：玻璃画质整体降一档（合成用的缩放比变小）；
 * 3 档：不再为每张卡重建页面快照，玻璃只留底色。
 *
 * 用户在设置里重新选一次画质档位就会全部复位（见 {@link GlassQuality#set}）。
 */
public final class Perf {

    /** 一帧超过这个毫秒数就算跟不上（60fps 是 16.7ms）。 */
    private static final long SLOW_FRAME_MS = 26L;
    /** 连续多少帧都慢才认定「这台机器吃不下」。 */
    private static final int WINDOW = 60;

    private static volatile int level;
    private static boolean installed;
    private static long sum;
    private static int count;
    private static long lastFrameAt;
    private static int slowWindows;

    private Perf() {}

    public static int level() { return level; }

    /** 用户手动改画质：一切复位。 */
    public static void reset() {
        level = 0;
        slowWindows = 0;
        sum = 0;
        count = 0;
        GlassSheenView.setGlobalOn(true);
        GlassPageCapture.setLowPower(false);
        GlassQuality.autoDrop(0);
    }

    public static void install() {
        if (installed) return;
        installed = true;
        try {
            Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() {
                @Override public void doFrame(long ns) {
                    try { tick(ns); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Perf"); }
                    Choreographer.getInstance().postFrameCallback(this);
                }
            });
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Perf"); }
    }

    private static void tick(long ns) {
        long now = System.nanoTime();
        if (lastFrameAt != 0L) {
            long d = (now - lastFrameAt) / 1000000L;
            /* 页面静止时系统本来就不出帧，太长的间隔不算卡（休眠、锁屏、后台） */
            if (d > 0L && d < 900L) {
                sum += d;
                count++;
            }
        }
        lastFrameAt = now;
        if (count < WINDOW) return;
        long avg = sum / count;
        sum = 0;
        count = 0;
        if (avg <= SLOW_FRAME_MS) {
            slowWindows = 0;
            return;
        }
        slowWindows++;
        if (slowWindows < 2) return;
        slowWindows = 0;
        step();
    }

    private static void step() {
        if (level >= 3) return;
        level++;
        try {
            if (level == 1) {
                GlassSheenView.setGlobalOn(false);
                GlassPageCapture.setLowPower(false);
                GlassQuality.autoDrop(0);
            } else if (level == 2) {
                GlassQuality.autoDrop(1);
            } else {
                GlassQuality.autoDrop(2);
                GlassPageCapture.setLowPower(true);
            }
            com.clearblue.furrygamehub.core.AppLog.add("perf", "帧时间偏慢，自动退到第 " + level + " 档");
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Perf"); }
    }
}
