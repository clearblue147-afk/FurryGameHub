package com.clearblue.furrygamehub;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;

/** 轻量运行日志：记录启动、打开插件、网页、下载、自检等关键动作，便于出问题时导出。 */
public final class AppLog {

    private static final long MAX_BYTES = 512L * 1024L;
    private static volatile Context app;

    private AppLog() {
    }

    public static synchronized void init(Context c) {
        if (c == null) return;
        app = c.getApplicationContext();
    }

    public static synchronized void add(String tag, String message) {
        Context c = app;
        if (c == null) return;
        try {
            File dir = Storage.logDir(c);
            if (!Storage.ensure(dir)) return;
            File file = new File(dir, "运行日志.log");
            if (file.length() > MAX_BYTES) {
                File old = new File(dir, "运行日志.old.log");
                if (old.exists()) old.delete();
                file.renameTo(old);
            }
            FileOutputStream out = new FileOutputStream(file, true);
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            w.write(Storage.readableTime());
            w.write("  [");
            w.write(tag == null ? "-" : tag);
            w.write("]  ");
            w.write(message == null ? "" : message);
            w.write('\n');
            w.flush();
            w.close();
        } catch (Throwable ignored) {
        }
    }

    public static File file(Context c) {
        return new File(Storage.logDir(c), "运行日志.log");
    }

    public static String tail(Context c, int maxChars) {
        File f = file(c);
        if (!f.isFile()) return "（暂无运行日志）";
        try {
            java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r");
            long start = Math.max(0, raf.length() - Math.max(1000, maxChars));
            raf.seek(start);
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = raf.readLine()) != null) sb.append(line).append('\n');
            raf.close();
            String s = sb.toString();
            return s.length() > maxChars ? s.substring(s.length() - maxChars) : s;
        } catch (Throwable t) {
            return "（日志读取失败）";
        }
    }
}
