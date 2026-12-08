package com.inkshelf.reader;

import android.content.Context;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 未捕获异常落盘；只在本地保存最近一份，设置页可查看/分享。 */
public final class CrashLog {
    private CrashLog() {}

    public static void install(final Context context) {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                File dir = new File(context.getFilesDir(), "crash");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, "last.txt");
                try (FileWriter w = new FileWriter(out, false)) {
                    w.write(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date()) + "\n");
                    w.write("thread=" + thread.getName() + "\n\n");
                    w.write(sw.toString());
                }
            } catch (Throwable ignored) {}
            if (previous != null) previous.uncaughtException(thread, error);
            else System.exit(2);
        });
    }

    public static String read(Context c) {
        try {
            File f = new File(new File(c.getFilesDir(), "crash"), "last.txt");
            if (!f.isFile()) return "";
            StringBuilder b = new StringBuilder();
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f))) {
                String line; while ((line = r.readLine()) != null) b.append(line).append('\n');
            }
            return b.toString();
        } catch (Throwable t) { return ""; }
    }

    public static void clear(Context c) {
        try { new File(new File(c.getFilesDir(), "crash"), "last.txt").delete(); } catch (Throwable ignored) {}
    }
}
