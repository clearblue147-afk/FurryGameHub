package com.winlator.execompat;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 崩溃日志落盘、崩溃页拉起与“停止所有操作”的进程终止。 */
public final class CrashStore {
    private static final String DIR = "crash";
    private static final String LAST = "crash_last.txt";
    private static final String PENDING = "crash_pending";
    private static final String TRACE = "install_trace.log";
    public static final String KIND_CRASH = "crash";
    public static final String KIND_ANR = "anr";
    public static final String EXTRA_KIND = "crash_kind";
    public static final String EXTRA_SILENT_MS = "silent_ms";
    private static boolean handlerInstalled = false;

    private CrashStore() {}

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), DIR);
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    public static File lastFile(Context c) { return new File(dir(c), LAST); }
    private static File pendingFile(Context c) { return new File(dir(c), PENDING); }
    private static File traceFile(Context c) { return new File(dir(c), TRACE); }

    public static boolean hasCrash(Context c) { return lastFile(c).isFile() && lastFile(c).length() > 0; }
    public static boolean hasPending(Context c) { return pendingFile(c).isFile(); }

    public static String readCrash(Context c) {
        File f = lastFile(c);
        if (!f.isFile() || f.length() == 0) f = new File(dir(c), "crash_native.txt");
        if (!f.isFile()) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
                if (sb.length() > 24000) break;
            }
        }
        catch (Throwable ignored) {}
        return sb.toString();
    }

    public static void clear(Context c) {
        try { lastFile(c).delete(); } catch (Throwable ignored) {}
        try { new File(dir(c), "crash_native.txt").delete(); } catch (Throwable ignored) {}
        try { pendingFile(c).delete(); } catch (Throwable ignored) {}
        try { traceFile(c).delete(); } catch (Throwable ignored) {}
    }

    /** 安装/初始化阶段标记，进程被直接杀死后仍能知道停在哪个阶段。 */
    public static void trace(Context c, String message) {
        try {
            File f = traceFile(c);
            if (f.length() > 64 * 1024) f.delete();
            try (FileOutputStream out = new FileOutputStream(f, true)) {
                out.write((new SimpleDateFormat("HH:mm:ss.SSS", Locale.ENGLISH).format(new Date())
                        + "  " + message + "\n").getBytes(StandardCharsets.UTF_8));
            }
        }
        catch (Throwable ignored) {}
    }

    public static void resetTrace(Context c) {
        try { traceFile(c).delete(); } catch (Throwable ignored) {}
    }

    public static String readTrace(Context c) {
        File f = traceFile(c);
        if (!f.isFile()) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
                if (sb.length() > 8000) break;
            }
        }
        catch (Throwable ignored) {}
        return sb.toString();
    }

    public static void clearPending(Context c) {
        try { pendingFile(c).delete(); } catch (Throwable ignored) {}
    }

    public static String processName(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 28) return android.app.Application.getProcessName();
        }
        catch (Throwable ignored) {}
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/self/cmdline")))) {
            String s = r.readLine();
            if (s == null) return "";
            int nul = s.indexOf('\0');
            if (nul >= 0) s = s.substring(0, nul);
            return s.trim();
        }
        catch (Throwable ignored) { return ""; }
    }

    public static void install(final Context context) {
        if (handlerInstalled) return;
        if (processName(context).endsWith(":crash")) return;
        handlerInstalled = true;
        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            write(app, thread, throwable);
            showCrashPage(app);
            try { Thread.sleep(900); } catch (InterruptedException ignored) {}
            // 崩溃页已由 :crash 独立进程接管；主进程立即终止，停止所有定时器、下载、导入和游戏进程。
            Process.killProcess(Process.myPid());
            System.exit(10);
            if (previous != null) previous.uncaughtException(thread, throwable);
        });
    }

    public static void write(Context context, Thread thread, Throwable throwable) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            throwable.printStackTrace(pw);
            pw.flush();
            String stack = sw.toString();
            if (stack.length() > 24000) stack = stack.substring(0, 24000) + "\n…(已截断)";

            String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "unknown";
            String header = "时间：" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(new Date())
                    + "\n版本：" + appVersion(context)
                    + "\n设备：" + Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE
                    + " / " + abi
                    + "\n线程：" + (thread == null ? "unknown" : thread.getName())
                    + "\n\n";

            try (FileOutputStream out = new FileOutputStream(lastFile(context), false)) {
                out.write((header + stack).getBytes(StandardCharsets.UTF_8));
            }
            try (FileOutputStream out = new FileOutputStream(pendingFile(context), false)) {
                out.write("1".getBytes(StandardCharsets.UTF_8));
            }
        }
        catch (Throwable ignored) {}
    }

    private static String appVersion(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        }
        catch (Throwable ignored) { return "unknown"; }
    }

    public static void writeAnr(Context context, long silentMs, StackTraceElement[] stack, String trace) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("类型：界面无响应（ANR）\n")
              .append("时间：").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(new Date())).append("\n")
              .append("版本：").append(appVersion(context)).append("\n")
              .append("设备：").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
              .append(" / Android ").append(Build.VERSION.RELEASE)
              .append(" / ").append(Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "unknown").append("\n")
              .append("主线程无响应：").append(silentMs / 1000).append(" 秒\n")
              .append("说明：ANR 不是 Java 异常，以下是主线程被卡住时的真实堆栈。\n\n")
              .append("---- 主线程堆栈 ----\n");
            if (stack != null && stack.length > 0) {
                for (StackTraceElement e : stack) sb.append("    at ").append(e).append('\n');
            }
            else sb.append("    (未取到主线程堆栈)\n");
            if (trace != null && !trace.isEmpty()) {
                sb.append("\n---- 安装/初始化阶段记录 ----\n").append(trace);
            }
            String text = sb.toString();
            if (text.length() > 30000) text = text.substring(0, 30000) + "\n…(已截断)";
            try (FileOutputStream out = new FileOutputStream(lastFile(context), false)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
            }
            try (FileOutputStream out = new FileOutputStream(pendingFile(context), false)) {
                out.write("1".getBytes(StandardCharsets.UTF_8));
            }
        }
        catch (Throwable ignored) {}
    }

    public static void showCrashPage(Context context) {
        showCrashPage(context, KIND_CRASH, 0);
    }

    public static void showCrashPage(Context context, String kind, long silentMs) {
        try {
            Intent i = new Intent(context, CrashReportActivity.class);
            i.putExtra(EXTRA_KIND, kind);
            i.putExtra(EXTRA_SILENT_MS, silentMs);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            context.startActivity(i);
        }
        catch (Throwable ignored) {}
    }
}
