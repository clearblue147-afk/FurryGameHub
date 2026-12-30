package com.clearblue.furrygamehub.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewTreeObserver;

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
    /** 当前挂着测量的那棵视图树（只有一个页面在前台，所以只需要一个）。 */
    /** 弱引用：只在页面活着的时候需要它，页面没了就允许回收（静态强引用会拖住整棵树）。 */
    private static java.lang.ref.WeakReference<View> tracked;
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

    /**
     * 只装开关，不挂任何循环。
     *
     * 以前这里是一层常驻的 Choreographer 帧回调：它每帧都要重新排队一次，
     * 于是**只要进程活着**（包括在后台、包括停在一个完全静止的页面上），
     * 屏幕的 60Hz 每帧都会把主线程叫醒一次——什么也不画，也要醒。
     * 现在改成挂在「这一屏真的在画」的时候（见 {@link #attach}）：
     * 页面静止就没有一次回调，页面在动才测量。
     */
    public static void install() {
        installed = true;
    }

    /** 有页面回到前台：挂上当前这棵视图树的绘制回调。 */
    public static void attach(Activity a) {
        if (a == null || !installed) return;
        detach();
        try {
            View root = a.getWindow().getDecorView();
            root.getViewTreeObserver().addOnDrawListener(DRAW);
            tracked = new java.lang.ref.WeakReference<View>(root);
            lastFrameAt = 0L;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Perf"); }
    }

    /** 页面退到后台：把回调摘掉，静止期间一次都不再被叫醒。 */
    public static void detach() {
        View root = tracked == null ? null : tracked.get();
        tracked = null;
        lastFrameAt = 0L;
        if (root == null) return;
        try {
            ViewTreeObserver vt = root.getViewTreeObserver();
            if (vt.isAlive()) vt.removeOnDrawListener(DRAW);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Perf"); }
    }

    /** 只在真的画了一帧时才进来一次：没有绘制就没有测量，也不会有任何唤醒。 */
    private static final ViewTreeObserver.OnDrawListener DRAW = new ViewTreeObserver.OnDrawListener() {
        @Override public void onDraw() {
            try { tick(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Perf"); }
        }
    };

    private static void tick() {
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
