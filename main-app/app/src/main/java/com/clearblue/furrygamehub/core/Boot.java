package com.clearblue.furrygamehub.core;

import android.os.SystemClock;

/**
 * 冷启动分段打点：只记时间，不改任何流程。
 *
 * 之前只有一条「冷启动到首屏 xxx ms」，出了「进界面时被系统判定无响应」也只能猜是解压、
 * 是数据库、还是首页那一堆卡片。现在把 Application 开始、Activity 建页、首帧、首帧后
 * 2 秒内的最长卡顿分开记，日志里一眼能看出卡在哪一段。
 */
public final class Boot {

    private static volatile long startAt;
    private static volatile long actAt;
    private static volatile long uiAt;
    private static volatile long frameAt = -1;
    private static volatile long worstGap;
    private static volatile boolean reported;

    private Boot() {}

    /** 进程起点（FghApp.onCreate 第一行）。 */
    public static void begin() {
        if (startAt == 0L) startAt = SystemClock.uptimeMillis();
    }

    public static long ageMs() {
        long s = startAt;
        return s == 0L ? -1 : SystemClock.uptimeMillis() - s;
    }

    public static void onActivityCreate(long ms) {
        actAt = ms;
    }

    public static void onUiSet(long ms) {
        uiAt = ms;
    }

    /** 首帧真的画出去时调用一次。 */
    public static void onFirstFrame(long ms) {
        if (frameAt > 0) return;
        frameAt = ms;
    }

    /** 首帧之后记一次最长掉帧间隔（由 Choreographer 或看门狗提供）。 */
    public static void noteGap(long gapMs) {
        if (reported) return;
        if (gapMs > worstGap) worstGap = gapMs;
    }

    /** 首帧后 2 秒收口，写一条总账；只写一次。 */
    public static void reportOnce() {
        if (reported) return;
        reported = true;
        try {
            StringBuilder sb = new StringBuilder("冷启动分段：");
            sb.append("应用起→建页 ").append(actAt > 0 ? actAt : -1).append("ms");
            sb.append(" · 建页→挂界面 ").append(uiAt > 0 ? uiAt : -1).append("ms");
            sb.append(" · 挂界面→首帧 ").append(frameAt > 0 ? frameAt : -1).append("ms");
            if (worstGap > 0) sb.append(" · 首帧后最长帧间隔 ").append(worstGap).append("ms");
            AppLog.add("BOOT", sb.toString());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Boot"); }
    }
}
