package com.clearblue.novelreader;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.database.Cursor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** 插件私有目录，不申请存储权限，也不读写用户没选的文件。 */
public final class Storage {
    private Storage() { }

    public static File root(Context c) {
        File f = new File(c.getFilesDir(), "novel");
        if (!f.exists()) f.mkdirs();
        return f;
    }

    public static File bookDir(Context c, String id) {
        File f = new File(root(c), "books/" + id);
        if (!f.exists()) f.mkdirs();
        return f;
    }

    public static String displayName(Context c, Uri uri) {
        if (uri == null) return "";
        try (Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return cur.getString(i);
            }
        } catch (Throwable ignored) { }
        String p = uri.getLastPathSegment();
        return p == null ? "" : p;
    }

    public static File copyTo(Context c, Uri uri, File dst) throws Exception {
        ContentResolver cr = c.getContentResolver();
        try (InputStream in = cr.openInputStream(uri); OutputStream out = new FileOutputStream(dst)) {
            if (in == null) throw new Exception("无法读取文件");
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        return dst;
    }

    public static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k);
        }
        f.delete();
    }

    public static String humanBytes(long n) {
        if (n >= 1048576) return String.format(java.util.Locale.US, "%.1f MB", n / 1048576.0);
        if (n >= 1024) return String.format(java.util.Locale.US, "%.0f KB", n / 1024.0);
        return n + " B";
    }
}
