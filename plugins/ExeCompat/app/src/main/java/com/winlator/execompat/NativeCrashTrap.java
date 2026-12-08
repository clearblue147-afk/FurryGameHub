package com.winlator.execompat;

import android.content.Context;

/** native 信号崩溃捕获：SIGSEGV/SIGABRT 不会走 Java 异常处理器，只能在这里落盘。 */
public final class NativeCrashTrap {
    private static boolean loaded = false;
    private static boolean installed = false;

    static {
        try {
            System.loadLibrary("crashtrap");
            loaded = true;
        }
        catch (Throwable ignored) { loaded = false; }
    }

    private NativeCrashTrap() {}

    public static void install(Context context) {
        if (!loaded || installed) return;
        try {
            String dir = context.getFilesDir().getAbsolutePath() + "/crash";
            new java.io.File(dir).mkdirs();
            install(dir);
            installed = true;
            CrashStore.trace(context, "native 信号捕获已安装");
        }
        catch (Throwable t) {
            CrashStore.trace(context, "native 信号捕获安装失败: " + t);
        }
    }

    private static native void install(String dir);
}
