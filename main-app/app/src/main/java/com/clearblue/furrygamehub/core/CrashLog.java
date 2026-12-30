package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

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
        /* 先把处理器装好，再去碰存储：目录创建/探针文件在极慢的存储上也可能卡住，
           不能因为准备日志目录失败而让真正的启动异常没有捕获。 */
        Thread.UncaughtExceptionHandler current = Thread.getDefaultUncaughtExceptionHandler();
        if (current instanceof Handler) return;
        Thread.setDefaultUncaughtExceptionHandler(new Handler(current));
        try {
            Storage.ensureTree(appContext);
        } catch (Throwable ignored) {
            /* 目录稍后写崩溃记录时还会再尝试 */
        }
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
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLog"); }
            /* 崩了就往云端报一份：管理层和带官方称号的人能在「崩溃日志」里看到是谁、什么设备、什么时候 */
            try {
                CrashReport.share(appContext, error, thread == null ? "" : thread.getName());
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLog"); }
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
            } catch (Exception ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLog"); }
            try {
                if (out != null) out.close();
            } catch (Exception ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLog"); }
        }
    }

    /** 本机最近写下的崩溃记录，按时间倒序；只读文件名，不解析内容。 */
    public static java.util.List<File> recent(Context c) {
        java.util.List<File> out = new java.util.ArrayList<File>();
        File dir = Storage.crashDir(c);
        File[] fs = dir.listFiles();
        if (fs != null) {
            for (File f : fs) {
                if (f != null && f.isFile() && f.getName().startsWith("crash_")
                        && f.getName().endsWith(".log")) out.add(f);
            }
        }
        java.util.Collections.sort(out, new java.util.Comparator<File>() {
            @Override public int compare(File x, File y) {
                return Long.compare(y.lastModified(), x.lastModified());
            }
        });
        return out;
    }

    /** 读一份记录的前 4 万字符，够看清异常类型与栈顶，避免把整份日志塞进弹窗。 */
    public static String read(File f) {
        if (f == null || !f.isFile()) return "";
        StringBuilder sb = new StringBuilder();
        java.io.BufferedReader r = null;
        try {
            r = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
                if (sb.length() > 40000) break;
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLog"); } finally {
            try { if (r != null) r.close(); } catch (Exception ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLog"); }
        }
        return sb.toString();
    }

    public static int clear(Context c) {
        int n = 0;
        for (File f : recent(c)) if (f.delete()) n++;
        return n;
    }

    private static String stackOf(Throwable error) {
        if (error == null) return "(无异常对象)\n";
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        try {
            error.printStackTrace(pw);
            pw.flush();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLog"); }
        return sw.toString();
    }
}