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

    /** 别处（比如镜像层）要拿应用上下文时用这个，没有就返回 null。 */
    public static Context ctx() {
        return app;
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
            /* readLine() 是按单字节拼字符串，中文会变成「ä¸»è½¯ä»¶」这种乱码；
               这里按字节读回来再用 UTF-8 解码，并丢掉被截断的首行。 */
            java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r");
            long len = raf.length();
            long want = Math.max(2000L, maxChars * 3L);
            long start = Math.max(0L, len - want);
            raf.seek(start);
            byte[] buf = new byte[(int) (len - start)];
            int off = 0;
            while (off < buf.length) {
                int n = raf.read(buf, off, buf.length - off);
                if (n <= 0) break;
                off += n;
            }
            raf.close();
            String s = new String(buf, 0, off, "UTF-8");
            if (start > 0) {
                int nl = s.indexOf('\n');
                if (nl >= 0) s = s.substring(nl + 1);
            }
            return s.length() > maxChars ? s.substring(s.length() - maxChars) : s;
        } catch (Throwable t) {
            return "（日志读取失败）";
        }
    }
}
