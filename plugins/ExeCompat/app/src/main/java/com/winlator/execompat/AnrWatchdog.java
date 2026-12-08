package com.winlator.execompat;

import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * ANR 看门狗：Android 的“应用无响应”不是异常，UncaughtExceptionHandler 抓不到。
 * 这里每秒向主线程投递一次心跳，若主线程超过阈值没有回心跳，就抓取主线程堆栈、
 * 写入崩溃日志并拉起 :crash 崩溃页，然后强制结束主进程。
 */
public final class AnrWatchdog {
    private static final long CHECK_INTERVAL = 1000L;
    private static final long BLOCK_THRESHOLD = 7000L;
    private static final long STARTUP_GRACE = 5000L;

    private static final AtomicBoolean started = new AtomicBoolean(false);
    private static final AtomicBoolean fired = new AtomicBoolean(false);
    private static volatile long lastHeartbeat = SystemClock.uptimeMillis();

    private AnrWatchdog() {}

    public static void start(final Context context) {
        if (CrashStore.processName(context).endsWith(":crash")) return;
        if (!started.compareAndSet(false, true)) return;
        final Application app = (Application)context.getApplicationContext();

        final Handler main = new Handler(Looper.getMainLooper());
        final Runnable beat = new Runnable() {
            @Override public void run() {
                lastHeartbeat = SystemClock.uptimeMillis();
                main.postDelayed(this, 500);
            }
        };
        main.post(beat);

        Thread t = new Thread(() -> {
            try { Thread.sleep(STARTUP_GRACE); } catch (InterruptedException ignored) {}
            while (!fired.get()) {
                try { Thread.sleep(CHECK_INTERVAL); } catch (InterruptedException ignored) {}
                if (!isForeground(app)) continue;
                long silent = SystemClock.uptimeMillis() - lastHeartbeat;
                if (silent >= BLOCK_THRESHOLD) {
                    if (!fired.compareAndSet(false, true)) return;
                    captureAndStop(app, silent);
                    return;
                }
            }
        }, "execompat-anr-watchdog");
        t.setDaemon(true);
        t.start();
    }

    private static boolean isForeground(Context context) {
        try {
            ActivityManager am = (ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return true;
            ActivityManager.RunningAppProcessInfo info = new ActivityManager.RunningAppProcessInfo();
            ActivityManager.getMyMemoryState(info);
            return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE;
        }
        catch (Throwable ignored) { return true; }
    }

    private static void captureAndStop(Context context, long silentMs) {
        try {
            Thread mainThread = Looper.getMainLooper().getThread();
            // 主线程可能卡在 native/系统调用里，Java 堆栈只能看到调用入口，但足够定位是哪个阶段。
            StackTraceElement[] stack = mainThread.getStackTrace();
            CrashStore.writeAnr(context, silentMs, stack, CrashStore.readTrace(context));
            CrashStore.showCrashPage(context, CrashStore.KIND_ANR, silentMs);
        }
        catch (Throwable ignored) {}
        try { Thread.sleep(1200); } catch (InterruptedException ignored) {}
        Process.killProcess(Process.myPid());
        System.exit(11);
    }
}
