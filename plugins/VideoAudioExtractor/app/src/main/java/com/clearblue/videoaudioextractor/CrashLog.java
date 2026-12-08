package com.clearblue.videoaudioextractor;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * 全局崩溃捕获：未处理异常写成文件放进「崩溃日志」目录（一个崩溃一个文件），
 * 然后交回系统原有处理器，应用照常退出，不会静默卡住。
 */
public final class CrashLog {

    private static volatile Context appContext;

    private CrashLog() {
    }

    /** 安装全局捕获；已经是本类处理器时不重复包装。 */
    public static void install(Context c) {
        if (c == null) return;
        appContext = c.getApplicationContext();
        Storage.ensureTree(appContext);

        Thread.UncaughtExceptionHandler current = Thread.getDefaultUncaughtExceptionHandler();
        if (current instanceof Handler) return;
        Thread.setDefaultUncaughtExceptionHandler(new Handler(current));
    }

    /** 交回系统原有处理器：没有的话就按系统默认方式结束进程。 */
    private static void forward(Thread.UncaughtExceptionHandler previous, Thread thread, Throwable error) {
        if (previous != null) {
            previous.uncaughtException(thread, error);
        } else {
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        }
    }

    private static final class Handler implements Thread.UncaughtExceptionHandler {

        private final Thread.UncaughtExceptionHandler previous;

        Handler(Thread.UncaughtExceptionHandler previous) {
            this.previous = previous;
        }

        @Override
        public void uncaughtException(Thread thread, Throwable error) {
            /* 记录本身绝不能再次抛异常，否则会把真正的崩溃原因盖住 */
            try {
                write(appContext, thread, error);
            } catch (Throwable ignored) {
            }
            forward(previous, thread, error);
        }
    }

    /** 写一份崩溃记录，返回落盘文件（失败返回 null）。 */
    public static File write(Context c, Thread thread, Throwable error) {
        File dir = Storage.crashDir(c);
        if (!Storage.ensure(dir)) {
            dir = Storage.appDir(c);
            if (!Storage.ensure(dir)) return null;
        }
        File file = new File(dir, "crash_" + Storage.stamp() + ".log");

        StringBuilder sb = new StringBuilder();
        sb.append("时间: ").append(Storage.readableTime()).append('\n');
        sb.append("软件: ").append(Storage.appName(c)).append(" (").append(c.getPackageName()).append(")\n");
        sb.append("线程: ").append(thread == null ? "未知" : thread.getName()).append('\n');
        sb.append("机型: ").append(android.os.Build.BRAND).append(' ').append(android.os.Build.MODEL)
                .append(" / Android ").append(android.os.Build.VERSION.RELEASE)
                .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n");
        sb.append('\n').append("异常堆栈:\n");
        sb.append(stackOf(error));

        FileOutputStream out = null;
        OutputStreamWriter w = null;
        try {
            out = new FileOutputStream(file, false);
            w = new OutputStreamWriter(out, "UTF-8");
            w.write(sb.toString());
            w.flush();
            return file;
        } catch (Throwable t) {
            return null;
        } finally {
            try {
                if (w != null) w.close();
            } catch (Exception ignored) {
            }
            try {
                if (out != null) out.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static String stackOf(Throwable error) {
        if (error == null) return "(无异常对象)\n";
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        try {
            error.printStackTrace(pw);
            pw.flush();
        } catch (Throwable ignored) {
        }
        return sw.toString();
    }
}